# 空岛输入与现成音效 · 2026-10-27

基线d0c23b60a29fbffff265dfbfa3f12d9ed38b18ee，独立codex/sky-controls-sound，实现d7c60c81ae68b74f9611d86c5ddb5c0a5f33e1c3。游戏双端1.4.0/Android code5；主程序、手柄、网络输入字段不变。未发布、未安装日常、未推送。实体统一RD-109，状态待用户集中真机测试。

## 已实现与边界

- 默认/调零坐标(0,0)落在人物躯干发射原点；右杆/体感移动后可发射，既有重合不耗弹/不消耗投掷物约束保持。
- 顶部独立体感开关，v1灵敏度配置迁移v2保留原值、默认开启；关闭状态跨重开保存，写失败不改变运行状态。后台/失焦/设置展开停止采样。操作48dp、状态独立行、窄屏可横滚；手柄圆与标签限制在可用画布内。
- 音量加开火，音量减单次道具，重复按键不叠加；左杆y≤-.55跳跃、y≥-.30或松开重新武装，支持回落再推二段跳。原触屏A/B/Y保留。
- 14份网上现成CC0原始素材共592462字节，来自Kenney Sci-fi/Digital Audio和SpringySpringo换弹录音；原文件未编辑/转码，逐文件SHA、原许可和URL集中[audio/SOURCES.md](../../modules/games/sky-island/audio/SOURCES.md)。用户要求网上寻找后已完全移除自制合成算法。EXE内嵌固定白名单路由，运行无需外网；电脑画面音效可静音。

## 第一阶段证据

最终组合资格#1236 passed，复用未变输入的#1233/#1235明确子范围：

- Node四组37/37：`node --test modules/games/sky-island/{engine,aim,solo,sound}.test.mjs`（PowerShell逐文件展开）。包括素材完整性、真实动作才产事件、有界队列/音源、下载失败和关闭途中迟到解码不回填。
- Rust游戏cargo test 1/1及release构建（#1233），独立CARGO_TARGET_DIR。最终EXE SHA256 `90d74e773ad7cbda268bf3cf93e3bd4f1fbecf71e023f052c9a0bf8712949e14`。
- #1235 `android/gradlew.bat -p android :skyIsland:testDebugUnitTest :skyIsland:assembleDebug :skyIsland:assembleDebugAndroidTest :skyIsland:lintDebug`通过，JVM10/10；仅既有scaledDensity弃用警告。最终同签APK SHA256 `dd9c631ee80bbe91b53a66738ade3b72a3d7cf3ec76d2b1c2202f18de7d7b9fe`。
- 官方LinkOS_API36/emulator-5580，Android16/API36：模块SkyInputDeviceTest+SkyAimSettingsDeviceTest 5/5。实际签名生产宿主0.2.29/code32，参考APK SHA c577b3ac90e03909bc531d90aec986ef1cd104062d17eebf2dd9bcb84b78e3f2；独立SkyGyroHostTests测试APK注入本轮真实签名组件。原分辨率2400×1080及1280×720/font1.3界面/保存/调零检查通过，后者最终修正后再测；`scripts/check-sky-gyro.py --serial emulator-5580 --ticket 1235 --owner sky-controls-sound-20261027 --output <独立新文件>`真实SensorManager yaw/pitch、忽略twist、开关停止/恢复、设置/失焦清理通过。离线传感器边界不伪造在线设备，本轮网络契约无变，不外推多人TLS验收。
- #1236 `node scripts/check-sky-sound.mjs --ticket 1236 --owner sky-controls-sound-20261027 --output <独立目录> --exe <本轮EXE>`：实际隔离EXE路由、原生用户开局手势后3次AudioBufferSource启动，14份原文件真实解码/OfflineAudioContext输出RMS非零、静音后无新增播放、1280/800布局无溢出且无JS异常。大厅通过真实按钮handler建立两人机；开局/静音为可信鼠标手势，不以注入假在线玩家代替。

运行环境沿用RUNBOOK本机JDK21、Gradle8.13、Android SDK与Rust；fixture配方为scripts/fixtures/sky-gyro-host，`-PtestOutput=<独立输出> -PfixtureAssets=<签名fixture>`。安装测试APK需adb显式`-s emulator-5580 install -t -r`，模块runner为dev.linkos.skyisland.test、宿主runner为dev.linkos.skygyro.tests，类名见源码。每次测试先FIFO，冻结代码。

## 失败与更正

#1231仅复用Android10+5及Cargo子范围：原合成波形断言-0/0与离线渲染调度顺序问题；#1232因用户要求网上素材中断，旧合成包作废。#1233浏览器只加入一个人机，开局后无其他事件；#1234曾通过；#1235增加席位断言后确认点击建立大厅不稳定，不能据此称音频失败或整轮通过。最终测试改用真实按钮handler确定两席，开局仍为原生手势，#1236通过。宿主fixture安装路径/缺少-t、模块runner误写均已更正后实际执行。窄屏Y/标签裁切已修复并复验。无未解决第一阶段失败。

## 解耦复查

结论：本轮及直接调用链通过。手机pad拥有按键边缘/摇杆锁存，settings拥有原子配置，EmbeddedSkyIsland仅组合传感器/界面生命周期，无宿主玩法反向依赖。Arena只产有界事实{kind,x}，GameSound不依赖Arena/网络/DOM，注入context/fetch、持有加载取消/缓存/24音源；screen排空并组合。静音/隐藏/退出停止，close取消加载且迟到结果不能回填，失败仍可玩。测试替换音频依赖并覆盖销毁/失败，真实浏览器复核解码和输出；既有screen读取Arena公开状态暂留，未借机重构。音效事件映射与Rust静态素材名单是必要显式部署联系，新增素材需同步两者与来源记录。

实际读取ios-hig-design/widgetkit/activitykit/avoid-ai-design，应用顶部信息层级、48dp目标、可滚动操作与关闭/失焦状态；不引入Apple API。模拟器视觉已查看，PCM/浏览器检查不等于实际扬声器或耳机听感通过。

## 后续与清理

RD-109覆盖真实OEM音量键、陀螺仪方向/手感、多指上推二段跳及多人音效/延迟、扬声器耳机混音和静音。旧RD-105–108保持原范围待测，历史“调零人物右侧”对1.4由本轮替代。

本轮测试EXE/Edge/AVD与自有Gradle进程已结束；日常安装进程8464/28540未操作。#1237将固定候选6d0b851b038ca0f0e5bf074f66455be4fa3bc908从d0c23b60快进main，合入后核对43个变更文件、完整候选tree dc1cc5fe98893c582c98c64a4f26f72c392a0759及干净状态，立即释放。

已核对并删除本任务3593文件/624083560逻辑字节：工作区.builds/sky-controls-sound-20261027（测试包/签名fixture/原始截图日志/下载ZIP/Cargo target）、android/.gradle与.kotlin、android/skyIsland/build及scripts/fixtures/sky-gyro-host/.gradle与.kotlin，全部确认不存在；原始证据不再可用，需要按配方重建。自建.tools及windows/node_modules两个junction仅解除链接，D:/tool/LinkOS共享目标保持。受版本管理的14份原始音效与许可属于源码保留。Codex archive_worktree返回“The task's primary checkout cannot be removed.”，因此保留已保存的干净源码worktree，不绕过管理保护删除；未移动缓存冒充释放。此为逻辑文件长度合计，未宣称实际磁盘净释放量。后续仅文字收尾，不改变已测源码。
