# Explorer 右键发送

2026-10-22标签更新为“发送到手机”，仍由shell_registration::apply每次正常安装版启动或配置时协调HKCU原verb，不换CLSID/命令/发送用途。Rust注册回归断言准确标签；Android收件后打开及设置开关见[文件指导](files.md#收件完成后呈现2026-10-22)，实现bffa558/#793；真实Explorer菜单与完整链路待RD-085/086。

设计/授权/解耦约定见 `docs/plans/Shell_Send.md`；阶段、证据及限制按本轮交接和唯一真机清单。首版为经典菜单，Windows11可能需要「显示更多选项」，不承诺一级现代菜单。

## 源码与归属

- `shell_drop.rs`：STA COM IClassFactory/IDropTarget、CF_HDROP完整多选、55秒超时、撤销注册/释放介质。COPY效果，不移动源。CLSID `{EA08A10B-C380-4F80-AF85-BC7D497FA541}` 与注册、NSIS卸载保持一致。
- `shell_launch.rs`：严格 `--send-files -- <paths...>`、`--shell-drop-server [-Embedding]`，Unicode/空格无损。helper无身份/托盘；DPAPI loopback转交，连接前才允许冷启动，发请求后不确定结果不重试。main保留desktop_runtime规范化及身份创建前的单实例检查。测试保留 `--test-instance <id>`，只用自己的状态。
- `shell_registration.rs`：正常已安装版仅在当前用户 `Software/Classes/*/shell/LinkOS.SendDrop` 及独占CLSID/LocalServer32注册；命令EXE带引号，ServerExecutable不带引号。`shell-send-settings.json` version1/enabled，默认启用；错误短状态且隔离。测试和未安装版不修改日常菜单；注册回归用私有HKCU根。
- `shell_send.rs`：单个内存批次pending→sending→completed/failed/cancelled，待确认300秒过期。整体校验1–20唯一普通本机文件、重解析路径、每文件100 GB、单路径4096/总12000 UTF8字节及API体积。路径不落盘、不在快照导出。确认一次，固定设备，失败/断线/取消停止余下项；已完成收件保留。
- `transfer::Hub::send_tracked`仍唯一拥有安全连接和字节协议。SendHandle持有原连接存活信息、引擎更新的单条只读进度快照和独占取消token；预留失败归属本ID，终态不受广播溢出/后续任务覆盖，Engine.clear及handle释放回收。不得按“当前手机”重新选路或全设备取消。文件名沿用transfer-v1的180 UTF8字节等约束。右键用普通Send，保存收件目录；相册入口仍是媒体save。
- `shell_send_commands.rs`/main：严格API/Tauri适配和窗口组合，`protocol/desktop-api-v1.json`与`scripts/desktop-api.py`同步。禁止任意注册路径、执行命令或自动发送参数。
- `windows/src/shell-send.ts/.css`：命令/只读快照、独立目标、44px操作区和窄窗/长文件名；相同状态不重建焦点；离线/stale禁确认，发送锁目标；dispose释放轮询/订阅，避免与其他dialog叠加。progress和文字终态不能只用颜色。
- 2026-10-22集成时补齐设置开关固定flex-basis，防旧窄窗input规则拉伸；暗色主按钮/终态使用可读配色。更新提示同样延后到其他dialog关闭才消费notice，双方只依赖通用HTML dialog呈现约束，不共享业务状态。
- `scripts/installer-hooks.nsh`：只删除本功能verb/CLSID，不清用户状态或收件。

## 更新与验证

先核对本机API/单实例/desktop-runtime边界；UI使用项目HIG、avoid-ai-design，紧凑布局/进度落实WidgetKit/ActivityKit的层级、适配、stale与终态原则，Apple API不适用。新增用途复用传输Hub，不复制协议；改API同步契约/CLI和严格JSON回归。后置审查Shell/注册不反向依赖UI或trust，取消不影响其他业务。

FIFO内运行Rust全套及shell_*聚焦回归、前端Node/TS/Vite；`node scripts/check-shell-send.mjs <worktree> <独立输出>`验证组件，fixture不是实机连接；`node scripts/check-shell-send-native.mjs <worktree> <实际EXE> <独立输出>`验证隔离实际EXE/嵌入WebView/冷热转交。EXE需当轮dist及`--features tauri/custom-protocol`；只停止自己profile/PID/调试端口。

真实Explorer菜单/多选、手机收件、DPI、覆盖安装/卸载集中唯一真机清单；编译和fixture不得算真机成功。代码或交集变化按两阶段复验更新版本；任务结束删除无依赖原始日志/截图/包，只保留文字摘要，删除后不可仍称原始证据可用。
