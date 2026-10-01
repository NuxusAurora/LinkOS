# 电脑固定输出替换 · 2026-10-01

- 用户授权替换电脑旧版本，复用本聊天codex/photo-folder-access交付工作区。main基线b53db94；构建实现8cdea8a，电脑业务代码无变化。
- #106：脚本解析通过、npm test 2/2、原生构建通过；PowerShell5重定向将Tauri Info作为NativeCommandError，票结果failed。finally恢复旧EXE（14,265,856字节及2026-09-29时间戳已核对）；旧版重启是否存活未验证。
- #107：修正stderr退出码判定，解析、原生DLL/桥接器、TypeScript/Vite、Tauri release通过（应用最终编译3m14s），前端2项同源复用#106。真实电脑普通PID30528来自 `D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/linkos.exe`，启动时间05:55:47 PDT、MainWindowHandle6949738。为合入暂时停止普通实例，确认构建结束、删除本任务工具/依赖junction后passed释放，立即提交。
- 最终EXE SHA256：`f9d7f84b52b8cedf12fa29ede4e435359fe772e520c7e5b0b928ef8e1d95a1ae`；桥接器 `c0041bd890dd13df02808d8ef6d663e3211cce527c9ae97deb28dd9710bbd764`；DLL `dab0198f6a5f9269b1abf7a711e367afdc61fdf579d49f4e1e2af4e0af773a32`。
- 解耦静态复查通过：构建脚本拥有输出、停止/启动及临时备份，单向调用原生与Tauri构建；不引用业务UI/状态或改动持久化。默认路径取Git common-dir，显式target保留测试隔离。
- 本次构建工具修改无需额外Android模拟器；未做新UI视觉、DLL会议软件占用或磁盘写满测试。旧文件恢复已实际观察，失败重启存活未验证；真实手机/OEM/相机/粘贴/目录保持RD-036–039待用户集中真机测试。
- 原始本地日志/哈希在本worktree `artifacts/desktop-replace-20261001/`；#107构建/进程输出保存在聊天及队列。恢复普通程序单独取号，合入单独取号。不推送。
- main合入#108：2026-10-01 13:00 UTC，main干净且无程序/构建占用，从b53db94精确ff至候选49dfcb1efa314cb79b7aaa976590b58e6db14ef3，HEAD一致、Git结束后passed释放。后续仅文档收尾，不改变被测源码或三份程序摘要。
