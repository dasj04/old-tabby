#!/usr/bin/env bash
# Prints the details of the tablet connected by USB that matter to this launcher.
adb shell 'getprop ro.product.model; getprop ro.build.version.release; getprop ro.build.version.sdk
getprop ro.product.cpu.abilist; getprop ro.board.platform; getprop dalvik.vm.heapgrowthlimit
wm size; wm density; grep -E "MemTotal|MemFree|^Cached" /proc/meminfo; df /data
dumpsys SurfaceFlinger | grep GLES'
# With the launcher running, how much memory it uses and how smoothly it draws:
adb shell dumpsys meminfo io.github.oldtabby.launcher | grep -E "TOTAL|Heap  " || true
