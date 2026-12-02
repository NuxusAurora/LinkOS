# 安卓屏幕投屏选项与反向桌面中文键盘

基线 `d9e3e59f`，实现 `07973afedd0f071d5a8a2e6bd13528b57ef7ffae`。实体矩阵见 [RD-136](Real_Device_Pending.md#rd-136--屏幕投屏选项与反向桌面中文键盘待用户集中真机测试)。

## 第一阶段

- #1570 在 LinkOS_API36（Android 16 / API 36，`emulator-5580`）通过两项首页仪器。实际菜单默认开启控制和声音，关闭后重开仍记得设置，「控制权限」打开 Android 系统设置。已检查长按菜单的模拟器画面。
- `scripts/check-reverse-desktop.py` 通过两项仪器及 Windows 原生宿主断言。使用真实证书绑定的 TLS 会话，保存两个关闭选项后单击投屏即出现系统确认，取消后释放请求。反向画面上，离线拼音候选「中文」实际写入 Windows 原生输入框。删除本地拼音时保留已选草稿，提交后退格把电脑里的「中文」变成「中」。已查看横屏候选及原生画面截图。系统输入法中文、退出及断线也通过原联测。
- Android 核心 216 项、App 3 项、Debug/测试双 APK 通过。#1569 的同源码 Windows 定向回归 12 项通过，3 个专项入口按约定忽略，其中原生宿主在 #1570 单独执行。全量 Android lint 仍报主线匹配的 `HeadphoneOutput.kt:122` 一处 `MissingPermission`，本轮改动文件无 lint 错误。主 APK SHA-256 `2d055487055b97eefb8f098b8d5fadec644fa8806e08a1877202267bd74f0356`，测试 APK `e5da8b09dc334d79d2022db6911f3c6a6ea4675af66eaf3846e0621d87a55a2d`，Windows 测试宿主 `0e31838e39ea7a8cff218fcb1b6db816ff1660518b0da5695f5439c8220cba40`。
- #1568 首次核心回归有既有文件续传的 Windows 文件占用，原源码复跑 216 项通过。菜单重开等待及后续快照缓存问题已修正。#1569 在原生画面证实拼音候选已经显示，仪器读取了旧无障碍树，#1570 刷新后完成实际文本断言。

## 解耦复查

通过。首页仅保存投屏偏好和发起原入口，`ScreenActivity` 在每次启动读取选项，系统授权与采集生命周期仍由既有入口和控制器负责。通知接续保留独立选项。本地键盘处理拼音和草稿，离线词表在后台读取。远端文本和退格复用既有 `desktop_text`、`desktop_key` 与当前租约和画面代际校验。Android core、生产 Windows 代码和协议无差异。词表源版本和重建命令见[维护指导](../../.agents/skills/linkos-feature-maintenance/references/reverse-desktop.md#横屏输入)。
