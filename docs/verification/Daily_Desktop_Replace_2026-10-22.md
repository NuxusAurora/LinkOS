# 日常电脑程序替换

2026-10-22，用户授权从已验证源码构建并替换日常程序，保留原身份、绑定及收件。本轮无业务源码改动、手机安装、公开发布或推送。

## 来源、构建与运行

固定源码 `950aebc8e8f7edd0736eefea24b3443005e42b01`，相对已验证集成7eb0df6仅文档变化；沿用#779/#780/#781/#782证据，不重复功能回归。从git archive提取独立源码，698文件在构建后逐字节等于固定快照；未修改main源码或其他worktree。#785全局独占票内，独立Vite/TypeScript及离线优化release构建通过（8条既有警告），命令为`npm run build`、`cargo build --offline --release --features tauri/custom-protocol --bin linkos`，独立CARGO_TARGET_DIR。

保留正式0.2.12/code15配套APK（SHA256 `86a14d5b880cc3e0f85639f8847c21ca73a2463b35b97ef4a9fbdf1f7fca1d96`），通过现有package-phone-update脚本验证包名、版本、minSdk及签名并重新嵌入原ADB资源。原生helper/DLL源码未变化，复用原安装组件；仅候选EXE的唯一Tauri包类型标记UNK改为NSS，保持原NSIS更新路径，不改签名验证或发布渠道。本次是同版本本地程序替换，不覆盖公开0.2.12载荷。

候选及实际运行EXE为 **71,461,376字节**，SHA256 **`befb3c07cc3633b8756ffde6260a822d840114c8f3ca182529a864121eac73e1`**。显式隔离实例daily-replace-785启动、runtime实际SHA/API0.2.12及合作退出通过，runtime=stopped且API描述符移除。

## 原位备份与数据核对

普通桌面API先确认无活动传输、共享音频、外设、投屏及更新；以实际进程句柄核对原PID5116和安装路径后精确停止。停止后在当前用户/SYSTEM ACL保护的私有目录备份原程序、43个持久文件及全部收件，备份逐件SHA验证后才暂存并原子替换唯一主EXE。未调用会关闭原通道偏好的connection/stop，未重绑、清数据或回写旧设置。WebView、camera和clipboard-media运行缓存原位保留，API凭据和锁不作为持久备份恢复对象。

- 实际普通新PID **32416**，路径 **`C:/Users/jacky/AppData/Local/LinkOS/linkos.exe`**；普通桌面上下文的物理文件版本 **0.2.12.0**、API **0.2.12**及EXE SHA一致。工具宿主PowerShell虚拟化视图曾报告旧0.2.9，未据此回退；独立桌面上下文直接读取实际文件版本消除了歧义。
- 原43个持久文件保持；仅trusted_devices.json的last_seen正常更新，剔除该时间字段后逐项相同。原server_id、identity.dpapi、电脑名称、1条绑定、公钥/权限及原配置保持，原手机已自动恢复连接。
- 原收件目录保持；**29文件、153,223,842字节**，相对路径/大小/SHA全部相同。替换前聊天和传输任务列表为空，不声称验证了非空内存历史跨重启保持。
- 原helper、摄像头DLL、安装脚本、卸载器及其他原安装文件逐字节保持；没有重新注册全局摄像头。原自动更新enabled=true保持，新notice/target_version字段和shell-send API证明实际运行新集成代码；右键注册available/enabled/registered均true，HKCU LocalServer32指向原安装路径。

#785通过后释放，仅正常日常程序继续运行。没有新增实体发送、Explorer菜单交互、视觉/声音或手机升级验收；RD-084/085及其他唯一真机清单状态保持，不把注册成功当作真实右键发送通过。无业务改动，未引入新的依赖边界，沿用已验证实现的限定解耦结论。

## 清理与交接

在main维护锁外清理自有构建、源码快照、原始回执/备份/脚本、测试profile及本轮意外生成的两个Python缓存；先移除唯一依赖junction，确认共享node_modules保持，再核对精确路径、无重解析点/Git跟踪和无活动依赖。共删除 **5127文件、2,532,396,597逻辑字节**，非实测磁盘净释放量。任务根`D:/tool/LinkOS/.builds/daily-replace-20261022`、daily-replace-785 profile及两个缓存目录确认不存在，原始证据/临时备份不再可用；实际安装、原身份和用户收件保持。本轮使用独立源码快照，未创建需回收的worktree。

#786文档票在编辑前以not-run释放以先在锁外清理；#787仅维护本记录及相关文档、移除活动登记并本地提交，无新增功能测试或推送。
