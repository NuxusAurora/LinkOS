# 0.2.14 / code17 与通知角标裁切修复

用户授权压扁聊天输入栏后发布服务器，追加修复通知角标上方裁切，并明确不跑大量回归。基线 main `5d818c3d7b1b3171e9e912d7262484629537b5ce`；独立 release-014 worktree，实现 `7d46c601227693cbb0a41d680fe338379b530cfe`。包含已合入的36px输入栏、底部留白、收件历史和通知菜单修复。仅发布双端正式渠道，不手动更新日常电脑/手机、不推送源码。

## 修复与必要验证

旧按钮64px边界16..80，角标顶部14/右侧83溢出；黑底预览会掩盖缺角，不能作为通过证据。#864仅复现。#867必要双端构建/签名和差分通过，但实际包内WebView在本机缩放下只有约81 CSS px，固定96px画布仍越界，因此该票最终failed，未发布该候选。临时检查先遇到已占端口、窗口未就绪409；改动态空闲端口/等待窗口，未修改产品状态或其他进程。

最终 `floating.css`：透明按钮宽高为min(96px,实际视口)，64px可见圆面居中，角标/红点相对圆心定位，focus/drag轮廓仍在圆面。96px原生窗口、通知状态/权限/事件归属保持；无深色矩形补角。仅样式与版本元数据，无新业务依赖；限定解耦检查通过。

#872第一阶段通过：Edge的81/96px视口×DPR1/1.5/2.5×浅深色，数字2/99+、红点与展开态，角标边界/64px圆面/透明四角检查；生产脚本 `scripts/check-notification-badge.mjs <fixture-url> <out>`，Playwright路径由LINKOS_PLAYWRIGHT_PATH提供。沿用#867未变化Android assembleDebug/lintDebug及原生COM/Start/RequestSample/Stop/JPEG缩放/缺失陈旧黑帧检查；Android无lint错误，原证书SHA256 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`、minSdk31、包名dev.linkos.app保持。未运行Android core全量、AVD、实体硬件或业务大回归。

最终TS/Vite、优化NSIS与原密钥签名通过；发布契约12/差分5通过。生产pinned公钥验证签名及受签0.2.14，篡改拒绝；生产update_delta.rs验证Windows精确重建/错误基线拒绝，Python双端重建字节一致。基线从服务器不可变0.2.13/code16取回并核历史SHA。实际NSIS内EXE版本/API0.2.14，显式隔离release014d、更新禁用、通知原生96×96；真实WebView可用81×81，角标边界约52.53,6.52..75.53,29.52，完整可见，四角alpha均0。浅色背景实际看图通过。测试只在隔离DOM固定显示角标，无假认证手机；截图时须隔离呈现节点，避免空快照轮询清除夹具。自有实例/CDP停止后释放。

497项windows/android/protocol/scripts受控输入，按路径/CRLF归一和紧凑排序JSON摘要：`7474f26374cac6e062e393de375728e2561afba641b66e55df02e65d6a07217f`，最终构建后核对一致。真实通知、系统DPI/跨屏/拖动/菜单仍RD-065；聊天实体RD-067；实际双端安装/确认/数据保持仍RD-059/060/066，均待用户集中真机测试。

| 载荷 | 字节 | SHA256 |
| --- | ---: | --- |
| Windows NSIS | 18371791 | 6220ed42a65140c5532a5d8ce5f799ff7495fec10fcf583cc3e430454a169c9d |
| Android APK | 39517735 | 4f9e1ffe3c084a5ad315c1fb7ff072efb796c2b1fa0425812fde3288b7b9eb8c |
| Windows from-0.2.13 | 18328017 | 409c0284b8300a4fd8d1fdd8279479cd99e0f2a4cce189b561e36df7b5def5e6 |
| Android from-0.2.13 | 287449 | eabf7e2bf104ff1bb0cbacf161d287ee392cebace149c967fcaf1233eca14399 |

## 发布与收尾

已完成：#877从c578052将固定候选105d238cdf5d0ccdb89134da8ad73b076437e5df快进main；HEAD、干净状态及499输入一致后立即释放。原7d46c60候选未发布，上表为最终集成载荷。


## 最新main同步与最终候选

#875发现main已前进后未执行Git并释放；在设计分支merge --no-commit --no-ff main，逐项保留三处文档双方段落，无源码冲突。最终集成 `77adc44ba1ce4b19581c7bc03b5290eedaf33d57` 包含main `c578052368e9898fb4cffc6e48e2cf7b978d5e4a` 的共享耳机静音。#876 Android assemble/lint及内嵌新APK的Windows签名包重建、生产签名/篡改拒绝/精确差分/四资源一致性/实际包内API和81px透明角标复验通过，最终隔离PID44160已停止。EXE SHA256 `a22ab1338df5d1bb641b84a5b1476f117452ee3ba9d808caf3296013bd3341cf`；499项受控输入摘要 `eb0778ea62181ab9ac6eeee9772576892d99e870089d8d9dad1bb59669465069`，结束一致。八个静音Android文件摘要与#870实测完全相同（fcfdc56b6b770ac3ac16d18a59f68a5ff3f62d3fa55f56c9ec17febf20d94e94），复用其API36五项/core四项；Windows角标未变，复用#872定向矩阵。限定解耦保持原服务/租约与呈现边界，无新业务交叉依赖。RD-047本批静音实体听感亦待集中。


#878原package-release.py绑定77adc44/#876回执，原publish-linkos.py在aurora-release锁下一次执行published，UTC2026-10-22 13:23:20（洛杉矶10月22日06:23:20）。公网两latest/两delta JSON与候选一致，四载荷完整下载长度/SHA与上表一致；服务器四新文件和两个旧0.2.13完整包SHA保持，官网卡片/入口指向0.2.14/code17。无重试/覆盖旧载荷、无日常安装、无GitHub附件/源码推送。下载：[Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.14/LinkOS-0.2.14-setup.exe) · [Android](https://nuxusaurora.cn/updates/linkos/android/17/LinkOS.apk)。

同一aurora-release锁下核对receipt/归属/无符号链接后删除本轮上传/home/ubuntu/linkos-release-014-20261022和唯一备份/var/backups/nuxus-homepage/linkos-0.2.14-20261022132320，共21文件76,584,651逻辑字节；正式载荷保持。SSH/公网下载结束后释放#878。本地清理结果见下方；原始证据已不可用。


## 本地收尾

#879固定48063a9230f06d8bf5d3ca20548bd55d11dd1c6f发布记录已快进main，运行输入未变。发布/下载/验证进程均结束、源码保存后，在正常桌面上下文核对精确绝对路径、归属、无跟踪文件/重解析点/活动进程，删除D:/tool/LinkOS/.builds/release-014-20261022、独立worktree的Android app/core build/.gradle/.kotlin、Windows dist/gen/target及AppData/Local/LinkOS/TestInstances/release014、release014b/c/d/e，共3705文件982,877,361逻辑字节；逻辑字节不等于物理净释放。两依赖junction只移除入口，实际共享Node/.tools及A5 Cargo target保持，未触碰此前安全审查拒绝清理的旧缓存。原始包/日志/截图/回执/验证清单与临时脚本已删除，后续依源码与不可变正式服务器载荷重建。

管理worktree C:/Users/jacky/.codex/worktrees/release-014/LinkOS已归档，archived_worktree附件、磁盘不存在及Git登记移除均已核对，源码/分支/恢复快照保留。#880仅本文件、HANDOFF、RUNBOOK、workbook、feature SKILL、package-delta六文档静态收尾，移除自有活动登记，不增加测试/安装/发布或源码推送。
