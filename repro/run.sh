#!/usr/bin/env bash
set -u
adb install -r repro/build/outputs/apk/debug/repro-debug.apk
adb shell settings put global animator_duration_scale 1
for mode in foreign own; do
  for seed in 1 2 3; do
    adb logcat -c
    adb logcat -b crash -c
    adb shell am start -W -n repro.lookahead/.ReproActivity --es mode "$mode" --ei seed "$seed" >/dev/null
    sleep 75
    echo "=================== RESULT mode=$mode seed=$seed"
    adb logcat -d -s Repro | tail -n 1
    if adb logcat -d -b crash | grep -q "FATAL EXCEPTION"; then
      echo "CRASHED"
      adb logcat -d -b crash | grep -E "FATAL|Exception|at androidx.compose" | head -n 30
    else
      echo "NO CRASH"
    fi
    adb shell am force-stop repro.lookahead
  done
done
