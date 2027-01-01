# Android EVO SDK and shared presets

Online source builds resolve the latest `main` commit of `amzxyz/librime-evo`, `amzxyz/librime-evo-lua` (LuaJIT) and `amzxyz/librime-evo-octagram`. CI resolves one snapshot for all ABIs in a run. The build stops if a repository cannot be resolved. [rime-sdk.lock.json](rime-sdk.lock.json) pins the separate Android dependency archive. The builder reuses the verified LevelDB, Marisa and yaml-cpp archives and OpenCC data. The release uses the EVO core’s built-in logger and Android liblog. Older EVO SDKs using spdlog declare their archive in the SDK manifest.

Run on Linux with the Android SDK, Python 3, Git, GCC, Make and Ninja. Production EVO SDKs are built only for `arm64-v8a` and `x86_64`. Use `ANDROID_HOME` to locate the SDK. The recipe uses the NDK and CMake versions defined for this project.

```sh
git submodule update --init --depth 1 native/rime-prelude
./gradlew -PbuildABI=arm64-v8a :app:assembleFxDebug
python3 tools/verify-direct-rime-apk.py app/build/outputs/apk/fx/debug/*.apk
python3 tools/audit-direct-rime-link.py app/build/outputs/apk/fx/debug/*.apk
```

`prepareRimeSdk` checks the dependency archive digest and file manifest, checks out the resolved commits, builds the requested ABIs and runs a real link probe. It validates the SDK files and source provenance before installing the SDK into `native/rime-sdk/`. Gradle `--offline` reuses this verified snapshot for the prepared ABIs while the dependency lock and build scripts match. The APK includes `assets/bundled/evo-release.lock.json` and `assets/bundled/rime-sdk-manifest.json`.

To reproduce an engine build, extract the APK snapshot or save `native/rime-sdk/evo-release.lock.json` outside the generated directory and pass `-PevoSourceLock=/path/to/evo-release.lock.json`. For multiple Gradle invocations, create that file once with `python3 tools/resolve_evo_sources.py > /path/to/evo-release.lock.json`. On other hosts add `-PreleaseEvoSdkDir=/path/to/sdk` for the matching Linux SDK. Performance comparisons and imported SDKs without an explicit snapshot use the checked-in [v0.1.20 reference](evo-release.lock.json). `-PlocalRimeSdkDir=/path/to/development-sdk` is available for Debug engine development. The linker audit checks the packaged ELF, build ID, link map and expected static archive inputs.

`rime-prelude` and `rime-data/default.yaml` supply punctuation, key bindings and shared defaults. Users install schemes into their selected work directory. The Wanxiang update page offers the EVO branch archive and its DLM model. Authorized runtime variants still use the app's isolated probe, immutable payload snapshot and profile binding.

The input owner passes initial per-app options into `Engine::begin` before publishing the first snapshot. These overrides use the session's `set_option` entry point. Reuse restores the values they displaced, respecting subsequent schema resets and explicit switch changes. Password, no-learning and Direct Boot bindings skip the overrides.

Editor context is opt-in per package. Check the active EVO extension table and the complete `set_editor_context` slot at runtime. The Android side reads at most 32 UTF-16 code units on each side of a caret off the input owner. A range carries only a selection flag. At the ABI boundary a null slice means unknown and a non-null empty slice marks a confirmed boundary. The owner rechecks the generation and privacy state before providing the sample and clears it before session reuse. Host tests exercise these contracts with both ordinary and EVO headers.

Password and PIN fields use the existing password keyboard preference. When Rime handles a sensitive editor, including one with `IME_FLAG_NO_PERSONALIZED_LEARNING`, the native session sets `private_mode` for librime's commit learner and `_no_learning` for compatible schemes. A change of the editor's privacy policy creates a fresh native session in either direction, including within the same editor generation. Ordinary editors preserve a scheme's own `private_mode` setting. Built-in commit learning honors `private_mode` in the locked EVO core. Third-party engines and Lua components implement their own learning policy.

The built-in log callback writes to logcat and the application log under `rime.direct-android`. The developer setting includes INFO and WARNING after an app restart. During sensitive input the callback suppresses log text, including text from plugins, and uses a fixed message for FATAL. External engines with an exported `RimeSetLogHandler` can use the same callback. Engines exposing only a different or unidentified API table retain their own log routing.
