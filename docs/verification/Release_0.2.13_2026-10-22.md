# 0.2.13 / code16 重新打包与服务器更新

用户要求重新打包并更新服务器。基线 main `b5d97068c298931643a5031f0e11e54969f1f699`，独立 `codex/release-013-driver`；版本实现 `15776d4d413278623f13e85fdcf69369e8e572f8`。包含已合入的可选麦克风驱动官网/重检与其他驱动手选、通知球模式、右键发送/手机收件呈现、更新用户确认。发布双端正式渠道，不手动安装日常电脑/手机，不发布GitHub附件或推送私有源码。

## 第一阶段

FIFO #816：仅递增原八处版本入口到0.2.13/code16，沿用构建/签名/差分/发布器。Android core144通过；assembleDebug/lintDebug成功，lint0错误/43Warning/6Hint。原生组件构建及真实COM加载、Start/RequestSample/Stop、JPEG缩放与黑帧路径通过。TS/Vite与优化NSIS构建通过；APK包名dev.linkos.app、minSdk31、0.2.13/code16与原签名一致（证书SHA256 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`）。

Python差分5/发布契约12通过；安装器8类检测、缺失/异常退出码、宏编译、静默/已装/未知分支通过，mock查询错误仍有既有QUERY噪声，预期catch/20通过。使用生产pinned公钥和minisign-verify0.3验证完整安装包及受签0.2.13，改一字节拒绝；直接编译生产update_delta.rs验证精确Windows重建/错基线拒绝，Python实际Android重建字节一致。两个基线完整包均由服务器不可变0.2.12取回并核对历史SHA；不以运行EXE为NSIS基线。

从同一NSIS提取主EXE与四资源，check-audio-driver.ps1与源码字节一致。实际包内EXE ProductVersion/FileVersion均0.2.13，SHA256 `81f659f42b4bae5f6374506f897fd0411f699283d34a71b191ce2ff09c63b209`；显式 `--test-instance release013-driver` 的API版本0.2.13、网络更新禁用、helper与manual_audio就绪。PID17164停止后释放票。无AVD/真手机或日常安装；未变化业务证据复用驱动#809/#813、通知球#807/#808、收件呈现#793/#798及原更新确认/右键记录，不将其当本轮完整实体通过。

492项受控windows/android/protocol/scripts输入按路径排序、文件CRLF→LF后SHA256，再对紧凑键排序JSON作SHA256：`3f451dd2c4cdd660889b3cd6aa94888963ba06fdd63217def793ffe38afd9623`，构建/验证后与冻结前一致。限定解耦复查通过：版本元数据同步，原更新服务拥有确认/安装与持久状态，原工具拥有签名、重建、原子发布/回滚；无新业务状态、协议、权限或驱动安装。

| 载荷 | 字节 | SHA256 |
| --- | ---: | --- |
| Windows NSIS | 18339066 | 63e66a8a82140c46263a521df72306b3f90772f1e2ce1d360cb974fccf64f99f |
| Android APK | 39197151 | 14b8521f141e2ea7f59901c02ee3c3bc0f7f81cce0518bdd3788b49cc0f9fde4 |
| Windows from-0.2.12 | 18295243 | 0fd1e77d3df028e8542c620094477b2754877b43644b3310af5c295d93d42d02 |
| Android from-0.2.12 | 475066 | 07f3b19eda654d3806290900a1e85ff5114fca76a1aa3864206a6f17a8712939 |

基线0.2.12/code15：NSIS `d8c508ea5b65036885e9502f8401d58fe0f4b05e93a0177f7ffb0dc0b0af44eb`，APK `86a14d5b880cc3e0f85639f8847c21ca73a2463b35b97ef4a9fbdf1f7fca1d96`。客户端仍只在基线匹配且patch较小时选择差分，完整包回退与原签名门槛保持。

## 发布与后续

#819从main `b5d97068c298931643a5031f0e11e54969f1f699`将固定候选 `c2d3f077fa62e6e43e7da0ec427a7e1049ddf380` 快进合入，实际HEAD/干净状态及492项被测输入一致；Git结束后释放合入票。发布继续绑定实现15776d4、#816 passing回执与四载荷SHA，不以文档提交替代被测来源。

#820沿用 scripts/build-release.ps1、package-release.py --base-candidate、server/publish-linkos.py，唯一上传 `/home/ubuntu/linkos-release-013-driver-20261022`，原aurora-release锁下一次执行返回published；UTC **2026-10-22 10:46:48**（洛杉矶 **10月22日03:46:48**）。两latest/两delta公网JSON与候选一致，四文件公网完整长度/SHA与上表一致，服务器四新载荷与两个旧0.2.12完整包SHA一致。公网官网tools-view下载卡片指向0.2.13/code16，公告入口保持；未重试或覆盖已发布版本，无GitHub发布/日常安装/驱动变更。

下载：[Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.13/LinkOS-0.2.13-setup.exe) · [Android](https://nuxusaurora.cn/updates/linkos/android/16/LinkOS.apk)。

真实NSIS全路径、缺失驱动环境/供应商安装/其他驱动实收仍RD-087；通知球/菜单、收件和更新确认等实体矩阵仍RD-065/084–086及原RD-059/060/066。仅“手机作为电脑麦克风”需要虚拟音频驱动，共享耳机及其他功能无需此驱动。VB-CABLE仅推荐，不捆绑/自动安装、不卸载原驱动。

复跑：独立worktree/缓存，先FIFO，Android core:test/assembleDebug/lintDebug、build-media-bridge.ps1及native verify、build-release.ps1；Python两契约、生产pinned签名与真实差分、提取NSIS/隔离EXE API。原始产物清理后从源码和不可变服务器包恢复，不假设旧缓存仍存在。

## 收尾

验证完成后，同一aurora-release锁下核对归属、无符号链接和发布receipt，删除本轮上传目录及唯一回滚备份 `/var/backups/nuxus-homepage/linkos-0.2.13-20261022104648`，共21文件76,386,191逻辑字节，正式新旧版本保留。SSH/下载/部署均结束后#820释放。

本地精确核对无Git跟踪/重解析点/活动占用，删除 `D:/tool/LinkOS/.builds/release-013-driver-20261022`、worktree的Android build/.gradle/.kotlin、Windows dist/gen/release-payload及专属 `AppData/Local/LinkOS/TestInstances/release013-driver`：8162文件2,502,877,772逻辑字节；两共享依赖junction仅移除入口，D盘实际工具/缓存保持。逻辑字节不等于实测物理净释放，原始包/日志/回执/清单已不可用，源码与正式载荷保持。

管理worktree `C:/Users/jacky/.codex/worktrees/release-013-driver/LinkOS` 已归档，archived_worktree附件、磁盘目录不存在及Git worktree登记移除均核对，Git分支/恢复快照保留。#823仅七文档静态收尾并移除本任务活动登记，无新构建/业务或实体测试、日常安装、发布、推送。
