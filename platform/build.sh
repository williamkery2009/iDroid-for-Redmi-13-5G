#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="${1:?Pass an absolute path to a dedicated source checkout}"
mkdir -p "$ROOT"
ROOT="$(cd "$ROOT" && pwd)"
command -v repo >/dev/null || { echo "Install Google's repo tool first"; exit 1; }
[[ "$(uname -s)" = Linux && "$(uname -m)" = x86_64 ]] || { echo "Use an x86_64 Linux build host"; exit 1; }
free_kb=$(df -Pk "$ROOT" | awk 'NR==2 {print $4}')
if [[ ! -d "$ROOT/.repo" && "$free_kb" -lt 419430400 ]]; then
  echo "Full platform checkout/build requires substantial disk; reserve at least 400 GiB free."
  exit 1
fi
cd "$ROOT"
if [[ ! -d .repo ]]; then repo init -u https://github.com/LineageOS/android.git -b lineage-23.2 --git-lfs; fi
repo sync -c -j "${SYNC_JOBS:-8}" --fail-fast
repo manifest -r -o "$HERE/source-lock.xml"
mkdir -p device/aether/virtual
cp "$HERE/product/"*.mk device/aether/virtual/
# envsetup uses shell variables that may not exist before initialization.
set +u
source build/envsetup.sh
lunch aether_arm64-bp4a-userdebug
m -j"${BUILD_JOBS:-8}" emu_img_zip
set -u
find "$ANDROID_PRODUCT_OUT" -maxdepth 1 -type f \( -name '*.img' -o -name '*.zip' -o -name 'kernel*' \) -print
