# Xiaomi Pad 7 (`uke`) — PixelOS 17 (Android 17)

[English](README.md) | **简体中文**

面向 **小米平板 7（代号 `uke`）** 的 **PixelOS 17（`seventeen` 分支 / Android 17）** 源码适配仓库，底包升级并适配至国行 **HyperOS 4（`OS4.0.4.0.XOZCNXM`）**。

本仓库仅包含构建所需的本地清单、平台/上游修复补丁、设备树补丁、纯文本源码覆盖层及自动化应用脚本，**不包含**完整的 PixelOS 源码树，也**不分发**任何小米闭源二进制（Vendor Blobs、底层固件、预编译内核、DTB/DTBO 或 DLKM 模块）。任何人拉取本仓库并准备一份官方原厂 `OS4.0.4.0.XOZCNXM` 完整卡刷包后，均可从零复现编译出可刷入使用的 PixelOS 17 刷机包。

---

## 刷机包下载

已编译验证的完整刷机包、配套 Fastboot 镜像（`boot`、`dtbo`、`init_boot`、`vendor_boot`、`recovery`、`vbmeta`、`vbmeta_system`）及 `SHA256SUMS.txt` 校验文件托管在 SourceForge：

- **SourceForge 下载页**：https://sourceforge.net/projects/xiaomi-uke-pixelos/files/

---

## 主要适配与修复内容

### 1. PixelOS 17 / Android 17 上游 Bug 修复与 HyperOS 4 适配

- **修复 Android 17 视频/杜比硬解服务崩溃（`patches/platform/frameworks__av.patch`）**
  - 原厂 OS4 保留了 Android 14 GRF Vendor ABI，其预编译 C2 HAL 服务（`vendor.qti.media.c2@1.0-service`、`c2audio`、`dolbycodec2` 等）按 `0x108`（264 字节）分配 `ComponentStore` 对象；而 Android 17 上游 `libcodec2_hidl@1.{0,1,2}.so` 新增了 `mParamReflectors` 和 `mMultiAccessUnitReflector` 两个成员使结构体膨胀至 `0x120`，启动即触发 24 字节堆溢出并引发 `__cfi_check_fail`（SIGTRAP）或 `SIGSEGV`。
  - 修复方案：将新增的两个成员迁入已有的堆分配 `StoreParameterCache`（完整保留 Android 17 功能），恢复 `sizeof(ComponentStore) == 0x108` 布局并添加编译期 `static_assert` 保护。
- **修复返回桌面 Dock 栏向上抽动 16px（`overlay/device/xiaomi/uke/overlays/PixelLauncherResUke`）**
  - Android 17 平板版 Pixel Launcher（`NexusLauncherReleaseTablet`）存在上游动画缺陷：`TaskbarViewController.createIconAlignmentController()` 在图标对齐计算中误用 `taskbarDp.getTaskbarOffsetY()`，当桌面 `iconSize60dp`（`66dp`）与瞬态任务栏图标（`57dp`）不一致时，返回桌面动画收尾移交 Hotseat 的一帧会瞬间向上跳变 `16px`。
  - 修复方案：通过静态 RRO 将 `iconSize60dp` 对齐至 `57dp`，使横竖屏各显示缩放档位下 Taskbar 与 Hotseat 偏差降至 `≤ 0.5px`。
- **修复 HyperOS 4 缺失 EGL/Vulkan 属性导致卡小米 Logo（`patches/device/device__xiaomi__sm8635-common.patch`）**
  - OS4 移除了旧版动态设置属性的 `init.qti.graphics.sh`，改为静态声明；在 `vendor.prop` 中补全 `ro.hardware.egl=adreno` 与 `ro.hardware.vulkan=adreno`，彻底解决 `surfaceflinger` / `zygote64` 找不到 Adreno 驱动崩溃的问题。
- **平板首次开机默认开启自动旋转（`patches/device/device__xiaomi__uke.patch`）**
  - 在 `SettingsProviderResUke` 覆写 `def_accelerometer_rotation=true`，避免首次开机手势引导阶段因锁定竖屏而无法通过旋转教学。
- **HyperOS 4 (`OS4.0.4.0.XOZCNXM`) 与 PixelOS 17 适配**
  - 新增 `custom_uke.mk` 接入 `vendor/custom/config/common_full_tablet_wifionly.mk`（内置完整 Pixel GMS 与 1440p 开机动画）。
  - 将 `BOARD_SUPER_PARTITION_SIZE` 调整为硬件实测大小 `11,274,289,152` 字节（10.5 GiB），满足 PixelOS 完整 GMS 空间需求。
  - 更新专有清单与修补规则以适配 OS4：`com.google.android.widevine.lazy.apex`、`vendor.qti.hardware.wifidisplaysession_aidl-V2-ndk.so`、`libwfdparserlite.so`、21 个 OS4 底层固件镜像以及 `2026-10-01` Vendor/Boot 安全补丁日期。

### 2. 平板相机（Aperture）与无缝旋转动效优化

- **LineageOS Aperture 平板布局、旋转补偿与零中断过渡动效（`patches/platform/packages__apps__Aperture.patch`）**
  - **大屏显示方向补偿**：跟踪当前显示的 `Surface` 旋转角并对 UI 控件与水平仪（`LevelerView`）进行方向补偿，解决 Android 16+/17 大屏自由旋转下的图标与水平仪倒置问题，覆盖自动旋转、旋转锁定、分屏、桌面模式与锁屏相机。
  - **单 View 树自适应横屏右侧栏布局**：横屏时在原位将相机控件栏与模式选择器重组为右侧栏（不重建 `CameraActivity`，不中断录像），配合分方向 `WindowInsets` 处理，在 3200×2136 屏幕上将横屏 4:3 取景面积显著提升至 ~80.0%（16:9 约 60.0%）。
  - **无缝旋转与自动旋转防抖**：启用 `WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS` 跳过系统全屏截图旋转动画；大屏开启自动旋转时对非零 UI 补偿增加 750 ms 防抖（旋转锁定时保持 0 ms 实时补偿，`LevelerView` 始终实时响应）。
  - **取景零重绑（`ApertureCameraController`）**：在 `ViewPort.FIT` 尺寸变化时跳过 CameraX `CameraGraph` 销毁与重建，实现旋转过程中 0 ms 零中断实时取景。
  - **控件与取景框同步过渡动效（`RotationTransitionController`）**：在预绘制阶段（`OnPreDrawListener`）零闪跳反算起始位置与角度，以 Choreographer 同步驱动邻边 90° 直线 FLIP（340 ms）与跨屏 L6 超椭圆沿边轨道（430 ms）按钮过渡，并同步实现实时取景框（`SurfaceView`）及对齐覆盖层（网格/虚化/水平仪/倒计时）的宽高位置平滑过渡。
- **底部手势小横条无缝旋转过渡动画（`patches/platform/frameworks__base.patch`）**
  - 在 WM Core（`AsyncRotationController` / `SeamlessRotator` / `WindowState`）为平板不可移动 `TYPE_NAVIGATION_BAR`（`Taskbar` 手势小横条）增加无缝旋转下的两段式过渡动画：旧底边 90 ms 淡出微沉 → 新底边 170 ms 淡入上浮。
  - 兼容 Taskbar 折叠态/展开态及 3 键导航，同时完整保留原有的触控优先内部显示桌面模式补丁（`config_enableDesktopFirstOnDefaultDisplay`）。

### 3. 系统设置与本地化修复

- **关于本机 → 监管信息标签（`patches/device/device__xiaomi__uke.patch`、`overlay/device/xiaomi/uke/overlays/SettingsResUke`）**
  - 通过 `device/xiaomi/uke/proprietary-files.txt` 的 `EXTRACT_ONLY;FILEGROUP=uke_stock_settings_rro_apk` 从原厂 HyperOS 4 自动提取 `product/overlay/SettingsRroDeviceTypeOverlay.apk`（仅作构建输入，不安装原厂 MIUI RRO）。
  - 经 Soong `genrule`（`zip2zip`）仅抽取国行 `2410CRP4CC` 浅/深色（`xhdpi`/`xxhdpi`/`xxxhdpi` 与 `night-*`）监管标签 PNG 编译进 `SettingsResUke`（`config_show_regulatory_info=true`），保持本仓库零二进制文件。
- **修复关于本机 → 移动网络信息点击闪退与连续点击触发重启（`patches/platform/packages__apps__Settings.patch`、`patches/platform/packages__services__Telephony.patch`）**
  - 纯 Wi-Fi 版 `uke`（`ro.radio.noril=yes`、无 `FEATURE_TELEPHONY`）上，点击 PixelOS 未加守卫的移动网络信息入口会令常驻进程 `com.android.phone` 崩溃，首次点击致设置关闭、连续点击触发 `RescueParty` 重启。
  - 两层纵深防御修复：`packages/apps/Settings` 绑定 `RadioInfoPreferenceController` 并为 `TestingSettings` 添加非蜂窝设备守卫，在关于本机、设置搜索与测试菜单中隐藏该入口；`packages/services/Telephony` 在导出的 `RadioInfo` / `PhoneInformationV2` 入口增加 `PhoneInformationUtil.isTelephonySupported()` 守卫，确保直接调用也能安全退出。
- **系统 → 悬浮键盘（`UkeKeyboardBacklight`）设置图标与简体中文翻译（`overlay/device/xiaomi/uke/keyboardbacklight`）**
  - 补齐深/浅色自适应 Material 矢量设置图标（`ic_settings_keyboard_backlight` + `com.android.settings.icon_tintable="true"`，快捷磁贴继续保留 `ic_keyboard`）及完整简体中文（`zh-rCN`）翻译，中文界面统一命名为**悬浮键盘**（英文为 `Focus Keyboard`）。

### 4. 硬件与外设适配修复

- **硬件三色灯对齐原厂相机隐私绿灯（`patches/device/device__xiaomi__sm8635-common.patch`、`overlay/device/xiaomi/uke/overlays/FrameworksResUke`）**
  - 修改 `sm8635-common` AIDL v2 Lights HAL，停止声明充电/通知/提示灯（`BATTERY`、`NOTIFICATIONS`、`ATTENTION`），仅保留 `LightType::CAMERA`（写入亮度前清零默认 `timer` 触发器）。
  - 在公共 Overlay 中关闭 `config_intrusiveNotificationLed` 并将 `config_deviceLightCapabilities` 置零，在 `FrameworksResUke` 配置原厂 HyperOS 4 相机隐私绿灯色值（`#ff004b00`，green=75/255）接入 AOSP `CameraPrivacyLightController`。
- **磁吸键盘（Nanosic pogo HID）按连接状态动态绑定，消除开机常驻鼠标光标（`patches/device/device__xiaomi__sm8635-common.patch`、`overlay/device/xiaomi/sm8635-common/{init,sepolicy}`）**
  - `nanosic_driver.ko` 驱动加载时会无条件注册虚拟 HID 设备 `00A1`–`00A4`，导致 Android 17 `PointerChoreographer` 在未外接任何键鼠时开机即常驻显示鼠标光标。
  - 新增在 `post-fs-data` 阶段启动的最小权限守护服务 `vendor.uke-keyboard-hid`（`uke-keyboard-hid.sh` 及收紧的 SELinux 策略）：永久解绑虚拟鼠标 `0006:15D9:00A2`（对齐原厂 HyperOS 4 行为），仅在磁吸键盘物理连接（`Connected=[1]`）时动态绑定 `00A1`/`00A3`/`00A4`。
- **继承自 LineageOS 24.0 社区的硬件与外设修复**
  - 四扬声器立体声与蓝牙 A2DP 脱离异常 `deep_buffer` 路由
  - `dtbo.img` 屏幕刷新率表修补（支持 `144 / 120 / 90 / 60 Hz`）与 CliffsP (`642`) / Cliffs7P (`643`) 温控配置
  - 小米焦点键盘原生 `MiDevAuth` 鉴权桥接、硬件确认 Caps Lock 指示灯，以及 `Off / 20 / 60 / 100` 背光控制 App 与快捷磁贴（`UkeKeyboardBacklight`）
  - 蓝牙 / Pogo / USB 外接物理键盘自动软键盘管理（`UkeImeAuto`）、软键盘与桌面模式快捷磁贴（`UkeSoftKeyboardTile` / `UkeDesktopModeTile`）
  - `frameworks/base` 触控优先默认显示桌面模式策略（`config_enableDesktopFirstOnDefaultDisplay`）
  - `bionic` / `build/soong` / `prebuilts/clang` / `vendor/lineage` 沙箱头文件清理与 `SOONG_GOGC` / `SOONG_GOMEMLIMIT` 内存控制补丁

---

## 仓库目录结构

```text
.
├── local_manifests/
│   └── uke.xml                  # PixelOS hardware/xiaomi 与锁定基准提交的小米平板 7 设备/内核/Vendor 仓库清单
├── patches/                     # 共 13 个补丁（10 个平台补丁 + 3 个设备补丁）
│   ├── platform/                # PixelOS / AOSP / LineageOS 上游修复与平台补丁（10 个仓库）
│   └── device/                  # device/xiaomi/{uke,sm8635-common,uke-kernel} 补丁（3 个仓库）
├── overlay/                     # 共 70 个纯文本源码覆盖文件（各类 RRO、悬浮键盘/HID/背光、快捷磁贴、UkeImeAuto 等）
├── scripts/
│   └── apply_patches.py         # 预检（--check）、应用（--apply）、回退（--revert）辅助脚本
├── UPSTREAMS.json               # 经实测验证的上游仓库地址与精确基准 commit 记录
├── README.md                    # 英文说明文档（默认）
├── README.zh-CN.md              # 中文说明文档
├── LICENSE                      # Apache-2.0 许可证
├── NOTICE                       # 上游归属与第三方声明
└── LICENSES/                    # Apache-2.0 与 JohnnyFFM MIT 许可证原文
```

### 补丁与覆盖层明细

- **平台补丁（`patches/platform/`，共 10 个仓库）**

  | 目标仓库 | 补丁文件名 | 修改摘要 |
  | --- | --- | --- |
  | `bionic` | `bionic.patch` | 暴露 `bionic_clean_header` 文件组以支持沙箱化内核头文件清理 |
  | `build/soong` | `build__soong.patch` | 处理绝对路径 `out` 目录并透传 `SOONG_GOGC` / `SOONG_GOMEMLIMIT` |
  | `frameworks/av` | `frameworks__av.patch` | 保持 `ComponentStore` 的 Android 14 GRF ABI（`0x108`）以修复 Vendor C2 HAL 崩溃 |
  | `frameworks/base` | `frameworks__base.patch` | 触控优先桌面模式策略配置，以及无缝旋转时不可移动导航栏两段式过渡动画 |
  | `hardware/qcom-caf/thermal` | `hardware__qcom-caf__thermal.patch` | 为高通温控 HAL 添加 CliffsP（`642`）/ Cliffs7P（`643`）平台 ID |
  | `packages/apps/Aperture` | `packages__apps__Aperture.patch` | 大屏旋转补偿、自适应横屏右侧栏、无缝旋转与防抖、零重绑 `ApertureCameraController` 及 FLIP/轨道过渡动效 |
  | `packages/apps/Settings` | `packages__apps__Settings.patch` | 在纯 Wi-Fi / 非蜂窝设备的关于本机、设置搜索与 `TestingSettings` 中隐藏移动网络信息入口 |
  | `packages/services/Telephony` | `packages__services__Telephony.patch` | 为导出的 `RadioInfo` / `PhoneInformationV2` 添加非蜂窝设备守卫，防止崩溃重启 |
  | `prebuilts/clang/host/linux-x86` | `prebuilts__clang__host__linux-x86.patch` | 暴露 `lineage_clean_headers_py_clang` 文件组以支持沙箱化头文件清理 |
  | `vendor/lineage` | `vendor__lineage.patch` | 在 `lineage_generator` 中声明 `clean_headers.sh` 所需沙箱工具与头文件输入 |

- **设备补丁（`patches/device/`，共 3 个仓库）**

  | 目标仓库 | 补丁文件名 | 修改摘要 |
  | --- | --- | --- |
  | `device/xiaomi/uke` | `device__xiaomi__uke.patch` | `custom_uke` 产品接入、`PixelLauncherResUke` 与 `SettingsResUke`（`EXTRACT_ONLY;FILEGROUP` 监管标签）、默认自动旋转、OS4.0.4.0 专有清单、`system_dlkm` 安装修复、键盘/输入法/快捷磁贴包 |
  | `device/xiaomi/sm8635-common` | `device__xiaomi__sm8635-common.patch` | OS4 静态 Adreno 属性、10.5 GiB super 与 `2026-10-01` SPL、OS4 专有库修补、移除 `deep_buffer`、Nanosic HID 按连接动态绑定与 SELinux/VINTF、仅相机隐私灯 Lights HAL |
  | `device/xiaomi/uke-kernel` | `device__xiaomi__uke-kernel.patch` | `extract-files.sh` 改用本地预编译 `extract_dtb` 与 `fdtget` |

- **纯文本源码覆盖层（`overlay/`，共 70 个文件）**
  - `overlay/device/xiaomi/sm8635-common/`（23 个文件）：Nanosic 键盘 IDC、init 脚本（`uke-keyboard-auth.sh`、`uke-keyboard-backlight.sh`、`uke-keyboard-capslock.sh`、`uke-keyboard-hid.sh`）、`midevauth` AIDL/鉴权组件及 SELinux 策略。
  - `overlay/device/xiaomi/uke/`（39 个文件）：`custom_uke.mk`、`overlays/{FrameworksResUke,FrameworksResUkeDesktopDisabled,PixelLauncherResUke,SettingsResUke}`、`keyboardbacklight`（含 Material 设置图标与 `zh-rCN` 简体中文）、`desktopmodetile`、`softkeyboardtile` 及 `UkeImeAuto` 特权白名单。
  - `overlay/packages/apps/UkeImeAuto/`（8 个文件）：蓝牙 / Pogo / USB 外接物理键盘自动软键盘管理助手。

---

## 从源码编译打包步骤

### 0. 环境与输入准备

- **编译宿主机**：Linux x86_64（推荐 Ubuntu 24.04 LTS），建议 64 GB 以上内存（内存偏小时可配合下文的 `SOONG_GOMEMLIMIT` 与 Swap），预留 **400 GB 以上** 可用磁盘空间。
- **安装基础依赖**（Ubuntu / Debian 示例）：
  ```bash
  sudo apt update && sudo apt install -y \
      bc bison build-essential ccache curl device-tree-compiler erofs-utils \
      flex g++-multilib gcc-multilib git git-lfs gnupg gperf imagemagick \
      lib32ncurses-dev lib32readline-dev lib32z1-dev libelf-dev liblz4-tool \
      libncurses6 libssl-dev libxml2 libxml2-utils lzop pngcrush python3 \
      python-is-python3 rsync schedtool squashfs-tools unzip xsltproc zip \
      zlib1g-dev cpio lz4
  ```
- 安装 [`repo`](https://gerrit.googlesource.com/git-repo) 工具并配置 `git config --global user.name` / `user.email` 及 `git lfs install`。
- **自备原厂固件输入**：准备小米平板 7 官方完整卡刷包（Recovery OTA `.zip`，内含 `payload.bin`），版本为 **`OS4.0.4.0.XOZCNXM`**（例如 `uke-ota_full-OS4.0.4.0.XOZCNXM-user-17.0-*.zip`）。

### 1. 克隆本仓库并同步 PixelOS 17 源码

```bash
# 克隆本适配仓库
git clone https://github.com/FlintyLemming/xiaomi-uke-pixelos.git ~/xiaomi-uke-pixelos

# 初始化 PixelOS 17 源码树（使用 --depth=1 节省空间与带宽）
mkdir -p ~/pixelos-uke && cd ~/pixelos-uke
repo init -u https://github.com/PixelOS-AOSP/android_manifest.git -b seventeen --git-lfs --depth=1

# 放入小米平板 7 本地清单
mkdir -p .repo/local_manifests
cp ~/xiaomi-uke-pixelos/local_manifests/uke.xml .repo/local_manifests/uke.xml

# 同步源码（如遇 android.googlesource.com 匿名限流，可降低并发如 -j4 重试）
repo sync -c --no-clone-bundle --no-tags --optimized-fetch --prune -j$(nproc)
```

> 说明：`local_manifests/uke.xml` 已将 `Xiaomi-Pad-7-Pro-Resources` 的 5 个上游仓库锁定在经实测验证的基准 commit，避免上游变动引起补丁冲突。完整上游基线信息见 [`UPSTREAMS.json`](UPSTREAMS.json)。

### 2. 应用平台修复、设备补丁与源码覆盖层

```bash
# 先只读预检（确保 13 个补丁与 70 个覆盖文件全部无冲突）
python3 ~/xiaomi-uke-pixelos/scripts/apply_patches.py --root ~/pixelos-uke --check

# 确认输出 PREFLIGHT_PASS 后正式应用
python3 ~/xiaomi-uke-pixelos/scripts/apply_patches.py --root ~/pixelos-uke --apply
```

> 如需还原源码树中的所有改动，可执行 `python3 ~/xiaomi-uke-pixelos/scripts/apply_patches.py --root ~/pixelos-uke --revert`。

### 3. 从原厂 `OS4.0.4.0.XOZCNXM` 卡刷包提取内核、固件与专有文件

将下面命令中的 `/path/to/uke-ota_full-OS4.0.4.0.XOZCNXM.zip` 替换为你本地官方完整卡刷包的实际路径：

```bash
cd ~/pixelos-uke

# 1) 提取 OS4 内核、DTB、修补刷新率后的 DTBO 及 ramdisk/vendor/system DLKM 模块
(cd device/xiaomi/uke-kernel && ./extract-files.sh /path/to/uke-ota_full-OS4.0.4.0.XOZCNXM.zip)

# 2) 提取 sm8635-common 与 uke 的 OS4 专有文件、21 个底层固件镜像及原厂 SettingsRroDeviceTypeOverlay.apk
#    （以 EXTRACT_ONLY 提取供 Soong zip2zip 抽取国行 2410CRP4CC 监管标签至 SettingsResUke，自动生成 vendor/xiaomi/* Makefile）
(cd device/xiaomi/uke && ./extract-files.py /path/to/uke-ota_full-OS4.0.4.0.XOZCNXM.zip)
```

### 4. 编译生成刷机包

```bash
cd ~/pixelos-uke

# 可选：启用 ccache 加速后续增量编译
export USE_CCACHE=1
export CCACHE_EXEC=/usr/bin/ccache

# 可选：若宿主机内存 <= 64 GB，可限制 Soong 内存峰值防止 OOM
# export SOONG_GOMEMLIMIT=32GiB

source build/envsetup.sh
breakfast uke
m pixelos
```

编译完成后，刷机所需全部产物位于 `out/target/product/uke/`：

- 完整卡刷包：`PixelOS_uke-17.0-*.zip`
- 配套 Fastboot 镜像：`boot.img`、`dtbo.img`、`init_boot.img`、`vendor_boot.img`、`recovery.img`、`vbmeta.img`、`vbmeta_system.img`

> 如需长期自用或公开发布，建议在编译前按 PixelOS / LineageOS 官方签名流程生成固定的私钥进行 `release-keys` 签名，以便后续版本保留数据平滑升级。

---

## 刷机步骤

> 假设电脑端已经正确安装并配置好 `adb` 和 `fastboot` 命令行工具，且平板已完成 **Bootloader 解锁**。

### 刷前必读

1. **备份数据**：首次从 HyperOS 刷入 PixelOS **必须清空数据（Format Data）**，请提前备份平板内所有重要资料。
2. **底包说明**：本包内置完整的 21 个 `OS4.0.4.0.XOZCNXM` 底层固件，推荐平板当前已在 HyperOS 4（`OS4.0.4.0.XOZCNXM`）基础上刷入；请勿在更高防回滚版本上降级混刷。
3. **文件准备**：从 [SourceForge](https://sourceforge.net/projects/xiaomi-uke-pixelos/files/) 下载（或自行编译）`PixelOS_uke-17.0-*.zip` 及 7 个 `.img` 镜像放在同一个目录下，核对 `SHA256SUMS.txt` 后在该目录打开终端。

### 一、首次刷入（从官方系统切换）

#### 1. 进入 Fastboot 模式

平板开启 USB 调试并连接电脑后执行（或直接关机后长按 **电源键 + 音量下键** 直到屏幕出现 `FASTBOOT`）：

```bash
adb reboot bootloader
```

#### 2. 刷入启动镜像与 PixelOS Recovery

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

> **提示**：新版 `fastboot` 在每条刷写命令前可能会输出 `Fetching super ... FAILED (remote: 'unknown command')`，这是小米 Bootloader 不支持 `fetch` 探测指令导致的已知无害提示。只要下方均显示 `Sending ... OKAY` 与 `Writing ... OKAY`，就表示已经正常刷入。

#### 3. 重启进入 PixelOS Recovery

```bash
fastboot reboot recovery
```

#### 4. 清空数据并开启 ADB Sideload

在平板的 **PixelOS Recovery** 界面操作：

1. 点击 **Factory reset** → **Format data/factory reset** → **Format data** 确认清除数据。
2. 返回主菜单，点击 **Apply update** → **Apply from ADB**。

#### 5. 刷入完整 PixelOS 17 卡刷包

在电脑终端执行（将文件名替换为实际下载/编译出的 `.zip` 文件名）：

```bash
adb sideload PixelOS_uke-17.0-*.zip
```

#### 6. 刷机完成与重启（重要提示）

> **⚠️ 正常现象提示（卡在 `47%` 左右）**
>
> 当电脑终端的 `adb sideload` 进度走到 **`47%`（约一半）左右** 时，进度条会停住不再前进（或提示 `Total xfer: 1.00x` / `2.00x` 后直接退出），同时平板屏幕会弹出提示：
>
> `To install additional packages, you need to reboot recovery first. Do you want to reboot to recovery now?`
>
> **这是 A/B 分区设备通过 `adb sideload` 刷机完成后的完全正常现象，并非卡死或刷机失败！**
>
> 由于 PixelOS 已经内置完整的 Google 服务（GApps），不需要再刷入其他附加包，**直接点击 `No` 取消重启到 Recovery，回到主菜单选择 `Reboot system now` 重启进入系统即可**。首次开机大约需要 2–4 分钟。

### 二、后续版本升级（保留数据脏刷）

后续如果只更新同签名的新版本 PixelOS 17，无需清空数据：

```bash
adb reboot recovery
```

在平板 Recovery 界面依次点击 **Apply update** → **Apply from ADB**，然后执行：

```bash
adb sideload PixelOS_uke-17.0-*.zip
```

同样等待电脑端走到 **`~47%`** 且平板弹出附加包重启提示时，**点 `No` 取消**，再点 **`Reboot system now`** 直接开机即可。

### 三、救砖 / 回退官方 HyperOS

如需恢复官方系统，请下载与设备匹配的官方完整线刷包（Fastboot `.tgz`，如 `OS4.0.4.0.XOZCNXM`），平板进入 Fastboot 模式后运行包内的 `flash_all.bat`（Windows）或 `flash_all.sh`（Linux/macOS）。

> **警告**：救砖或回退原厂时**绝对不要运行 `flash_all_lock.bat` / `flash_all_lock.sh`**，避免意外回锁 Bootloader。

---

## 上游声明与致谢（Credits & Acknowledgments）

本项目的完成高度依赖并直接引用了以下开源项目与社区维护者的适配成果，特此声明并致谢：

1. **LineageOS 与小米平板 7（`uke`）LineageOS 24.0 适配维护者及贡献者**
   - 本仓库所用的小米平板 7 设备树、SM8635 公共树、内核提取框架与 Vendor 树基准均直接来源于 [`Xiaomi-Pad-7-Pro-Resources`](https://github.com/Xiaomi-Pad-7-Pro-Resources) 组织维护的 LineageOS 24.0 仓库：
     - [`android_device_xiaomi_uke`](https://github.com/Xiaomi-Pad-7-Pro-Resources/android_device_xiaomi_uke)
     - [`android_device_xiaomi_sm8635-common`](https://github.com/Xiaomi-Pad-7-Pro-Resources/android_device_xiaomi_sm8635-common)
     - [`android_device_xiaomi_uke-kernel`](https://github.com/Xiaomi-Pad-7-Pro-Resources/android_device_xiaomi_uke-kernel)
     - [`android_vendor_xiaomi_uke`](https://github.com/Xiaomi-Pad-7-Pro-Resources/android_vendor_xiaomi_uke)
     - [`android_vendor_xiaomi_sm8635-common`](https://github.com/Xiaomi-Pad-7-Pro-Resources/android_vendor_xiaomi_sm8635-common)
   - 本仓库同时完整移植并保留了 LineageOS 24.0 社区维护者在小米平板 7 上完成的大量硬件周边修复成果（源自 `uke-lineage24-stock304-local-sources-20261114`）：包括四扬声器与蓝牙 A2DP 音频路由修复、Cliffs7P 温控配置、原生 `MiDevAuth` 焦点键盘鉴权与 Caps Lock 指示灯、键盘背光调节（`UkeKeyboardBacklight`）、外接物理键盘自动软键盘管理（`UkeImeAuto`）、软键盘/桌面模式快捷磁贴，以及触控优先桌面模式策略。
   - 以及 [The LineageOS Project](https://github.com/LineageOS) 提供的 Android 17 / LineageOS 24.0 底层框架、`extract-utils` 与高通平台 HAL。
2. **PixelOS**
   - 感谢 [PixelOS-AOSP](https://github.com/PixelOS-AOSP) 提供 Android 17（`seventeen`）ROM 源码、Pixel 体验集成以及 `android_hardware_xiaomi`。
3. **JohnnyFFM**
   - 感谢 [JohnnyFFM/xiaomi-keyboard-fix](https://github.com/JohnnyFFM/xiaomi-keyboard-fix)（`v3.1.1`，MIT 协议）提供的 `tokenhelper.cpp` 与重构的 `IMidevauthService.aidl` 接口，使小米焦点键盘得以在类原生系统上原生鉴权工作。

---

## 许可证与免责声明

- 本仓库整体采用 [Apache License 2.0](LICENSE) 发布；各文件原有的版权声明、SPDX 标识与第三方协议（如 `LICENSES/MIT-JohnnyFFM.txt`）保持原样有效，详见 [`NOTICE`](NOTICE)。
- 本仓库**不包含且不分发**任何小米专有闭源库、原厂分区镜像、底层固件、内核二进制或 DLKM 模块。
- 刷机存在一定风险，操作前请务必做好个人数据备份，一切操作风险由使用者自行承担。
