#!/vendor/bin/sh
# SPDX-License-Identifier: MIT
# Copyright (c) 2026 JohnnyFFM
# Copyright (c) 2026 uke LineageOS project contributors
# Native adaptation of the hardware-confirmed 20261109-r1 backlight module.
# Never read nanodev0: native MiAuth remains the sole response-stream reader.

STATE_DIR=/data/vendor/uke_keyboard/backlight
DEV=/dev/nanodev0
previous=
requested=0
effective=unknown
result=WAITING

level_valid() { case "${1-}" in 0|20|60|100) return 0 ;; *) return 64 ;; esac; }

emit_frame() {
    level_valid "${1-}" || return 64
    value=$(printf '%02x' "$1") || return 1
    sum=$(((0x4e + 0x31 + 0x80 + 0x38 + 0x23 + 1 + $1) & 255))
    checksum=$(printf '%02x' "$sum") || return 1
    fmt= count=0
    for byte in 32 00 4e 31 80 38 23 01 "$value" "$checksum"; do
        fmt="$fmt\\$(printf '%03o' "$((0x$byte))")"
        count=$((count + 1))
    done
    while [ "$count" -lt 66 ]; do fmt="$fmt\\000"; count=$((count + 1)); done
    printf "$fmt"
}

find_pogo() {
    [ -c "$DEV" ] || return 1
    for led in /sys/class/leds/input*::capslock; do
        resolved=$(readlink -f "$led") || continue
        case "$resolved" in
            */0006:15D9:00A3.*/input/input*/input*::capslock)
                printf '%s\n' "$resolved"; return 0 ;;
        esac
    done
    return 1
}

write_level() {
    level_valid "$1" || return 64
    frame=$STATE_DIR/level-$1.bin
    [ "$(wc -c < "$frame")" = 66 ] || return 1
    timeout -k 1 3 sh -c 'cat "$1" > "$2"' uke-backlight "$frame" "$DEV" \
        9>&- 2>"$STATE_DIR/last-write.error"
}

status_write() {
    printf 'REQUESTED=%s\nEFFECTIVE=%s\nRESULT=%s\n' "$requested" "$effective" "$result" \
        > "$STATE_DIR/backlight.status.tmp" || return 1
    mv "$STATE_DIR/backlight.status.tmp" "$STATE_DIR/backlight.status"
}

update_backlight() {
    requested=$(getprop persist.sys.uke.keyboard_backlight)
    level_valid "$requested" || requested=0
    effective=$requested
    if [ "$(getprop sys.uke.keyboard_backlight_awake)" != true ]; then effective=0; fi
    pogo=$(find_pogo) || {
        previous=
        effective=unknown
        result=WAITING_FOR_POGO
        status_write
        return "$?"
    }
    key=$pogo\|$effective
    if [ "$key" != "$previous" ]; then
        if write_level "$effective"; then
            previous=$key
            result=FRAME_WRITTEN
        else
            previous=
            result=WRITE_FAILED
            status_write
            return 1
        fi
    else
        result=UNCHANGED
    fi
    status_write
}

cleanup() {
    trap - 0 INT TERM HUP
    if find_pogo >/dev/null; then
        if write_level 0; then effective=0; result=STOPPED_OFF_WRITTEN
        else effective=unknown; result=STOPPED_OFF_FAILED; fi
    else
        effective=unknown; result=STOPPED_KEYBOARD_ABSENT
    fi
    status_write
}

backlight_main() {
    [ "$(id -u)" = 0 ] && [ "$(getprop ro.product.device)" = uke ] || return 1
    umask 077
    exec 9>>"$STATE_DIR/backlight.lock" || return 1
    flock -n 9 9<&9 || return 0
    for level in 0 20 60 100; do
        emit_frame "$level" > "$STATE_DIR/level-$level.bin" || return 1
        [ "$(wc -c < "$STATE_DIR/level-$level.bin")" = 66 ] || return 1
    done
    trap cleanup 0
    trap 'exit 0' INT TERM HUP
    while :; do
        update_backlight || :
        sleep 3 9>&-
    done
}

# MAIN
backlight_main "$@"
