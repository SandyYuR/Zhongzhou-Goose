# Android EVO SDK and shared presets

The built-in engine uses the EVO source revisions resolved by the [Wanxiang IME v0.1.18 release build](https://github.com/amzxyz/wanxiang-ime/actions/runs/48580019785/job/149270899318). [evo-release.lock.json](evo-release.lock.json) pins the EVO core, EVO Lua with LuaJIT, and EVO Octagram. [rime-sdk.lock.json](rime-sdk.lock.json) pins the separate Android dependency archive. The builder reuses the verified LevelDB, Marisa and yaml-cpp archives and OpenCC data. The release uses the EVO core’s built-in logger and Android liblog. Older EVO SDKs using spdlog declare their archive in the SDK manifest.

Run on Linux with the Android SDK, Python 3, Git, GCC, Make and Ninja. Install the 32-bit GCC host toolchain (for example, `gcc-multilib` on Ubuntu) when building `armeabi-v7a` or `x86` so LuaJIT can build a host executable with the corresponding pointer width. Use `ANDROID_HOME` to locate the SDK. The recipe uses the NDK and CMake versions defined for this project.

```sh
git submodule update --init --depth 1 native/rime-prelude
./gradlew -PbuildABI=arm64-v8a :app:assembleFxDebug
python3 tools/verify-direct-rime-apk.py app/build/outputs/apk/fx/debug/*.apk
python3 tools/audit-direct-rime-link.py app/build/outputs/apk/fx/debug/*.apk
```

`prepareRimeSdk` checks the dependency archive digest and file manifest, checks out the locked sources, builds the requested ABIs and runs a real link probe. It validates the SDK files and source provenance before it installs the SDK into the generated `native/rime-sdk/` directory. After online preparation, Gradle `--offline` can reuse the verified SDK for the prepared ABIs while the locks and build scripts are unchanged. On other hosts, pass `-PreleaseEvoSdkDir=/path/to/sdk` for an SDK built from the exact lock on Linux. For Debug engine development, `-PlocalRimeSdkDir=/path/to/development-sdk` remains available.

To update the SDK, update the lock to the intended Wanxiang IME source snapshot and verify the requested ABIs. The APK stores the built-in SDK manifest with the selected source commit and the application exposes it in the engine manager. The linker audit checks the packaged ELF, build ID, link map and expected static archive inputs. The APK keeps the compressed native library packaging and 16 KiB ELF alignment checks.

`rime-prelude` and `rime-data/default.yaml` supply punctuation, key bindings and shared defaults. Users install schemes into their selected work directory. The Wanxiang update page offers the EVO branch archive and its DLM model. Authorized runtime variants still use the app's isolated probe, immutable payload snapshot and profile binding.

Password and PIN fields use the existing password keyboard preference. When Rime handles a sensitive editor, including one with `IME_FLAG_NO_PERSONALIZED_LEARNING`, the native session sets `private_mode` for librime's commit learner and `_no_learning` for compatible schemes. A change of the editor's privacy policy creates a fresh native session in either direction, including within the same editor generation. Ordinary editors preserve a scheme's own `private_mode` setting. Built-in commit learning honors `private_mode` in the locked EVO core. Third-party engines and Lua components implement their own learning policy.

The built-in log callback writes to logcat and the application log under `rime.direct-android`. The developer setting includes INFO and WARNING after an app restart. During sensitive input the callback suppresses log text, including text from plugins, and uses a fixed message for FATAL. External engines with an exported `RimeSetLogHandler` can use the same callback. Engines exposing only a different or unidentified API table retain their own log routing.
