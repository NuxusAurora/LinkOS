# 电脑工作台与文件快捷操作

设计与能做/受限项统一见 `docs/plans/Vivo_Experience_Alignment.md`。工作台增量包含Windows桌面工作台、设备拖入、最近文件与收件排序/终态；后续右键Shell发送独立维护于[shell-send](shell-send.md)，阶段按本轮交接。本指导不取代相应验证记录与唯一真机清单。

## 源码与边界

- `windows/src/main.ts`组合唯一导航/目标与已挂载的聊天、传输、剪贴板等模块。`phone-shell.css`仍是主窗专用样式：≥860px左侧导航、设备与内容主区/工具次区；窄屏底部导航。主窗样式不控制小球或媒体窗口。
- `peer-context.mjs`仍拥有不可变呈现选择；导航、设备切换、hover不启用功能或发起采集。长设备名两行截断，title保留全文；现有短状态与无障碍名称保持。
- `device-drop.mjs`只拥有原生拖入的命中检测、发起目标和高亮。Tauri位置为物理像素，除以devicePixelRatio后与设备卡DOM bounds比较；离开/取消/销毁清高亮，卡片外或页面隐藏/模态打开时不发送。拖动中目标变化必须重新拖入。上限沿用1–20件，原生路径不通过HTML/消息注入。
- 主窗`onDragDropEvent`仅注册一次，beforeunload取消；迟到注册的promise同样被解除。发送调用唯一`mountChat().dropped(paths,true)`，复用已有顺序、任务终态/断连/错误停止与save_file_path分流，不复制传输状态机。小球原路径保持。
- `recent-files.ts`只读取原`recent_files`最多5项元信息，显示文件后缀、名称、大小与发送按钮；文件正文不读取，不增自动索引。显式刷新；失败清旧列表并可重试；离线禁发，名称用textContent。发起时固定当前手机，通过同一聊天发送器调用原send_file_path；原文件上限/可信会话/路径校验在业务层执行。
- `transfer.ts`既有快照与打开命令保持，历史按updated_at降序，增加已发送/已接收/未完成/取消/拒绝的文字终态。打开/定位仍仅完成接收且具location时可用，不接受UI任意路径。

## 更新与验证

先按测试队列取号；Windows Node回归包含`tests/device-drop.test.mjs`的物理坐标、卡片外释放、取消、目标变化、离线、批量上限、销毁和失败。`npm run build`验证所有前端入口与TS。

`tests/desktop-shell.check.cjs`对明确标记的`tests/ux-preview.html`夹具执行真实前端：侧栏/三入口、草稿与目标隔离、最近文件发送/失败/文本安全、原生事件适配、收件结果排序、360/720/1440、长名称、深浅/缩放/减少动态效果。PLAYWRIGHT_MODULE、LINKOS_BROWSER、LINKOS_UI_URL、LINKOS_UI_OUTPUT均使用本任务路径。夹具原生事件是模拟回调，不证明Windows OLE拖入/真手机实收通过；不得把夹具设备放入正式入口。

每次改动核对：主窗无第二套聊天/文件Controller；选择目标不授予业务权限；发送绑定正确设备；切页不结束真实任务；无订阅或迟到异步更新泄漏。真实Explorer/DPI/缩放、手机相册与Download落点、多件/断连/忙碌及视觉集中到唯一清单。A4 Shell集成必须另行补齐命令转交、实例隔离、可关闭注册、卸载和真实验收，不能只写注册表后声称完成。
