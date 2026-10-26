# 可选手机手柄：实现与验证

后续正式交付：0.2.26/code29与两端可选组件1.0.0/code1已发布，首次真实下载缺TLS provider已修复并经冷启动实际HTTPS下载/卸载验证；准确发布/六SHA/清理见[最终发布记录](Release_0.2.26_2026-10-26.md)。下方开发阶段“未发布”为当时状态，实体游戏仍RD-104待集中。

状态：实现1f0f86a、真机登记8cfbf47已提交；最新main0372804合并工作树的第一阶段#1147复验通过，集成c6f2bcf、最终候选d6e61cb已由#1149快进main；真实手机/游戏端到端仍待集中验收。没有发布组件载荷、安装日常或推送。

## 授权、来源与边界
- 用户选择手机横屏作为电脑游戏手柄，双摇杆、方向键、ABXY、肩键/模拟扳机；两端均可不下载、独立卸载。
- 工作区 C:/Users/jacky/.codex/worktrees/phone-gamepad/LinkOS，分支codex/phone-gamepad，原基线65dd0c8f9b24282303bfc69c59eab575bce10983。测试工作树包含待提交merge的4a93d22b8d2082990a326f4b87e061fe99064e59；main随后前进至9731692，须同步并复验交集。
- 约定与维护入口：docs/plans/Phone_Gamepad.md、.agents/skills/linkos-feature-maintenance/references/phone-gamepad.md。主程序只提供安装/签名桥/不透明隧道；独立APK与EXE拥有手柄UI、快照、驱动和虚拟设备。
- 自有缓存D:/tool/LinkOS/.builds/phone-gamepad-20261026；本worktree Android输出，Rust target独占缓存。仅复用共享工具/Gradle依赖；.tools与windows/node_modules是junction。

## 第一阶段有效证据
Windows 11主机；官方LinkOS_API36、Android16/API36 x86_64，显式emulator-5580，只读headless、swiftshader、无快照。每轮FIFO冻结并核对逐文件SHA；票据旧HEAD不代表未提交源码。

| 票号 | 实际结果与复用范围 |
| --- | --- |
| #1137 | core184项0失败；主/组件APK与测试APK构建、两模块lint0 errors；Node38项、TS/Vite通过。后因外部5586占用中断后续Rust，票为interrupted。 |
| #1140 | Rust库10通过；主回归261通过、25忽略、1个未改动相册时序断言失败；新模块向量、真实TLS协商/缺组件/旧端聊天隔离、API和卸载测试通过。独立手柄3项与release、完整Windows custom-protocol EXE通过。API36组件5项、主桥1项及卸载后主桥1项通过。发现ABXY命中区重叠和打包脚本问题，failed释放后修复。 |
| #1142 | 几何修正后的组件6项、主桥1项及卸载后主桥1项通过；Android两APK/测试APK/lint完成。签名包生成、实际验签/拒改/安装/真实ViGEm设备ready和输入提交ACK/停止/独立卸载测试1项通过（SIGNED_MODULE_DEVICE_READY）。原相册失败测试未改源码，单独复核通过。隔离原生EXE/API拒绝非法动作/未知字段、stop/uninstall、未安装状态及设置页实际预览通过。因深色状态栏低对比而failed释放后修复。 |
| #1145 | 仅OptionalModuleActivity新增enableEdgeToEdge；Android构建/lint通过，API36实际浅/深管理页、安全区与系统栏可读。测试APK漏装首次ClassNotFound，重新安装当轮主/测试APK后主桥1项通过；没有修改测试源码掩盖结果。其余运行源与#1142逐文件一致，复用对应有效结果；本票passed。 |

完整Rust套件曾有一次相册失败，不声称整次零失败；该文件与main逐字节相同，独立复测通过，无本轮相册源码改动。25项显式环境/设备测试未默认运行；其中本轮签名组件专项已显式运行，不能把其余忽略项算通过。

外部5586属于“制作双侧敲击键盘 APK”聊天，用户明确选择等待。block3期间未操作其AVD；聊天结束后核实15816/33560与5586不可达，按原owner解除。#1145启动时系统UI短暂ANR，等待恢复后完成截图；不将系统对话框当产品预览。

## 摘要、复查与清理
- 最后40个受影响非Markdown文件聚合SHA256（排序JSON键、紧凑序列化）：e85d6518b4662d7f0c22d2e9af07c24068bc788a38e256a081c01e19dd6fb039。#1142前序为5b53846e773cbb53a374c5c6d29fe2640f4c9df73faf3f0a49b86694deb4c5a9，差异仅管理页系统栏。
- #1145主APK SHA256 34e44b347059ca46c3512802eff8f33ad8c5238c4730c8f04bec38fc33d85473；组件APK 9ef0c69de83151eb4629aa872ea09eaf58418ebc1e443e6ada3b462237872f88。
- Windows主EXE 3aecafaa553bb97a3ca59f9e545e51a294727e8bde7122cda67a88536959ec20；组件EXE 2c53d36a84f15c203ac8481fd1ff730097a5083f51f5b612122bb599c4d42ee3。Windows签名清单346e8d50253448f0cf2d0d3b5344e04fd346438fb5df634447775d7ee0d5b6f0。
- 限定解耦复查通过：主APK DEX不含dev/linkos/gamepad，app无gamepad工程依赖；主Cargo无vigem-client，独立manifest/lock拥有SDK；UI只显示快照/操作，API与UI共用Hub；适配器不依赖UI，独立组件无网络监听；签名Binder/token死亡、可信会话guard、随机控制ID与有界队列隔离资源。卸载先停止、仅所属文件，不动绑定/收件/共享驱动。功能证据与结构复查分别成立。
- ios-hig-design实际用于横屏安全区、明确开始/停止、48dp操作与状态层级；avoid-ai-design用于沿用既有设置行/短状态、避免额外说明卡。未修改设备卡/胶囊/小球。
- #1142自有EXE26360按带pid/启动时刻stop-request正常退出；各轮自有AVD已emu kill并核实5580 not found；构建/仪器/组件子进程结束后释放票。其他日常实例与外部设备保持。
- 合入和清理已完成，见末节；原始资料已删除，不再可用。

## 第二阶段与发布限制
真实手机多指触感、厂商前台/失焦/后台与网络行为、手机到Windows完整会话游戏控制、XInput游戏兼容性/时延、系统驱动安装确认待用户集中真机测试。当前Windows已有ViGEmBus让组件可实际创建虚拟设备，但不代表游戏端到端验收。
ViGEmBus已停止维护；只提供官方设置入口，不静默安装、不更改系统安全策略、不随组件卸载共享驱动。独立载荷尚未发布，下载入口只能如实显示不可用，不能宣称现网可下载。


## 最新主线集成复验
实际合并目标0372804dd750527ec1b5bb1412c1ffb7841fd1f2包含9731692手机ADB页及其文档收尾。逐项解决manifest、MainActivity、PhoneAction/设置行与交接/唯一清单冲突，保留手柄与ADB两个入口、RD-103和RD-104，未整批选ours/theirs。
#1147：Android主/手柄/两测试APK、lint通过；API36手柄6、ADB3+主页导航1+主桥1共5、卸载后主桥1均通过。真实设置双入口、已安装可选管理页、ADB实际10.0.2.16/IP刷新页预览可读。Windows/协议/驱动源未变，复用匹配的既有证据；限定解耦复查仍通过。
44个受影响非Markdown输入聚合SHA256 fcfc706610e5f480f3963881562390f09b2d409b13063279995b5817058a7a5f；结束逐文件无变化。最终主APK SHA256 df9f999aade386db82575bc7f41e3a59d0ca6cf1b924c8985d0c5cddb378050b，独立组件摘要保持前表。自有AVD30096及构建/仪器结束，5580不可达后passed释放；普通日常EXE位于用户安装目录、未替换或停止。RD-104继续待用户集中真机测试。


## 合入与空间收尾
#1148申请未写完整候选绑定，未执行Git更新即not-run释放，重新登记#1149；#1149将main从0372804dd750527ec1b5bb1412c1ffb7841fd1f2以ff-only快进至d6e61cbacc267f6d8890659d62e886eb662c0823，检查工作区干净。44份实际输入除27份LF/CRLF差异外全部逐字节一致，统一换行后无内容差异；未扩大运行验收范围，RD-104保持待集中。
main锁释放后删除本任务缓存D:/tool/LinkOS/.builds/phone-gamepad-20261026、worktree内Android .gradle/.kotlin/三模块build、Windows dist/gen及唯一隔离profile gamepad-20261026：共14,487文件、7,888,443,679逻辑字节，精确目录已核不存在。仅解除自有.tools与windows/node_modules两个junction，共享目标与用户日常数据/驱动保持；原始日志/截图/XML/报告/签名包/构建中间物已不可用，复验按源码配方重建。首次清理预检将Codex cua_node携带工作区参数误认为构建依赖，未删除即退出；核实为工具运行时后排除，未停止其他进程。
自有workbook活动条目已移除。管理归档工具返回“The task's primary checkout cannot be removed.”，因此保留干净源码worktree C:/Users/jacky/.codex/worktrees/phone-gamepad/LinkOS及其已合入分支，不绕过保护强制删除。未发布、未代装日常、未推送；本轮1150只更新限定文档，不新增业务测试证据。
