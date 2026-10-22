# 收件后打开 LinkOS（2026-10-22）

最终#799将固定`cd0864403a39cc4ea0b68044ba727fd24f98636a`从main1ef3147快进合入，实际main指针/干净状态/运行输入与已验3f2166f一致核对通过后立即释放。任务管理worktree已归档，附件为archived_worktree，磁盘目录与Git worktree登记均移除，Git历史/恢复快照保留；#800仅三文档收尾，不增加验收范围。

实现 `bffa558`，基线 `a67a15c`。Windows Explorer注册文案改为“发送到手机”；手机文件完成刷新后自动打开聊天/收到的文件。设置→同步与接收→“收到文件后打开 LinkOS”默认开启，独立于可信设备自动接收，关闭持久保存并移除本功能通知；关闭期间的旧收件不因重新开启而弹出。

## 验证

- FIFO #788：Android core144、双APK构建、lint通过；Windows原生Rust `shell_registration::tests` 1通过（临时HKCU注册根验证准确标签/空格中文路径/更新/精确删除，未改真实Explorer菜单）。API36六项五通过一失败，测试误选文字；#790同样五通过一失败，实际XML确认带名称的Switch子节点本身不可点击，须向上定位可点击父节点。两票均结束并关闭自有AVD后释放，产品代码未因测试定位问题修改。
- 最终FIFO #793：`gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --console=plain --no-daemon`成功，未变生产源码复用#788 core144/Rust1，后续Gradle core为UP-TO-DATE。API36 AOSP x86_64/Android16，LinkOS_API36、emulator-5580：ReceiveFileOpenDeviceTest与PhoneLayoutDeviceTest **OK (6 tests)**。覆盖Activity新建/复用、消息→设置后重新收件定位、开关UI及新适配器读取持久偏好、关闭/重开不重放旧收件、新收件只呈现一次、排除剪贴板/发送/失败，以及原草稿/文件分段重建和系统媒体选择器/离线入口回归。
- 实际浅色设置、深色1.3倍字体设置与收件分段截图已逐张预览，无裁切；字体1.0/night no已恢复。未执行TalkBack、真实OEM/小屏/横屏完整矩阵。
- 调试APK SHA256 `5c15731f637a4a068a2913893ae061abed57ad67707348dcc7ac93c54ff54d56`。按ReceivedFilePresentation/MainActivity/LinkApplication/ChatScreen/PhoneLayout/shell_registration次序拼接LF规范化字节的生产源码SHA256 `fdf4fdf7deafd69dc1daa75ffaa6833b1000e67aae38637866530888f869e7a9`。
- 复用D:/tool/LinkOS/.tools的JDK21、Gradle下载/daemon缓存及Cargo/Rust工具链；APK、Gradle项目输出、Cargo target与截图均在独立worktree。未安装新依赖。Python别名不可用后使用py -3；Get-FileHash不可用后用标准库hashlib。

## 解耦与限制

同步main补记：#796取得合入资格后发现main前进至c244b0e，未执行并释放not-run。在设计分支merge --no-commit --no-ff main，逐项保留交接/运行/清单双方新增；本任务RD-086与主线RD-087独立。#798集成复验通过：364个Android/Windows/protocol输入与已验3f2166f保持，原始图标按二进制、其余LF规范化核对（初次对图标误作文本规范化的断言已纠正）；运行脚本test-audio-driver.ps1通过8分类、缺失/查询异常退出码、NSIS编译及静默/已装/未知分支，未安装驱动/打开网页；脚本伴随QUERY usage输出但自身全部断言与退出0通过。无受影响Android/Rust运行输入，复用#793/#788，不宣称重跑设备。集成提交6b438a4；随后main1ef3147仅两份音频收尾文档，保留最新音频结论与本任务段落，静态核对，无需重复业务测试。

限定解耦检查通过：core传输/协议/存储不依赖UI；LinkRuntime只组合刷新与呈现。ReceivedFilePresentation拥有偏好、进程内完成ID去重、通知及系统Activity适配；MainActivity一次消费receivedFiles请求，ChatScreen消费可保存序号且保留草稿。PhonePreferences是只读快照，设置只调用明确命令。关闭、失败和剪贴板同步不改变文件传输、信任或权限；无新增后台作业/订阅，通知固定ID替换且打开/关闭时清除。

自动拉起受Android后台规则约束：仅未锁屏且有前台owner或已获悬浮权限时尝试；普通可点击通知回退，不唤醒/解锁屏幕、不自动执行收件。通知被禁用时可能无回退。[Android官方后台启动约束](https://developer.android.com/guide/components/activities/secure-bal)。真实Explorer→可信网络→MediaStore完成→后台拉起完整链路、锁屏/OEM及通知权限矩阵未验证，登记RD-086；测试直接调用原生呈现适配器及导航，不冒充真实网络收件。

设计使用ios-hig-design及accessibility参考：复用语义字号/主题颜色、56dp设置行与原生Switch无障碍名称；avoid-ai-design按现有组件局部检查，无新增装饰、引导、动效或布局重构。未修改卡片、胶囊或进度，无WidgetKit/ActivityKit新增适用面。

本轮不安装日常双端、不发布、不推送。已核对无任务运行进程、无跟踪文件/重解析点，删除本worktree的.builds/receive-file-open、android/app/build、android/core/build、android/.gradle、android/.kotlin，五路径均确认不存在，首次8610文件/3565079779逻辑字节，集成复验另3文件/44174字节也已删除；未测量物理净释放量。原始APK、Cargo/Gradle项目缓存、截图及报告不再可用，共享工具/下载缓存保持；后续集中测试从保存源码重建。
