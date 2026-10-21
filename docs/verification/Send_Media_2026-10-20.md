# 图片和视频发送（2026-10-20）

实现 `882d93c`，基线 `6572b4e`；集成 `87924af` 包含最新 main `47e04d1`，分支 `codex/send-media`。双端首页改为「发图片和视频」，手机聊天/后台附件及无障碍标签同步；Android 使用 ImageAndVideo，旧系统 GET_CONTENT 保留双 MIME，电脑原生筛选合并原图片格式和常见视频扩展名。仍使用原文件发送引擎、取消/失败处理，不新增协议、权限或持久状态。

## 验证

- 按用户要求仅覆盖本次入口，未运行 windows-check、android-check、全套 npm/Rust/core 测试或其他功能回归。
- #710：TypeScript/Vite 构建通过；Edge 显式 UX 夹具在 900/320px 核对文字、媒体/文件标志与当前设备，按钮无溢出，实际截图已查看。夹具不证明真实设备在线或原生文件对话框。
- #710：Android 应用/测试两 APK 编译通过。#714：只增量编译测试 APK，官方 LinkOS_API36 / emulator-5580 / Android 16 API36 上单项 `PhoneLayoutDeviceTest#mediaSendEntryAndSystemPickerAcceptImagesAndVideos` 为 `OK (1 test)`；核对首页标签、双类型 MIME、系统解析及打开/返回。#712 实际截图显示系统 “No photos or videos”，已查看；仪器结束后的截图是系统桌面，不作为 Android 首页视觉证据。
- #710 首次仪器因测试重复点击同名设备标题失败；移除冗余导航。#712 因 UiAutomation 缓存仍返回旧窗口包名失败；实际已打开系统选择器，测试改为复用 freshTree 清缓存并有界等待。两票均如实 failed，未改产品代码；最终 #714 通过。Vite 首次启动目录错误及不支持的 CLI cacheDir 参数均为临时预览命令问题，最终使用正确 root 与 createServer 独立缓存通过。
- 原生 Windows Rust 对话框变更仅文字/静态扩展名数组，已静态核对，未另做完整原生构建或打开真实对话框。旧系统/OEM、在线图片与视频实收及哈希、大文件/取消/不可读 Uri 仍待 RD-081 集中真机测试。
- #714 结束后本轮仪器、预览服务器、浏览器及自启 AVD 已停止；不替换日常安装，不发布、不推送。
- #716 合并后相关输入静态复核通过：Android 全部生产/构建输入、整个 Windows 前端及本单项测试相对 882d93c 无变化；Rust send_file 函数与已核对版本完全一致，main.rs 其余部分精确等于 47e04d1。身份修复的入口/会话边界保持，两组指导/交接/登记同时保留；据此复用 #710/#714，不重跑未变化组件，也不将本次静态复核称为新增设备测试。

本轮变更的 9 个代码文件原始 SHA256 映射汇总（按路径排序 JSON）：`2ce641af0b4d97dd6a295d332cc0c926fd81e2bf33c88985c6d55c9a10967a9c`。应用 APK SHA256：`2fef1ce8e3c0165f8a4cde990cd638b442337c8b0650ad000a041e15d87d1a6b`；最终测试 APK：`a6f5f0c349a84c425c9a813d5c3b3ccd453e8e0a7f426cba9479b5249144be6e`。

## 限定解耦复查

通过。范围为首页/聊天/后台附件 → MainActivity/ImagePickerContract 或 Tauri send_file → 既有文件引擎。系统适配继续只负责选择与筛选；布尔兼容参数 image=true 表示媒体入口，调用方无协议变化。Uri/本地用户路径仍交原适配器，UI 不直接写传输状态；pickingFile 复位、取消、后台会话和流清理的原归属保持。未新增依赖、循环引用或公共可变状态。取消/真实网络传输未在本轮重跑，其实体矩阵见 RD-081。

系统多 MIME 的参考为 [Android 官方通用 Intent 指导](https://developer.android.com/guide/components/intents-common)，实际代码由 AndroidX 生成 MIME 限制后仅调整最终回退 action，避免自行复制其类型分派。

## 交接

真机集中条目为 RD-081；维护入口为 `.agents/skills/linkos-feature-maintenance/references/files.md`。构建依赖复用主工作区 node_modules（本任务 junction）及 Gradle 下载/转换缓存，项目输出均在本任务 worktree。合入前须包含最新 main 并核对本轮相关输入。

本轮两 APK、原始日志/截图/输入清单及独占 Android build/.gradle/.kotlin、`.builds/send-media` 已删除，3890文件、129452171逻辑字节，精确目标均确认不存在；两个共享依赖目标保持，唯一 node_modules junction 入口已移除。原始证据不再可用，复跑须从源码重建；只保留本文字结论及摘要。余下665文件、5050286逻辑字节源码 checkout 已由管理工具归档，附件为 archived_worktree、Git登记与磁盘目录均移除；Git提交/恢复快照保留，不将逻辑字节数称为实际物理磁盘净释放量。

#717 固定候选 `bd48b9bcaaff0dedc11428ba33810337e1c3a67f` 已从 `47e04d10dc84ee0a835e52b2fac3f22ed26e4d69` 快进本地 main，SHA相等及干净 checkout 核对通过并立即释放。#718 仅更新本记录、HANDOFF、RUNBOOK、workbook 收尾并移除自己的活动条目，未改变运行源码或重跑测试；真机仍 RD-081 待集中，未安装日常、发布或推送。
