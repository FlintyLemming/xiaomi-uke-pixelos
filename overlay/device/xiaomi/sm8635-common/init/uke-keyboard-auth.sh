#!/vendor/bin/sh
# SPDX-License-Identifier: MIT
# Adapted from JohnnyFFM/xiaomi-keyboard-fix for ROM-native use.

DEV=/dev/nanodev0
DIR=/data/vendor/uke_keyboard
TAG=uke_keyboard_auth
HELPER=/vendor/bin/uke-midevauth-tokenhelper

logline() { log -t "$TAG" "$*"; }

send_frame() {
    fmt=""
    fn=0
    for h in "$@"; do
        fmt="$fmt\\$(printf '%03o' $((0x$h)))"
        fn=$((fn + 1))
    done
    while [ "$fn" -lt 66 ]; do
        fmt="$fmt\\000"
        fn=$((fn + 1))
    done
    printf "$fmt" > "$DIR/hframe.bin"
    [ "$(wc -c < "$DIR/hframe.bin")" = "66" ] || {
        logline "frame size invalid"
        return 1
    }
    cat "$DIR/hframe.bin" > "$DEV" 2>/dev/null
}

sum_hex() {
    s=0
    for h in "$@"; do s=$((s + 0x$h)); done
    printf '%02x' $((s & 255))
}

send_auth_start() {
    body="4f 31 80 38 31 06 4d 49 41 55 54 48"
    send_frame 32 00 $body $(sum_hex $body)
}

send_step3_chal() {
    km="$1 $2 $3 $4"
    shift 4
    body="4f 31 80 38 32 14 $km $*"
    send_frame 32 00 $body $(sum_hex $body)
}

send_step3() {
    chal=$(od -An -N16 -tx1 /dev/urandom | tr -s ' \n' ' ' | sed 's/^ //;s/ $//')
    send_step3_chal "$1" "$2" "$3" "$4" $chal
}

send_step5() {
    body="4f 31 80 38 33 10 $*"
    send_frame 32 00 $body $(sum_hex $body)
}

choose_keymeta() {
    if [ $((0x$1 & 0x40)) -ne 64 ]; then
        echo "$1 $2 $3 $4"
    else
        echo "$5 $6 $7 $8"
    fi
}

while [ ! -e "$DEV" ]; do sleep 1; done
sleep 2

logline "MiAuth bridge started"
exec 3< "$DEV" || {
    logline "cannot open $DEV"
    exit 1
}

UID_HEX=""
KM=""
send_auth_start
carry=""

while true; do
    chunk=$(dd bs=128 count=1 2>/dev/null <&3 | od -An -v -tx1 | tr -d '\n' | tr -s ' ')
    [ -z "$chunk" ] && {
        sleep 1
        continue
    }
    set -- $carry $chunk
    carry=""
    while [ "$#" -ge 1 ]; do
        case "$1" in
            22) n=16 ;;
            23) n=32 ;;
            24|26) n=0 ;;
            *) shift; continue ;;
        esac
        if [ "$2 $3 $4" != "31 38 80" ]; then
            shift
            continue
        fi
        if [ "$6 $7 $8" = "31 38 80" ]; then
            shift 4
            continue
        fi
        if [ "$n" -eq 0 ]; then
            if [ "$#" -lt 7 ]; then carry="$*"; break; fi
            n=$((7 + 0x$6))
        fi
        if [ "$#" -lt "$n" ]; then
            case "$1" in 24|26) carry="$*" ;; esac
            break
        fi
        cmd=$5
        len=$6
        val=$7
        case "$cmd" in
            24)
                if [ "$val" = "64" ] || [ "$val" = "01" ]; then
                    send_auth_start
                    logline "authentication restarted"
                fi
                ;;
            31)
                uid=$(echo "$*" | cut -d' ' -f9-24)
                k1=$(echo "$*" | cut -d' ' -f25-28)
                k2=$(echo "$*" | cut -d' ' -f29-32)
                KM=$(choose_keymeta $k1 $k2)
                UID_HEX=$uid
                send_step3 $KM
                ;;
            32)
                if [ "$len" = "20" ]; then
                    kchal=$(echo "$*" | cut -d' ' -f23-38)
                    # Use the native linker namespaces: the ROM MiAuth HAL is
                    # registered on /dev/binder, not the legacy vendor binder.
                    tok=$("$HELPER" token 1 "$UID_HEX" "$KM" "$kchal" \
                        2>"$DIR/tokenhelper.err")
                    token_rc=$?
                    if [ "$token_rc" -eq 0 ] && [ -n "$tok" ]; then
                        send_step5 $(echo "$tok" | sed 's/../& /g')
                        logline "authentication token sent"
                    else
                        logline "token request failed (rc=$token_rc)"
                        while IFS= read -r helper_error; do
                            logline "MiAuth: $helper_error"
                        done < "$DIR/tokenhelper.err"
                    fi
                fi
                ;;
        esac
        i=0
        while [ "$i" -lt "$n" ] && [ "$#" -gt 0 ]; do
            shift
            i=$((i + 1))
        done
    done
done
