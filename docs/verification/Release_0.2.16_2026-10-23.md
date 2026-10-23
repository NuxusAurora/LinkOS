# LinkOS 0.2.16 / code19

用户授权将最新胶囊交互推送现有服务器，并同步公告。基线main `4f7c83b8b15560207c49b0ae7672fdd94ad1f4f8`，独立codex/release-016，实现 `34662a560d93897807aecdd21672be53edebeff7`。本轮仅递增原八处版本并新增对应公告源docs/releases/0.2.16.md；包含已合入A5内容缩略图、复制触发及胶囊粘贴交互，未变功能沿用#897/#901/#907。真实Huawei Chrome自动复制仍失败待兼容复测，不以发布覆盖RD-089；本轮不更新日常客户端、不发布GitHub或推送私有源码。

## 第一阶段

#911通过：JDK21/共享Gradle、独立双APK与lint（0错误/43警告/6提示）；原minSdk31、包名及签名证书SHA256 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`保持。TS/Vite四入口、原生COM激活/实际Start/RequestSample/Stop、二维内容/JPEG缩放/缺失陈旧黑帧通过；Python publisher12/差分5通过。更新原公钥验证本轮NSIS签名/受签版本/篡改拒绝，Rust最终实际差分与错误基线/截断向量2+1通过；Python双端精确0.2.15→0.2.16逐字节重建一致。

官方LinkOS_API36/emulator-5580 Android16/API36本轮主/测试APK：CopyGestureDeviceTest2、UpdateSettingsDeviceTest1及PackageDeltaDeviceTest真实APK差分/版本/原签名集合1通过；成功状态截图已看，原App可见且不展开。该复制测试使用协议适配器ACK，不是真配对电脑。真实NSIS提取EXE的FileVersion/ProductVersion及隔离release016本机API均0.2.16，更新禁用，停止实例并清理reverse、恢复overlay app-op及关闭自有AVD后释放。

构建准备问题均无源码修复：首次旧APK的SCP读传输断连留下部分文件，由HTTPS Range补齐并核正式0.2.15 SHA；未完整旧包的预打包拒绝。随后Tauri缺portable Cargo环境，明确加入.tools/cargo、RUSTUP_HOME；实际签名构建成功后，复制的A5 Cargo缓存含旧0.2.14 NSIS导致包装器exactly-one守卫拒绝，明确只选新0.2.16 EXE和sig导出，并逐项验证，未重签旧包。启动器依赖Path.is_junction需既有Python3.12，首次3.11调用在启动前拒绝，改既有3.12后通过；API状态目录为实例/state。功能源码未改，508项受控输入结束核对不变。正常发布仅允许最终本版本固定载荷，不将这些准备失败当发布成功。

| 载荷 | 字节 | SHA256 |
| --- | ---: | --- |
| Windows NSIS | 18440754 | 09d5d375bf30f21e656526346c9a82eaf7698bb0e690fcafcf24a422efae6b5a |
| Android APK | 39213683 | 1663f068fd28761afef020af20c66a892a138a87c566cf8888faf0f65021a998 |
| Windows from-0.2.15 | 18396968 | 38cec6d5dde31f9a2b9f63757c7605d9dc751a2b3c8a35d70d576464dac72df4 |
| Android from-0.2.15 | 475179 | 671e60cce8ab58c1ccc6cbbff8d7c9c0378b1eb547f7a1d9e707a4974615a195 |

原正式0.2.15基线完整SHA来自历史发布记录并重新核对：Windows c31ed11a5b1050f864acd82c96978c4a6c8094a7a9ecd39312d0e2c6b652b5c0，Android dd383cfcd3c56cfe77425bb1abe25043ac495b3a9e94562c015926aeda0d1dc5。NSIS内EXE ed2267052e6551606225cc5a7810a6a7fbe76c8078cadde398021ac65eaf518d/71,767,552字节。Windows patch仅少43,786字节，不夸大节省。

限定解耦复查通过：版本仅沿既有打包/签名契约进入构建；业务与协议无变化，现有发布器拥有固定集合/摘要/原子切换/回滚。公告只从本仓库同版本Markdown生成新article，保留旧公告与资源/样式；有界单页指纹守卫部署独立使用aurora-release锁，不修改其他作品或通用官网源码。旧官网首次入口部署器不重复执行。

任务独占根D:/tool/LinkOS/.builds/release-016-20261023；Cargo缓存从A5 target复制后只写本任务target，共享Node/.tools为junction，JDK/Gradle下载复用。实际导出、合入、发布和清理见下述记录。

#912最终导出通过：package-release.py绑定34662a5/#911及上表四SHA，再生成并精确重建双patch、publisher.validate通过；同版本公告新增article后去掉该article，原官网页面逐字节保持。旧公告原SHA51afaff8d0dc0c0164f538788e991d4affc146134a256374c8ed537dc832e2cf，新公告SHA6da2bc46aaf1bd5a38d5fc680d1b70ddea4e47572910f95d5825ce703cf33381，Markdown源SHA0b59abd7e1b71c125183c802ea87cdcc0a9dfc0d9701d648164065759d00db94。发布不重跑官网首次入口脚本，单页采用原版本目录/页面摘要守卫、同锁备份/原子替换/HTTPS校验及失败回滚。

## 正式发布与核验

#913将main4f7c83b快进到固定候选6eed15401098e5e5a6261d06501363480da42ceb，HEAD/干净状态及508运行输入与#911一致后立即释放。#914原publisher在aurora-release锁下一次published，UTC2026-10-23 11:17:39（洛杉矶10月23日04:17:39）；两latest/两delta JSON和四公网完整下载长度/SHA均与上表一致，服务器新四载荷及旧0.2.15两完整包完整SHA保持。Android首次下载达到180秒上限留下部分文件，以HTTPS Range补齐相同对象后完整摘要通过，无重发/覆盖旧载荷。

同票仅LinkOS公告单页按51af旧指纹守卫追加0.2.16，6da2新SHA与同源Markdown内容、Windows0.2.16/Androidcode19下载一致，原首次发布/资源/样式逐字节保持。首页index→app→tools-view的0.2.16缓存链、LinkOS对应双平台下载及公告入口均通过公网核对；浏览器打开超时，本轮没有声称公告视觉验收通过。没有改通用官网源码或其他产品，后续公告仍须读取实际在线页面保留历史，不能用首次生成器覆盖。

下载：[Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.16/LinkOS-0.2.16-setup.exe) · [Android](https://nuxusaurora.cn/updates/linkos/android/19/LinkOS.apk) · [公告](https://nuxusaurora.cn/projects/linkos/updates/)。本轮未手动更新日常两端、GitHub附件或私有Git；实体更新/组件/常用App矩阵仍RD-059/060/066/088/089，发布不能覆盖Huawei Chrome自动触发失败。

## 清理

同aurora-release锁下核对本轮receipt与源码/四新两旧完整SHA、精确绝对路径和无符号链接，删除唯一上传/home/ubuntu/linkos-release-016-20261023、公告暂存同名-announcement及唯一/var/backups/nuxus-homepage/linkos-0.2.16-20261023111739，共25文件76,646,516逻辑字节，正式新旧包和公告保持；SSH/核验结束后释放#914。

本地测试实例/AVD和构建均结束，确认main包含候选、lease stopped、精确目标无Git跟踪/重解析点后，删除任务独占根、worktree Android app/core build/.gradle、Windows dist/gen/target、SDK配置/artifacts及独占release016 profile，共8730文件3,066,955,923逻辑字节，均确认不存在。两共享依赖junction解除，原共享Node/.tools/Gradle及A5 target保持；未扫描/清理他人任务。原始包/截图/回执/临时单页部署脚本与备份均不可再用，后续按本记录、原构建配方和受控公告Markdown重建。逻辑字节不等于测得物理净释放量。

管理release-016 worktree已归档，archived_worktree附件、磁盘目录不存在和Git登记移除均核对；源码历史/恢复快照保留。#915仅本记录、HANDOFF/RUNBOOK/workbook与两维护入口的静态收尾，自有活动登记结束，不增加业务测试、安装、部署或源码推送。
