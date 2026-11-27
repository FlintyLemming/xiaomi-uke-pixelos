#!/vendor/bin/sh
# SPDX-License-Identifier: MIT
# Copyright (c) 2026 JohnnyFFM
# Copyright (c) 2026 uke LineageOS project contributors
# Caps-only adaptation of JohnnyFFM/xiaomi-keyboard-fix's MIT kbd_leds.sh.
# ROM-native entry point for the hardware-confirmed r6 worker; init owns it.

STATE_DIR=/data/vendor/uke_keyboard/capslock
DEV=/dev/nanodev0
LOG=$STATE_DIR/caps-led.log
STATUS=$STATE_DIR/caps-led.status
FIFO=$STATE_DIR/caps-led.fifo
reader_pid=
watchdog_pid=
node=
caps=unknown
sent=unknown
result=WAITING

enabled() { return 0; }
logline() { printf '%s %s\n' "$(date '+%Y-%m-%dT%H:%M:%S%z')" "$*" >> "$LOG"; }
status_write() {
    printf 'CAPS_WORKER=%s\nPID=%s\nEVENT_NODE=%s\nLOGICAL_CAPS=%s\nLAST_FRAME_STATE=%s\nLAST_RESULT=%s\n' \
        "$1" "$$" "$node" "$caps" "$sent" "$result" > "$STATUS"
}

# Parse only read-only capability metadata, never another keyboard's events.
find_pogo() {
    # Preserve the ID/capability fields without opening debugfs HID descriptors.
    /system/bin/getevent -v127 -lp 2>/dev/null | {
        candidate= bus= vendor= product=
        while IFS= read -r line; do
            set -- $line
            case "${1-}" in
                add) candidate=${4-}; bus=; vendor=; product= ;;
                bus:) bus=${2-} ;;
                vendor) vendor=${2-} ;;
                product) product=${2-} ;;
            esac
            case "$line" in
                *LED_CAPSL*)
                    if [ "$bus:$vendor:$product" = 0006:15d9:00a3 ]; then
                        case "$candidate" in /dev/input/event[0-9]*) printf '%s\n' "$candidate"; break ;; esac
                    fi
                    ;;
            esac
        done
    }
}

initial_caps() {
    for led in /sys/class/leds/input*::capslock; do
        resolved=$(/system/bin/readlink -f "$led") || continue
        case "$resolved" in
            */0006:15D9:00A3.*/input/input*/input*::capslock)
                IFS= read -r initial < "$led/brightness" || continue
                case "$initial" in 0|1) printf '%s\n' "$initial"; return 0 ;; esac
                ;;
        esac
    done
    return 1
}

make_frame() {
    # Only the two documented Caps Lock commands are accepted.
    case "$1" in 0) value=fc; checksum=62 ;; 1) value=fd; checksum=63 ;; *) return 1 ;; esac
    fmt= count=0
    for byte in 32 00 4e 31 80 38 2e 01 "$value" "$checksum"; do
        fmt="$fmt\\$(printf '%03o' $((0x$byte)))"
        count=$((count + 1))
    done
    while [ "$count" -lt 66 ]; do fmt="$fmt\\000"; count=$((count + 1)); done
    printf "$fmt" > "$2" || return 1
    [ "$(wc -c < "$2")" = 66 ]
}

apply_caps() {
    case "$1" in 0|1) caps=$1 ;; *) return 1 ;; esac
    [ "$sent" = "$caps" ] && return 0
    # A separate file and bounded write; the MiAuth frame file is untouched.
    if /system/bin/timeout -k 1 3 /system/bin/sh -c \
        '/system/bin/cat "$1" > "$2"' caps-led "$STATE_DIR/caps-led-$caps.bin" "$DEV"; then
        sent=$caps
        result=FRAME_WRITTEN
        logline "caps=$caps FRAME_WRITTEN (controller/LED acceptance not verified)"
    else
        result=WRITE_FAILED
        sent=unknown
        logline "caps=$caps WRITE_FAILED"
    fi
    status_write RUNNING
}

process_event() {
    case "$1:$2:$3" in
        EV_KEY:KEY_CAPSLOCK:DOWN)
            case "$caps" in 0) apply_caps 1 ;; 1) apply_caps 0 ;; esac
            ;;
        EV_LED:LED_CAPSL:00000000|EV_LED:LED_CAPSL:0) apply_caps 0 ;;
        EV_LED:LED_CAPSL:00000001|EV_LED:LED_CAPSL:1) apply_caps 1 ;;
    esac
}

stop_children() {
    [ -z "$watchdog_pid" ] || { kill "$watchdog_pid" 2>/dev/null; wait "$watchdog_pid" 2>/dev/null; }
    [ -z "$reader_pid" ] || { kill "$reader_pid" 2>/dev/null; wait "$reader_pid" 2>/dev/null; }
    watchdog_pid= reader_pid=
    [ ! -p "$FIFO" ] || rm -f "$FIFO"
}

cleanup() { stop_children; status_write STOPPED; }

run_session() {
    caps=$(initial_caps) || { result=NO_CAPS_STATE; status_write WAITING; sleep 2; return; }
    sent=unknown
    [ ! -p "$FIFO" ] || rm -f "$FIFO"
    mkfifo -m 600 "$FIFO" || { result=FIFO_FAILED; status_write ERROR; sleep 2; return; }
    /system/bin/getevent -lq "$node" 9>&- > "$FIFO" 2>/dev/null &
    reader_pid=$!
    parent_pid=$$
    (
        exec 9>&-
        while kill -0 "$parent_pid" 2>/dev/null && kill -0 "$reader_pid" 2>/dev/null && enabled; do
            [ -e "$node" ] || break
            ls -l "/proc/$reader_pid/fd" 2>/dev/null | grep -q '(deleted)' && break
            sleep 2
        done
        kill "$reader_pid" 2>/dev/null
    ) &
    watchdog_pid=$!
    logline "watching pogo=$node"
    apply_caps "$caps"
    while read -r event_type event_code event_value rest; do
        enabled || break
        process_event "$event_type" "$event_code" "$event_value"
    done < "$FIFO"
    stop_children
    result=RECONNECTING
    status_write WAITING
}

caps_main() {
    umask 077
    # A second start cannot create a second reader or duplicate LED commands.
    exec 9> "$STATE_DIR/caps-led.lock" || return 1
    /system/bin/flock -n 9 9<&9 || return 0
    trap cleanup 0
    trap 'exit 0' INT TERM
    make_frame 0 "$STATE_DIR/caps-led-0.bin" && make_frame 1 "$STATE_DIR/caps-led-1.bin" || return 1
    logline 'Native r6 Caps Lock worker started; no backlight control'
    while enabled; do
        node=$(find_pogo)
        if [ -z "$node" ] || [ ! -e "$DEV" ]; then
            result=WAITING_FOR_POGO
            status_write WAITING
            sleep 2
            continue
        fi
        run_session
        sleep 1
    done
}

caps_main "$@"
