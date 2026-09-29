# 灵动岛附件选项验证

合入记录：#25释放后核对main仍为b0ea690、checkout干净、队列无活动票；候选包含最新main。实现f6df752、清单/指导cf354e3，本地 `git merge --ff-only codex/chat-attachment-options` 已将main快进至cf354e3379c4983de7eb124600f03abf10780dea，工作区干净；不推送。此后仅补该合入记录，运行源码/产物未变，沿用#25证据。

- 工作区 `C:/Users/jacky/.codex/worktrees/chat-attachment-options/New project 7`，分支codex/chat-attachment-options，基线main b0ea690aa2c90eaccd5d28d1b1b8ab5e8639de23，实现f6df752；无Windows/协议/core改动。
- FIFO #25，API36/Android16 AOSP x86_64，LinkOS_API36/emulator-5580，1080×2400/420dpi。源码SHA256：ChatService.kt `453ba22564ba1c97a631af3b856c19937c64f09d5eca30e38e9bec7cf0c08f3f`；MainActivity.kt `81b6a60a6b87ea9796f980dcf8403622a5d778de2f2f7b014ad8cc195229f2e6`。结束时比对一致。
- JDK21/Gradle8.13，使用既有Gradle依赖缓存，本worktree隔离app/core/build。命令 `gradlew.bat :core:test :app:assembleDebug :app:lintDebug --no-daemon -Pkotlin.compiler.execution.strategy=in-process --console=plain` 成功2m9s；core XML36项0失败/错误，lint XML0错误12警告。初次命令属性被PowerShell拆分而失败，正确引用属性后完整成功，无源码修改。
- APK `android/app/build/outputs/apk/debug/app-debug.apk` SHA256 `a41d6bf5a6317a41a87076dda487dae2ad4ad88479a26826eb610a8659be8546`；模拟器安装Success。实际＋展开/再次收回，两选项均44dp点击高度；图片进入系统Photos/Albums，文件进入DocumentsUI Recent；取消返回，非空悬浮草稿LinkOS_Q25_DRAFT保持。收起重开菜单关闭、草稿保留；横屏打开及旋回竖屏菜单/草稿保留，无裁切。截图menu、photo-picker、file-picker、draft-restored、nonempty-file-cancel、landscape-open、rotated-menu均在忽略artifacts/attachment-options；实际查看menu、landscape-open。8项XML证据断言及源码hash通过。自动点击在IME关闭/Activity切换尚未稳定时曾找不到节点，等待稳定后重试，不计失败尝试为通过。
- 清理：force-stop测试app清服务/内存草稿，删除设备临时XML，原accelerometer_rotation=0/user_rotation=0恢复，crash buffer无输出；单次Gradle已结束，不停止原有缓存daemon或AVD；#25 passed释放。
- 技能实际落实：widgetkit等宽自适应两项与44dp动作、activitykit展开内容与紧凑胶囊分工及生命周期清理、ios-hig-design可访问名称/展开状态、avoid-ai-design沿用黑白层级和既有布局。没有加入Apple API；额外动画不在本轮范围。
- 解耦复查通过（仅本轮）：菜单/草稿属于Service，Activity适配系统选择器，Uri/认证/发送仍走原模块；无反向/循环依赖和领域状态直写，意图一次消费，收起/隐藏/销毁清理展开状态。
- 第二阶段：真实图库/OEM、在线选择期间连接、实际图片文件收件哈希、权限/断连/大字体/读屏/其他IME见唯一清单RD-027；无模拟在线设备，不以非连接状态证明发送成功。
