#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
abi="${1:-x86_64}"
case "$abi" in
 x86_64) target=x86_64-unknown-linux-musl; sha=b753c409f23441075a02d01a30903f6f81297e85af0a2e53c6caed366800ce2b ;;
 arm64-v8a) target=aarch64-unknown-linux-musl; sha=4656fb9d58c4d1c575bca6562511eb20dbe752424a740b11a524fd2de6f90f38 ;;
 *) echo "Unsupported experimental ABI" >&2; exit 1 ;;
esac
temp="$(mktemp -d)"
trap 'rm -rf "$temp"' EXIT
asset="codex-app-server-$target.tar.gz"
curl --fail --location --retry 2 --max-time 300 -o "$temp/$asset" "https://github.com/openai/codex/releases/download/rust-v0.180.0/$asset"
echo "$sha  $temp/$asset" | sha256sum -c -
python3 - "$temp/$asset" "$temp/engine" "$target" <<'PY'
import sys, tarfile, shutil
archive, output, target = sys.argv[1:]
with tarfile.open(archive) as t:
    candidates=[m for m in t.getmembers() if m.isfile() and m.name.rsplit('/',1)[-1] in ('codex-app-server', 'codex-app-server-'+target)]
    if len(candidates)!=1: raise SystemExit('Unexpected upstream archive contents: '+str([m.name for m in candidates]))
    with t.extractfile(candidates[0]) as src, open(output,'wb') as dst: shutil.copyfileobj(src,dst)
PY
readelf -h "$temp/engine"
readelf -l "$temp/engine"
if readelf -l "$temp/engine" | grep -q 'INTERP'; then echo "Dynamic Linux interpreter: not an Android candidate" >&2; exit 1; fi
# Android's APK extraction mechanism requires executable names matching lib*.so.
mkdir -p "app/src/main/jniLibs/$abi"
install -m 0755 "$temp/engine" "app/src/main/jniLibs/$abi/libcodex_probe.so"
