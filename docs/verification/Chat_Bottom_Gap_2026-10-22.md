# 聊天输入栏下方留白与电脑更新

用户要求缩小输入栏下方留白、改完更新电脑，不跑大量回归。实现1892259215bf375c866b6b3052ce05efca0905a1，基线87facde。仅在共享chat.css增加`.chat-notice:empty{min-height:0;margin:0}`：空状态栏原16px最小高度及上下各6px边距不再占位；有内容仍使用原样式和role=status。44px控件、草稿/发送/键盘/附件及所有业务状态保持。主窗/浮窗继续共用，无新增依赖；纯CSS呈现调整。

## 必要检查

#850通过TypeScript、Vite四入口生产构建及offline release/custom-protocol EXE；Edge340/420px各浅/深色四组，空提示0px、悬浮面板底部约10px、三控件44px，错误提示可见且清空后恢复紧凑，无页面错误；深色截图已查看。应用ios-hig-design/avoid-ai-design既有紧凑布局和widgetkit空状态不占无用空间的原则。临时夹具只证明呈现，不冒充手机在线；系统DPI/跨屏/实体消息仍RD-067。本轮不跑大量回归或Android测试。

为保留期间最新main的通知菜单修复与收件历史，同步89ea0d9后，#853再次通过必要TS/Vite/正式EXE与同四组Edge空/错误/清空检查；已查看最新深色截图。合并冲突仅交接/登记文档，逐项保留双方记录，产品源码与该main相比仍只有一条CSS。随后同步main b9e798a仅涉及文档，windows/android/protocol/scripts运行输入与已测89ea0d9完全相同，无需重复构建/测试。集成提交8590ef0，最终源码以本轮合入候选为准。

配套APK沿用官方0.2.13/code16，SHA256 14b8521f141e2ea7f59901c02ee3c3bc0f7f81cce0518bdd3788b49cc0f9fde4；独立副本经摘要及原package-phone-update校验后仅嵌入，不安装手机。最终EXE维持0.2.13及唯一UNK→NSS标记，沿用原NSIS更新通路。

最终EXE71,512,064字节，SHA256 6db897e7c3f756056483c6cef0dd4fd6623c1d43ce664017e280a610cb390370。build.ps1/定向Edge脚本暂在独立缓存；前端与Rust优化构建均成功，未跑Node/Rust整套回归或Android测试。

## 合入、更新与清理

待实际执行后补记。临时目录D:/tool/LinkOS/.builds/chat-bottom-gap-20261022；构建串行复用已完成A5 target，不清理其他任务缓存。不发布服务器、不推送源码。
