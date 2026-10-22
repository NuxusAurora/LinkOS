# 0.2.12 / code15 相册修复与电脑工作台发布

用户要求打包发布更新并更新当前安装，明确选择仅这台电脑；双端渠道提供新包，不代理手机安装。版本提交`6f9cbf563ad4d9f1ec79b3c039043b072b2a080f`，基线`f1f2d46`包含媒体修复88c593b与桌面工作台6868616/59a9034；shell-send尚未合入不纳入本版。不推送私有源码。

## 第一阶段

仅递增八处版本入口，沿用原签名、版本校验、差分重建、发布器与正常桌面维护。#763完成Android assembleDebug、原生组件、TS/Vite及优化签名NSIS，APK包名/minSdk/0.2.12/code15及原证书一致，Python差分5/发布12通过；其最初整体计划签名/差分验收移到独立小验证器，故以not-run关闭，不单独称完整第一阶段通过。#764补齐：原pinned公钥/生产minisign-verify0.3校验受签0.2.12、完整包及改一字节拒绝；直接编译生产update_delta.rs验证精确Windows重建和错基线拒绝；Python真实Android重建SHA一致。两票合并构成发布所需第一阶段通过。

从同一签名NSIS提取主EXE，ProductVersion/FileVersion0.2.12。真实release EXE显式`--test-instance release012-20261021`隔离启动，API版本0.2.12、网络更新禁用通过；本实例/专属profile和构建守护进程已清理，无AVD或手机安装。未重复未变化的业务回归：媒体功能沿用#756，桌面工作台沿用#739/#750，实体/OEM、真实选择器及OLE等仍唯一清单待测。

470项规范化生产/构建输入在构建及验证后保持，汇总SHA256 `28ee159b09e82875a2cf93cc2fa184b1d28b77966dcdb9134a6415efb832f714`。限定解耦复查通过：版本元数据与原构建/签名/差分/更新服务归属保持，无新增业务状态、协议或权限。发布说明见`docs/releases/0.2.12.md`。

| 载荷 | 字节 | SHA256 |
| --- | ---: | --- |
| Windows NSIS | 18294709 | d8c508ea5b65036885e9502f8401d58fe0f4b05e93a0177f7ffb0dc0b0af44eb |
| Android APK | 39180767 | 86a14d5b880cc3e0f85639f8847c21ca73a2463b35b97ef4a9fbdf1f7fca1d96 |
| Windows from-0.2.11 | 18250850 | 5cdd46d46dbc6d226f6314418de0b8d042e145e18d006df9f7f138c7683b37d3 |
| Android from-0.2.11 | 42181 | ac75270c2b5d1159c93611d1827e9c80b3545e2b5c5048b976ecdc91c3d174e4 |

差分基线为不可变0.2.11/code14，SSH取回并核对NSIS `72bd2b7ec9a4cd752382d01e4e1329b048402db82264e99eea5dff13f838c321`、APK `84c57a7652bd24bd6f4471ec8dc7e6e3f506bea4a3ceb129488ba4be992edc80`。Windows差分接近完整包，Android约42KB，客户端仍按匹配且更小时使用，原完整回退不变。

## 发布及安装

#767把固定候选`b5361139d3812b2f35b86dbcee4d912e74930691`从main `f1f2d46b45c839741f8fe1038001583ad542f33c`快进，main及干净checkout核对通过，全部运行输入与已测6f9cbf5相同，立即释放合入锁。

#769经原publisher及aurora-release锁一次发布成功，UTC **2026-10-22 07:05:57**（洛杉矶10月22日00:05:57）；两latest/两delta公网JSON与候选相同，四完整公网载荷SHA及服务器四新载荷/两旧0.2.11载荷SHA通过。首次代理读APK和Windows patch在240秒超时，APK续读又遇TLS close_notify中断；保留partial后使用正常网络直连、保留TLS校验的HTTP断点续传补齐，两文件完整长度/SHA最终一致，没有重新发布或覆盖版本。

GitHub [v0.2.12](https://github.com/NuxusAurora/LinkOS_release/releases/tag/v0.2.12)已正式发布，Release ID **420402523**。Windows/Android/SHA256SUMS三个附件上传后分别核对服务端digest与长度，再转正式；匿名读取通过。GitHub连接器无Release附件接口，复用现有Credential Manager认证，仅内存传给REST/curl，未写入日志/仓库；私有源码未推送。

普通电脑在打包期间由原自动更新从0.2.10升至0.2.11，实际安装前已重新记录正常桌面状态。API确认没有活动文件/采集/投屏，仅停止路径与原SHA匹配的PID37148；自动更新原true临时关闭避免安装竞争。签名NSIS经standalone-process正常桌面上下文静默覆盖安装，安装器PID44724退出0；重新启动后实际API PID5116、ProductVersion/FileVersion及API均 **0.2.12**，真实数据目录保持，主EXE SHA与下面包内载荷一致。随后恢复原自动更新true，原identity.dpapi、clipboard/connection/notification四文件SHA保持，1个可信设备规范化内容一致（允许last_seen变化），原29收件逐件SHA与数量保持；更新用完整NSIS缓存SHA等于本次安装器。没有代理手机安装或新增实体功能验收。

本次安装核对以签名NSIS内主EXE为准，SHA256 `704591725d111323e12978c5b2a38d171529881145b32fd9509be6b849d5ab0f`；原始delivery EXE未经NSIS三字节标记处理，不用于日常安装比较。没有新的系统相机业务源码变动，未重复注册原全局摄像头组件。

下载：[Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.12/LinkOS-0.2.12-setup.exe) · [Android](https://nuxusaurora.cn/updates/linkos/android/15/LinkOS.apk)。

## 限制与产物

真实手机相册及选择器完整链路RD-083、桌面OLE/DPI与操作RD-082、真实更新异常RD-059/060/066及原未通过矩阵保持待用户集中验收。本轮只通过电脑维护覆盖安装及数据保持，不等于产品网络差分/拒绝/中断/OEM全部通过。用户仅更新电脑，手机不安装；macOS无构建环境。

发布和安装及读传输进程已结束，仅正常新版客户端留运行。服务器本轮暂存`/home/ubuntu/linkos-release-012-album-20261021-01`与唯一回滚备份`/var/backups/nuxus-homepage/linkos-0.2.12-20261022070557`经同一aurora-release锁核对无链接/归属后删除，共 **21文件75848186逻辑字节**，正式新旧载荷保持。

本地本轮独占的Android build/.gradle/.kotlin、Windows dist/gen/release-payload、scripts生成pycache，以及`D:/tool/LinkOS/.builds/release-012-album-20261021`中的安装包/基线/下载副本/原始回执/验证器/target等已删除，共 **7096文件2603731550逻辑字节**；删除前核对精确路径、无Git跟踪/重解析点和活动依赖，两个共享依赖junction仅移除入口，共享目标保持。原始资料不再可用，复跑从源码及不可变正式下载恢复；只保留短文字结论，不把逻辑大小当作实测物理净释放量。管理worktree已归档，附属类型archived_worktree、磁盘目录及Git登记均移除，Git历史/恢复快照保留。#773仅八文档收尾并移除本任务活动登记，无额外发布/安装或源码推送。
