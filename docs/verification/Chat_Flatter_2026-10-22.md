# 聊天输入栏压扁及电脑更新

2026-10-22 用户要求更扁，随后授权合入main并更新电脑，明确不跑大量回归。实现4d3a8cf，基线main00bbd4c；仅chat.css将输入框/按钮统一44px、上间距8px，chat.ts默认一行。主窗/浮窗共享，多行内容在框内滚动；业务状态、草稿、键盘、发送、附件、协议和生命周期无改动。纯呈现尺寸调整，无新增依赖或跨模块状态。

## 必要验证

#831构建准备未通过：日常目录没有已提取的配套手机包，未编译或改动生产程序。改取官方0.2.13/code16 APK，39,197,151字节，SHA256 14b8521f141e2ea7f59901c02ee3c3bc0f7f81cce0518bdd3788b49cc0f9fde4与发布记录一致，package-phone-update重新校验包名/min31/证书后嵌入；不安装手机。

#832通过：TypeScript、Vite四入口生产构建及offline release/custom-protocol EXE；既有8条Rust warning，无错误。Edge夹具340/420px各浅/深色，三个控件44px且上下边缘一致，多行滚动、Shift+Enter及无页面错误通过；深色截图已查看。初次临时夹具启动器未等待事件绑定、Vite启动目录不正确而超时，修正临时脚本后通过，产品源码未变。浏览器/Vite已停止并释放票。采用ios-hig-design的44px操作高度和既有层级、avoid-ai-design的局部紧凑布局；不新增装饰或文案。实体Windows系统DPI/跨屏/真实消息与附件仍RD-067，不将夹具算作真机联调；未跑整套回归或Android测试。

候选EXE71,614,976字节，唯一Tauri类型标记UNK→NSS保留原NSIS更新通路；SHA256 3e8bdf11033e36db6b46db8115ab7392b83b78faf63e8ba31863f278df4fad6d。复跑需独立worktree/缓存及FIFO，TS/Vite→cargo build --offline --release --features tauri/custom-protocol --bin linkos，再按正常桌面上下文维护日常安装。缓存暂在D:/tool/LinkOS/.builds/chat-flatter-deploy-20261022；复用已完成A5 target，旧任务缓存不在本轮删除范围。

## 合入与安装

待本轮执行后补记。未发布服务器、未更新手机、不推送源码。
