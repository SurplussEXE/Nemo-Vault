#!/usr/bin/env bash
# Experimental ARMv7 Android Bionic port. No engine is run during CI.
set -euo pipefail
cd "$(dirname "$0")/.."
root="$PWD"
report="$PWD/native-armv7-report"
mkdir -p "$report"
exec > >(tee "$report/check.log") 2>&1
ndk="${ANDROID_HOME:?}/ndk/27.2.12479018"
bin="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
test -x "$bin/armv7a-linux-androideabi26-clang"
export CC_armv7_linux_androideabi="$bin/armv7a-linux-androideabi26-clang"
export CXX_armv7_linux_androideabi="$bin/armv7a-linux-androideabi26-clang++"
export AR_armv7_linux_androideabi="$bin/llvm-ar"
export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER="$CC_armv7_linux_androideabi"
export ANDROID_NDK_HOME="$ndk"
export ANDROID_NDK_ROOT="$ndk"
export PATH="$bin:$PATH"
export CARGO_BUILD_JOBS=2
export CARGO_TERM_COLOR=never
cd upstream/codex/codex-rs
# Toolchain comes directly from the pinned source's rust-toolchain.toml.
toolchain="$(python3 -c 'import tomllib; print(tomllib.load(open("rust-toolchain.toml", "rb"))["toolchain"]["channel"])')"
test -n "$toolchain"
rustup toolchain install "$toolchain" --profile minimal --component rust-src
rustup target add --toolchain "$toolchain" armv7-linux-androideabi
rustc +"$toolchain" -V
# Cargo's upstream lockfile needs resolution for the Android target. Allow only a
# temporary checkout's lockfile to change; preserve the full diff and resolved lock
# for review even when compile-check fails. Do not update upstream source or auth.
capture_lock() {
    git diff -- Cargo.lock > "$report/Cargo.lock.diff"
    git diff -- app-server/Cargo.toml > "$report/android-openssl.patch"
    git diff -- Cargo.toml > "$report/mxc-dependency.patch"
    git -C ../../mxc diff -- src/mxc-sdk/src/core/mxc_engine/dispatch.rs > "$report/mxc-platform.patch"
    if test -f Cargo.lock; then cp Cargo.lock "$report/Cargo.lock"; fi
}
trap capture_lock EXIT
# Build TLS dependency for Android with the NDK instead of linking host OpenSSL.
# Enable an additive vendored feature for the already resolved openssl-sys crate.
# Keep version and native security features intact; review this temporary patch.
python3 - <<'PY'
from pathlib import Path
import tomllib
p = Path("app-server/Cargo.toml")
original = p.read_text()
manifest = tomllib.loads(original)
android = manifest.get("target", {}).get('cfg(target_os = "android")', {}).get("dependencies", {})
assert "openssl-sys" not in android
with p.open("a") as f:
    f.write('\n[target.\'cfg(target_os = "android")\'.dependencies.openssl-sys]\nversion = "=0.9.118"\nfeatures = ["vendored"]\n')
tomllib.loads(p.read_text())
PY
# MXC's three calls to desktop-only policy logging are unreachable on Android:
# ensure_host_supported()? already rejects all streaming execution there.
# Match the upstream platform cfg ONLY on the logging statements. Never alter
# support detection, execute any fallback, or claim the Android sandbox works.
python3 - <<'PY'
from pathlib import Path
import tomllib
p = Path("../../mxc/src/mxc-sdk/src/core/mxc_engine/dispatch.rs")
s = p.read_text()
call = "    crate::mxc_engine::run::log_policy_hash(request, logger);"
assert s.count(call) == 3
assert "Err(MxcError::unsupported_containment(" in s
for name in ["spawn_runner", "spawn_pty_runner", "spawn_with_stdio_runner"]:
    start = s.index("pub fn " + name + "(")
    check = s.index("ensure_host_supported()?;", start)
    log = s.index(call, start)
    assert start < check < log
s = s.replace(call, '    #[cfg(any(target_os = "windows", target_os = "linux", target_os = "macos"))]\n' + call)
p.write_text(s)
manifest = Path("Cargo.toml")
s = manifest.read_text()
old = 'mxc-sdk = { git = "https://github.com/microsoft/mxc", rev = "d666552e8d88074f337ac522973341221f5f15cb" }'
new = 'mxc-sdk = { path = "../../mxc/src/mxc-sdk" }'
assert s.count(old) == 1
manifest.write_text(s.replace(old, new))
tomllib.loads(manifest.read_text())
PY
# ARMv7 Android's stat mode is u32 while libc's S_IF* constants are u16.
# Widen constants losslessly; keep SYMLINK_NOFOLLOW, link rejection and flags intact.
python3 - <<'PY'
from pathlib import Path
import re
p = Path("exec-server/src/no_follow/unix.rs")
s = p.read_text()
start = s.index("fn file_metadata(metadata: Stat, created_at_ms: i64)")
head, tail = s[:start], s[start:]
assert tail.count("metadata.st_mode & libc::S_IFMT") == 2
tail, count = re.subn(r"libc::S_IF(?:MT|LNK|DIR|REG)\b", lambda m: "u32::from(" + m.group() + ")", tail)
assert count == 7, count
p.write_text(head + tail)
PY
git diff -- exec-server/src/no_follow/unix.rs > "$report/armv7-mode-types.patch"
case "${NEMO_NATIVE_MODE:-check}" in
  check)
    cargo +"$toolchain" check --target armv7-linux-androideabi -p codex-app-server --bin codex-app-server
    ;;
  build)
    # Validate and stage licenses BEFORE the expensive build. MXC's pinned
    # repository uses LICENSE.md (MIT), not LICENSE.
    out="$root/native-armv7-bin"
    mkdir -p "$out/licenses"
    test -s "$root/upstream/codex/LICENSE"
    test -s "$root/upstream/mxc/LICENSE.md"
    cp "$root/upstream/codex/LICENSE" "$out/licenses/Codex-LICENSE.txt"
    cp "$root/upstream/mxc/LICENSE.md" "$out/licenses/MXC-LICENSE.txt"
    if test -f "$root/upstream/codex/NOTICE"; then
      cp "$root/upstream/codex/NOTICE" "$out/licenses/Codex-NOTICE.txt"
    fi
    # Reproduce the Cargo.lock from successful CI run 52575637780 exactly.
    git -C .. apply --check "$root/native-port/Cargo.lock.patch"
    git -C .. apply "$root/native-port/Cargo.lock.patch"
    echo "b84f211bcfc5762df276af900766768921d964f3d8f3a5a6db229fe1a916e92d  Cargo.lock" | sha256sum -c -
    # Resolve the exact locked crate first. This target's observed footprint is
    # 40 bytes (10 words), rather than the 48-byte wasm-style 32-bit estimate.
    # Preserve the static size assertion on every target; change only ARMv7 Android.
    cargo +"$toolchain" fetch --locked --target armv7-linux-androideabi
    python3 - "$report" <<'PY'
from pathlib import Path
import os, sys, hashlib, tomllib, difflib
root = Path(os.environ.get("CARGO_HOME", str(Path.home() / ".cargo")))
lock = tomllib.loads(Path("Cargo.lock").read_text())
packages = [p for p in lock["package"] if p["name"] == "pagable" and p["version"] == "0.4.1"]
assert len(packages) == 1
archives = list(root.glob("registry/cache/*/pagable-0.4.1.crate"))
assert len(archives) == 1
archive = archives[0]
assert hashlib.sha256(archive.read_bytes()).hexdigest() == packages[0]["checksum"]
sources = list(root.glob("registry/src/*/pagable-0.4.1/src/pagable_arc.rs"))
assert len(sources) == 1
p = sources[0]
s = p.read_text()
old = '#[cfg(target_pointer_width = "32")]\nstatic_assertions::assert_eq_size!(PagableArcInner<[usize; 4]>, [usize; 12]);'
new = '''// ARMv7 Android Bionic has a measured 40-byte layout for this type.
#[cfg(all(target_os = "android", target_arch = "arm", target_pointer_width = "32"))]
static_assertions::assert_eq_size!(PagableArcInner<[usize; 4]>, [usize; 10]);
#[cfg(all(target_pointer_width = "32", not(all(target_os = "android", target_arch = "arm"))))]
static_assertions::assert_eq_size!(PagableArcInner<[usize; 4]>, [usize; 12]);'''
assert s.count(old) == 1
t = s.replace(old, new)
p.write_text(t)
Path(sys.argv[1], "pagable-armv7-layout.patch").write_text("".join(difflib.unified_diff(s.splitlines(True), t.splitlines(True), fromfile="pagable-0.4.1/src/pagable_arc.rs", tofile="pagable-0.4.1/src/pagable_arc.rs")))
PY
    export CARGO_PROFILE_DEV_DEBUG=0 CARGO_PROFILE_DEV_INCREMENTAL=false
    cargo +"$toolchain" build --locked --target armv7-linux-androideabi -p codex-app-server --bin codex-app-server
    engine="target/armv7-linux-androideabi/debug/codex-app-server"
    test -x "$engine"
    "$bin/llvm-readelf" -h -l -d "$engine" | tee "$report/engine-elf.txt"
    install -m 0755 "$engine" "$out/libcodex_probe.so"
    "$bin/llvm-strip" --strip-all "$out/libcodex_probe.so"
    "$bin/llvm-readelf" -h -l -d "$out/libcodex_probe.so" | tee "$report/engine-stripped-elf.txt"
    grep -E "Class: +ELF32" "$report/engine-stripped-elf.txt"
    grep -E "Machine:[[:space:]]+ARM([[:space:]]|$)" "$report/engine-stripped-elf.txt"
    grep -F "/system/bin/linker]" "$report/engine-stripped-elf.txt"
    grep -F "PIE" "$report/engine-stripped-elf.txt"
    if grep -Fq 'libc++_shared.so' "$report/engine-stripped-elf.txt"; then
      install -m 0755 "$ndk/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/lib/arm-linux-androideabi/libc++_shared.so" "$out/libc++_shared.so"
    fi
    (cd "$out"; sha256sum ./*.so licenses/* > SHA256SUMS; ls -lh ./*.so)
    ;;
  *) echo "Unknown native mode" >&2; exit 2 ;;
esac
# Neither compile-check nor build proves on-device runtime, authentication, or sandbox.
