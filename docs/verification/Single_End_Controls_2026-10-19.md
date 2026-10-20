# 任一端操作 · 2026-10-19

实现 `5427987a675c57ba7a2828b26781a03cf336e250`，独立分支 `codex/single-end-controls` 自 `9d0f5ca` 开发，提交同时保留已同步的 `e4983d5` 主线历史。手机可发起拍照、摄像头与麦克风；电脑 photo 直接完成一次 JPEG，不再等待手机快门。剪贴板任一端显式开关，经原 Hub 串行保存并同步；重连仅协商既有状态，手机离线显式设置另存 pending Boolean。Android 系统授权及后台限制继续保留。设计和维护入口见 [计划](../plans/Single_End_Controls.md)。

## 第一阶段

- FIFO #589：前端25、Rust5+133、core115、原生双APK/lint/native及浏览器14检查通过；API36组件12通过。真实TLS发现手机自动打开相机的生命周期时序问题；释放后修复。多个虚拟音频端需手机选择也一并补齐。
- #595：前端25、Rust5+134（17 ignored）、core116均通过；TS/Vite、双APK/lint和 `cargo build --features tauri/custom-protocol` 通过；实际隔离原生EXE、本机认证API `/v1/status` 正常。系统照片已能打开；第一跑缺隔离 received 目录，补环境后手机照片回传、手机选择虚拟接收端、两端各自麦克风与剪贴板切换走通，电脑直拍因 NOT_FOCUSED_LOCKED 被错误阻止。组件实际11/12通过，首屏检查因先授予采集权限违背前置失败；该票 note 的“12 pass”是记载错误，由本记录和 #598 更正。
- #598：只修改 AutoPhotoGate/对应测试及脚本创建收件目录；复用未变的 #595 核心与Windows证据。双APK/lint通过；自有 AOSP API36 x86_64 AVD `LinkOS_SingleEnd_20261019`、明确 `emulator-5580`，先撤销CAMERA/RECORD_AUDIO运行组件 **12/12**，再授权限执行 `scripts/single-end-device-test.ps1 -Ticket 598 -Owner single-end-controls-20261019 ...`，真实固定证书TLS **1/1**通过。手机系统照片、电脑无需手机操作的自动JPEG均实际保存且由原图像准备回调解码；两端麦克风各收到4包PCM；任一端剪贴板开启/关闭及持久值/协商就绪通过。手机私有照片临时文件清理、采集停止及可信测试设备移除通过。
- #598冻结输入396项，原始字节聚合SHA256 `cce410e7f5b24ea683c4d15f6bf9eee1f5dcc57e9f3c14d56c10e9dd9ea2e53d`，执行前逐项变化0；APK `cf86987def1c2d526ff3de9d452478e0e190eb4dd1b14e928047670efe476ad7`，测试APK `484a7080c11f02d46017dda86663a9ac7520134f5c9fbc7693f81fd6b9f04647`；Windows未变EXE `e5d59720dfcb800f4a39ca8a802163f0a2672d91a07f82f0411dde7356ebe4b4`，宿主测试EXE `d903e8ca4778d6950bb010cac9b670037b90894e2dd5fd7225dedd6d992c43bc`。

自动快门等待至少3帧及300ms、AF结束与AE稳定；按 [Android Camera2Basic](https://android.googlesource.com/platform/developers/samples/android/+/refs/heads/main/media/Camera2Basic/kotlinApp/Application/src/main/java/com/example/android/camera2basic/Camera2BasicFragment.kt) 兼容 NOT_FOCUSED_LOCKED，不在扫描中拍摄。五秒仍未就绪失败；原JPEG质量/分辨率、十五秒结果等待和原文件传输保持。该状态不证明真实合焦或照片清晰。

## 范围与复核

限定解耦复核通过：UI只发命令和读快照；PeripheralController/Hub仍独占会话、请求、去重、取消及超时；local来源只由待启动ID匹配，不接受网络注入。原会话有界worker准备桥且不持业务锁，停止/撤销重查预约、服务退出等待worker/桥；音频设备提供器可替换，仅系统适配枚举并验证虚拟端。音频选项只对pending麦克风生效，断连清空，成功启动才记本会话偏好。Camera2代际、自动快门和JPEG回调由CaptureService持有；照片传输清理仍由PhonePeripherals/TransferController所有。剪贴板通过注入持久化/系统Port隔离UI，失败不开启、关闭失败即时停止共享，多手机不能抢占和回环。功能测试与上述调用/资源复查是分别核对的结论。

实际已查看API36手机外设页：三个本端操作清晰、无裁切，结束状态和操作可用；沿用ios-hig-design、widgetkit/activitykit状态与布局原则及avoid-ai-design的短状态约束，未引入Apple API。Windows原生嵌入前端及离线操作禁用已在#589查看；多DPI、大字体、音频选项长名称/读屏、实体相机清晰度、真实声音/OEM后台和锁屏权限场景均待 [RD-070](Real_Device_Pending.md)。本轮麦克风证据是PCM接收，照片剪贴板使用图像准备回调，不能当作实体听感/Win32图片剪贴板通过。未安装或发布日常客户端，不推送。

## 主线集成复验

集成提交 `157bb2c433c54732897e64d42c857583ea89cd57` 保留 main `5565ff59fbc08113ecce62ca8c438b956aa732a9` 的设备名称同步历史。4处冲突逐项合并：三份文档同时保留两项记录，PeripheralController同时保留pending/音频选择和renamed快照回调；回归确认改名不丢待启动请求/音频选项。其余自动合并的LinkApplication和会话调用已复查，无本轮职责交叉问题。

FIFO **#600**：前端25、Rust5+137（18 ignored）、core119（0失败）、TS/Vite、双APK/lint及真正custom-protocol原生EXE/认证API通过；同一独立API36上先撤销采集权限运行12/12组件，再授权并跑11.118秒SingleEnd TLS 1/1，通过双向照片、手机选择音频端、两端麦克风各4PCM包和任一端剪贴板设置/持久值/就绪，结束停止采集和移除测试绑定。398项冻结原始SHA256 `e2bcb52d721c266c19cf06a4d0d7406b4acb45aa0b051f750941159734fbc7b4`、执行前变化0；文本规范LF（非文本按原字节）聚合 `6999c48fd4e33d5d44d1e4a9dd11ecef08382405683510d6cf87d508d7eec14a` 用于main实际输入核对。

最终debug APK `febec145c1df8530d897a0a4b8bd7df647e6adf474f7b19660277cc9d1ba3408`，测试APK `559481c0709e538249de4903c92dbc0a8eca0e9cd7d2c1fdaf81a72e6ea28ea6`，原生EXE `f4ed4bf4a4096a1e96c42a82b46fa3918b85ab11e61cab31cd5a8452b805b0a6`，宿主测试EXE `3355e4b8d82cedecc7e46d2993f921580016a6acabcc7fb1646a51b9dcf928af`。测试版本仍0.2.3/code6，不是公开正式载荷；需要发布时另递增版本/code。未扩大实体/音频/剪贴板边界，RD-070保持待集中验收。

## 合入与清理

#604将main从 `5565ff59fbc08113ecce62ca8c438b956aa732a9` 快进到固定候选 `53dc35a1f8ea04ec637ef75040ac955a1595b737`；实际主线398项规范LF输入逐项与#600一致，变化0，主线和候选干净，随即释放合入票。#602因合入说明遗漏SHA、#603因待测清单仍引用初次版本而撤回，均未操作main；补齐后才使用#604。#605仅文字收尾。

确认本任务宿主、原生EXE、Vite和自有AVD均已结束，无活动依赖；精确核对所属绝对路径、无跟踪缓存/重解析点后，删除缓存8454文件/11,269,536,258逻辑字节；独立工作区3722文件/123,834,647逻辑字节经Codex管理归档，磁盘目录及Git登记已移除，已合入的任务分支已删除。合计 **12176文件/11,393,370,905逻辑字节**；这是逻辑大小，不表示等量实际磁盘分配。共享.tools/node_modules仅移除本任务junction，依赖目标保留，其他任务及日常两端保持。

`D:/tool/LinkOS/.builds/single-end-controls-20261019` 和原 `C:/Users/jacky/.codex/worktrees/single-end-controls/LinkOS` 已确认不存在，原始APK/EXE/日志/截图/AVD与接收夹具不再可用，只保留本文文字结论、提交、票号和摘要。复跑须从main源码新建独立工作区/输出并重新领FIFO；实体仍RD-070待集中，未发布/安装/推送。
