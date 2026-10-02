# 拍照不写相册与完成提示淡出（2026-10-01）

用户要求不尝试保存手机相册，传输完成提示慢慢隐去。设计worktree：`C:/Users/jacky/.codex/worktrees/photo-transfer-fade/LinkOS`，分支codex/photo-transfer-fade，main基线75b74ec，实现14242ec99f6dbce6df2cfb2ff5c2331797d2852e（实际完整SHA以Git为准）。

CaptureService仅将JPEG写入私有cache供既有传输发送，完成/取消/断连清理；删除全部相册插入/发布调用。Android TransferIsland与Windows transfer完成后停留2500ms，再淡出1200ms并移除；状态变化取消旧计时，下一次活动显示，失败/拒绝/取消仍保留收起提示。引擎任务与历史记录未删除。

## 第一阶段

- FIFO #118：隔离worktree，JDK21、SDK36、共享只读下载/Gradle缓存，`:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --console=plain --offline`成功；核心61项无失败，lint成功。Windows tsc/Vite/前端2项通过。初次环境变量命令解析失败的构建已停止，无测试结果。
- #118桥测试越过拍照/无相册/清理/提示消失断言后，复用旧宿主因默认共享根目录不为空而失败；10秒后续状态超时由宿主退出导致。#120修正仓库宿主过时empty roots断言为根项均目录，隔离Rust target重建后真实桥双端通过：Android `OK (1 test)`，Rust `1 passed`。使用官方LinkOS_API36、Android16/API36 AOSP、明确emulator-5580；真实Camera2 JPEG经认证TLS与SHA校验到电脑文件，未用虚假在线设备。手机无该照片MediaStore记录、cache照片已删除；启动实际MainActivity五秒后不再有“传输完成”可访问节点。宿主图片剪贴板只验证prepare callback，未操作系统剪贴板。
- #120 Windows夹具暴露同id状态再次完成沿用dismissedKey，释放后修复。#121最终tsc/Vite/前端2与Rust36通过（4个手动桥默认ignored，其中拍照桥已在#120实际执行），复用未改变的Android #118/#120证据。
- #121实际浏览器：`windows/tests/transfer-preview.html`、127.0.0.1:1438；opacity采样1→0.953626→0.801438→0.4425→0.0934748→0.00846523→hidden。随后轮询保持隐藏，切传输中恢复显示，失败三秒后仍可见且收起。截图在artifacts/photo-transfer-fade/dismissed.png；夹具不代表原生Windows硬件传输。
- 成功释放#121前停止自有host、官方AVD、Vite和浏览器tab，移除专属reverse及设备临时QR；无操作真手机或正式客户端。

## 设计与边界复查

实际读取activitykit及patterns、widgetkit及advanced、ios-hig-design、avoid-ai-design；落实完成活动终止、缓慢淡出、原信息层级/弹性宽度、失败可追溯。Windows淡出期间inert且移除后释放activity-space，减少动态效果时立即移除；Compose遵循系统动画缩放。verification-before-completion/decoupling-check复查通过：UI仅拥有显示状态/计时器，不修改领域状态、权限、协议或缓存清理所有权。临时JPEG仍由既有PhonePeripherals生命周期清理；无新增依赖或反向依赖。

## 第二阶段及产物

APK在本worktree `android/app/build/outputs/apk/debug/app-debug.apk`，测试APK在同目录androidTest/debug。真实手机/OEM相机、相册确认、深浅主题/横竖屏/减少动态效果、原生Windows/DPI与连续任务观感留RD-040，待用户集中真机测试。未自动安装真手机或替换正式EXE，未推送。
