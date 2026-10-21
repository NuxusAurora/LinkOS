# 设备身份与原绑定恢复修复（2026-10-20）

## 已核实根因

同一逻辑 `LocalAppData/dev.linkos.desktop` 被 Windows 桌面应用运行时映射到不同物理位置。Codex 启动的诊断进程即使 `GetPackageFullName` 返回无包，也继承了文件系统重定向；`CreateFileW` + `GetFinalPathNameByHandleW` 显示身份文件实际位于 `Packages/OpenAI.Codex_2p2nqsd0c76g0/LocalCache/Local/dev.linkos.desktop`，其公开身份为 e1b92a6f…。日常进程提供 c53070f1…；对影子文件的独占读锁不阻止日常通道重载，其通道配置也写入另一物理文件。不是身份按日过期、换 IP 或 DPAPI 随机解出不同密钥。历史脚本仅比较逻辑路径/SHA 的结论不能证明物理日常安装数据未变。

依据：[Microsoft 桌面包运行时](https://learn.microsoft.com/en-us/windows/msix/desktop/desktop-to-uwp-behind-the-scenes)、[CreateProcess 桌面运行时策略](https://learn.microsoft.com/en-us/windows/win32/api/processthreadsapi/nf-processthreadsapi-updateprocthreadattribute)。原始路径探针 #702–706 只覆盖诊断，不代表修复验收。

## 修复与解耦约定

- Windows 组合层在任何正式身份/信任/业务存储读取之前，用当前交互桌面作为父上下文并显式设置 desktop breakaway process-tree 策略重新启动一次。必须核对桌面与调用方 SID 相同；不提权、不访问其他用户。仅设置策略标志在 #707 的实际探针中仍失败，桌面上下文 + 策略在 #708 正确恢复实际 c53070f1…。内部标记只防止重启循环，不代替物理目录校验；测试实例保持原隔离策略。
- 独立 `desktop_runtime` 系统适配器拥有进程属性列表、句柄、Windows 参数编码、物理路径确认及跨登录会话的数据目录锁；不依赖 UI、会话、发现、DPAPI 或测试队列。失败关闭，释放所有自有句柄，不创建替代密钥，不迁移或合并不同历史公钥。
- Tauri 组合层只解析一次状态目录，所有原业务 Hub/API/更新继续使用同一目录。正式启动必须确认物理目录未被重定向；日常实际可信身份与权限保留，影子历史数据不自动删除。
- 开发/安装维护提供同一语义的显式独立启动工具，避免比较或更新的仍是影子 EXE/状态。安装、发布和真实手机测试仍遵循原授权及队列。
- 会话控制器继续拥有通道与重连；补充启动时已启用 Wi-Fi、但无地址时的有界周期恢复。尊重用户关闭、存储故障和测试实例隔离，不重启 ADB 或无限重置蓝牙。身份/认证/撤销和协议不放宽。
- 跨天仅影响一次性二维码；已可信恢复不依赖过期二维码。原协议和 Android Keystore/Room 格式不改。

## 验证

先建立真实重定向红例，再验证独立启动得到非影子物理目录和原公钥；覆盖参数引号/Unicode、句柄释放、目录互斥、错误/重定向失败关闭。使用临时独立标记而非复制生产私钥到仓库。

第一阶段：FIFO 下执行 Rust 相关/全回归、两端适用构建/自动测试；API36 原固定 TLS 绑定在宿主与客户端冷启后恢复，并验证二维码过期/时间跨天不要求重绑。正式 EXE 在实际独立运行时做目录/身份断言。涉及实际日常应用替换时另取票、用独立安装维护链确认真实 EXE/版本/实际状态目录与原认证，不以影子文件的版本号冒充已安装。

第二阶段：实体冷启动、次日自然恢复、真实后续更新与 OEM 后台矩阵记录唯一 `Real_Device_Pending.md`；没有实际经历次日或后续更新时不得声称已通过。交付前限定解耦复核与结果分别报告。
