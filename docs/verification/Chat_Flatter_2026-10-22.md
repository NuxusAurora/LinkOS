# 聊天输入栏压扁及电脑更新

2026-10-22 用户要求更扁，随后授权合入main并更新电脑，明确不跑大量回归。实现4d3a8cf，基线main00bbd4c；仅chat.css将输入框/按钮统一44px、上间距8px，chat.ts默认一行。主窗/浮窗共享，多行内容在框内滚动；业务状态、草稿、键盘、发送、附件、协议和生命周期无改动。纯呈现尺寸调整，无新增依赖或跨模块状态。

## 必要验证

#831构建准备未通过：日常目录没有已提取的配套手机包，未编译或改动生产程序。改取官方0.2.13/code16 APK，39,197,151字节，SHA256 14b8521f141e2ea7f59901c02ee3c3bc0f7f81cce0518bdd3788b49cc0f9fde4与发布记录一致，package-phone-update重新校验包名/min31/证书后嵌入；不安装手机。

#832通过：TypeScript、Vite四入口生产构建及offline release/custom-protocol EXE；既有8条Rust warning，无错误。Edge夹具340/420px各浅/深色，三个控件44px且上下边缘一致，多行滚动、Shift+Enter及无页面错误通过；深色截图已查看。初次临时夹具启动器未等待事件绑定、Vite启动目录不正确而超时，修正临时脚本后通过，产品源码未变。浏览器/Vite已停止并释放票。采用ios-hig-design的44px操作高度和既有层级、avoid-ai-design的局部紧凑布局；不新增装饰或文案。实体Windows系统DPI/跨屏/真实消息与附件仍RD-067，不将夹具算作真机联调；未跑整套回归或Android测试。

候选EXE71,614,976字节，唯一Tauri类型标记UNK→NSS保留原NSIS更新通路；SHA256 3e8bdf11033e36db6b46db8115ab7392b83b78faf63e8ba31863f278df4fad6d。复跑需独立worktree/缓存及FIFO，TS/Vite→cargo build --offline --release --features tauri/custom-protocol --bin linkos，再按正常桌面上下文维护日常安装。缓存暂在D:/tool/LinkOS/.builds/chat-flatter-deploy-20261022；复用已完成A5 target，旧任务缓存不在本轮删除范围。

## 合入与安装

#835将main从00bbd4c快进至固定9a3bd8cfe572b1ed1c40ee2864a58d92a20761e3，合后HEAD/干净状态核对通过并立即释放；#832至候选间仅文档改变，运行输入不变。

#838正常桌面API确认业务空闲，通过进程句柄核对并停止旧日常PID26288；当前用户/SYSTEM私有ACL下备份原状态/收件/程序，逐项摘要一致后原子替换EXE。首次维护脚本尝试读取运行中的desktop-profile.lock被拒，发生在停止旧进程之前；将运行锁与local-api.json一同排除出持久文件核对后成功，没有回写用户设置。

实际普通PID49340，C:/Users/jacky/AppData/Local/LinkOS/linkos.exe，0.2.13，物理EXE SHA与上文候选一致。48个持久文件保持，其中47个逐字节一致、trusted_devices.json仅last_seen正常变化；原server_id/identity/名称/设置与1条可信绑定保持，原手机Wi-Fi已重连。原29个收件、153,223,842字节逐项路径/大小/SHA保持；其他安装组件、卸载器、开机/卸载登记与自动更新enabled=true保持。运行任务历史由1重启为空是既有内存模型，磁盘文件保持；本次不宣称收件历史持久化或实体消息/系统DPI验收通过。安装/验证进程已结束，#838释放，日常程序留运行。未发布服务器、未更新手机、不推送源码。

## 清理与最终交接

锁外清理本次独占缓存104文件710,146,717逻辑字节（临时包/官方APK/私有备份/维护脚本/原始资料）及worktree前端dist17文件191,391字节，合计121文件710,338,108逻辑字节；两路径均确认不存在，不报告净磁盘释放量。自己的node_modules junction已解除，共享依赖及旧A5 target保持，旧任务被策略拒绝的缓存不在本轮删除范围。管理worktree已归档且磁盘/Git登记均移除，可恢复Git快照保留；原始任务资料已删除。#841仅本轮五份交接/指导/登记文档收尾，无新构建或测试。
