# Sprint 1 · 实施与边界约定

## 范围

交付审查后的 V1 规格、共享 BLE 报文契约、Windows 广播器、Android 扫描列表、可复现构建/验证方法。后续五个 Sprint 保留为规格，不创建假实现入口。

## 解耦约定

- 协议层是纯函数：Rust/Kotlin 分别编解码同一字节契约；不依赖蓝牙或 UI。
- Android `bluetooth/AndroidBleScanner` 只适配系统 API，输出发现/错误事件；`discovery/DiscoveryController` 拥有扫描窗口、去重表、过期时间、节流和清理。时钟与扫描源可替换。UI 读取不可变 StateFlow，通过命令启动/停止；Activity 只负责权限与前台生命周期。
- Windows `bluetooth` 拥有 WinRT Publisher、事件订阅和停止清理；Tauri 命令作为组合层，UI 读取快照，不直接调用系统 API。广播状态来自 WinRT，不能调用 Start 后直接宣称广播成功。
- UI 不依赖后续网络、文件或信任存储。没有全局服务定位器或反向业务引用。协议测试可脱离硬件运行。
- 清理：Android 退出前台/销毁停止扫描、取消超时并拒绝旧回调；Windows 停止/退出释放 Publisher 与 StatusChanged 订阅。失败时保留清楚错误而非空列表冒充成功。

## 实施顺序

1. 固化协议及共享正反测试向量，覆盖 UTF-8 边界、版本、截断、控制字符和长度。
2. Windows 实现 WinRT 广播与状态查询、名称校验和随机发现 ID；Tauri 页面提供开始、停止、错误与诊断。
3. Android 实现权限、适配器状态、限时扫描、节流、列表去重/过期和 Compose 界面。
4. 自动测试解析/状态机；构建 Windows 和 APK；设备允许时做真实 BLE 互通与 UI 验收。
5. 对照本文件审查依赖与清理路径，更新 RUNBOOK、HANDOFF、验收证据，检查 staged diff 并本地提交。

## 验收

- Rust 与 Kotlin 消费同一测试向量；未知版本/非法 UTF-8/异常长度不进入列表。
- 扫描停止后的回调不更新列表；双启动不重复注册；时间到自动停止；高频重扫返回明确提示。
- Windows Start/Stop 可重复，实际广播状态与 OS 回调一致；适配器不支持与蓝牙关闭可区分。
- 真机结果记录设备/系统/应用版本、是否真实发现、RSSI 和截图；无硬件证据时写“未验证”。
