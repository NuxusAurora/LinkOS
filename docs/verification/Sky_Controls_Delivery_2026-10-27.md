# 空岛1.4双端更新 · 2026-10-27

用户明确要求“更新电脑和手机”，复用本聊天独立worktree/分支，基线80e6d98，玩法实现d7c60c8与#1236 API36证据不变。主程序两端已是0.2.29，当前电脑游戏1.3正在运行；手机Huawei PLA-AL10/API31，明确serial3EV0225618004634、User0，主包code32，firstInstallTime 2026-09-28 19:15:11、ceDataInode515924。本轮仅交付游戏双端1.4/code5，保留设置与主程序数据，不推送Git。

## 准备与第一阶段

#1239 Node37、游戏Cargo1/release、Android JVM10/assemble/lint、原组件发布器12项通过。原正式0.2.29 APK经既有SSH只读获取，完整SHA c577b3ac90e03909bc531d90aec986ef1cd104062d17eebf2dd9bcb84b78e3f2；原package-sky-island核相同签名并生成双平台Minisign清单，两个manifest的原公钥预哈希与global签名均独立验证通过。Shell Get-FileHash不可用，已改Python完整SHA校验后通过，不依赖失败的检查。

#1239浏览器只等静态HTML出现，onclick尚未绑定，0席断言失败，未发布/安装。仅修scripts/check-sky-sound.mjs，等待实际handler再操作；#1240真实EXE/14份原素材解码和OfflineAudioContext输出、原生开局3次AudioBufferSource、静音、1280/800布局及无JS异常通过，结合上述未变子范围第一阶段通过。测试游戏/Edge均停止；未扩大为实体听感通过。此为测试就绪条件修正，不改变产品依赖，沿用前轮解耦结论。

| 本轮重新构建载荷 | SHA256 |
| --- | --- |
| Windows 1.4.0 | 4a1b5fca79236b7c0a3ba32a522faade203b405950b21265dca0a41b79541bc2 |
| Android 1.4.0/code5 | 671121825f094941c01af061d86aa07e098a3dc251defe5f39ad83236865825d |

重建产物与前轮源相同但字节不同，发布/安装按本表固定本轮产物，不混用前轮SHA。公告源docs/game-releases/sky-island/1.4.0.md；服务器原主包0.2.29、组件1.3/code4，公告基线SHA2fac38ed55a18571d50da275b6b1b56b268e01e25cdf701a5ffd1f865fd5216c。发布与实际安装状态待后续回执登记。

RD-109全部玩法/OEM/听感/多人仍待集中；本轮将仅按实际更新与版本/启动结果登记对应子范围。缓存.builds/sky-controls-delivery-20261027仅本轮所有，完成后默认清理。
