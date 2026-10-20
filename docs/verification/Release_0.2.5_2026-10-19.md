# 0.2.5 Windows日常安装与服务器更新

## 2026-10-20 系统相机组件补记

用户明确要求再次弹出管理员确认；#626仅登记，#627取得安装资格后UAC通过，复用scripts/install-camera.ps1，regsvr32及包装安装进程退出0。提权前/提权进程内均核对安装旁既有0.2.5 DLL；传入实际C:/Users/jacky/AppData/Local/Packages/OpenAI.Codex_2p2nqsd0c76g0/LocalCache/Local/LinkOS目录，未重建、重装主程序或重复发布。

C:/Program Files/LinkOS/Camera/LinkOSCameraSource.dll实际SHA256为efa487b7091ef9bed889c3d51f0a327a824d9c43f28455c7ec53e983a8d14f78，与已验0.2.5候选及安装旁DLL一致。独立读取64位HKLM SOFTWARE/Classes/CLSID/{E2B0C19A-56BD-4678-90CC-65ED0A0D3A96}/InprocServer32，确认默认值准确指向该Program Files文件。此前#623 UAC取消的历史事实保留，注册更新待办已于本次完成。

本次仅安装/注册与实际文件核对，不运行真实相机媒体或手机联测，不扩大原真机矩阵。安装/提权子进程结束，.builds/camera-register-20261020三份临时脚本/回执1538逻辑字节已删除，原始文件不可用；#627 passed释放，#628仅七份文字收尾并移除活动workbook登记。无源码变更，无新构建/模拟器验证，无服务器重发或Git推送。

用户明确要求更新电脑上的日常安装版和服务器；基线main829c1d07fd0d71cd09a576cb4b503107ee78b5b4，包含a699d56照片“已复制图片，可以粘贴”短提示，独立codex/release-025。已从公开0.2.4/code7递增到0.2.5/code8；不代理手机系统安装，不推送Git。

解耦约定：仅八处版本/打包元数据；复用原签名/版本校验、差分重建及完整回退、系统确认、业务空闲和原子发布。UI、业务服务、可信身份/持久化及协议边界保持；签名私钥只从现有用户受限目录读取，不写日志或候选。日常安装保留原身份、绑定、设置和收件，安装前确认无活动业务并保存必要临时回滚资料。

验证计划：FIFO第一阶段自动回归、双APK/lint/签名NSIS、从不可变公开0.2.4精确SHA恢复基线、双端实际差分重建与签名/篡改拒绝；独立官方API36 userdata运行更新/Provider仪器检查，正式EXE --test-instance隔离启动/API/合作退出；通过释放后提交版本、登记唯一真机清单并排队合入。随后另取号一次发布、校验公网完整与差分，再更新电脑日常安装并核对实际EXE/版本/API/原数据和页面。各阶段按实际结果记录，不把包已发布或更新安装成功当全部功能/实体矩阵通过。

## 第一阶段通过

实现818910ceb385daf9569d756814a2e5bdcbc7ad36。#618前端25/TS/Vite、Rust库5+二进制140（18硬件/手动项ignored）、Android core119/两APK/lint、Python差分5/发布11/路由5/API客户端3、原生组件、签名正式NSIS、实际双端差分重建及可信版本/篡改拒绝通过。冻结406个实际输入，完成后逐项未变；Windows完整17716250字节、差分17672199，仅省44051；APK完整38751504字节、差分41415。差分只在匹配且更小时使用。

| 载荷 | SHA256 |
| --- | --- |
| Windows完整NSIS | 072b70ab4339c564f45a9a6673ba82cc956bf8f1b104531e5f6b52f17c90a748 |
| Android APK | 855d29dedc7d9be4e8fbab90c48f6f8cd8538823a4aaef8cf3baa09988b4eed7 |
| Windows从0.2.4差分 | 076fc13b895dd518e9ea60cf779c0ba4461563b6005fcc515d74a645c33a54e8 |
| Android从0.2.4差分 | a3a2e4a10f515491ee9d4e5a6358f31c44d0e9726bde0b8646ddfe05c7a3cf3c |

API36/emulator-5580为本任务独立userdata/cache/SD/encryption镜像；两个APK安装通过。run-as无法遍历尚未由应用创建的外部夹具目录，shell建立目录后chown因普通shell权限拒绝；仅对本票独立模拟器的adbd临时root，准确包UID10150后仅将自己建立的包外部目录改为该UID，注入本轮三个release-delta夹具。实际仪器以正常应用UID运行，原六项OK (6 tests)/3.873秒，包含真实APK重建与原签名集合、坏摘要拒绝、更新设置、Provider隔离及JPEG/路径约束。未操作真实手机或重启主机ADB服务，原AVD数据不变。

#618额外EXE窗口查询在runtime ready前读取，API已发布但chat-ball尚未创建，返回409；测试辅助脚本缺少ready等待，不是源码变更导致。该票如实failed，其他独立通过结果保留。首次finish紧接emu kill时监听计数仍4，后续wrapper退出、所属qemu进程和5580/5581/9247均确认关闭后才重新申请#619，纠正过早的清理文字。修正辅助脚本等待ready，新实例release-025-619的真实0.2.5/更新disabled/API/通知窗口、实际custom-protocol主窗显示及合作退出0全部通过，截图已查看，监听再次为0后释放。406输入与上表四载荷逐项重核一致，复用#618已通过构建/回归/模拟器证据，无重复构建。

限定解耦复核通过：仅八处版本元数据，更新器、签名、差分、系统适配和UI职责保持；未新增业务状态/权限或反向依赖。第一阶段通过后已提交版本；实体新版本网络/安装异常及所有原未通过功能仍唯一清单，不因包已验证而判定实体通过。

## 公开发布与日常电脑安装

#620将固定307680bb22ba71b9ff191557c528af72301ca4cf从829c1d0快进main，实际main的406输入（仅允许同Git blob换行差异）及四个包SHA通过，锁已释放。#621于2026-10-19 22:20:43-07:00（UTC次日05:20:43）仅发布一次，服务器回执published，源码818910c/第一阶段619；公网两个latest和两个delta.json逐字段一致，四个完整实际HTTP200下载的大小/SHA均与上表一致。不可变0.2.4路径和字节保持，无重复发布。下载：[Windows安装包](https://nuxusaurora.cn/updates/linkos/windows/0.2.5/LinkOS-0.2.5-setup.exe) / [Android APK](https://nuxusaurora.cn/updates/linkos/android/8/LinkOS.apk)。没有代理手机系统安装。

普通电脑安装前用本机API确认业务空闲，保存原六个持久文件（身份、信任、设备名、连接/通知/剪贴板设置）与22个收件文件142359541字节摘要。#621签名NSIS /S /UPDATE /R安装退出0，注册表/磁盘文件版本已为0.2.5，但旧PID10584仍运行0.2.4。辅助校验错误地将安装后的EXE与原始delivery EXE比较，导致该票failed；原先怀疑MSIX写错目录的推断经#622无包上下文/文件ID探针否定，两路径指向相同文件，不应复制或删除所谓影子安装。

#622从同一签名NSIS提取主EXE，确认Tauri只将内嵌__TAURI_BUNDLE_TYPE_VAR_UNK标记改为NSS，恰好三个字节，其他字节完全相同（tauri-utils 2.10.2 platform.rs的安装包类型标记）。原始delivery SHA为56f79c5e61c2c33cec6f67b39eaa646d3d4587181567f496539d01933084f871；真正NSIS主EXE及已安装文件SHA均为529a5cc08eb5dfe0b31efd5caf72e3cf85be27e5abfcc48b834c83665c70619c。该票只诊断，not-run释放，没有重装或重复发布。

#623再次核对普通旧进程路径/0.2.4/API与业务空闲，只结束该旧PID后从Explorer启动已安装EXE。新普通PID11624的API实际0.2.5、通知窗口可用，主EXE与NSIS内载荷一致；六持久文件摘要完全保持、22收件全量摘要不变、完整NSIS缓存等于上表072b70a、安装旁媒体helper和相机DLL等于已验候选。此结果只覆盖普通电脑安装/重启/数据保持，不等于真实连接/照片/功能矩阵验收。

系统相机组件尚未同步：现有scripts/install-camera.ps1必须管理员权限，RunAs的Windows UAC返回“操作被用户取消”，没有执行注册；#623整体记interrupted，已通过的电脑安装检查单独保留。C:/Program Files/LinkOS/Camera/LinkOSCameraSource.dll仍为8ec3b1501904b3c5660f46a3418c82786edaf7635cc63141fab471140bc1a9b7，安装旁新版DLL为efa487b7091ef9bed889c3d51f0a327a824d9c43f28455c7ec53e983a8d14f78。后续在FIFO取得资格且用户完成UAC时，以管理员PowerShell执行D:/tool/LinkOS/scripts/install-camera.ps1 -Components C:/Users/jacky/AppData/Local/LinkOS，再核对实际注册路径SHA，不能仅凭安装旁DLL称系统组件已更新。未自动重试提权、未操作声音驱动。

## 清理与后续边界

#623在既有aurora-release.lock下先后核对新四载荷、旧两完整包及当前清单，删除本轮服务器暂存/home/ubuntu/linkos-release-0-2-5-20261019和回滚/var/backups/nuxus-homepage/linkos-0.2.5-20261020052043，共21文件74254971逻辑字节；正式0.2.4/0.2.5载荷保持。原始服务器临时证据已不可用。

#624已将发布/安装记录54e7d09811f97b30dff52109f47301ff0c9624ac快进main，实际406源码输入与四包SHA再次一致，锁已释放。随后核对精确路径、归属、无活动依赖/跟踪文件/重解析点，删除本轮.builds/release-025-20261019、独占Android/Windows构建输出及release-025-618/619隔离profile，共7896文件3816577791逻辑字节；普通profile路径与MSIX等价实际路径只计/删一次。仅移除.tools与node_modules的本任务junction，保留共享目标。清理辅助文件四份7440字节不在上述目录计数内，随锁外收尾删除。逻辑大小不代表实测磁盘净释放量。

codex/release-025全部已合入，活动workbook登记已移除，工作区干净后由Codex管理归档；已核对archived_worktree附件、磁盘目录及Git worktree登记均移除，归档仍保留可恢复Git快照。原始候选/包/日志/截图/XML/私有备份已不可用，后续从源码和不可变公网载荷恢复，不引用旧本地缓存。#625仅五份文字收尾，未修改运行输入。

正式日常安装/用户数据、服务器正式载荷和共享开发依赖保持。RD-059/060/066的后续网络更新/差分回退/系统安装异常、RD-072真实照片提示及原未通过功能仍待用户集中真机测试；系统相机注册已按顶部#627补记完成，不把第一阶段、发布或普通安装结果扩大为它们通过。未推送Git。
