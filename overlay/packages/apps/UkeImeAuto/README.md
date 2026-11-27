# UkeImeAuto

`UkeImeAuto` is a small privileged LineageOS component for Xiaomi Pad 7
(`uke`). It controls Android's `show_ime_with_hard_keyboard` secure setting for
generic physical hardware keyboards, including Bluetooth, pogo-pin and USB.

The on-screen keyboard is hidden while at least one enabled physical full
keyboard is present. It is restored when the last such keyboard disconnects
or is disabled. Disconnecting Bluetooth does not restore it while a pogo
keyboard remains active, and vice versa. Virtual keyboards, touchpads and
consumer/media-key devices do not count as full hardware keyboards. Detection
does not depend on transport, manufacturer, device name, vendor ID or product
ID. Input-device add/remove/change events trigger reevaluation, so no reboot
is needed. The existing Quick Settings tile still allows manual override;
the next input-device/connection event reapplies the automatic policy.

This application uses platform APIs, the platform certificate and privileged
permissions. It is intended to be built as part of the matching device tree,
not installed as a normal user APK.

Licensed under the Apache License 2.0. See `LICENSE` and `NOTICE`.
