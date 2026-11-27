# Xiaomi Pad 7 (`uke`) — PixelOS 17 (Android 17)

**English** | [简体中文](README.zh-CN.md)

Build sources, patches, and adaptation overlays for **PixelOS 17 (`seventeen` / Android 17)** on **Xiaomi Pad 7 (`uke`)**, upgraded and adapted to the **HyperOS 4 (`OS4.0.4.0.XOZCNXM`)** stock firmware base.

This repository contains only the local manifest, platform/upstream bug-fix patches, device patches, pure-text source overlays, and an automated apply script. It does **not** mirror the full PixelOS source tree, nor does it redistribute any Xiaomi proprietary binaries (vendor blobs, firmware images, prebuilt kernel, DTB/DTBO, or DLKM modules). Anyone can clone this repository, supply a stock `OS4.0.4.0.XOZCNXM` full recovery OTA package, and reproduce a working flashable ROM from scratch.

---

## Downloads

Prebuilt flashable ROM packages, companion Fastboot images (`boot`, `dtbo`, `init_boot`, `vendor_boot`, `recovery`, `vbmeta`, `vbmeta_system`), and `SHA256SUMS.txt` are hosted on SourceForge:

- **SourceForge Files**: https://sourceforge.net/projects/xiaomi-uke-pixelos/files/

---

## Key Adaptations & Fixes

### 1. PixelOS 17 / Android 17 Upstream Bug Fixes & HyperOS 4 Adaptation

- **Fix Android 17 Hardware Video / Dolby Codec2 HAL Crash (`patches/platform/frameworks__av.patch`)**
  - Stock HyperOS 4 retains the Android 14 GRF vendor ABI, where prebuilt vendor C2 HAL services (`vendor.qti.media.c2@1.0-service`, `c2audio`, `dolbycodec2`, etc.) allocate `0x108` (264 bytes) for `ComponentStore`. Upstream Android 17 `libcodec2_hidl@1.{0,1,2}.so` added `mParamReflectors` and `mMultiAccessUnitReflector`, growing the struct to `0x120` and causing a 24-byte heap buffer overflow at startup (`__cfi_check_fail` SIGTRAP or `SIGSEGV`).
  - Fix: move both members into the existing heap-allocated `StoreParameterCache` (preserving full Android 17 functionality), restore the `0x108` layout, and enforce it with a compile-time `static_assert(sizeof(ComponentStore) == 0x108)`.
- **Fix 16px Upward Dock Jump When Returning Home (`overlay/device/xiaomi/uke/overlays/PixelLauncherResUke`)**
  - Upstream Android 17 tablet Pixel Launcher (`NexusLauncherReleaseTablet`) mixes `taskbarDp.getTaskbarOffsetY()` with `launcherDp` in `TaskbarViewController.createIconAlignmentController()`. When workspace `iconSize60dp` (`66dp`) differs from the transient taskbar icon size (`57dp`), the Dock snaps upward by `16px` on the handoff frame from Taskbar to Hotseat.
  - Fix: add a static RRO overriding `iconSize60dp` to `57dp`, aligning Taskbar and Hotseat within `≤ 0.5px` across portrait, landscape, and all display scaling sizes.
- **Fix Stuck on Mi Logo on HyperOS 4 (`patches/device/device__xiaomi__sm8635-common.patch`)**
  - HyperOS 4 removed `init.qti.graphics.sh` in favor of static properties. Added `ro.hardware.egl=adreno` and `ro.hardware.vulkan=adreno` to `vendor.prop` so `surfaceflinger` and `zygote64` load Adreno drivers cleanly.
- **Enable Auto-Rotate by Default on Tablet (`patches/device/device__xiaomi__uke.patch`)**
  - Set `def_accelerometer_rotation=true` in `SettingsProviderResUke` so first-boot setup gesture tutorials do not get stuck in locked portrait orientation.
- **HyperOS 4 (`OS4.0.4.0.XOZCNXM`) & PixelOS 17 Bringup**
  - Added `custom_uke.mk` inheriting `vendor/custom/config/common_full_tablet_wifionly.mk` (full Pixel GMS and 1440p boot animation).
  - Updated `BOARD_SUPER_PARTITION_SIZE` to the measured hardware size of `11,274,289,152` bytes (10.5 GiB) to fit full PixelOS GMS cleanly.
  - Updated proprietary file lists and fixups for OS4: `com.google.android.widevine.lazy.apex`, `vendor.qti.hardware.wifidisplaysession_aidl-V2-ndk.so`, `libwfdparserlite.so`, 21 OS4 firmware images, and `2026-10-01` Vendor/Boot SPL.

### 2. Hardware & Peripheral Fixes Inherited from LineageOS 24.0 Community

- Quad stereo speaker & Bluetooth A2DP routing away from the broken `deep_buffer` path
- `dtbo.img` panel refresh rate patching (`144 / 120 / 90 / 60 Hz`) and CliffsP (`642`) / Cliffs7P (`643`) thermal HAL entries
- Native Xiaomi Focus Keyboard `MiDevAuth` authentication bridge, hardware-confirmed Caps Lock LED indicator, and `Off / 20 / 60 / 100` backlight app & Quick Settings tile (`UkeKeyboardBacklight`)
- Automatic soft-keyboard control for Bluetooth / Pogo / USB physical keyboards (`UkeImeAuto`), plus soft-keyboard and desktop-mode Quick Settings tiles (`UkeSoftKeyboardTile` / `UkeDesktopModeTile`)
- Touch-first internal-display desktop mode policy (`config_enableDesktopFirstOnDefaultDisplay` in `frameworks/base`)
- `bionic` / `build/soong` / `prebuilts/clang` / `vendor/lineage` sandboxed kernel-header cleaning fixes and `SOONG_GOGC` / `SOONG_GOMEMLIMIT` memory controls

---

## Repository Structure

```text
.
├── local_manifests/
│   └── uke.xml                  # Local manifest for PixelOS hardware/xiaomi & pinned Xiaomi Pad 7 upstream repos
├── patches/
│   ├── platform/                # PixelOS / AOSP / LineageOS upstream fixes & platform patches (7 repos)
│   └── device/                  # Patches for device/xiaomi/{uke,sm8635-common,uke-kernel} (3 repos)
├── overlay/                     # Added pure-text source files (custom_uke.mk, PixelLauncherResUke, keyboard/tiles/UkeImeAuto, etc.)
├── scripts/
│   └── apply_patches.py         # Preflight (--check), apply (--apply), and revert (--revert) helper script
├── UPSTREAMS.json               # Exact verified upstream URLs and base commit SHAs
├── README.md                    # Documentation (English)
├── README.zh-CN.md              # Documentation (简体中文)
├── LICENSE                      # Apache-2.0 License
├── NOTICE                       # Upstream attributions & notices
└── LICENSES/                    # Full Apache-2.0 and JohnnyFFM MIT license texts
```

---

## Building from Source

### 0. Prerequisites

- **Build Host**: Linux x86_64 (Ubuntu 24.04 LTS recommended), 64 GB+ RAM recommended (or combine Swap with `SOONG_GOMEMLIMIT` below), and **400 GB+** free disk space.
- **Required Packages** (Ubuntu / Debian):
  ```bash
  sudo apt update && sudo apt install -y \
      bc bison build-essential ccache curl device-tree-compiler erofs-utils \
      flex g++-multilib gcc-multilib git git-lfs gnupg gperf imagemagick \
      lib32ncurses-dev lib32readline-dev lib32z1-dev libelf-dev liblz4-tool \
      libncurses6 libssl-dev libxml2 libxml2-utils lzop pngcrush python3 \
      python-is-python3 rsync schedtool squashfs-tools unzip xsltproc zip \
      zlib1g-dev cpio lz4
  ```
- Install [`repo`](https://gerrit.googlesource.com/git-repo), configure `git config --global user.name` / `user.email`, and run `git lfs install`.
- **Stock Firmware Input**: Obtain the official Xiaomi Pad 7 full recovery OTA `.zip` (containing `payload.bin`) for **`OS4.0.4.0.XOZCNXM`** (e.g. `uke-ota_full-OS4.0.4.0.XOZCNXM-user-17.0-*.zip`).

### 1. Clone This Repo & Sync PixelOS 17 Source

```bash
# Clone this adaptation repository
git clone https://github.com/FlintyLemming/xiaomi-uke-pixelos.git ~/xiaomi-uke-pixelos

# Initialize PixelOS 17 source tree (--depth=1 saves disk space and bandwidth)
mkdir -p ~/pixelos-uke && cd ~/pixelos-uke
repo init -u https://github.com/PixelOS-AOSP/android_manifest.git -b seventeen --git-lfs --depth=1

# Copy the Xiaomi Pad 7 local manifest
mkdir -p .repo/local_manifests
cp ~/xiaomi-uke-pixelos/local_manifests/uke.xml .repo/local_manifests/uke.xml

# Sync sources (if android.googlesource.com rate-limits anonymous fetches, retry with -j4)
repo sync -c --no-clone-bundle --no-tags --optimized-fetch --prune -j$(nproc)
```

> Note: `local_manifests/uke.xml` pins the 5 upstream `Xiaomi-Pad-7-Pro-Resources` repositories to their exact tested commits so patches apply cleanly. See [`UPSTREAMS.json`](UPSTREAMS.json) for full revision details.

### 2. Apply Platform Fixes, Device Patches & Source Overlays

```bash
# Dry-run preflight check (verifies all 10 patches and 63 overlay files)
python3 ~/xiaomi-uke-pixelos/scripts/apply_patches.py --root ~/pixelos-uke --check

# Apply after PREFLIGHT_PASS
python3 ~/xiaomi-uke-pixelos/scripts/apply_patches.py --root ~/pixelos-uke --apply
```

> To cleanly undo all applied patches and overlays later, run `python3 ~/xiaomi-uke-pixelos/scripts/apply_patches.py --root ~/pixelos-uke --revert`.

### 3. Extract Kernel, Firmware & Blobs from Stock `OS4.0.4.0.XOZCNXM` OTA

Replace `/path/to/uke-ota_full-OS4.0.4.0.XOZCNXM.zip` with the path to your stock full recovery OTA package:

```bash
cd ~/pixelos-uke

# 1) Extract OS4 kernel, DTBs, refresh-rate-patched DTBO, and ramdisk/vendor/system DLKM modules
(cd device/xiaomi/uke-kernel && ./extract-files.sh /path/to/uke-ota_full-OS4.0.4.0.XOZCNXM.zip)

# 2) Extract sm8635-common & uke vendor blobs and 21 OS4 firmware images
(cd device/xiaomi/uke && ./extract-files.py /path/to/uke-ota_full-OS4.0.4.0.XOZCNXM.zip)
```

### 4. Build the ROM

```bash
cd ~/pixelos-uke

# Optional: enable ccache for faster incremental builds
export USE_CCACHE=1
export CCACHE_EXEC=/usr/bin/ccache

# Optional: cap Soong memory usage on hosts with <= 64 GB RAM
# export SOONG_GOMEMLIMIT=32GiB

source build/envsetup.sh
breakfast uke
m pixelos
```

Build outputs are placed in `out/target/product/uke/`:

- Flashable OTA package: `PixelOS_uke-17.0-*.zip`
- Companion Fastboot images: `boot.img`, `dtbo.img`, `init_boot.img`, `vendor_boot.img`, `recovery.img`, `vbmeta.img`, `vbmeta_system.img`

> For long-term daily use or public distribution, consider signing builds with your own persistent `release-keys` following PixelOS / LineageOS signing documentation so future updates can be dirty-flashed without wiping data.

---

## Flashing Instructions

> These steps assume `adb` and `fastboot` are already available in your terminal and the tablet's **Bootloader is unlocked**.

### Before You Start

1. **Back up your data**: Switching from stock HyperOS to PixelOS for the first time **requires Format Data**.
2. **Firmware base**: All 21 `OS4.0.4.0.XOZCNXM` firmware images are bundled inside the ROM zip. Flashing from HyperOS 4 (`OS4.0.4.0.XOZCNXM`) is recommended; do not downgrade across higher anti-rollback versions.
3. **Prepare files**: Download `PixelOS_uke-17.0-*.zip` and the 7 `.img` files from [SourceForge](https://sourceforge.net/projects/xiaomi-uke-pixelos/files/) into the same directory, verify `SHA256SUMS.txt`, and open a terminal in that directory.

### 1. First-Time Installation (Clean Flash)

#### Step 1: Reboot to Fastboot

With USB debugging enabled (or power off and hold **Power + Volume Down** until `FASTBOOT` appears):

```bash
adb reboot bootloader
```

#### Step 2: Flash Boot Images & PixelOS Recovery

```bash
fastboot devices
fastboot flash boot boot.img
fastboot flash dtbo dtbo.img
fastboot flash init_boot init_boot.img
fastboot flash vendor_boot vendor_boot.img
fastboot flash recovery recovery.img
fastboot flash --disable-verity --disable-verification vbmeta vbmeta.img
fastboot flash --disable-verity --disable-verification vbmeta_system vbmeta_system.img
```

> **Note**: Newer `fastboot` versions may print `Fetching super ... FAILED (remote: 'unknown command')` before each flash because Xiaomi's bootloader does not support `fetch`. This is completely harmless as long as `Sending ... OKAY` and `Writing ... OKAY` succeed.

#### Step 3: Reboot into PixelOS Recovery

```bash
fastboot reboot recovery
```

#### Step 4: Format Data & Enter ADB Sideload

On the tablet in **PixelOS Recovery**:

1. Tap **Factory reset** → **Format data/factory reset** → **Format data**.
2. Go back to the main menu, then tap **Apply update** → **Apply from ADB**.

#### Step 5: Sideload PixelOS 17

```bash
adb sideload PixelOS_uke-17.0-*.zip
```

#### Step 6: Finish & Reboot (Important Note)

> **⚠️ Normal Behavior at `~47%`**
>
> When `adb sideload` reaches around **`~47%`** on your PC, progress will stop (or exit with `Total xfer: 1.00x` / `2.00x`), and the tablet will display:
>
> `To install additional packages, you need to reboot recovery first. Do you want to reboot to recovery now?`
>
> **This is completely normal on A/B devices and means the flash has finished successfully — it is NOT stuck or failed!**
>
> PixelOS already includes full Google Apps (GApps), so no additional packages are needed. Simply select **`No`** to cancel rebooting to recovery, then choose **`Reboot system now`** from the main menu. First boot takes about 2–4 minutes.

### 2. Updating to a Newer Build (Dirty Flash, Preserves Data)

```bash
adb reboot recovery
```

In PixelOS Recovery, tap **Apply update** → **Apply from ADB**, then run:

```bash
adb sideload PixelOS_uke-17.0-*.zip
```

When PC progress stops at **`~47%`** and the tablet prompts to reboot to recovery, tap **`No`**, then tap **`Reboot system now`**.

### 3. Returning to Stock HyperOS / Unbrick

Download the matching official HyperOS 4 Fastboot package (`.tgz`, e.g. `OS4.0.4.0.XOZCNXM`), enter Fastboot mode, and run `flash_all.bat` (Windows) or `flash_all.sh` (Linux/macOS).

> **Warning**: **NEVER** run `flash_all_lock.bat` / `flash_all_lock.sh` unless you intentionally want to relock the bootloader.

---

## Upstream Credits & Acknowledgments

This project builds directly upon the hard work of the following open-source projects and community maintainers:

1. **LineageOS & Xiaomi Pad 7 (`uke`) LineageOS 24.0 Maintainers / Contributors**
   - Base device, common, kernel-extraction, and vendor trees come directly from [`Xiaomi-Pad-7-Pro-Resources`](https://github.com/Xiaomi-Pad-7-Pro-Resources) (`lineage-24.0`):
     - [`android_device_xiaomi_uke`](https://github.com/Xiaomi-Pad-7-Pro-Resources/android_device_xiaomi_uke)
     - [`android_device_xiaomi_sm8635-common`](https://github.com/Xiaomi-Pad-7-Pro-Resources/android_device_xiaomi_sm8635-common)
     - [`android_device_xiaomi_uke-kernel`](https://github.com/Xiaomi-Pad-7-Pro-Resources/android_device_xiaomi_uke-kernel)
     - [`android_vendor_xiaomi_uke`](https://github.com/Xiaomi-Pad-7-Pro-Resources/android_vendor_xiaomi_uke)
     - [`android_vendor_xiaomi_sm8635-common`](https://github.com/Xiaomi-Pad-7-Pro-Resources/android_vendor_xiaomi_sm8635-common)
   - Incorporates the community LineageOS 24.0 hardware fixes for Xiaomi Pad 7 (`uke-lineage24-stock304-local-sources-20261114`): speaker/Bluetooth A2DP audio routing, Cliffs7P thermal configuration, native `MiDevAuth` Focus Keyboard authentication & Caps Lock LED, keyboard backlight app & QS tile (`UkeKeyboardBacklight`), physical keyboard auto-IME helper (`UkeImeAuto`), soft-keyboard & desktop-mode QS tiles, and touch-first desktop mode policy.
   - [The LineageOS Project](https://github.com/LineageOS) for the Android 17 / LineageOS 24.0 platform base, `extract-utils`, and QCOM HALs.
2. **PixelOS**
   - [PixelOS-AOSP](https://github.com/PixelOS-AOSP) for the Android 17 (`seventeen`) ROM base, Pixel features, and `android_hardware_xiaomi`.
3. **JohnnyFFM**
   - [JohnnyFFM/xiaomi-keyboard-fix](https://github.com/JohnnyFFM/xiaomi-keyboard-fix) (`v3.1.1`, MIT License) for `tokenhelper.cpp` and the reconstructed `IMidevauthService.aidl` interoperability interface.

---

## License & Disclaimer

- This repository is licensed under the [Apache License 2.0](LICENSE). Individual file copyright headers, SPDX identifiers, and third-party licenses (including `LICENSES/MIT-JohnnyFFM.txt`) remain in effect; see [`NOTICE`](NOTICE).
- No Xiaomi proprietary blobs, stock images, firmware binaries, prebuilt kernels, or DLKM modules are included or redistributed here.
- Flash at your own risk. Always back up your personal data before modifying device partitions.
