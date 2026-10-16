# 最新 main 双端构建、部署与集中验收（2026-10-16）

## 已完成

用户授权构建最新 main 完整双端版本，冒烟后保留原绑定和配置更新两端，再集中真机验收。运行源码基线 `1a344138b349835dc5a55ab70c0e8dfd638d08d5`；本轮未修改业务源码。持久证据、命令、产物与私有备份位于 `D:/tool/LinkOS/.builds/main-dual-deploy-20261016`，不提交生产身份、偏好或内容。

- FIFO #390 第一阶段通过。`scripts/build-phone-update.ps1` 使用已验证 feature-isolation APK 作签名参考，独立 Cargo 输出；Android APK/lint、TypeScript/Vite、Rust release、原生 helper/DLL、内嵌同源 APK/官方 ADB 完整组合成功。`source-build.json` 的320项运行/测试输入按LF归一前后一致；完整摘要见 `artifacts.json`。
- `:core:test` 98、npm15、Rust release lib5/bin107通过（11个手动宿主默认忽略）；官方 API36 B `emulator-5582` headless/read-only 的导航/布局/设备名/证书/迁移/窗口几何24项通过。使用本轮测试二进制与 APK 的 `DesktopApiDeviceTest` 实际 TLS、双向消息、HTTP API 回执与唯一可信记录通过；release EXE `--test-instance lane-b` 就绪及真实认证 API GET status通过，合作停止并清除reverse。
- 首次 Android测试构建遗漏ANDROID_HOME失败；只补命令环境后通过。首次24项冒烟因未准备运行时/悬浮权限及未预热，2项失败；按PermissionSetup等价预备测试权限、启动后，同组24项通过，保留两份日志。Python3.11不支持测试启动器的Path.is_junction，改用现有捆绑Python3.12，未改工具源码。PowerShell原生stderr以NativeCommandError包装的编译进度不当作失败，实际进程exit0。
- #390隔离EXE、TLS宿主和AVD均结束；AVD launcher随后退出，开始真机前已核对无模拟器/测试实例进程，reverse为空。

## 日常双端更新与局部真机结果

FIFO #391：Huawei PLA-AL10/API31/user0，同签名 `install --user 0 -r`，安装与MainActivity启动成功。原firstInstallTime、ceDataInode、Room DB/WAL/SHM及shared_prefs在启动前保持；启动后原电脑ID/公钥/名称逐字段相同，可信电脑仍1条。旧APK、私有数据库/偏好tar与安装前后回执已保存。

电脑固定 `D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release` 三文件先备份核摘要，再替换本轮EXE/helper/DLL；当时无普通LinkOS进程。普通新版 PID49644 从正常用户TEMP启动并响应API；原DPAPI、手机公钥/权限与所有原有配置文件保持，准确回执 `desktop-deployed.json`。版本仍0.1.1/code2，是同签名同版内容更新，未改版本号。

手机初始系统Wi-Fi关闭；用户明确开启并确认同网后，手机10.234.173.191/16与电脑10.234.247.50/16，原绑定自动恢复Wi-Fi认证，无重绑、无USB reverse。电脑API发专用文本且回执delivered；ADB操作实际手机聊天界面发送 `391-phone-reply`，电脑收到，见 `twoway-message-result.json`。

ADB通过实际系统文件选择器选择专用 `LinkOS-main-391-test.txt`，3067字节经Wi-Fi到电脑Documents/LinkOS/Received，同源SHA256完全一致，见 `file-result.json`。原始fixture在证据根、真实收件文件保留；手机临时fixture/XML已删除。未修改用户文件。手机被其他应用占用时输入保护拒绝操作；征得用户留出操作窗口后继续。选择器搜索控件实际为AutoCompleteTextView，按实际树定位后成功，不改产品代码。

上述通过只覆盖RD-044原安装/数据/原认证、RD-045/046前台Wi-Fi双向消息及RD-049聊天/文件选择发送子范围。完整清单未通过，#391以interrupted关闭以便补建缺失电脑API，普通新版两端留用。不是连接故障或产品失败，不把整票写为集中验收通过。

## 下一步与限制

按AGENTS电脑API维护规则，在独立worktree补齐继续验收所需的文件发送/收件定位、外设请求与状态、投屏状态等接口，复用原业务服务与授权，不增加手机能力；先第一阶段与解耦复查、提交/排队合入，再更新电脑及继续第二阶段。

RD-036/037/038/041/042/043/044/045/046/048/049以及历史未完成子项按唯一清单继续。电脑→手机文件、原生Explorer/图片剪贴板、照片不写图库、胶囊/真实触控/字体、投屏系统确认/长时/换网、通知访问/真实应用动作/系统横幅、蓝牙与OEM异常均未由本轮验证。RD-047按用户此前确认保持关闭，不因历史失败重开。

无新增解耦结论：本轮只部署既有实现，未修改协议、业务或UI。必要产物/旧版回滚组合/私有备份保留；构建中间缓存暂留供补接口复用，后续收尾按依赖清理。不推送。
