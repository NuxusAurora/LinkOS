# 电脑本机 API 第一阶段验证

用户2026-10-12要求电脑LinkOS提供API，并明确不用Computer Use；继续Wi-Fi/热点无感恢复与单设备目标。实现`13c860c95c8ca535316497905af26f69d519ff1d`位于`codex/desktop-local-api`，worktree `C:/Users/jacky/.codex/worktrees/desktop-local-api/LinkOS`，基线main `7b28a5fddab1c44588436b9f4d1c2d758cdcaa4b`。本记录先覆盖API第一阶段，尚未部署普通客户端或完成Huawei切网；真实网络结果另记，不能由模拟器通过推定热点通过。

API复用现有SessionService/Chat：GET状态与最近200条聊天、PUT Wi-Fi/蓝牙通道、POST停止/可信设备消息。127.0.0.1动态端口、每进程256位随机令牌、当前用户DPAPI清单；严格Host/Bearer，拒绝Origin/重复字段/长度歧义/过限，不提供配对、撤销、权限、任意执行或采集。手机协议及Android生产代码未改。源码、契约、调用和维护入口集中[专用指导](../../.agents/skills/linkos-feature-maintenance/references/desktop-local-api.md)。

## 来源、环境与命令

同源被测工作树摘要`182ec6692068bd1c7fd9cfd51b70f81861b0f65903dbd89f6b476502195bcfd1`，266个Windows/Android/protocol/scripts输入，逐文件SHA256再汇总，LF归一；`source-before.json`与`source-after.json`一致。未把票据HEAD当成未提交实现摘要。

证据根`.builds/desktop-local-api-20261012`，独立cargo-target；临时task-cache测试结束已清理。portable Cargo/Rust来自main `.tools`，JDK21.0.12.1+1及Gradle共享依赖，npm11.16/node24.18。API36 B为官方Android16 AOSP x86_64，AVD `LinkOS_API36_B`/`emulator-5582`，Emulator37.1.11，D盘专用AVD。全部设备命令显式B，没有操作实体手机。

辅助命令保存在证据根`commands/check.ps1`、`run.py`、`bridge.py`、`exe-smoke.py`、`source.py`；不提交含临时端口/私有二维码或身份的输出。实际入口：

```powershell
rtk proxy python -B .builds/desktop-local-api-20261012/commands/run.py test
rtk proxy python -B .builds/desktop-local-api-20261012/commands/run.py android
rtk proxy python -B .builds/desktop-local-api-20261012/commands/bridge.py 250
rtk proxy python -B .builds/desktop-local-api-20261012/commands/run.py release
rtk proxy python -B .builds/desktop-local-api-20261012/commands/exe-smoke.py 250
```

test调用Python客户端测试、npm test、cargo test；android执行`:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process`。release调用`dev.ps1 -Task windows-build -BuildOnly`，显式独立CARGO_TARGET_DIR及原已验证签名phone-package，包含原生桥/DLL、Tauri前端及custom-protocol发行EXE。`-BuildOnly`未替换或启动普通电脑程序。

## 结果与失败历史

| FIFO/范围 | 实际结果 |
| --- | --- |
| #248编译准备 | npm ci/build及cargo check --tests通过；发现ring旧比较函数deprecated后，在测试/AVD启动前not-run释放并换稳定HMAC验证，未将此编译当成最终行为测试 |
| #249自动回归 | Python客户端2、前端15、Rust library5+binary77通过，5个手动宿主ignored；Android core84无失败、双APK及lint通过，lint0 errors/21 warnings。当前API新增4个Rust测试包含真实TCP拒绝/取消、DPAPI、令牌多实例/重启、真实隔离服务通道与身份保持 |
| #249平台宿主尝试 | 辅助脚本错用LINKOS_BRIDGE_ROOT，而既有bridge_root读取LINKOS_BRIDGE_OUTPUT；宿主写到默认artifacts路径，辅助就绪检查失败，尚未启动instrument。宿主120秒超时并自清理，票如实failed释放；原B信任偏好恢复，host/B/端口已结束。不是手机认证失败 |
| #250同源平台重试 | 改正辅助env，运行已编译宿主测试EXE，避免与release构建的Cargo锁冲突。DesktopApiDeviceTest专用Room与Keystore真实TLS首次绑定，HTTP GET状态看到1个已认证Wi-Fi设备且无public_key；手机phone-api送达，HTTP POST api-reply被手机收到并由宿主看到送达回执。instrument1+host1退出0，原B信任偏好逐字节恢复，API清单删除 |
| #250发行构建 | 初次WIL下载网络失败。复制本机同版本包后独立校验固定SHA256 `b3e3ac9077c4f5f96bd8f90785bcae47bac6ba9688d896cd04422c8972ec5b2b`，原构建脚本再次校验；不改版本/锁文件。原生三组件/TS/Vite/Tauri release通过，Rust4个既有unused警告 |
| #250真实发行EXE | `--test-instance api-check-20261012`启动，实际main组合发布可调用API。关闭/恢复Wi-Fi、全停、隔离蓝牙与离线聊天409、重启令牌轮换、身份编号及identity.dpapi原字节保持通过。使用runtime精确PID/started_unix_ms合作退出，两轮exit0，runtime stopped/清单删除/原端口关闭；生产身份/信任文件摘要未变 |

客户端测试验证非loopback清单在解密/网络前拒绝、重定向不转发凭据。Rust拒绝测试覆盖错误token、Origin、Host、重复HTTP/JSON字段、未知字段、无效长度、chunked、过大body、HTTP版本/绝对路径/query、跨实例/旧令牌；错误请求不会调用后端。部分界限由解析器测试与代码检查验证，未把模拟器说成真实蓝牙或恶意网络全矩阵。

前期有一次只读PowerShell查询外层变量转义错误、Get-FileHash在该shell不可用；改用单引号完整命令及Python hashlib核对。未改变应用状态；不将失败输出包装为成功哈希检查。

## 产物SHA256

发行文件在证据根`cargo-target/release`，APK仅为B测试构建，未覆盖真手机：

| 文件 | SHA256 |
| --- | --- |
| linkos.exe | fe66c42f86b7af4337522e0c3c4be2caddbaf7b326d6b98ad2ee03da412f5b23 |
| linkos-media-bridge.exe | e5c8987a4edbee858ac9ff28ec48b027c9645e2b827a75a9560407fe51fdc7db |
| LinkOSCameraSource.dll | b941596a3bb7f174c60a703c26d662e9b634a5cb7233224e038b7b98918d7762 |
| app-debug.apk | 1d12f9bfa86a40d0a8986331dbe9abb40c1f1882b7f067e00a13671f079246c2 |
| app-debug-androidTest.apk | 856828c4de24f1d2f32172d7cfa2d2e6ec87ea60f62b633cb40acec9026bf77c |

## 限定解耦复查及清理

结论：**通过，本次diff和直接调用链范围**。HTTP层只管理解析/监听/令牌/有界子请求，以注入handler调用desktop_control；后者单向调用原SessionService/Chat，没有第二份连接/信任状态。Tauri五个通道命令同样调用共享适配，现有媒体/外设/文件调用只改变Sessions的共享所有权类型。DPAPI提取保留原加密格式，身份和API共同依赖无应用状态的下层函数；atomic_write只复用存储工具，不访问TrustStore。API启动失败不阻断原服务；退出先API取消/JoinSet回收、再updater/会话清理，drop也发取消。代码审查未发现本轮需修复的行为或安全问题；独立于功能通过作此结论。

证据为最终diff/新文件/直接调用方、4个API socket/共享服务测试、原TLS/双通道/隔离生命周期回归、真实API36消息和发行EXE两轮合作退出。未引入UI依赖到HTTP/系统适配、未向测试复制生产信任或私钥。取消中途的既有后端偏好写入仍采用原服务行为；HTTP不自动重试修改请求。

#250 passed前实际确认自身host/发行测试EXE/B AVD及5582/5583已结束，无ADB reverse；专用Room/Keystore由instrument finally删除，原B数据库/偏好逐字节核对恢复。自己的api-check profile和task-cache在验证绝对路径及非重解析点后移除，确认不存在；命令/日志/构建产物/必要私有备份保留证据根。普通应用及其他worktree未操作。

UI未新增/修改，未作本轮视觉/动效验收。实体蓝牙、OEM前后台、Wi-Fi/热点切换、真实消息/小文件及旧显示矩阵仍按唯一[真机清单](Real_Device_Pending.md)后续验证；本地API通过不能消除RD-045网络待测或RD-043历史热点失败。
