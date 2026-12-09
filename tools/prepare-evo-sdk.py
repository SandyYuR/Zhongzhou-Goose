#!/usr/bin/env python3
"""Assemble the Android SDK for the exact EVO core and plugin revisions in the lock."""
import argparse
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile


def run(*args):
    subprocess.run([str(arg) for arg in args], check=True)


def checkout(repository, commit, path, submodules=True):
    if not re.fullmatch(r"amzxyz/librime-evo(?:-lua|-octagram)?", repository):
        raise ValueError(f"Unexpected EVO source: {repository}")
    if not re.fullmatch(r"[0-9a-f]{40}", commit):
        raise ValueError(f"Expected a full commit for {repository}")
    path.mkdir(parents=True, exist_ok=True)
    run("git", "init", "-q", path)
    run("git", "-C", path, "fetch", "--depth=1", f"https://github.com/{repository}.git", commit)
    run("git", "-C", path, "checkout", "--quiet", "--detach", commit)
    if submodules:
        run("git", "-C", path, "submodule", "update", "--init", "--recursive", "--depth=1")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--lock", type=Path, required=True)
    parser.add_argument("--dependencies", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--abi", action="append", required=True)
    parser.add_argument("--offline", action="store_true")
    args = parser.parse_args()
    if args.offline:
        parser.error("The requested EVO SDK must first be prepared online")
    sdk_root = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not sdk_root:
        parser.error("Set ANDROID_HOME to the Android SDK directory")
    os.environ["ANDROID_HOME"] = sdk_root
    if not sys.platform.startswith("linux"):
        parser.error("Build the locked EVO SDK on Linux or pass -PreleaseEvoSdkDir")
    sdk = Path(sdk_root)
    # Check the same versions used by the Android Gradle build.
    from importlib.util import module_from_spec, spec_from_file_location
    spec = spec_from_file_location("evo_recipe", Path(__file__).with_name("build-evo-sdk.py"))
    recipe = module_from_spec(spec)
    spec.loader.exec_module(recipe)
    packages = []
    if not (sdk / "ndk" / recipe.NDK / "source.properties").exists():
        packages.append(f"ndk;{recipe.NDK}")
    if not (sdk / "cmake" / recipe.CMAKE / "bin/cmake").exists():
        packages.append(f"cmake;{recipe.CMAKE}")
    if packages:
        manager = shutil.which("sdkmanager") or sdk / "cmdline-tools/latest/bin/sdkmanager"
        run(manager, f"--sdk_root={sdk}", "--install", *packages)
    lock = json.loads(args.lock.read_text())
    builder = Path(__file__).with_name("build-evo-sdk.py")
    with tempfile.TemporaryDirectory(prefix="locked-evo-") as tmp:
        work = Path(tmp)
        core = work / "core"
        checkout(lock["repository"], lock["commit"], core, submodules=False)
        run("git", "-C", core, "submodule", "update", "--init", "--depth=1", "deps/spdlog")
        for plugin in ("lua", "octagram"):
            checkout(lock[f"{plugin}_repository"], lock[f"{plugin}_commit"], core / "plugins" / plugin)

        manifest = None
        template = core / "plugins/lua/cmake/BuildLuaJIT.cmake.in"
        original_template = template.read_bytes()
        for abi in args.abi:
            part = work / abi
            try:
                run(sys.executable, builder, "--core", core, "--dependencies", args.dependencies,
                    "--output", part, "--abi", abi)
            finally:
                template.write_bytes(original_template)
            current = json.loads((part / "sdk-manifest.json").read_text())
            if manifest is None:
                manifest = {**current, "abis": [], "files": {}}
            manifest["abis"].append(abi)
            for name, digest in current["files"].items():
                previous = manifest["files"].setdefault(name, digest)
                if digest != previous:
                    raise RuntimeError(f"Different SDK inputs for shared file {name}")
                target = args.output / name
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(part / name, target)
        (args.output / "sdk-manifest.json").write_text(json.dumps(manifest, indent=2) + "\n")


if __name__ == "__main__":
    main()
