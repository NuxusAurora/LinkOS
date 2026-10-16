# Wi-Fi 虚拟地址修复 · 2026-10-01

用户报告Wi-Fi“设备暂不可达”，蓝牙可用。只读诊断：普通电脑PID9552监听172.24.144.1:53317（Hyper-V Default Switch），物理WLAN地址192.168.43.93。原session::addresses收集非link-local IPv4后字符串排序，默认设置取首项，造成虚拟地址优先。

基线main75b74ec0c69b9ea309e8d6b788cb879269edea89；独立worktree C:/Users/jacky/.codex/worktrees/wifi-physical-address/LinkOS，分支codex/wifi-physical-address；实现1786c1ff28c247596511ad4979c4537353f99379。

修复依据Windows [MIB_IF_ROW2官方契约](https://learn.microsoft.com/en-us/windows/win32/api/netioapi/ns-netioapi-mib_if_row2)：GetIfEntry2读取HardwareInterface位0、OperStatus、Type，仅允许Up的物理以太网/Wi-Fi。if-addrs提供当前IPv4接口索引。API失败排除未知接口，无虚拟地址回退。不按IP段或名字猜测；多物理网卡按数值排序，设置仍允许选有效候选。

## 第一阶段证据

共享FIFO #119，owner wifi-physical-code-20261001，2026-10-01T14:10:00Z取得资格、14:16:21Z清理释放passed。Windows本机自动回归；无需Android源码/模拟器操作，不声称Android虚拟机通过。

- `npm.cmd run build`：TypeScript/Vite成功。首次嵌套PowerShell环境变量被外层展开导致cargo未启动；随后以单引号传递脚本正确设置便携环境，未变更测试源码。
- `cargo test --manifest-path windows/src-tauri/Cargo.toml`，独立target D:/tool/LinkOS/.builds/wifi-physical-address/cargo-target：40 passed，0 failed，4 ignored（原手动Android桥接）；原COMPANY_ID死代码警告1条。包含新增3项过滤、1项设置回退以及原TLS/双通道/绑定/传输回归。
- 同源诊断：隔离probe通过path直接导入已测试lan_addresses.rs，依赖if-addrs0.13和同Cargo Windows features；`cargo run --offline --manifest-path D:/tool/LinkOS/.builds/wifi-physical-address/probe/Cargo.toml`输出`LAN_CANDIDATES=["192.168.43.93"]`，退出0。真实Windows API结果排除Hyper-V地址；不创建监听或发送网络请求。
- 测试/诊断均退出，无本票服务、端口或设备改动。未操作普通客户端或手机。`git diff --cached --check`通过后立即提交实现。

被测SHA256：

| 文件（windows/src-tauri下） | SHA256 |
| --- | --- |
| src/lan_addresses.rs | fe06c0f6f532b2df5d27f86898eabdd83d528b6093dc60e957a9a08ccdb4c524 |
| src/session.rs | 0b10f74429c7c976d1269d9ab80b74a1927586f3d9de3589f4cc9f784f28aa43 |
| src/connection_settings.rs | 5a3883b8b50de292f21cad7eb32e95bbc05b9cfb48b94ed6f8e014c4f32aab2b |
| src/main.rs | 17ba37ae3c1385bbe8fdeb48d82f442445009d207cde2b96e5dd356dc89af362 |
| Cargo.toml | 837c4bd325acf0c838393b763b4820db48bea706f3c676322046b07457f2527c |

## 结构复查及限制

lan_addresses独占OS查询与纯过滤，session返回只读候选，connection_settings继续原选择/保存流程；无UI反向依赖、协议变化或新共享可变状态。复查调用方restore_channels/start与快照地址列表，边界符合workbook约定。

普通旧EXE仍运行，修复保留分支未合入/部署，未推送。运行中旧监听与手机保存地址不会热更新。无物理手机LAN聊天/文件、重启、换网或多网卡矩阵验收；第二阶段RD-040。某些Hyper-V外部桥接配置会将主机LAN本身呈现为虚拟接口，此版按用户要求排除，不保证该拓扑可用。非Windows兼容入口仅保留IPv4基础校验，不声称其他OS硬件过滤。


## 2026-10-16 归档更新

旧设计worktree已由所属聊天按#361管理归档，目录/Git登记移除，main包含c82d5ff。12份旧dist/gen文件SHA一致迁至D:/tool/LinkOS/.builds/old-worktree-release-20261016/wifi-physical-address-preserved（原相对路径保持，receipt.json）；外部D:/tool/LinkOS/.builds/wifi-physical-address诊断/构建目录保留。历史源码路径仅作来源，复跑以最新main另按授权准备；不恢复历史部署或关机任务。完整清理事实见Old_Worktree_Release_2026-10-16.md的wifi节，无新增功能验收。


2026-10-16缓存续清更新：用户要求后，#388已清理原D:/tool/LinkOS/.builds/wifi-physical-address，诊断EXE、原probe源码/依赖锁及编译元信息迁至D:/tool/LinkOS/.builds/old-worktree-release-20261016/wifi-physical-address-preserved/external-build，原相对路径保持；5份新增与原12份证据SHA一致。旧cargo run命令仅为当时证据，不能直接复跑已删除的源路径。删除清单/哈希在保留根cache-cleanup-receipt.json；详细事实集中Old_Worktree_Release_2026-10-16.md的Wi-Fi缓存续清节，不新增功能验收。
