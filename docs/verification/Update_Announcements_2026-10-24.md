# 应用内更新公告与本次更新说明

用户要求 EXE/APK 在设置→更新增加独立公告板块，并追加检测/下载新版时显示“本次更新了什么”。实现 `9135fc20cdd05f2d0738e72e69041e2f13049baa`；从 main `980204d` 独立开发，实施中合并 main `b257a02` 的相册修复，随后仅同步 `537023b` 三份交接文档，保留双方历史。维护入口集中于[更新指导](../../.agents/skills/linkos-feature-maintenance/references/package-delta.md#应用内公告与本次更新说明2026-10-24)。

## 实现与边界

- 两端更新页增加独立“更新公告”：同一 `docs/releases/*.md` 随包离线展示，按数字版本倒序，最新展开、历史折叠。目前六篇，兼容首次发布标题后缀及无平台标题的旧公告。
- 新版提示和下载/合成/校验/安装等待阶段显示目标版本说明，进度和操作优先，长说明可滚动。Windows 使用既有 updater body，Android 从目标 Windows 版本现有不可变 latest.json 只读 notes 并匹配版本；显示失败不阻断更新。Android 原六字段清单保持，兼容严格旧客户端。
- 发布打包从对应版本公告生成原 Tauri notes，标题版本一致、正文8KiB、只读清单16KiB、Android可选读取五秒，无重定向。正文仅纯文本，不执行HTML；更新说明不授予下载/安装权限。现有签名、业务忙门槛、用户确认和系统安装确认保持。
- GET `/v1/update` 添加只读 notes；原 CLI `scripts/desktop-api.py --state-dir <实例state> --path /v1/update` 已在隔离实例读取成功，原认证/loopback/实例禁用保持。

## 第一阶段结果

最终通过范围为 #1016 有效自动/构建/原生检查、#1017 最终API36七项与公告交互、#1018 深色按钮修复后的前端/EXE重嵌，以及 #1019 仅同步文档后的输入复核；各票只覆盖所述范围。

- 自动：Node **38/38**，Android core **151/151**；Rust `cargo test --release update` **21通过、2条件忽略**（正式签名包校验及精确差分基线，本轮无正式候选）；Python发布公告检查 **3/3**。TypeScript/Vite、两APK、优化release/custom-protocol EXE均构建成功，Android lint **0错误**；既有弃用/未用代码警告保留。
- APK资源：六份 `assets/releases/*.md` 与唯一源逐字节一致。API36官方 `LinkOS_API36 / emulator-5580`、Android16/AOSP x86_64、1080×2400/420dpi，断Wi-Fi验证离线公告、展开/收起、下载说明、提示不自动安装、说明缺失不阻断offer、关闭后迟到说明拒绝、并发与进度；最终 **OK (7 tests)**。浅色/字体1.3下载说明另 **1/1**，深浅截图已实际查看。
- Edge：360/1000px浅深四组公告、历史折叠/键盘、纯文本/空状态、对应目标说明、下载持续显示、无说明及清空；原 update-consent/update-progress通过。360px深色长公告弹窗约512px高、内部滚动，操作未裁切；最终按钮使用深色字/浅蓝底，颜色断言和实际截图通过。
- 原生：#1016完整EXE在 `--test-instance announcements-20261024` 启动，实际嵌入前端的设置导航/六公告/当前版本/折叠/深色及原生API notes字段通过；测试实例仍不联网检查或安装。#1018仅修CSS后重新嵌入完整EXE，运行Rust/Android/发布代码与已验版本一致。
- #1019核对全部 windows/android/scripts/protocol/docs/releases 相对实现提交无diff，20关键构建输入Git blob一致，复用有效证据；没有因主线三份文档更新重复设备测试。

最终构建身份（本地开发版本仍0.2.18/code21，未发布）：

| 项目 | SHA-256 |
| --- | --- |
| EXE | `8a77c2fb59de602423e72a33959334954e9a9ac887fb6cc5113ae3b93eb125f6` |
| debug APK | `c5a17bd6cce2e2fa39967843bd48be5ee0e670b0884e22aabf2308731751d154` |
| 20项关键输入Git blob映射摘要 | `2320e7affca02acf955ab774d3c0d269f0bc02c6ada19a08819710ab01ba3542` |

## 复跑入口

先按共享FIFO从设计工作区领号。复用现有Node依赖、JDK21/SDK36与下载缓存；任务独立Cargo目标及Android工作区输出。公告源属于构建输入，不能仅比较windows/android源码树。

- `node --test windows/tests/*.test.mjs`；`npm --prefix windows run build`。
- `py -X utf8 -B scripts/check-release-announcements.py`。
- `cargo test --manifest-path windows/src-tauri/Cargo.toml --release update`；`cargo build --manifest-path windows/src-tauri/Cargo.toml --release --features tauri/custom-protocol`。
- Android Gradle `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`。
- Vite独立端口下设置 `LINKOS_UI_URL / LINKOS_UI_OUTPUT / PLAYWRIGHT_MODULE / LINKOS_BROWSER`，执行 `windows/tests/release-notes.check.cjs`、`update-consent.check.cjs`、`update-progress.check.cjs`。
- 显式 `adb -s emulator-5580` 安装本轮两APK，运行 `ReleaseNotesDeviceTest,UpdateConsentDeviceTest,UpdateProgressDeviceTest`；预览断网及深浅/大字时先记录并最终恢复设置。

## 失败更正与清理

#1012漏读带“首次发布”后缀的首篇公告、Windows相对bat启动失败，修正标题兼容与绝对路径后重排。#1013旧公告不必带平台标题，修正测试假设；Android复制任务未进入依赖图，补preBuild显式依赖；用户追加本次更新说明时停止自有未完成Cargo并释放。#1016浏览器单数选择器遇新增正文、Android折叠断言未等待Compose帧，均仅修测试后#1017通过；实际设置页折叠另独立验证通过。#1017视觉发现深色主按钮对比不足，#1018修正并重建EXE通过。临时长公告脚本误用不存在的Playwright方法，已终止自有浏览器树、改用bounds并验证，无产品代码变更；不将这些失败记作通过。

所有自有EXE/Vite/浏览器/仪器进程已结束，唯一实例reverse合作移除；AVD停止，原Wi-Fi/夜间模式/字号恢复。#1021已删除9371文件、2,133,254,167逻辑字节的任务包/编译缓存/原始日志截图XML、Android输出、Vite输出和独立测试profile，两个junction仅解除自身，共享目标保持。实际profile位于Codex/MSIX的LocalCache/Local/LinkOS/TestInstances/announcements-20261024，清理前已解析并核对该唯一物理路径；不是日常身份目录。#1021临时启动日志因AVD延迟退出出现WinError32，旧票“另删日志”表述不准确，#1022确认释放后补删两日志12,623逻辑字节，并清除AVD本轮固定XML/PNG及五张进度夹具截图，核对不存在后停止。以上仅为逻辑文件字节，不宣称磁盘净释放量；原始产物/资料不再可用，复验须按源码重建。

#1020将固定 `7501845265060c32f16f97fb801bfd2ac8c78ba5` 从 `537023b` 快进main，指针/干净状态与20实际构建输入核对通过，立即释放合入资格；本轮未推送。自有登记已清除，缓存根及生成目录确认不存在。管理归档工具返回“The task's primary checkout cannot be removed”，未绕过保护或强删；`C:/Users/jacky/.codex/worktrees/update-announcements/LinkOS` 仅保留干净源码checkout，附属登记/分支及Git历史仍在，共享依赖、正式载荷、日常安装及用户数据保持。#1023仅静态文档收尾，不增加功能验收范围。

## 解耦复核与第二阶段

**限定解耦通过**：仅本次展示→只读快照/随包资源→现有更新服务/发布公告源的单向关系；没有UI反向进入签名/信任/设备服务，没有新共享可变状态、后台轮询、安装入口或权限。网络、候选状态和并发归原更新服务，资源生成归构建，显示失败隔离，Android生命周期状态由Composition/原app scope分别管理；已核对取消/关闭及迟到结果。既有更新服务与组合层保持，不扩展历史重构。

应用 ios-hig-design 的原设置层级/语义字号/48dp操作/深浅色，avoid-ai-design 按既有组件作局部调整，使用分隔与版本列表，未新增营销说明或装饰卡片。技术检查与实际预览分别如上。

真实厂商设备、大字/触控/系统更新提示及下一正式版本从公网检测→下载→安装说明保持，统一 **RD-095 待用户集中真机测试**。本轮未签名发布新版本、未修改服务器/已发布公告、未覆盖日常EXE/手机、未推送源码；开发构建不等于真实下一版本更新已通过。
