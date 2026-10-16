# 集中验收所需电脑 API（2026-10-16）

## 已完成与来源

本轮用户授权最新main双端构建、保持原绑定配置部署并集中验收；前段结果见[完整部署](Main_Dual_Deploy_2026-10-16.md)。继续验收缺少电脑操作接口，按AGENTS长期规则在独立worktree `C:/Users/jacky/.codex/worktrees/acceptance-desktop-api/LinkOS` / `codex/acceptance-desktop-api` 补建，main基线 `e4d1da700466093ffc579c1c2f45eefa2152868b`，实现 `baca94a`。

新增11个HTTP入口：文件状态/发送/accept-reject-cancel/按已完成收件device-id定位；外设状态/既有请求/已验证照片复制；投屏元数据/准确ID停止；剪贴板就绪/既有授权开关。准确方法与body集中 `protocol/desktop-api-v1.json`，`scripts/desktop-api.py`同步选择。没有手机协议/业务变化，手机权限、采集确认、只读目录及既有传输限制仍由原Hub执行。Tauri路径发送、收件定位和投屏停止复用新操作入口。

## 第一阶段证据

独立证据根 `D:/tool/LinkOS/.builds/acceptance-desktop-api-20261016`，复用同一任务已结束main-dual独占Cargo输出与验证APK，不覆盖其他任务。新release稳定副本在delivery；SHA见artifacts.json，源码322项见source-395.json（与394仅Android测试诊断不同）。UI资源沿用精确未变的main dist，未改界面。

- #393测试编译失败：新增断言访问Snapshot私有字段。释放后改为序列化公开快照断言，不改业务边界。
- #394 Rust lib5/bin110通过（12个手动宿主忽略），release EXE构建通过。新增3项覆盖严格路由拒绝、无信任快照/错误设备或任务拒绝、测试源仅fixtures且断连不排队；原HTTP认证/Host/Origin/实例轮换/退出排空继续通过。与#395的Windows源码完全一致，复用有效证据。
- #394初次联测等待offered超时；后续快照证实默认可信自动接收时首见已为transferring，脚本改为观察实际接收任务。另一次配对等待25秒超时，未确证根因；两个原始设备日志保留，不能写成已修复产品问题。宿主通过只表示清理/关闭正确，不单独算设备通过。
- #395仅为旧ParallelInstanceDeviceTest增加配对超时状态诊断，重建仪器APK（Android业务源码不变）。官方API36 B emulator-5582 headless/read-only，安装验证APK/本轮测试APK，实际TLS配对、错误pin拒绝、手机→电脑1MiB、API发送电脑→手机1MiB和双向字节比较连续两轮通过。trusted auto receive沿用原授权，未声称本轮执行成功的API accept。脚本bridge.py/bridge-confirm.py、device-395及confirm日志/bridge-confirm-result记录；首次bridge-result中的ticket394是辅助脚本遗留标号，应以本节#395及队列为准。
- #395实际release EXE `--test-instance lane-b`，四类新快照可读，媒体正文/预览不外露；额外字段、无效ID、无设备/任务和实例外源文件拒绝。原HTTP认证/实例隔离由同源Rust回归覆盖。exe-result-395.json留证，合作停止、自己的reverse移除，测试宿主/仪器/AVD结束。
- Android原核心98/前端15/布局24及实际手机业务APK沿用本轮#390：相关源码与UI未变；不把新API测试扩大为这些平台的重新运行。

## 结构复查

主代理按requesting-code-review与decoupling-check复查本轮diff及main→desktop_control→desktop_operations→Hub调用链，限定结论通过：HTTP仅路由/严格解析，业务命令复用原Hub；克隆Hub后释放Sessions锁，磁盘/Shell/外设请求在blocking worker，不复制状态或直接读取信任存储。已完成收件路径由Hub的device/id查询，API不允许传入reveal路径；测试发送在Hub.send_path限制自身fixtures且拒绝重解析点。screen只元数据、peripherals清preview、clipboard无正文。原Hub的操作失败、取消、撤权和生命周期保持。不是全仓库耦合审查或对所有原生设备操作的验证。

## 后续

真机在RD-050登记，同时关联原RD-036/037/038/041/042/043/046/049；先排队合入main、核对实际main输入与候选，再按新真机票替换电脑EXE（手机业务APK保持本轮已验版本）并继续验收。电脑仍有普通实例时只停止本任务准确PID/路径，不终止其他任务或系统服务。尚未通过的真机矩阵继续保留，RD-047不重开。不推送。

#397已将候选631e822精确快进main，实际322输入与source395一致；#398电脑完整组合覆盖、身份配置保持及API双向真实文件/收件定位与缺失拒绝/照片格式与图库无新增/共享目录60文件4页及fetch子范围通过，详细证据只维护[部署记录补充](Main_Dual_Deploy_2026-10-16.md#398-后续真机与拍照卡顿反馈)。用户确认拍照整机界面卡顿，性能失败待定位，#398整票failed；RD-050完整异常/媒体/剪贴板/投屏仍未全部验收。普通新版留用，不推送。
