#!/vendor/bin/sh
# SPDX-License-Identifier: Apache-2.0
# Connection-aware HID driver binding for the Xiaomi Pad 7 (uke) Nanosic 8030
# pogo-pin keyboard controller.
#
# nanosic_driver.ko unconditionally registers four virtual HID devices at probe:
#   0006:15D9:00A1  Xiaomi Touch    (hid-multitouch -> SOURCE_MOUSE|TOUCHPAD)
#   0006:15D9:00A2  Xiaomi Mouse    (hid-generic    -> SOURCE_MOUSE)
#   0006:15D9:00A3  Xiaomi Keyboard (hid-generic    -> full physical keyboard)
#   0006:15D9:00A4  Xiaomi Consumer (hid-generic    -> consumer keys)
#
# Unbind all of them while detached (and keep 00A2 permanently unbound, matching
# stock HyperOS 4 IICKeyboard) so InputFlinger/PointerChoreographer never sees
# phantom mouse/touchpad/keyboard devices on boot.

HID_BUS=/sys/bus/hid
STATE=/sys/class/nanodev/nanodev0/_version176x
TAG=uke_keyboard_hid
FAST_POLL_SEC=0.2
FAST_POLL_TICKS=50
STEADY_POLL_SEC=1

logline() { log -t "$TAG" "$*"; }

unbind_pid() {
    pid=$1
    for devpath in "$HID_BUS"/devices/0006:15D9:"$pid".*; do
        [ -e "$devpath" ] || continue
        [ -L "$devpath/driver" ] || continue
        dev=$(basename "$devpath")
        drv=$(basename "$(readlink "$devpath/driver" 2>/dev/null)" 2>/dev/null)
        case "$drv" in
            hid-generic|hid-multitouch) ;;
            *) continue ;;
        esac
        if [ -w "$HID_BUS/drivers/$drv/unbind" ]; then
            echo "$dev" > "$HID_BUS/drivers/$drv/unbind" 2>/dev/null && \
                logline "unbound $dev from $drv"
        fi
    done
}

bind_pid() {
    pid=$1
    fallback_drv=$2
    for devpath in "$HID_BUS"/devices/0006:15D9:"$pid".*; do
        [ -e "$devpath" ] || continue
        [ -L "$devpath/driver" ] && continue
        dev=$(basename "$devpath")
        if [ -w "$HID_BUS/drivers_probe" ] && \
           echo "$dev" > "$HID_BUS/drivers_probe" 2>/dev/null && \
           [ -L "$devpath/driver" ]; then
            logline "bound $dev via drivers_probe"
        elif [ -w "$HID_BUS/drivers/$fallback_drv/bind" ] && \
             echo "$dev" > "$HID_BUS/drivers/$fallback_drv/bind" 2>/dev/null; then
            logline "bound $dev to $fallback_drv"
        fi
    done
}

sync_hid_state() {
    # 00A2 (Xiaomi Mouse) stays permanently unbound, matching stock HyperOS 4.
    unbind_pid 00A2
    if [ "$1" = "1" ]; then
        bind_pid 00A3 hid-generic
        bind_pid 00A4 hid-generic
        bind_pid 00A1 hid-multitouch
    else
        unbind_pid 00A1
        unbind_pid 00A3
        unbind_pid 00A4
    fi
}

is_connected() {
    [ -r "$STATE" ] && grep -Fq 'Connected=[1]' "$STATE" 2>/dev/null
}

query_mcu_status() {
    # version_176x_store() sends 0xa1 (MCU/hall status) and 0x01 (version) over
    # I2C so Connected=[1] is populated on cold boot with keyboard attached.
    [ -w "$STATE" ] && echo 1 > "$STATE" 2>/dev/null
}

# Wait for nanosic_driver.ko probe (may defer until DRM panel is ready).
while [ ! -e "$STATE" ]; do
    sleep "$FAST_POLL_SEC"
done

# Unbind immediately before InputReader/PointerChoreographer scan /dev/input.
# In nanosic_803_probe(), Nanosic_chardev_register() creates _version176x just
# before Nanosic_input_register() creates 00A1..00A4 and Nanosic_i2c_register()
# initializes gI2c_client, so the initial fast-poll window catches late arrivals.
sync_hid_state 0
query_mcu_status

ticks=0
while true; do
    if is_connected; then
        cur=1
    else
        cur=0
        # Re-query during early boot (~0.4s, ~2.0s, ~6.0s) while detached in case
        # gI2c_client was not yet ready at tick 0 or 8030 MCU was still waking up
        # on a cold boot with the magnetic keyboard already attached.
        if [ "$ticks" -eq 2 ] || [ "$ticks" -eq 10 ] || [ "$ticks" -eq 30 ]; then
            query_mcu_status
        fi
    fi

    # Idempotent reconciliation: only touches sysfs if actual driver symlink
    # differs from desired state (handles deferred HID creation cleanly).
    sync_hid_state "$cur"

    if [ "$ticks" -lt "$FAST_POLL_TICKS" ]; then
        ticks=$((ticks + 1))
        sleep "$FAST_POLL_SEC"
    else
        sleep "$STEADY_POLL_SEC"
    fi
done
