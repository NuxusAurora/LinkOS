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
| Windows NSIS | 18365957 | d8e18189f8b9446bdadade102d34979f67fb41776fca0f12baae384e5eb9f452 |
| Android APK | 39197151 | e024f1bba78a8caecef92a3f264ecfc50bedffb01a972200b91ab69dd8ee39a1 |
| Windows from-0.2.13 | 18322123 | 09475a33751da229c1ad97499542106f3167f01c132070e673b6773f00cda5a5 |
| Android from-0.2.13 | 42172 | 4fc6059dc64ea936485c7d677b90957f649878efbca196a18692cb138ca2b482 |

## 发布与收尾

待执行：固定候选按FIFO快进main；以实现7d46c60/#872和上表回执运行原package-release.py、publish-linkos.py一次发布，随后核对公网/服务器并清理本任务产物。此行不是发布完成证据。
