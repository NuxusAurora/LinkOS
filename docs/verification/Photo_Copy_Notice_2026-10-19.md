# 照片已复制提示

用户2026-10-19最终要求收到照片且自动复制成功后提示“已复制图片，可以粘贴”；取消自动粘贴到其他窗口。已有手机拍照→电脑图片剪贴板直接复用，本轮不新增协议或系统输入。

基线main c3c085b3ee35c3e0199ce572f1c9a61ad82b90b7，分支codex/quick-sharing，独立工作区C:/Users/jacky/.codex/worktrees/quick-sharing/LinkOS。

本次限定解耦约定：UI只消费原completed/clipboard只读结果；手动复制仅在原命令成功后提示；存储、认证、图片剪贴板写入和请求生命周期保持原职责。首条通知仍按原observed集合去重，照片预览成功不能替代真实复制成功。

第一阶段#615：Windows前端自动回归25/25通过；npm run build的TS及Vite四入口通过；实际Edge headless页面检查复制成功短提示、复制失败不误报、手动复制成功提示、预览失败/重试、设备切换迟到结果、轮询不重复读取、760及360像素宽度通过。宽窄截图已实际查看，短提示完整可读。使用ios-hig-design及avoid-ai-design的现有应用组件原则，仅修改原状态/通知文字，保留布局、角色与控件；不添加装饰或操作步骤。

命令：独立worktree/windows运行npm test、npm run build；Vite --host 127.0.0.1 --port 15437 --strictPort启动后，以Playwright及本机Edge执行tests/photo-preview.check.cjs。夹具明确标记非真实在线设备，未运行ADB、手机或普通客户端，未写真实剪贴板。测试进程/Vite已退出，15437监听数0后释放#615。

包装脚本末尾Get-FileHash在当前PowerShell不可用，导致包装命令退出1；此前三项检查均独立成功。未把包装脚本视为整体零退出，随后certutil独立核对SHA并补全输入证据，无源码修改或重复测试。输入SHA256：peripherals.ts=aa8b5794ba96dff363c89a0c4c4d7ed93620b229a94c3cd354f2be62c9f1df7a；photo-preview.ts=20d026fdd161e918f40365e2b7109669206ff5b087b9af7e553a9aa399252ea0；photo-preview.check.cjs=8633fdb434794ee47c0ab965cdbe2cd0bdf59b6897111fa3c1eba4130c3be786。

限定解耦复核通过：仅peripherals.ts读原结果并调用原复制命令；未改变Controller/Hub、存储、会话、协议及取消边界，原observed去重保持。功能测试通过范围仅前端；Android、Rust和协议未改，未重复构建这些模块，未生成原生EXE/APK或替换日常安装。真实手机/原生窗口及实际Win32复制结果按唯一清单待集中验收。

实现提交a699d567009b6e9a943418bf4a1e2e55e49a9f59；实体仅登记RD-072。源码与上述三输入摘要一致，后续文档提交不改变测试内容。

清理：测试进程已退出、15437无监听，核对准确绝对路径/无Git跟踪/无重解析点后，删除D:/tool/LinkOS/.builds/quick-sharing-20261019及本任务worktree/windows/dist，共25文件/200175逻辑字节。截图、日志、临时运行/清理脚本和原始产物已不可用；node_modules仅删除指向主目录共享依赖的junction，共享依赖保持。后续复跑从保存的源码及上述命令重新生成，不保留安装包或缓存。

#616已将固定候选1d5970b0833bf1b7507967d43068e4844292c1ef从c3c085b3ee35c3e0199ce572f1c9a61ad82b90b7快进main，合入后HEAD/干净状态及三输入SHA与#615逐项核对一致，已释放。独立worktree已管理归档，附件转archived_worktree且原目录和Git worktree登记均已移除；源码提交和可恢复归档保留。#617仅本页文字收尾，不改变运行内容/扩大验收范围；本轮未发布、推送或替换日常客户端，RD-072待用户集中验收。
