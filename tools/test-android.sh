#!/usr/bin/env bash
# Only run on the fresh CI emulator: no personal device or real profile.
set -euo pipefail
mkdir -p app/build/runtime-crash
adb -s emulator-5554 logcat -b crash -c
status=0
gradle --no-daemon :app:connectedDebugAndroidTest || status=$?
# Preserve Android native crash evidence before the runner terminates the emulator.
adb -s emulator-5554 logcat -b crash -d -v threadtime > app/build/runtime-crash/crash.txt || true
adb -s emulator-5554 logcat -b all -d -v threadtime | grep -Ei 'libcodex_probe|SIGSYS|SYS_SECCOMP|seccomp prevented|fatal signal 31' > app/build/runtime-crash/filtered.txt || true
cat app/build/runtime-crash/filtered.txt
exit "$status"
