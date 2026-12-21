# All adb operations use one verified emulator transport. If it reconnects, the
# old transport fails closed and "clean" can resume on the same Android user.
device() { "$adb" -t "$transport" "$@"; }
shell() { device shell "$@"; }

select_emulator() {
  local serials
  serials=$("$adb" devices -l | awk '$1 ~ /^emulator-[0-9]+$/ && $2=="device" {
    for (i=3;i<=NF;i++) if ($i ~ /^transport_id:[0-9]+$/) {
      sub(/^transport_id:/,"",$i); print $1, $i
    }
  }')
  if [[ -z "$serial" ]]; then
    [[ -n "$serials" && "$serials" != *$'\n'* ]] || fail '请启动一台模拟器，或用 -d emulator-端口 指定其中一台。'
    serial=${serials%% *}
  fi
  [[ "$serial" =~ ^emulator-[0-9]+$ ]] || fail '只允许 Android Studio 模拟器。'
  transport=$(awk -v s="$serial" '$1==s {print $2}' <<< "$serials")
  [[ "$transport" =~ ^[0-9]+$ ]] || fail "$serial 不在线。"
  [[ "$(shell getprop ro.kernel.qemu)" == 1 && "$(shell getprop sys.boot_completed)" == 1 &&
      "$(shell am get-current-user)" == 0 ]] || fail '需要已启动的模拟器及主用户。'
  device_id=$(shell settings get secure android_id)
  [[ "$device_id" =~ ^[0-9a-f]{1,16}$ ]] || fail '无法识别模拟器。'
}

# The emulator orders its ABIs by preference. Only pass names Asuka accepts.
build_emulator_apk() {
  local list abi
  if list=$(shell getprop ro.product.cpu.abilist); then
    list=${list%$'\r'}
    while IFS= read -r abi; do
      case "$abi" in
        arm64-v8a|armeabi-v7a|x86_64)
          echo "验收 APK 架构  $abi"
          build_android_apk --abi "$abi"
          return ;;
      esac
    done <<< "${list//,/$'\n'}"
  fi
  echo '未识别模拟器架构，构建全架构验收 APK。'
  build_android_apk
}

# "am instrument" can exit zero when the test itself failed.
instrument() {
  local step=$1 result
  result=$(shell am instrument -w -e step "$step" "$package/folders.WorkspaceQA") || return 1
  if ! grep -qx "INSTRUMENTATION_RESULT: passed=$step" <<< "$result" ||
      ! grep -qx 'INSTRUMENTATION_CODE: -1' <<< "$result"; then
    printf '%s\n' "$result" >&2
    return 1
  fi
  observed=$(sed -n 's/^INSTRUMENTATION_RESULT: device=//p' <<< "$result")
  [[ "$observed" =~ ^([0-9]+([.][0-9]+)?|on|off)\ (true|false)$ ]] || return 1
  frames=$(sed -n 's/^INSTRUMENTATION_RESULT: frames=//p' <<< "$result")
  echo "通过  $step  动画和深色状态 $observed${frames:+  工作区帧数 $frames}"
}

run_paths() {
  [[ "$token" =~ ^[a-f0-9]{12}$ ]] || fail '无效的验收编号。'
  package="com.isshikisenn.nnam.qa.q$token"
  source_dir="/sdcard/Download/nnam-qa-$token"
  music="/sdcard/Music/nnam/qa$token"
  results=".scratch/android-qa/$token"
}

# Match only the reserved random prefix. Compare actual files as well as UI counts.
media_files() {
  shell "for f in '$music'-*.mp3; do if [ -f \"\$f\" ]; then echo \"\$f\"; fi; done"
}

check_media() {
  local found expected file
  found=$(media_files)
  expected=$(printf '%s\n' "$@" | LC_ALL=C sort)
  [[ "$(LC_ALL=C sort <<< "$found")" == "$expected" ]] ||
    fail "输出文件不符。预期 [$expected]，实际 [$found]"
  for file in "$@"; do shell "test -s '$file'"; done
}

save_device() {
  local size
  size=$(shell wm size)
  override=$(sed -n 's/^Override size: //p' <<< "$size")
  override=${override:-reset}
  night=$(shell cmd uimode night)
  night=${night#Night mode: }
  duration=$(shell settings get global animator_duration_scale)
  [[ "$size" == 'Physical size: '* && "$override" =~ ^(reset|[0-9]+x[0-9]+)$ &&
     "$night" =~ ^(no|yes|auto)$ && "$duration" =~ ^(null|[0-9]+([.][0-9]+)?)$ ]] ||
    fail '无法安全还原当前屏幕、主题或动画设置。'
  printf '%s\n' "$size" > "$state/size"
  printf '%s\n' "$device_id $token $override $night $duration" > "$state/device"
}

restore_settings() {
  local actual=$1 value=$duration
  # Removing a null setting alone can leave ValueAnimator stuck at zero.
  if [[ "$duration" == null ]]; then
    value=${actual%% *}
    case "$value" in on) value=1;; off) value=0;; esac
  fi
  shell settings put global animator_duration_scale "$value" || return 1
  sleep .5
  if [[ "$duration" == null ]]; then shell settings delete global animator_duration_scale >/dev/null || return 1; fi
  shell wm size "$override" || return 1
  shell cmd uimode night "$night" >/dev/null || return 1
  sleep .7
  local size
  size=$(shell wm size) || return 1
  [[ "$size" == "$(cat "$state/size")" &&
      "$(shell cmd uimode night)" == "Night mode: $night" &&
      "$(shell settings get global animator_duration_scale)" == "$duration" ]] || return 1
  instrument probe || return 1
  [[ "$observed" == "$actual" ]]
}

# Treat the journal as data. Only remove exact, validated paths on shared storage.
restore_run() {
  local previous actual installed files file
  [[ -f "$state/device" ]] || return 0
  read -r previous token override night duration < "$state/device" || return 1
  [[ "$previous" == "$device_id" && "$token" =~ ^[a-f0-9]{12}$ && "$override" =~ ^(reset|[0-9]+x[0-9]+)$ &&
     "$night" =~ ^(no|yes|auto)$ && "$duration" =~ ^(null|[0-9]+([.][0-9]+)?)$ ]] || return 1
  run_paths
  installed=$(shell pm list packages "$package") || return 1
  if [[ "$installed" == "package:$package" ]]; then
    shell am force-stop "$package" || return 1
  fi
  if [[ -f "$state/modified" ]]; then
    read -r actual < "$state/modified" || return 1
    [[ "$actual" =~ ^([0-9]+([.][0-9]+)?|on|off)\ (true|false)$ ]] || return 1
    restore_settings "$actual" || return 1
    rm -- "$state/modified" || return 1
  fi
  if [[ "$installed" == "package:$package" ]]; then
    device uninstall "$package" || return 1
  fi
  # A deduplication regression can produce extra numbered copies. Validate
  # each generated name before quoting it for the device shell.
  files=$(media_files) || return 1
  while IFS= read -r file; do
    [[ -n "$file" ]] || continue
    [[ "$file" =~ ^${music}-(a|b|bad)(\ \([0-9]+\))?\.mp3$ ]] || return 1
    shell "rm '$file'" </dev/null || return 1
  done <<< "$files"
  shell "set -e
    for file in '$source_dir/qa$token-bad.ncm' '$source_dir/next.bin' '$source_dir/qa$token-a.ncm' \
                '$source_dir/qa$token-b.ncm' '$source_dir/sub/qa$token-b.ncm'; do
      if [ -f \"\$file\" ]; then rm \"\$file\"; fi
    done
    for dir in '$source_dir/sub' '$source_dir'; do
      if [ -d \"\$dir\" ]; then rmdir \"\$dir\"; fi
    done" || return 1
  echo "已还原 ${serial}，已清理测试包和样本。"
}
