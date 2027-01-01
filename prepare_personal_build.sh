#!/usr/bin/env bash
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

# The shared submodule supplies Rime presets. Gradle builds the locked EVO SDK
# using the verified Android dependency archive.
git submodule update --init --depth 1 native/rime-prelude
./gradlew prepareRimeSdk
