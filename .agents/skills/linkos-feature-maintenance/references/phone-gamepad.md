# 可选手机游戏手柄

2026-10-26用户授权：手机横屏模拟电脑游戏手柄，双摇杆/方向键/ABXY/肩键/扳机；两端都必须可选择不下载并可单独卸载。设计、职责与解耦约定见 `docs/plans/Phone_Gamepad.md`。主程序0.2.26/code29与独立组件1.0.0/code1已发布，真机待集中，不把组件文件存在当成游戏可用。

## 入口与归属

- 手机独立 `android/gamepad` → `dev.linkos.gamepad`：GamepadActivity拥有前台/焦点与控制租约，GamepadView拥有指针ID、完整快照/死区与多指组合，CoreLink只有固定Binder契约。不依赖`:app`或`:core`、不申请INTERNET、无障碍、悬浮或存储。
- 手机主程序 `modules/OptionalModuleActivity.kt`：固定下载源/大小/SHA、APK包名版本和同签验证、系统安装与卸载确认。`modules/ModuleBridgeService.kt`：签名权限、Binder token/death及前台owner，不能暴露身份/路径/任意系统操作。`core/ModuleTunnel.kt`只拥有有界、不透明、会话隔离的组件信封；LinkApplication仅组合，PairingClient仅协商。
- 电脑独立 `modules/gamepad`：唯一`vigem-client`依赖；严格完整快照、递增序号、实际提交后回执、500ms无输入终止和中立/销毁。stdin/stdout私有管道，组件不监听网络。驱动替换限该目录，不改主程序、手机UI和隧道。
- Windows主程序 `optional_modules.rs`拥有每会话管道/子进程/有界队列，`module_packages.rs`拥有固定签名下载、启动前复验和精确文件卸载。SessionService只接入已认证Wi-Fi；协商缺失的旧端/蓝牙/安卓互连不接入组件。UI `optional-modules.ts`只显示快照和安装/卸载/停止；API和Tauri复用同一个Hub。
- `protocol/optional-module-v1.json`是隧道/IPC/组件快照契约；`protocol/desktop-api-v1.json`登记GET `/v1/modules/gamepad`和POST `/v1/modules/gamepad/action`。调用`rtk proxy py -3 -B scripts/desktop-api.py --state-dir <隔离实例状态目录> --path /v1/modules/gamepad`；动作body仅`{"action":"install|uninstall|stop|setup"}`。

## 更新约束

1. 主APK不引用`:gamepad`，主EXE不链接虚拟手柄SDK，不往主安装包/自动更新载荷里塞组件；用户主动下载才访问组件源。正式载荷不存在时明确失败，不能伪装已安装。
2. 手机组件必须和主APK同签，安装/卸载仍由Android系统确认。两端卸载都先停止本轮控制，仅删除所属APK/组件文件，保护主程序、绑定、用户收件和共享第三方驱动。
3. 手机显式开始生成新的随机ID，仅可信Wi-Fi当前电脑。重连不恢复。前台退出/失焦/取消/解绑/Binder死亡结束租约；旧ID迟发包不能影响新控制。
4. 输入完整快照，最多一包未获组件实际提交回执；手机500ms无回执停止，电脑组件500ms无输入归零退出。管道有界、写超时终止；不把旧帧排成长队重放，不在网络reader等待驱动I/O。
5. Windows清单用现有更新公钥验证原始Minisign签名；固定版本HTTPS路径、长度/SHA都核验，启动前再次验证所属清单和EXE。拒绝任意路径/URL/参数；不为缺驱动放宽系统安全策略。
6. 首版使用ViGEmBus，由用户从官方渠道显式安装；已终止维护的状态必须保留于组件说明。共享驱动不随组件卸载自动移除，不在主程序增加SDK。签名载荷准备脚本`scripts/package-gamepad.ps1`不上传、不安装驱动。

## 验证与限制

先FIFO冻结候选，再运行Kotlin ModuleTunnelTest、Rust optional_modules/module_packages与组件快照/看门狗回归；主程序同源回归包括旧端TLS/撤销/文件和API，Android两APK/测试APK及lint、WindowsTS/Vite/EXE与独立组件构建。API36执行OptionalModuleDeviceTest、GamepadInputDeviceTest及真实TLS能力/缺组件故障隔离链路；实际预览安装页/横屏控制、停止/焦点/系统卸载，移除后主程序仍可启动。视觉、触控与构建分别报告。

正常/异常场景：默认未安装无网络/进程；错误源/签名/大小拒绝；缺驱动明确失败；多指摇杆+按钮、指针抬起/取消归零；500ms心跳与回执丢失；更换会话/旧ID拒绝；卸载活跃组件、删除占用失败可重试；核心聊天/文件不受组件失败影响。真实Wi-Fi延迟/触感、Windows游戏/XInput、实体厂商生命周期、实际驱动系统确认/共享卸载留唯一真机清单。准确证据与清理以本轮verification记录为准。

## 独立组件发布
发布主程序时仍不捆绑手柄。scripts/package-gamepad.ps1生成同主APK签名的android/<code>/LinkOS-Gamepad.apk及清单、Windows/<version>/独立EXE与原更新公钥Minisign签名。先本地验证，再构造publication.json（app_version、完整source_commit、first_stage_ticket）和覆盖全部固定载荷/工具的package-sha256.json。
服务器scripts/server/publish-gamepad.py只接受/home/ubuntu/linkos-gamepad-release-*，同aurora-release锁，必须先有对应app_version主发布。固定/opt/linkos-updates/modules/gamepad目录、严格清单/尺寸/完整SHA、不可重用组件版本；失败只回退latest，保留不可变暂存供明确恢复，不自动重试。Nginx只开放对应manifest/sig及固定APK/EXE文件，不开目录索引或任意路径。
对应主版本公告仍以docs/releases为唯一文案；publish-linkos-notes.py在同锁、匹配主版本与原公告页SHA下只追加新article，旧正文逐字节保持，公开字节不符回滚。辅助脚本不安装驱动、不改业务或原Android六字段清单。新增工具验证入口scripts/tests/gamepad-publication.test.py；准确发布状态以Release_0.2.25_2026-10-26记录为准。

0.2.25正式下载联测暴露冷启动缺CryptoProvider：reqwest0.13使用rustls-no-provider，不可假定Wi-Fi/其他测试已初始化。module_packages::download_client在构建Client前安装既有ring provider，尊重已安装provider且保留默认证书/主机名校验；cold_component_https_client用全新测试进程防止其他用例掩盖。0.2.26/code29已由#1155验证/#1158发布，需包内EXE在未建Wi-Fi会话时真实HTTPS下载/独立卸载通过，不能只凭签名夹具通过。组件1.0.0/code1已不可变发布，不重发或捆绑驱动。

0.2.26正式结果：新主程序冷启动真实下载/单独卸载已通过，组件仍原不可变1.0.0/code1。两端主包、差分、组件清单/签名/完整载荷与同版双平台公告均已公网核对；原始任务包/证据已清理，重建按源码配方。准确源码/票号/SHA/限制集中docs/verification/Release_0.2.26_2026-10-26.md，不把发布或虚拟设备提交当真实游戏手感通过。
