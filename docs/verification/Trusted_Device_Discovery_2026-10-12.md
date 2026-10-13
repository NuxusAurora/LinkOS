# 固定编号发现与自定义名称 · 第一阶段

实现 `7b915caa4f36c04c62e09801f4509359250b17a1`，基线 main `0263df5be3a3b11dc8d1aecf868a2718b6129f3c`，分支 `codex/trusted-device-discovery`。原工作区为 `C:/Users/jacky/.codex/worktrees/trusted-device-discovery/LinkOS`；2026-10-13产物与必要验收证据已迁移至 `D:/tool/LinkOS/.builds/trusted-device-discovery-20261012-preserved`，管理归档状态和恢复信息见[归档记录](Trusted_Device_Discovery_Archive_2026-10-13.md)。最终 FIFO #234 通过并清理后立即提交实现；#232/#233 失败历史保留。当轮未替换普通客户端或真实手机，不推送。

## 主线合入

FIFO #236 在资格 active/ready=true 后复查 main 分支、干净/无运行占用、候选与证据，并执行 `git -C D:/tool/LinkOS merge --ff-only d2eb920a8f970de695bd54eda378759d11914e4e`。main 从上述0263df5精确快进到该固定候选（实现7b915ca＋证据/RD文档d2eb920），核对目标工作树干净、18个受测输入LF归一摘要一致、Git结束后passed释放。回执现保存于 `D:/tool/LinkOS/.builds/trusted-device-discovery-20261012-preserved/main-merge.json`，原JSON中的路径保留当时环境。先前#235因申请命令未写完整SHA，未执行Git并按not-run释放，重新领#236；没有绕过FIFO。

#237 只保存这次合入与交接，运行源码/协议未变，复用#234第一阶段证据；不增加硬件、真机、部署或发行包结论。当时设计worktree/分支与产物/日志保留，自己的task-cache/profile已清理；2026-10-13按用户清理授权迁移必要文件并办理管理归档，详见上述归档记录。

## 行为与边界

固定编号沿用公钥 SPKI SHA256，名称不参与信任判断。手机恢复已绑定电脑时，通过 UDP53318 按原编号查找地址；回复只是路由候选，仍须通过原 TLS 公钥/SAN、挑战签名、ready 和持久化，才能显示连接并更新端点。新地址失败可按原规则尝试保存路径，身份或协议失败则停止。发现为空、异常或超时且没有已开启缓存路径时结束 busy，自动连接可继续下一轮；取消/暂停/关闭 Wi-Fi 会关闭查询。

电脑生产监听保持端口，接受连接时核对当前物理 LAN 地址，使用原 DPAPI 私钥生成当前地址 SAN；UDP 子网过滤也读取当前地址。测试实例仅 loopback、动态端口，额外 10.0.2.2 SAN 供 AVD 宿主别名使用。已连蓝牙不会被后台发现抢占。旧电脑不支持探测时，新手机保留旧地址回退；旧手机绑定认证协议不变。仅覆盖可达 LAN/热点，未增加互联网中继或蓝牙视频。

手机“连接→连接设置”修改本机名称，下次连接经已签名 auth 同步到电脑。手机已绑定电脑“详情→设备名称”修改本机显示名，重连保留；电脑“连接→连接设置→电脑名称”保存自身名称，用于后续绑定。既有绑定的电脑显示名由手机本地编辑，不自动用广播或电脑名称覆盖。名称仍限制 1–64 UTF-8 字节/无控制字符，独立于编号、密钥、权限与端点。

## 实际验证

| 层级 | #234 结果与范围 |
| --- | --- |
| 静态/构建 | TypeScript/Vite 已在 #232 前构建，前端源码至最终未变；#234 两 APK、Android lint、`cargo build --features tauri/custom-protocol` 成功。lint 0 errors / 21 warnings / 3 hints；既有弃用/unused 警告未扩大修复。EXE 是调试测试版，不是完整发行包 |
| 自动回归 | `npm --prefix windows test` 15/15；Rust 5 library + 73 binary 通过，4 手动宿主默认忽略；Kotlin core 84/84。共享探测/回复向量、错误 ID/nonce/字段/端口、名称非法写入、身份保持/当前地址选择、错误 pin 不降级、取消/暂停/Wi-Fi 关闭、无缓存地址的空/异常/超时和后续重试通过 |
| Android 平台 | 官方 `LinkOS_API36_B` / `emulator-5582`，AOSP Android16/API36。PairingKeyDeviceTest 1 + Rust 宿主 1 通过：真实 UDP/五位密码、Android Keystore/Room/原 pin TLS、已消费密码拒绝、错误编号与取消、Room 更名只改名称、旧 192.0.2.9 地址通过原编号发现到 10.0.2.2 后认证恢复、实际端点保存、原公钥/编号/显示名保持及撤销 |
| Android 界面/系统 | DeviceNameDeviceTest、PinnedTrustDeviceTest、TransportFailureDeviceTest、TrustMigrationDeviceTest 合计 7/7。空名称禁用保存，中文名称实际保存且原信任列表未变；认证/SAN/失败类别/迁移既有 6 项通过。已查看 `android-name-settings.png` 的实际设置页，输入、说明和保存按钮可见 |
| Windows 界面 | 原生隔离实例 #233 保存/重开名称通过；#234 空白名称提示且未写入、57 字节中文长名称保存/重开显示通过，保存前后 identity.dpapi 字节一致。1062×790 截图已检查。尝试拖边未改变窗口尺寸，窄窗不能算通过；手机可信设备详情更名 UI、真实 IME/大字/读屏/DPI 矩阵待测 |
| 第二阶段 | 新版本 Huawei 个人热点、实际 Wi-Fi 换网、真实蓝牙、OEM 后台、投屏恢复与显示矩阵均未测，统一 RD-045 及继承条目。AVD 宿主别名/ADB reverse 不能代表真实热点成功 |

## 命令与证据

先按项目 FIFO 取号；明确 worktree 与设备，隔离 `CARGO_TARGET_DIR`。标准命令为：

```powershell
rtk proxy npm.cmd --prefix windows run build
rtk proxy npm.cmd --prefix windows test
rtk proxy cargo test --manifest-path windows/src-tauri/Cargo.toml
rtk proxy cargo build --manifest-path windows/src-tauri/Cargo.toml --features tauri/custom-protocol
# 在 android 目录，使用项目 JAVA_HOME/GRADLE_USER_HOME：
rtk proxy ./gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process --console=plain
# 专用 AVD 已启动并且 sys.boot_completed=1 后：
rtk proxy powershell -NoProfile -File scripts/pairing-key-device-test.ps1 -Serial emulator-5582 -SkipBuild
rtk proxy adb -s emulator-5582 shell am instrument -w -r -e class dev.linkos.app.ui.DeviceNameDeviceTest,dev.linkos.app.pairing.PinnedTrustDeviceTest,dev.linkos.app.pairing.TransportFailureDeviceTest,dev.linkos.app.pairing.TrustMigrationDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
```

完整命令/回执/截图现保存于 `D:/tool/LinkOS/.builds/trusted-device-discovery-20261012-preserved`：`commands/check.ps1`、`android-234.log`、`regressions-234.log`、`bridge-234-recovered.log`、`instrumentation-ui-234.txt`、`desktop-name-error.png`、`desktop-name-wide.png`、`desktop-name-final-reopened.png`、`android-name-settings.png`、`artifacts-234.json`、`restored-app-data.json`、`cleanup-234.json`。宿主日志位于该稳定根的 `artifacts/pairing-key-device/emulator-5582/host.log`；core XML/HTML与app lint报告位于 `reports/android-core`、`reports/android-app`。原命令/JSON中的旧路径保持历史字节，重跑须使用可用工作区并调整输出路径。这些是本地证据，不提交生成产物、二维码、身份或私有备份。

18 个本轮源码/协议输入的原始与 LF 归一摘要见 [来源清单](Trusted_Device_Discovery_Source_2026-10-12.json)。冻结至清理字节不变，暂存内容归一后全部匹配。下列产物路径以现稳定保存目录 `D:/tool/LinkOS/.builds/trusted-device-discovery-20261012-preserved` 为根；原来源与新位置逐文件映射见该目录 `migration-plan.json`，复制后摘要记录见 `migration-verified.json`：

| 产物 | SHA256 |
| --- | --- |
| `outputs/android/LinkOS.apk` | `61bf93e9cc107f7fbf984efa776736ce48a1061e3b7b3d6fdd7bab0c1264cf1f` |
| `outputs/android/LinkOS-test.apk` | `b43fc9775590f272b59d9781c0c3761982d3059f1c4c08a4e9e5dfb58d53e9a4` |
| `outputs/windows/linkos.exe` | `ca2fad3d3589be2bfc803ebb9e9068c2033b05ee4b7d2dc22535fe54980ff83b` |

## 失败、恢复与清理

- #232：旧通用 JSON 解析器拒绝数值 port，Kotlin 83 项中的探测回复用例失败。清理释放后改为独立严格解析器，#233 Kotlin83/平台恢复通过。
- #233：名称 UI 测试把 Compose 说明子节点当编辑节点，ACTION_SET_TEXT 返回 false；树证明父层是可编辑 EditText。清理释放后改为每次重新定位 editable 祖先，#234 通过；同时补上无候选路由的 busy 退出及异常/超时后重试回归。
- #234 初次日志 Tee 路径随 Push-Location 变到 android 子目录，日志写入失败；改为绝对日志路径，原同源 Gradle任务已完成，复跑全部 up-to-date / BUILD SUCCESSFUL，XML证据84/84保留。期间测试进程与会话环境中断，首次桥设备不存在；未修改冻结源码，核对资格/端口后恢复专用 AVD/实例，最终桥和界面通过。恢复后的通用 python 指向 Store 别名，后续使用已验证的 Codex bundled Python 绝对路径。
- 每轮保存并恢复 B 原 databases/shared_prefs；最终 6 个原文件逐字节比对通过，私有备份只留忽略目录。自己 instrumentation、宿主、EXE、AVD、reverse、端口与两个测试 profile 已结束/清理，未手动重启或结束共享 ADB 服务；环境中断后首次查询由工具自动启动服务，所有设备操作显式限定模拟器，未操作物理手机。命令/产物/日志留存，task-cache 已删除并确认不存在。

## 解耦复核

**通过（限定本次变更和直接调用链，独立于功能测试结论）**。检查最终 diff、PairingController→TrustedDeviceResolver/transport/store、LinkRuntime 组合、Room rename、SessionService serve/serve_keys/stop、名称命令与 UI 调用。

发现适配只返回有界候选，不读取/写入信任或触发采集；core 无 Android/Compose/Tauri 网络/UI依赖，平台 resolver 可替换。原认证与 ready/持久化边界仍在 core/服务中；Room更名是单列 UPDATE，名称未增加权限。UDP取消通过实际 socket.close、deadline与finally清理；显式断连代数取消后不会打开迟到候选，空候选清 busy；Windows stop 等待查询/会话任务，接受新地址不重置旧会话。名称存储只由平台/服务拥有，UI仅编辑并调用命令/读取快照。共享向量、实际取消、原身份/名称保持与停止回归提供证据；真实物理网卡切换、OEM/防火墙及上述视觉保留项仍须第二阶段，不用测试通过代替该硬件结论。
