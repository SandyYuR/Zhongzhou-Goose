#!/usr/bin/env python3
"""Bundle the explicitly selected Zhongzhou Goose layout skill, or verify it.

No build task depends on a maintainer's workspace. With --check and no --source,
this checks the committed bundle only. --source additionally detects source drift.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path

BUNDLE = Path(__file__).resolve().parents[1] / "app/src/main/assets/assistants/layout"
MANIFEST = "skill-manifest.json"

def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()

def skill_files(source: Path) -> list[str]:
    if not (source / "SKILL.md").is_file():
        raise ValueError("The source must contain SKILL.md")
    files = ["SKILL.md"]
    for folder, suffix in (("references", ".md"), ("examples", ".json")):
        files.extend(p.relative_to(source).as_posix() for p in sorted((source / folder).glob("*"))
                     if p.is_file() and p.suffix == suffix)
    required = {"references/format.md", "references/keys.md", "references/actions.md"}
    if not required.issubset(files):
        raise ValueError("The source is missing mandatory layout grammar")
    return files

def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, help="Explicit source skill directory")
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    try:
        if args.check:
            manifest = json.loads((BUNDLE / MANIFEST).read_text(encoding="utf-8"))
            if manifest.get("skill") != "zhongzhou-goose-layout" or manifest.get("version") != 1:
                raise ValueError("Unrecognized skill manifest")
            records = manifest.get("files", {})
            if not isinstance(records, dict) or not records:
                raise ValueError("Empty skill manifest")
            for name, expected in records.items():
                path = Path(name)
                if path.is_absolute() or ".." in path.parts or not (BUNDLE / path).is_relative_to(BUNDLE):
                    raise ValueError("Invalid manifest path")
                data = (BUNDLE / path).read_bytes()
                if digest(data) != expected:
                    raise ValueError(f"Bundled skill drift: {name}")
                data.decode("utf-8")
            if args.source:
                source = args.source.resolve(strict=True)
                if set(skill_files(source)) != set(records):
                    raise ValueError("Source and bundled skill file lists differ")
                for name, expected in records.items():
                    if digest((source / name).read_bytes()) != expected:
                        raise ValueError(f"Source skill drift: {name}")
            print(f"PASS: {len(records)} bundled skill files match SHA-256")
            return 0
        if not args.source:
            parser.error("--source is required when updating the bundle")
        source = args.source.resolve(strict=True)
        files = skill_files(source)
        content = {name: (source / name).read_bytes() for name in files}
        for data in content.values():
            data.decode("utf-8")
        BUNDLE.mkdir(parents=True, exist_ok=True)
        for name, data in content.items():
            target = BUNDLE / name
            target.parent.mkdir(parents=True, exist_ok=True)
            if not target.is_file() or target.read_bytes() != data:
                target.write_bytes(data)
        manifest = {"version": 1, "skill": "zhongzhou-goose-layout",
                    "files": {name: digest(data) for name, data in content.items()}}
        target = BUNDLE / MANIFEST
        text = json.dumps(manifest, ensure_ascii=False, indent=2) + "\n"
        if not target.is_file() or target.read_text(encoding="utf-8") != text:
            target.write_text(text, encoding="utf-8", newline="\n")
        print(f"Bundled {len(files)} Zhongzhou Goose layout skill files")
        return 0
    except (OSError, UnicodeError, ValueError, TypeError) as error:
        print(f"FAIL: {error}")
        return 1

if __name__ == "__main__":
    raise SystemExit(main())
