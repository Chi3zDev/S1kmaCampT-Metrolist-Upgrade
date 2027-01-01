#!/usr/bin/env bash
set -u
adb install -r repro/build/outputs/apk/debug/repro-debug.apk
for variant in match nomatch match-lookahead nomatch-lookahead; do
  for mode in foreign own; do
    for seed in 1 2; do
      adb logcat -c
      adb logcat -b crash -c
      adb shell am start -W -n repro.lookahead/.ReproActivity --es mode "$mode" --es variant "$variant" --ei seed "$seed" >/dev/null
      result="NO CRASH"
      for _ in $(seq 12); do
        sleep 5
        if adb logcat -d -b crash | grep -q "FATAL EXCEPTION"; then result="CRASHED"; break; fi
      done
      echo "=================== RESULT variant=$variant mode=$mode seed=$seed -> $result"
      adb logcat -d -s Repro | tail -n 1
      adb logcat -d -b crash | grep -E "Exception|at androidx.compose.(animation|ui.node.LayoutModifier|ui.node.Lookahead)" | head -n 6
      adb shell am force-stop repro.lookahead
    done
  done
done
