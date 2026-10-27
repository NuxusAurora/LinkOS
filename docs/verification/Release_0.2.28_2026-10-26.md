# LinkOS 0.2.28 / code31（2026-10-26）

状态：实现3a033ac77ea6200cb3829ff1d43cdcf0ff49378c，第一阶段 #1197 通过，待固定导出、main 合入及正式发布。最新主线基线 f989e71ebaa2ec4a672e5538ad092e232b03433b；独立分支 codex/release-028。

## 范围与边界

主包沿用原八处版本入口、签名、Android 六字段清单、更新确认和精确 0.2.27/code30 差分。内嵌手柄 1.3.0/code4 与游戏双端 1.1.0（控制器 code2）独立分发，不捆绑游戏、手柄或驱动。公告唯一源 docs/releases/0.2.28.md。

本次补充 scripts/server/publish-sky-island.py、固定 games/sky-island Nginx 路由及发布器回归。专用发布器只接受本产品两个平台、固定文件集合/域名/版本目录/大小/SHA，复用 aurora-release.lock，主版本不匹配或版本目录存在即拒绝，失败恢复自身 latest；不调用业务服务，不改变手柄发布器、客户端 ABI 或任意路径权限。限定解耦与直接调用链审查通过；正式部署仍待实际执行。

## 第一阶段与失败更正

- #1196：Python 主发布13/手柄7/游戏7/公告3/差分5、Node 游戏引擎18通过；前端37/38因新公告缺少原检查要求的 Wi-Fi 限定失败。释放后公告明确同一 Wi-Fi，#1197 Node38通过。未削弱测试。
- #1197：Android core190通过，主APK/测试APK/两模块APK构建与 lint（0 errors）通过。测试资产只进入仪器APK；追加签名 fixture 后主APK摘要不变。
- 官方 LinkOS_API36 / Android16 API36 AOSP x86_64 / emulator-5580，以 read-only、no-snapshot-load/save 运行。更新设置/公告3项、内嵌手柄8项、游戏宿主3项共14项中，首次10项通过，4项界面检查被 com.android.systemui 的 ANR 弹窗遮挡；重启仍有同一系统弹窗。截图和日志确认后选择系统 Wait，原4项全部通过，未修改业务或测试源码。实际 APK 差分重建/原签名集合/目标版本/篡改拒绝另1项通过，合计15项有效通过；专用 AVD 已停止。
- 原始 Windows 构建外层 PowerShell 将 Tauri 普通 Info stderr 当终止错误，尚未进入 Rust 编译；改用 Python 子进程统一保存 stdout/stderr 后从同一冻结源码续建，未改发布器或业务实现。
- 精确旧 APK SHA256：00f5ec07f1a2cc0fe4478c1440f895578bc5d9d523955bd08b58073828f57ace；旧 NSIS：f593df6674c4b6a062e182423ca8e344432e19c4905941986cd2fd0e4471fb68。均从正式不可变 URL 分段完整读取后核对。大连接读取曾超时，改为有界分段续读，只重试读取，未重试部署。
- Windows 原签名 NSIS、实际双端差分精确重建通过。使用本轮 Windows 依赖包直接 rustc --test 包装原 phone_update.rs / update_delta.rs 及原 desktop_update.rs 验签测试，无实现复制；原更新8/跨语言错误基线1/实际NSIS差分1/原签名及篡改拒绝1/三个可选manifest签名与payload1，共12通过。依赖固定在 Windows 构建结束时点，避免混用后续游戏 Cargo.lock 的不同依赖版本。
- 实际 NSIS 经本机7-Zip提取（未运行安装器）；提取的 linkos.exe 以独立 r028-release 实例启动，API实际版本0.2.28、测试更新禁用、手柄/游戏默认未安装，进程正常退出0。693个非Markdown源码/配置输入与冻结摘要一致；两Android正式模块manifest与仪器fixture正文一致、正式签名另已验证。所有自有构建/AVD/EXE进程已停止后释放 #1197。

## 固定载荷

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.28_x64-setup.exe | 19359083 | c4c8818bbf8e08d4e098f85f3dc8818f59cd87f6663d32ef3005594b776ba138 |
| LinkOS.apk | 41193975 | 4a56e974ad4ea8a744e9b2ce30cdeb5fdbed0635f66d77fa6da4719e7f85f027 |
| windows-from-0.2.27.ldp | 19315669 | a3cc796f0d7b57cedc70a947efe7bbc5be3bfe42eae31d73e8c0d526c1e3739b |
| android-from-0.2.27.ldp | 883731 | a75d70b507000c03baa42c22dc9226a8c9e67ed1b3069063693b803ed9bfa17d |

Windows差分接近完整包，不宣称显著节省；Android按原条件选择较小且匹配的差分。重建通过不代表系统覆盖安装已通过。

## 第二阶段

真实更新安装/拒绝/中断沿用 RD-059/060/066；真实体感、OEM音量键、相机扫码、2–4手机及原生大厅操作仍为 RD-104–107 待用户集中真机测试。模拟器和发布成功均不替代这些验收。本轮不代理日常安装、不推送 Git。

## 发布与清理

尚未导出或发布；本轮缓存/原始资料在 D:/tool/LinkOS/.builds/release-028-20261026，任务仍依赖，暂保留。完成并核验后按项目规则删除本任务无依赖包、暂存、备份和原始资料，只留文字摘要。

## 固定导出 #1198
原package-release.py绑定实现3a033ac/#1197与精确0.2.27；两端差分再次逐字节重建，主发布器/手柄发布器/游戏发布器严格validate通过。三可选组件原公钥与签名载荷已在#1197核验。归档56,671,438字节，SHA256 e424f5dee51024b94c7b884b042d6eba31136708726667aa4cbb2dcef5848711；旧公告页SHA180d5d80，预览保持所有旧公告原始字节。尚未写服务器。
