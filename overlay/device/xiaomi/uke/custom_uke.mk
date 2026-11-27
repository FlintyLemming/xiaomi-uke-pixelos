#
# Copyright (C) 2025-2026 The LineageOS Project
# Copyright (C) 2026 PixelOS
#
# SPDX-License-Identifier: Apache-2.0
#

# Inherit from those products. Most specific first.
$(call inherit-product, $(SRC_TARGET_DIR)/product/core_64_bit_only.mk)
$(call inherit-product, $(SRC_TARGET_DIR)/product/full_base.mk)

# Inherit common PixelOS tablet (Wi-Fi only) stuff.
$(call inherit-product, vendor/custom/config/common_full_tablet_wifionly.mk)

# Inherit from device makefile.
$(call inherit-product, device/xiaomi/uke/device.mk)

PRODUCT_DEVICE := uke
PRODUCT_BRAND := Xiaomi
PRODUCT_NAME := custom_uke
PRODUCT_MANUFACTURER := Xiaomi
PRODUCT_MODEL := 2410CRP4CG

PRODUCT_GMS_CLIENTID_BASE := android-xiaomi

# PixelOS tablet-specific flags
TARGET_SCREEN_WIDTH := 1440
TARGET_SUPPORTS_QUICK_TAP := false

PRODUCT_BUILD_PROP_OVERRIDES += \
    BuildDesc="missi-user 17 CP2A.260605.016 17OS4.0.261106.200255240.QCPDCN.S release-keys" \
    BuildFingerprint=Xiaomi/uke/uke:17/CP2A.260605.016/17OS4.0.261106.200255240.QCPDCN.S:user/release-keys
