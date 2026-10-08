# Workbook

历史集中真机验收#170/#171已结束，原产物和证据保留，当前工作登记如下。

## task: peripheral-session-fixes-20261008
- 负责人：当前聊天；主代理
- 开始/更新：2026-10-08T03:00:00-07:00（启动时间近似）
- 状态：实现69f887c/第一阶段#190完成，文档提交及FIFO main合入准备中；基线main333315c，codex/peripheral-session-fixes
- 正在做：保存维护指导/验收证据，RD-036–038登记本版待集中真机复测，静态核对最终候选。
- 为什么：RD-038目录列表失败；RD-036–038关闭后台胶囊后进入外设页断连。
- 涉及范围：PeripheralController/Protocol、PhoneFolders/SharedStorageFolders/PhonePeripherals、LinkRuntime/MainActivity/PeripheralActivity、Windows目录翻页、相关回归与维护/交接文档。
- 共享资源：同仓库FIFO、官方AVD、只读复用现有工具及依赖；不替换正式EXE或真机应用。
- 独立缓存区：D:/tool/LinkOS/.builds/peripheral-session-fixes/task-cache；产物/证据留在本worktree artifacts/peripheral-session-fixes。
- 当前改动/影响：完整4096字节帧分页/根层继续加载，页面owner与500ms退出清理；core63/Rust41/前端2/AVD目录导航7及最终实际TLS相机生命周期1+宿主1通过，首次桥超时未重现记录保留。正式EXE/真手机未更新，不推送。
- 解耦约定：core协议拥有完整文本帧预算及编码；系统目录适配器按预算分页并保留offset/能力校验。应用组合层拥有前台页面与系统选择器暂留，PairingController仍只接收是否活跃，后台服务单独登记；UI只发请求/读快照。取消、销毁、全部页面退出及后台服务停止必须释放各自归属，不引入权限/信任或协议放宽。
- 协作提示：全部实现/测试在独立worktree；main及其他分支原改动保留。测试等待/执行期间冻结源码。
