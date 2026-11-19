# Windows 右键发送

2026-10-21 用户确认开始实施，承接 Vivo_Experience_Alignment A4。基线 main `7481d3f3762efb7cf1f46376c1c876efc2e085a5`，独立分支 `codex/shell-send`。

## 行为与范围

Explorer 选择 1–20 个普通文件 →「通过 LinkOS 发送」→ 同一主窗确认文件及接收手机 → 显式发送 → 逐项进度/终态。单文件不超过既有 100 GB 上限，文件名遵守transfer-v1的180 UTF8字节等约束；目录、重解析路径、无效路径、过长批次整体拒绝。没有可信在线手机时保留确认框，连接后由用户选择，不自动切换接收方。此入口沿用普通文件发送，保存到手机收件目录；相册保存仍由已有媒体入口承担。

已运行时通过既有 DPAPI 令牌 loopback API 转交并显示主窗；未运行时启动相同 EXE，再在内存暂存选择。退出不持久化文件路径、不重发。设置可关闭当前用户菜单；升级启动时校准 EXE 路径，卸载删除本功能独占的 verb/CLSID。Windows 11 首版位于经典菜单/「显示更多选项」，不承诺一级现代菜单。

## 解耦约定

- `shell_drop`：COM IDropTarget/IDataObject 适配，单批选择回调；不接触信任、传输或 UI。
- `shell_registration`：仅 HKCU 的独占 verb/CLSID、配置及安装目录检查；测试使用私有注册根，不修改日常菜单。
- `shell_send`：内存批次、有限文件校验、固定目标、取消和结果；只调用既有 transfer Hub 的 tracked send/进度，不拥有连接或字节协议。关闭只取消自己的 handle，不取消其他业务传输。
- tracked SendHandle持有引擎写入的单个只读进度快照和原连接存活信息；终态不因广播溢出或后续任务覆盖而丢失，预留失败也必须属于本次ID，handle释放后回收。
- `shell_launch`：严格 OsString 参数、loopback/DPAPI 转交、冷启动；普通单实例锁仍先于身份/窗口创建，重复进程不得额外建立身份。只有 main 组合层连接窗口显示和服务。
- UI 仅使用命令与只读快照。轮询卸载时清理；相同状态不重建文件列表/选择器，不抢焦点。发送后目标固定，断线停止余下项，不回退到其他手机。

## 推进与验收

1. 实现并测试批次校验/取消/重复确认、私有注册开关、Shell 多选载荷和严格路由。
2. 接入冷/热转交、单实例、确认框及设置。采用现有系统字体/灰白蓝 tokens、44px 操作区、长文件名省略与窄窗自适应，明确待发送/发送中/完成/失败状态。
3. FIFO 内执行 Rust 与前端回归、完整 Windows 编译、Edge 宽窄及键盘/状态检查、隔离实际 EXE 的 API/冷热启动验证。原生 Explorer 手工菜单、多选/厂商真机收件、DPI 和覆盖安装/卸载集中登记第二阶段。
4. 后置解耦审查；第一阶段通过立即提交实现，另提交唯一真机清单/交接。同步最新 main 并验证交集，另领 main 合入票快进；不发布、不安装日常、不推送。

## 依据

当前实现029bbd8/集成863e2fa已完成最终第一阶段：#780深浅色/窄窗Edge27、更新确认避让、同源EXE/native15通过，#779 Node31/Rust192沿用；#781静态同步与#782固定7eb0df6快进main通过。真实菜单、手机、DPI、安装卸载列RD-085；原始证据/包/缓存已清理，未安装日常或发布。准确范围与清理集中[验证记录](../verification/Shell_Send_2026-10-22.md)。

采用 Microsoft 的 [verb selection model](https://learn.microsoft.com/en-us/windows/win32/shell/how-to-employ-the-verb-selection-model) 与 [LocalServer32](https://learn.microsoft.com/en-us/windows/win32/com/localserver32)：COM DropTarget 一次接收完整选择，避免 `%1` 按文件启动和命令行拼接；EXE 路径明确引用，ServerExecutable 使用不带引号的完整路径。
