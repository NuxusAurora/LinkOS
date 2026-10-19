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

当前已停止并确认本任务宿主、原生EXE、Vite和自有AVD；主线同步复验及最终合入/清理结果随后补记。原始产物仅在任务活动期保留，完成后按用户规则删除，只留本文文字摘要。
