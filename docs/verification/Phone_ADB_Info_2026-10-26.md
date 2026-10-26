# 手机 ADB 信息页（2026-10-26）

用户确认：手机设置增加ADB入口，显示本机Wi-Fi IP并打开系统无线调试；普通APK不显示系统配对码，配对码/端口仍在系统页查看。原电脑组件恢复记录独立保留，本功能不改电脑端。

- 基线：main `4a93d22b8d2082990a326f4b87e061fe99064e59`；分支`codex/phone-adb-info`，独立worktree。
- 入口：`adb/WirelessAdbPlatform.kt`只读取非VPN Wi-Fi网络IPv4及执行固定系统设置Intent；`adb/AdbSetupActivity.kt`展示快照、恢复/显式刷新、处理返回和系统跳转失败；MainActivity/PhoneLayout只组合导航，Manifest非导出Activity。
- 生命周期：无后台线程/网络订阅/新权限/持久化，不读取或保存ADB配对码，不切换调试开关、不扫描/配对/连接/控制。页面按既有foregroundStarted(owner,true/false)计数参与前台行为；IP不是连接端口。
- UI：ios-hig-design及avoid-ai-design按现有设置系统应用。20dp边距、语义字体/浅深色、48dp标准按钮、可选择IP、无装饰面板；字体缩放/滚动按实际预览记录。
- 解耦约定：网络和Intent外部依赖只在适配器；UI仅快照和显式动作，设置页只导航。系统设置不能打开时逐级回退，不依赖LinkOS绑定码/会话/ADB服务。完成前复查上述直接调用链与无后台资源路径。

## 验证状态

开发中，第一阶段未执行；首次独立纯编译发现生命周期方法名不匹配，#1138等待票已撤回，修正后重新编译/排队。后续FIFO覆盖双APK、lint、API36 AdbSetupDeviceTest、设置导航回归及浅深/大字实际预览；系统设置跳转应通过用户点击，测试不启用无线调试、不生成或采集配对码。原有实体RD-101不因此变为通过；本功能按唯一清单追加待用户集中真机测试。

## 来源和限制

- [Android ADB使用说明](https://developer.android.com/tools/adb#wireless-android11-command-line)：配对码、IP及端口来自手机系统无线调试页。
- [AOSP AdbService](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/adb/AdbService.java)：配对管理及无线端口读取受MANAGE_DEBUGGING约束；本功能不调用。
- 直接无线调试action只作有界尝试，厂商导出情况不可保证；没有直达页时回退公开开发者选项，并提示选择无线调试。

## 产物

本任务独占目录：`D:/tool/LinkOS/.builds/phone-adb-info-20261026`；APK/原始预览/编译中间件仅供当前验证，交付收尾按无依赖条件清理。不覆盖日常安装、不发布、不推送源码。

#1139有效子范围：双APK编译、新增3项API36仪器、深色断网/真实Wi-Fi10.0.2.16及浅色1.5倍字体布局通过；首次SystemUI ANR处理后同包复测。旧导航断言仍查找已不存在的通知文案、lint仅ignored local.properties盘符转义错误，故整票failed释放。另发现开发者选项关闭时系统开发页立即返回，新增只读检查并回退系统设置，不替用户开启开发者选项。修正后重新取号复验；无实体通过声明。
