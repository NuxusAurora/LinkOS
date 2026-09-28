# 展开悬浮窗拖动与手机相册入口 · 2026-09-28

## 范围与原因

- 用户明确无法拖动的是 Windows 小球展开后的聊天窗。旧版本 `floating.ts` 只给 `#chat-ball` 绑定拖动，展开后隐藏该按钮，标题区没有拖动入口。实际旧 EXE 从标题拖动时窗口坐标保持 `(2560,784)`，文字被选中。
- Android `MainActivity.pickFile(true)` 原先仍调用 OpenDocument，只改变 MIME 筛选，因此显示文件管理器。

## 实现

- `windows/src/floating.ts` 给 `.chat-header > div` 绑定左键 pointerdown，调用已有 `drag_chat_ball`；原生命令继续校验 chat-ball 窗口标识。CSS 为该标题区提供移动光标、禁用文字选择、44px 最小高度。收起/隐藏按钮、消息选择、输入与设备选择维持独立交互。
- `transfer/ImagePickerContract.kt` 优先使用 AndroidX 系统照片选择器，不可用时使用 ACTION_PICK + MediaStore Images 的图库入口。原生 PickVisualMedia 的最终默认回退是 OpenDocument，因此明确替换这一分支；不硬编码 OEM 包名，不新增媒体/存储权限。
- MainActivity 分别注册图片和文件结果，共用 sendSelected → AndroidFileAccess → TransferController。选择/取消清除 pickingFile，启动失败恢复并提示；Activity 保存/恢复 pickingFile，以保持选择器期间的连接例外。
- 协议、可信设备记录、文件状态机和接收保存方式未改变。

平台依据：[AndroidX PickVisualMedia](https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.PickVisualMedia) 和 [照片选择器回退规则](https://developer.android.com/training/data-storage/shared/photo-picker)。

## 本轮证据

| 检查 | 结果与限制 |
| --- | --- |
| `scripts/dev.ps1 android-build` | BUILD SUCCESSFUL，APK/lint 通过，0 errors / 19 warnings / 2 hints；只编译 core 测试源码，没有运行自动测试 |
| `scripts/dev.ps1 windows-build` | TypeScript/Vite 和 Rust release 通过；初次 EXE 被随后运行的旧实例占用，关闭无活动连接实例后重建成功 |
| 手机安装 | 初次 PLA-AL10 USB 安装 Success；用户要求“用wifi adb”后切换 `adb -e`，确认无线连接可用。清理临时日志后重新 android-build，最终 `adb -e install -r` 返回 Success，保留正式应用数据；未重启 ADB 或断开其他目标 |
| 手机图片入口 | 实际已认证 Wi-Fi 会话中，聊天＋→图片→系统应用选择→图库，进入 `com.huawei.photos` 的“所有照片”；打开“相册”列表通过，没有进入 DocumentsUI |
| 相册取消 | 从图库返回 LinkOS 后仍显示 TLS 1.3 / Wi-Fi 安全会话；本次草稿为空，不能据此证明非空草稿保持 |
| 文件入口 | ＋→文件仍进入 `com.android.documentsui`，返回后安全会话保持 |
| 新版电脑拖动 | 标题区布局已目视检查，拖动时标题没有被选中；使用有效窗口句柄重试自动拖拽，原点仍为 `(2228,507)`，没有形成位移验收。已请用户手动按住顶部标题区核对，尚未收到结果。不宣称本轮原生拖动验收通过 |
| 选图发送 | 无线 ADB 继续测试专用图标，进入专用相册并选择后返回 LinkOS，但会话已离线，没有实收文件。期间手机多次旋转、切换外部应用；临时日志确认打开图库时 pickingFile=true，未走 Activity 主动断连分支，进程仍存活，随后出现 SocketException。尚不能确定断连原因；持续选图/实际发送/实收哈希待后续可连续操作的联测，不以历史附件结果替代 |
| 队列与清理 | 项目在本轮进行期间新增测试排队规则；读到新规则后登记既有观察为 #3，停止本轮只读 logcat、以 interrupted 释放，再取得 #4 执行最终构建/无线安装，结束后释放。两票均无新增端口/reverse；临时生命周期/连接日志已从源码移除 |
| 结构复查 | 通过本轮范围复查：拖动由浮窗 UI 调用原生窗口适配器；相册选择由 app 层契约拥有，结果仍经既有 Uri 适配与文件控制器；无 core→UI/Android 反向依赖、无新共享业务状态或持久化格式 |

产物：

- EXE：`windows/src-tauri/target/release/linkos.exe`，SHA-256 `35f44a2349509998a0d425abdb7c87ac64a033486f1abc5753efdaecd7902629`。
- APK：`android/app/build/outputs/apk/debug/app-debug.apk`，SHA-256 `cf6190fa0ef69bde14bddb1f0d7736161a5d71abc827a8fa3214b53da8c1ebeb`。
- 本地 UI XML、截图、临时观察脚本在忽略的 `artifacts/chat-device/`，不提交。手机专用图片夹具在 `Pictures/LinkOS_Picker_Test/linkos-photo-picker.png`，来源为仓库图标，未选取用户私人照片发送。

## 待用户后续联测

1. 新 EXE 展开聊天窗，按住顶部“设备聊天”文字和连接状态区拖动；左右/上下实际改变位置，文字不选中；收起/隐藏、消息选择、输入框仍可用。补测小球原有拖动、跨屏/DPI 与屏幕边缘展开/收起。
2. 手机通过 Wi-Fi ADB 连接，用户暂时保持屏幕方向及前台应用不变，先按测试队列取得资格。建立可信安全会话，＋→图片→图库/系统照片选择器，停留至少 60 秒，选择专用测试图并确认；要求连接保持、实际传输完成、电脑保存 SHA-256 与源图一致。源图 SHA-256 为 `845460cd3691fd2523009dd382b6d8d10b27bf5c0a540945aa60b49dd981598e`。用非空草稿取消选择，要求草稿/连接保留且没有新任务。若再次断连，保留生命周期/连接关闭原因再定位，不将本次干扰环境归因于选择器或传输实现。
3. 补测 Android 13+ 原生照片选择器、选择器期间 Activity 重建、选择后断连/无法读取 Uri、无图库应用；失败须明确提示并可重新打开选择器。
