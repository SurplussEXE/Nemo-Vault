#!/usr/bin/env bash
# Compile-check pinned upstream source against Android Bionic. No engine is run.
set -euo pipefail
cd "$(dirname "$0")/.."
report="$PWD/native-port-report"
mkdir -p "$report"
exec > >(tee "$report/check.log") 2>&1
ndk="${ANDROID_HOME:?}/ndk/27.2.12479018"
bin="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
test -x "$bin/aarch64-linux-android26-clang"
export CC_aarch64_linux_android="$bin/aarch64-linux-android26-clang"
export CXX_aarch64_linux_android="$bin/aarch64-linux-android26-clang++"
export AR_aarch64_linux_android="$bin/llvm-ar"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$CC_aarch64_linux_android"
export ANDROID_NDK_HOME="$ndk"
export ANDROID_NDK_ROOT="$ndk"
export CARGO_BUILD_JOBS=2
export CARGO_TERM_COLOR=never
cd upstream/codex/codex-rs
# Toolchain comes directly from the pinned source's rust-toolchain.toml.
toolchain="$(python3 -c 'import tomllib; print(tomllib.load(open("rust-toolchain.toml", "rb"))["toolchain"]["channel"])')"
test -n "$toolchain"
rustup toolchain install "$toolchain" --profile minimal --component rust-src
rustup target add --toolchain "$toolchain" aarch64-linux-android
rustc +"$toolchain" -V
# Cargo's upstream lockfile needs resolution for the Android target. Allow only a
# temporary checkout's lockfile to change; preserve the full diff and resolved lock
# for review even when compile-check fails. Do not update upstream source or auth.
capture_lock() {
    git diff -- Cargo.lock > "$report/Cargo.lock.diff"
    if test -f Cargo.lock; then cp Cargo.lock "$report/Cargo.lock"; fi
}
trap capture_lock EXIT
cargo +"$toolchain" check --target aarch64-linux-android -p codex-app-server --bin codex-app-server
# Passing check proves compilation feasibility only; no APK, runtime, or sandbox claim.
