# 反向画面速度与清晰度

基线main63a95117d7d9a1002b3507ac423a8f8f1b2e8698；用户确认“使用我的电脑”画面慢且模糊。当前工作区codex/reverse-desktop。正式服务器仍为0.2.33/code36，本轮未发布或安装日常版本。

实现提交`cab66e81996963e708c89d84f6b5024b6f68e31e`；实体RD-114最新候选已单独登记。17项输入经CRLF→LF归一后聚合SHA256为`a8944ea67bba335c4957c24a590247e1c2db999096a340f659898760d798b044`，供main快进后比较同一源码；原始Windows工作树摘要保留在下文，换行差异不算重新功能验证。

main合入#1364：原`63a95117d7d9a1002b3507ac423a8f8f1b2e8698`已`--ff-only`到固定候选`83df48f4aaea338ad2f966d141e486e7cb651417`（含真机登记9faba92和清理记录）；main干净、17项归一源码摘要与#1363一致，释放票。#1365只允许本记录/HANDOFF/workbook记最终结果并静态核对提交，没有运行内容变化，原第一阶段不扩展为实体或发布通过。

## 本轮边界

旧单图60000字节预算使大桌面递减到较小尺寸；旧编码后固定125ms轮询继续增加等待。改为专用worker内WIC JPEG与ACK唤醒/捕获起点限速。新端HD明确请求/回显：长边1920、quality88/4:4:4，超768000先quality76再减尺寸，最多20fps；旧端LRD1长边1280/60000/8fps。JPEG不同编码器的quality数字不可当等比例画质提升。

HD每片仍<=60000字节，LRD2追加总长与偏移，Android每租约只持一个有界重组缓冲，完整图像才ACK，解码前验证真实尺寸。原输入、停止/窗口恢复、授权、64KB socket与文件传输协议保持。本轮没有增加新控件或改变排版。

## 解耦约定与复查

编码模块只接收像素/参数并拥有同线程COM资源，不接触Hub/UI/文件系统；原生适配拥有GDI/窗口；Hub拥有profile/租约/背压/截止时间；session只协商和路由；core控制器拥有有界组帧，UI仍串行取最新快照解码。Backend不再声称Send，工厂依旧Send+Sync，系统对象没有跨线程移动。复查限本次直接调用链。

新增独立`reverse_desktop_capture.rs`优先D3D11/DXGI主屏取图，按有界矩形返回BGRA，适配器独占GPU/缓存/清理；非默认显卡主屏、旋转、超16000000像素或驱动不可用回退GDI。每轮保留普通桌面检查，视图改变清缓存；Acquire/Map使用RAII释放，不向Hub/UI暴露系统图形对象。WIC原生格式转换和Fant缩放；源长边<=8192、单连续缓冲<=64MB，输出仍<=1920。

## 验证

最终第一阶段#1363通过：官方LinkOS_API36/emulator-5580、Android16/API36、Windows原生桌面，Rust11项、仪器2项及真实TLS/首帧实际白色fixture/竖屏绘制/触控/中文输入/应用切换/模式/停止确认重开/HOME停止/窗口恢复/真实HTTP状态与旧ID停止通过，人工检查本轮截图和JPEG的中文/颜色/排版通过。第一次GPU完整联调#1361曾因电脑焦点变化保护停止，原因未复现，不关闭该保护；#1362重跑完整链路通过，随后补指针更新首帧检查并以#1363复验。模式切换保留旧图ACK背压，不提前发下一张HD图，Rust新增回归通过。

- 实际HD桌面1920×1200，30帧median102.282ms（约9.8fps）、p95143.4398ms、首帧255124字节；竖屏实际720×1199。此前#1362同机median70.0438ms/p9587.3068ms，波动不能宣传固定20fps或触屏到响应延迟。
- #1361同像素1280×800七次release优化编码中位数：旧image库quality65为18.725ms/256791字节，WIC quality88/4:4:4为5.344ms/404738字节。仅编码CPU比较，约3.5倍；不等同完整链路或任意图像速度。优化隔离小crate引用同一生产源码，永久重跑入口为`cargo test --release --bin linkos native_jpeg_quality_and_throughput -- --ignored --nocapture`（设置正常manifest/环境并先FIFO）。GPU原生七次采集+缩放+编码中位42ms，实际GPU=true，首张初始化较慢。
- 复用#1355未变范围：core206、app3、认证/重放/恢复/撤销2项通过。双APK/lint、前端tsc/Vite、Windows全量测试EXE构建通过；完整Windows正式release安装包未构建，不把优化编码小crate称为正式安装包。
- 命令：`scripts/check-reverse-desktop.py --ticket 1363 --owner reverse-desktop-performance-20261101 --output .builds/reverse-desktop-performance/api36-final-first-frame --host-binary .builds/reverse-desktop-performance/cargo-target/debug/deps/linkos-2998d878a9cb9818.exe`；Rust测试EXE过滤`reverse_desktop --test-threads=1`。自有host/fixture/模拟器/App由finally清理，源码摘要复核无变化后释放票。
- 最终17项运行/测试/契约输入聚合SHA256：`20e866ba65e10ccedaa3283585d7869c4c111ea34002cd55e0958f855085ab3f`（变更路径→各文件SHA256、键排序JSON再SHA256，不含纯文档）。APK `b4ba90a57c536c18f6475c9f855e22b6af2952e3d801c7fb1a5b1f845eaccd75`；仪器APK `39beb73453c7bdf3ddc6ffe6544f056855ad47351af10adccfdad667e081002c`；最终Windows测试EXE `6754fc8b49cf31ad85ff7f80f5b164962b8cd9de27f22b95bf439c2937c84317`。第一阶段版本以本轮实现提交为准。

限定解耦后置复查通过：新增GPU/WIC模块只受原生适配拥有，资源同线程释放；Hub/路由/core/显示职责没有反向依赖。功能、视觉结论独立于此结构检查。

失败更正：#1355 core206/app3、Rust10+认证2、release编码基准通过，但API36画面1920×1200 median257.834ms未达125ms，不能记第一阶段通过；失败后host因缺完成文件报错属次生退出。#1356单独采集诊断median189ms定位逐像素拷贝；整行/24bpp后#1357采集85ms但实际TLS median144.616ms仍失败。原尺寸24bpp+WIC缩放#1358实际169.377ms，32bpp路径#1359采集135ms未启动API36。#1360分步确认BitBlt85–99ms，创建<1ms/读回10–12ms/释放1–2ms，故接入GPU路径。上述票均在自有进程/资源清理后释放，不能当最终功能通过。

实体待用户集中真机测试：RD-114，需双端更新才能使用HD；真实Wi-Fi/弱网、手机解码/发热、中文小字与彩色文字、传统/竖屏/切窗/停止和旧端兼容按清单。

## 清理与后续

第一阶段/实现及真机登记提交已保存后，核对无本轮进程、Git跟踪或重解析点依赖，删除本任务`.builds/reverse-desktop-performance`、Android app/core build及本工作区.gradle/.kotlin、Windows dist和临时清理脚本，共14516文件、9454613241逻辑字节；逐一核对路径已不存在。windows/node_modules仅解除指向D:/tool/LinkOS共享依赖的junction，未删目标。原始测试日志/截图/数据/profile/输入摘要文件及APK/EXE均已删除，以上路径仅用于说明执行配方，不再称原始证据可用。共享工具/AVD和日常程序保持；当前primary源码工作区仍被本聊天使用，按此前管理工具的primary保护保留，不强制删除。

后续若发布本修复，先从包含cab66e8的版本构建双端、递增正式版本并按原发布流程校验下载包与同版本双平台公告；当前服务器0.2.33不包含本修复。真实Wi-Fi/OEM/GPU兼容与手感继续RD-114；本轮没有Git推送。
