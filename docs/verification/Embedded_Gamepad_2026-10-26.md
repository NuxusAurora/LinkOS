# LinkOS 内嵌可选手柄（2026-10-26）

当前已随0.2.27/code30及内嵌模块1.1.0/code2正式发布，实际官网下载/主程序内打开/独立卸载通过，准确状态集中[发布记录](Release_0.2.27_2026-10-26.md)。下文“未发布”为开发时历史状态。

## 完成与范围
用户要求在LinkOS内使用手柄，继续可选下载/单独卸载。基线 main ad92d50dce761da3de6d698a9e0d1f77b5c7a98c，复用设计分支codex/phone-gamepad。手机改为LinkOS同任务非导出横屏宿主和私有签名代码载荷，不使用系统安装器、不注册第二App入口；旧独立App有显式系统卸载入口。Windows原内置管理+后台helper无需变动，原虚拟设备和隧道协议保持兼容。

下载独立android-embedded源，严格Minisign ED与global签名、固定公钥/host_api/URL/大小/SHA；私有noBackup文件原子启用，使用完整复验后的DEX字节内存加载。卸载先停宿主/租约，取消在途下载的旧generation，再删模块目录；核心身份/绑定/收件与共享驱动不动。新载荷1.1.0/code2无launcher/Activity；主包不编入触控、映射或载荷。

实现提交：9fd6ff4681a73e22fefd28a43953db6de8540809。真机新增内嵌范围统一RD-104，旧独立App发布记录不自动继承为内嵌结果。

## 第一阶段
- #1160：core184、ModuleSignatureTest3、Android主APK/模块及模块测试APK构建、lint0错误；发布器7/既有路由5及新旧限定路由7检查通过。API36 GamepadInputDeviceTest/InputWindowDeviceTest共5项（多指、短按、抬起/取消、几何、死区、超时）；真实签名模块加载/错误源/篡改/同任务横屏/移除及原桥共5项通过。未把编译或代码签名当真实游戏成功。
- #1161：生产输入与#1160一致，只补测试并删除不再适用的独立App桥仪器用例；主/模块测试APK增量构建，API36定向6项通过，实际后台pause解绑、租约清理、返回销毁与同任务页面已断言。实际预览横屏手柄和设置→可选组件页面；第一张自动settings截图截到过渡首页，没有用它充当设置验收，之后正常UI导航截图/XML核对通过。未发布固定新源返回404，客户端显示真实失败且可重试，无伪安装。
- #1162：复查发现并发下载可能在卸载后完成，增加generation取消保护及回归。最终主APK/测试APK、签名单测3及lint0错误通过；API36 EmbeddedModuleDeviceTest与OptionalModuleDeviceTest共7项通过。组件与输入映射未变，复用#1160核心/输入与#1161界面结果；未重复不受影响的Windows构建。
- 环境：官方LinkOS_API36，Android16/API36 AOSP x86_64，emulator-5580；每次read-only/headless/no-snapshot-load/save，不改变AVD持久用户数据，不操作真手机。三个票的模拟器及Gradle均已结束，无reverse/桌面测试实例。
- 最终643项非Markdown实际输入（LF规范化映射再canonical JSON SHA256）：c6711f22c5b6f5c43fe7a5245e40bc6e16a3353ad661b8faa52595bd3ea05a36。实现提交后只增文档时该输入可复用。

## 产物摘要（开发验证，不是已发布版本）
- android/app/build/outputs/apk/debug/app-debug.apk：41355769 bytes，SHA256 e5fe8ef298fc5147f0e296103a4dfee4ba2ec9665babd8a26eedc15af3d6ffc0。
- android/gamepad/build/outputs/apk/debug/gamepad-debug.apk：2492764 bytes，SHA256 46bb1a1881ccba99e0294616e3f6787fe599fced71187136ebb7206bf6294670。
- android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk：4120273 bytes，SHA256 f1599b17ba57877f33db192167223223ef065786f2dceabee287b50668e240e6。

## 解耦与代码复查
限定范围通过：宿主/下载只处理固定模块契约和生命周期，GamepadView/InputWindow/CoreLink仍只在载荷，app不依赖:gamepad；Android平台View与固定Binder是必要边界，没有反向app/core依赖。主APK的条目和DEX均无模块载荷/手柄实现类，运行时主ClassLoader不能解析GamepadView。生产入口不接受自定义URL/路径/类名；测试签名夹具仅在仪器APK。Windows主程序仍不链接虚拟手柄SDK，本次无修改。载荷同UID属于职责边界，并非代码安全沙箱，只加载官方签名代码。
按requesting-code-review执行主代理复查，未委派；没有剩余已知阻断问题。采用ios-hig-design/avoid-ai-design的既有设计系统小范围原则：PhoneHeader/PhoneTheme、48dp按钮、安全区、单一主动作和短错误，未加新卡片/装饰或实现说明。技术、界面和实体结果分别记录。

## 后续与限制
本次为开发实现，未增加主程序版本或发布服务器、未覆盖日常安装、未推送Git。公网仍使用此前0.2.26/旧独立手柄源；新源在正式发布前不可下载。后续发布需递增主版本/Android code、生成同版本双平台公告，先发主包，再以package-gamepad.ps1 -Platform android-embedded发布新独立载荷及签名；不能重发不可变Windows1.0.0或覆盖旧android源。
真实手机/游戏/XInput、Wi-Fi延迟/触感、多指与厂商后台及实体安装/移除保持RD-104待用户集中真机测试。维护与复跑见phone-gamepad.md；构建测试APK传-PgamepadTestAssets=<独立test-assets>，夹具绝不能放入主assets。原始产物与证据在完成收尾时按默认偏好清理，实际清理结果追加于本记录。

## 合入与清理
#1163已将固定3e56ada332f266e0f36199cb03155425a5f9e91b从ad92d50快进main，主线643项规范化非Markdown输入与最终#1162摘要一致，主线干净，Git操作结束后立即释放票；未在main重新运行产品。#1164只维护本节和交接。
本任务D:/tool/LinkOS/.builds/embedded-gamepad-20261026、设计worktree内android/.gradle、android/.kotlin及app/core/gamepad/build均已删除并逐路径确认不存在；签名夹具/包、截图/XML/日志、测试报告与中间件不再可用，重跑从源码配方生成。删除前核对精确绝对路径、无跟踪内容/重解析点/活动构建，保留共享依赖。清理脚本已删生成物，但旧PowerShell移除junction时异常中止了大小汇总输出；核实后用.NET仅删除两个已验证junction入口，共享D:/tool/LinkOS/.tools和windows/node_modules保持。未取得可靠的文件总数/逻辑字节汇总，不宣称准确释放量。
管理归档返回“The task's primary checkout cannot be removed.”，遵守保护保留小型干净源码，不强制移除；Git/磁盘仍有本worktree登记。自有工作登记已移除，原其他条目保留；无活动测试票。实体仍RD-104，未发布服务器、未代装日常或推送Git。
