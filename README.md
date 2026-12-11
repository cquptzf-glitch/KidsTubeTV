# KidsTubeTV

面向 Android TV 与 Android 手机（最低 **Android 9 / API 28**）的儿童安全 YouTube 播放应用。内置仅限本应用的 Mihomo (Clash Meta) VPN 隧道（`oviron/libmihomo-android v0.3.13`），**进入软件自动开启、退出自动关闭，不影响电视系统及其他应用的正常网络访问**。

[![Android TV build](https://github.com/cquptzf-glitch/KidsTubeTV/actions/workflows/android.yml/badge.svg)](https://github.com/cquptzf-glitch/KidsTubeTV/actions/workflows/android.yml)

## 核心特性

- **统一 TV 影院风 UI（TV 与手机共用）**：深海午夜蓝高对比视觉、天空蓝遥控器焦点光环与平滑缩放动效、顶部常驻分类胶囊栏（首页 / 英语儿歌 / 动物世界 / 睡前故事 / 我的频道 / 我的收藏 / 最近观看）以及平滑页面切换过渡。
- **仅本应用 VPN（进入开启、退出关闭）**：
  - 无需 Root，通过 `VpnService.Builder.addAllowedApplication(packageName)` 严格限制仅 KidsTubeTV 走内置代理，其他应用继续使用系统网络。
  - 自动同步 Android 宿主 DNS（`Clash.updateDNS`）、自动为订阅注入安全 Mihomo `dns` 与 `fake-ip` 配置、默认启用兼容 Android TV 的 `gvisor` 用户态 TUN 协议栈与 IPv6 防泄漏接管。
  - 支持 HTTPS Clash/Mihomo YAML、Base64 节点列表、VLESS / VMess / SS / Trojan / Hysteria2 分享链接及本地 YAML 导入；导入前经独立 `:profilevalidator` 进程内核校验，失败自动保留旧配置。
- **儿童内容白名单与播放控制**：
  - 仅允许家长批准的频道与单视频，结合 YouTube Data API `madeForKids`、`embeddable` 与黑名单校验，播放前再次复核。
  - 支持每日观看时长上限、自动续播、收藏、最近观看及可选自动连播。
- **极简家长设置与凭据保护**：
  - PIN（PBKDF2-SHA256 + 连续错误锁定）保护，高频操作（订阅导入、连接网络、节点测速切换、一键诊断）一屏直达，低频内核参数折叠收起。
  - 支持 YouTube Data API Key 或官方 Google TV OAuth 设备码扫码登录导入订阅频道。API Key、OAuth 令牌与订阅链接均使用 Android Keystore AES-GCM 加密存储，诊断报告与内核日志自动脱敏。

## 快速开始

1. 从 [GitHub Actions](https://github.com/cquptzf-glitch/KidsTubeTV/actions/workflows/android.yml) 下载最新构建的 APK 安装，或参考 [构建与安装指南](docs/SETUP.md) 本地编译。
2. 打开 KidsTubeTV 进入 **家长设置**，设置 4–12 位数字 PIN。
3. 在 **应用网络** 粘贴 HTTPS 订阅链接（或导入本地 YAML），校验通过后点击 **连接应用网络** 并授予系统 VPN 权限。
4. 在 **YouTube 账号** 配置 API Key 或使用 [Google TV 设备码授权](docs/GOOGLE_LOGIN.md)，在 **儿童内容** 添加批准的频道或视频即可开始观看。

## 项目架构

```text
app/src/main/java/dev/kidstubetv/
├── KidsApp.kt                 # 应用生命周期：退出自动关闭仅本应用 VPN
├── AppContainer.kt            # 共享 SettingsStore 与受控后台线程池
├── data/                      # 配置存储、Keystore 加密、订阅归一化、YouTube API、儿童准入策略
├── proxy/                     # KidsVpnService、LibMihomoCore、宿主 DNS 同步、脱敏日志、独立校验进程
└── ui/                        # 统一深海蓝设计系统 (TvUi / UiMotion)、首页、播放器、家长设置与诊断
```

## 技术栈

- Kotlin 2.2.20 / Android Views / minSdk 28 / compileSdk 36 / JDK 17
- [libmihomo-android](https://github.com/oviron/libmihomo-android) v0.3.13（本地 AAR，通过 `scripts/fetch-mihomo.sh` SHA-256 校验获取）
- [android-youtube-player](https://github.com/PierfrancescoSoffritti/android-youtube-player) 13.0.0（IFrame）
- [Glide](https://github.com/bumptech/glide) 4.16.0 / [ZXing](https://github.com/zxing/zxing) 3.5.3 / [SnakeYAML](https://bitbucket.org/snakeyaml/snakeyaml) 2.7

## 相关文档

- [构建与安装指南](docs/SETUP.md)
- [Google TV OAuth 授权配置](docs/GOOGLE_LOGIN.md)
- [安装与签名说明](docs/INSTALL_AND_SIGNING.md)

## 许可

本项目原创部分采用 [GPL-3.0-only](LICENSE) 开源许可。公开仓库不包含任何私人订阅令牌、API Key、OAuth Secret 或签名密钥。
