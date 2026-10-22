# LinkOS 单实例

入口 `windows/src-tauri/src/single_instance.rs`、`main.rs::main`；已有 windows 0.62 的 Threading / Security / Foundation 功能，未增加新库。Android `AndroidManifest.xml` 的 MainActivity singleTask 与同进程 ChatService 保持不变。显式测试实例的例外及配套隔离见 [并发测试指导](parallel-testing.md)；普通启动仍按本节规则。

- InstanceGuard 在 Tauri builder/Advertiser/身份/托盘/会话前 CreateMutexW 获取 `Local\LinkOS.Desktop.SingleInstance.v1`，已存在则关闭新句柄并直接返回；创建错误退出1，不继续初始化。
- 整个 main 生命周期持有句柄，隐藏主窗/小球和托盘不释放。真正退出及异常进程死亡由内核释放；不用PID文件/轮询/超时，不终止其他实例。名称跨checkout、debug/release稳定，仅同一Windows登录会话；多用户会话分别运行。
- 模块只依赖Win32，不依赖UI/会话/信任，不修改用户数据，不持久化锁。普通重复启动仍直接退出；显式`--send-files -- ...`的重复进程由shell_launch在锁拒绝后转交给原实例，不创建身份/托盘，并由既有API显示确认主窗，详见[shell-send](shell-send.md)。
- 回归 `single_instance::tests` 覆盖同进程重复、释放后获取、实际子进程争用与退出释放。FIFO内运行windows-check；实际EXE重复启动/托盘存活/退出再启动补充行为验收。Android显式重复启动核对singleTask复用、通知/胶囊仅一份。
- 更新命名或获取时机前核对旧新版本共存边界；不能按worktree/路径改锁名导致多实例。维护与实测入口见 RUNBOOK，证据 `docs/verification/Island_Perimeter_2026-09-28.md`。
