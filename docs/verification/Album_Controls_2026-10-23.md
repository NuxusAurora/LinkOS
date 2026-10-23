# 相册读取、范围选择和暂停控制

实现提交 `59d15b05f43e3d7dc43d434ba606e9ceaf42b82c`，基线main `1e256f1b951422855cecef2877e9050fc97cc888`，独立工作区album-reading-progress。用户在双端[本地安装](Album_Daily_Update_2026-10-23.md)后追加：读取读条、日期筛选再逐项勾选、暂停/继续以及暂停后显式清理已校验项目。此次开发未向用户手机发删除请求，原件默认保留。

## 行为

读取阶段原生不定进度持续滚动并显示listed数量；完成后进入selecting，初始不选，按文件**修改日期**筛选及100项一页复选，支持筛选结果全选/取消并保留范围外及跨页选择。begin只冻结所选非空集合，才选择电脑目录并调用原传输；旧显式全量start API保留兼容。

暂停先显示pending，到读取页或当前文件复制、SHA校验、源重验及manifest持久之后才进入paused，不发下一项fetch；继续沿用当前进程/会话。暂停清理只包含已完成验证的副本，仍执行一次token、电脑重验、Android系统WRITE、电脑再验、手机再验/commit；清理结束回paused，清理期间不能继续。已发生清理后暂停提示准确显示“电脑备份保留”，不再笼统称手机原件全部保留。取消/重连/重启不提供跨进程恢复或旧清理资格。

## 第一阶段实际检查

| 票 | 结果 |
| --- | --- |
| #948 | 等待期间静态发现tsconfig无DOM.Iterable；先撤票，按既有Array.from约定适配，再排队。未运行测试。 |
| #949 | Rust相册8/API5、TS/Vite、Edge交互6通过；API36官方LinkOS_API36_B/emulator-5582 Android16 AOSP x86_64真实pinned TLS宿主1/仪器1通过，覆盖scan不选、单选/范围选、暂停/继续、原件保留及原系统确认清理仅两自有媒体。Android两APK构建退出0；源手机协议无修改。视觉夹具漏载主窗主题，原深色截图不足，因此整票记failed，不能称全票通过。Vite最初从仓库根启动有输入扫描警告，改为windows目录启动后消失。 |
| #951 | 等待时静态发现暂停清理后的提示会被等待循环覆盖；先撤票，按cleaned计数修正并补回归，未运行。 |
| #952 | 最终相册8/API5复验通过，TS/Vite复用生产前端未变结果；补齐phone-shell结构/主题的Edge6组通过，实看浅深800/320px、22px及暂停状态，读取相同内容两帧PNG不同且蓝条位移。原生progress未知长度不伪造百分比，减少动效状态仍有文字及语义。最终custom-protocol release退出0、8个既有warning；实际嵌入WebView15项启动/重复启动/交互通过、截图已查看。#949手机协议和Android产物/桥接控制逻辑未变，仅最终暂停提示和夹具变更，复用其有效TLS/系统授权子范围。 |

最终Windows候选72,322,048字节，SHA256 `87551c378f17302ee8e5898348c07711aadabf5366ee5f723e527a60d8afb7ef`；`--release --features tauri/custom-protocol --bin linkos`，配套APK包名/0.2.16/code19/min31及既有签名经原packager核对，唯一Tauri标记UNK→NSS保留既有更新方式。独立实例`shell-104a656578d4`已停止。仅隔离候选，不等于日常安装已更新。

模拟器夹具为759字节JPEG和32字节视频容器字节；不证明可播放长视频、大相册性能或真实OEM删除确认。真实8064项媒体等用户范围不作为自动测试夹具。用户旧日常批次后续只读状态为cancelled，55项/77,685,557字节已校验、0失败、0清理；本任务没有调用该批次取消或清理。其F:/111目录和手机原件均为用户数据，不纳入任务产物清理。

## 解耦与设计复核

当前及直接调用链通过：album_backup Hub唯一拥有entries/selected/worker/cleaning/暂停和token；Tauri及loopback/DPAPI本机API都复用该Hub。快照只给计数、分页最多100条，select请求最多100 ID，日期批选在Hub执行；UI不读手机路径、不改领域状态。目录创建/文件复制不持Hub互斥，worker/cleaning未结束不能覆盖批次，取消不会复活已结束选择；暂停仅在安全边界等待。没有改MediaStore适配器、系统权限、普通共享目录写边界或添加第二传输实现。保留既有同会话清单、20k/2GiB与串行传输依赖，跨进程恢复不在本轮范围。

实际使用ios-hig-design、widgetkit及advanced、activitykit及patterns、avoid-ai-design，按既有设计系统做局部组件修改：原生progress未知/已知转换、明确读取/暂停/清理终态、44px操作及60px复选行、浅深/窄窗/大字、键盘与文本文件名防HTML。未引入Apple API或平台原生评分。

## 交付与未测项

第一阶段已通过，后续main合入/日常安装与清理按实际补记。实体日期范围/长视频等待暂停、真实OEM授权、异常网络/磁盘满与不可读媒体统一[RD-090](Real_Device_Pending.md)，保持待用户集中真机测试；此记录不把部分旧批次或自有模拟器清理当成日常原件删除验收。不公开发布、不推送。
