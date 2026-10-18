# USB 手机应用升级维护

2026-10-18升版0.2.0/code3及Aurora网络更新授权见[自动体验与发布](automatic-experience.md)。USB仍明确安装命令、原签名与数据保留校验；Android网络自动下载独立交由系统安装器确认，Windows签名NSIS独立。下述0.1.1/code2属于历史证据，不能算新版通过。

正式桌面打包：优先既有Tauri CLI构建入口；若隔离工作区仅复用已核实同源前端dist而直接Cargo构建，必须显式`--features tauri/custom-protocol`，否则即使`--release`仍可能加载devUrl（127.0.0.1:1420）。#410已真实复现，#411正确特性构建/#412普通窗口及原绑定Wi-Fi恢复；证据Camera_Preview_Performance_2026-10-16。配套APK签名/摘要及API启动之外，交付必须查看真实正式EXE窗口页面，不能把API可用当WebView页面加载成功。错误delivery-407桌面禁止复用，当前delivery-411与phone-package-407同源。

2026-10-11部署发现Huawei Android12/API31将firstInstallTime放在包级，而#214 API36在当前用户块；原版安全拒绝“无法核对原安装记录”，未安装。修复6d5b797/#221第一阶段通过，证据见docs/verification/USB_Update_API31_2026-10-11.md；#222已合入main；#223真实Huawei产品按钮升级至0.1.1、原user/安装时间/inode及信任DB/WAL/SHM摘要和启动通过，普通修复EXE已部署。连接页仍尝试Wi-Fi重连，原绑定/Keystore实际认证和其余矩阵按RD-044待集中验收。更新parse_package时优先当前用户块的唯一非空安装时间，缺字段才使用首个User块之前的唯一非空包级字段；不能拿当前用户之前另一用户的字段兜底，也不能忽略所选范围空/重复。用户installed/inode、完整Phone目标核对及明确安装流程仍必需。新增supports_package_install_time_without_borrowing_other_users、rejects_ambiguous_or_empty_install_time_metadata覆盖实际Huawei格式和异常，不改UI/协议/Android包。

本轮用户授权下一版本先USB自动准备及提供安装；设计与解耦约定见`docs/plans/Phone_App_Update.md`。实现932b7ca、最终#214第一阶段自动回归/实际AVD覆盖安装/数据标识与信任摘要/正常和720px UI及限定解耦复核通过，证据与失败历史集中见`docs/verification/Phone_App_Update_2026-10-11.md`；真实USB/Huawei OEM/生产绑定有效性按RD-044待用户集中测试。#214时点尚未部署，当前修复版两端部署见上述本轮证据。旧APK缺少升级接收器，禁止向旧v1发送新查询/认证字段；现有认证/聊天/文件协议不变，不读取生产信任或绕过系统权限。

Windows入口`src-tauri/src/phone_update.rs`拥有串行状态和只读Snapshot/当前offer；`phone_update_usb.rs`只做参数化、隐藏、有期限的ADB子进程与固定包/缓存路径；`phone_update_bundle.rs`按编译固化摘要释放配套APK、官方ADB及NOTICE，校验后临时文件原子替换，损坏缓存从内置资源修复，资源准备失败可显式重新检查。main组合并注册IPC，`src/phone-update.ts/.css`在连接页消费快照和明确安装命令，提交安装到状态回执之间禁用重复操作。同版/高版不准备或降级，自动传送不自动安装，切设备/版本/断线废止offer，失败不会自动重试安装。退出取消当前客户端并等待，仅清理本次固定缓存路径，每次最多5秒；断线无法清理的手机临时APK只能在重连时复用/清理，不声称立即删除成功。Android安装事务提交后，电脑退出/客户端超时不能保证撤销系统安装；重连检查实际版本，不自动回滚、降级或重装。保留ADB服务及其他应用。

配套 APK 固定dev.linkos.app、code2/0.1.1/min31；`scripts/package-phone-update.ps1`使用SDK aapt/apksigner验证实际包名/版本/SDK和签名，并与已验证参考APK证书比对；`build.rs`校验完整manifest资源摘要并嵌入EXE。`scripts/build-phone-update.ps1`提供隔离BuildOnly入口。无`LINKOS_PHONE_UPDATE_PACKAGE`时明确缺包，不假装可安装；不得以外部可编辑manifest当运行时信任根。签名不匹配/更高版本/未授权/多USB/缺原数据标识/手机空间不足均安全失败，不能卸载、清数据、加-d或改包名来绕过。

普通实例只用`adb -d get-serialno`确定唯一USB，再显式-s执行；明确测试实例可通过`LINKOS_UPDATE_TEST_SERIAL=emulator-5582`选择专用AVD，普通实例忽略该变量，测试不能填写物理serial。检测时用am get-current-user确定当前Android用户，解析该User行内ceDataInode及优先该用户块、必要时兼容包级的firstInstallTime，pm path/install显式指定同用户；用户变化同样废止offer。更新时重新核对设备、用户及原版，验证手机缓存SHA后pm install -r，并复核版本、firstInstallTime及ceDataInode；数据目录一致是保留证据之一，实际绑定/Keystore与OEM仍需真机验证。

修改状态/生命周期先跑phone_update/USB解析回归及相关windows-check、android-check；按FIFO在专用AVD从此前真实APK覆盖到新版，核对手机缓存、版本、数据/信任摘要、实际Windows按钮和状态/窄宽。打包拒绝错误包、版本或签名；旧协议连接回归保持。范围限定解耦复查追踪main→Updater→Backend/资源，UI不得直接依赖ADB或信任存储。通过清理后提交实现、追加唯一Real_Device_Pending并提交文档，再按合入FIFO快进main；真实Huawei普通升级已有#223子范围证据，其余OEM/异常及原绑定认证继续待集中验收。不推送或发布网络服务器。

后续升版同步Android code/name、Windows package/lock/Cargo/tauri、Engine VERSION_CODE/NAME、build.rs断言、packager校验及UI默认文案；参考APK必须来自已验证同签名发布。不得沿用旧版本SHA或把可改manifest当运行时更新授权。真实dumpsys的ceDataInode在`User N:`行内，原安装时间可能在所属用户块或首个User块之前的包级，按上述优先/唯一性规则选择；仪器必须实际核对这些字段，不允许undefined互相比对假通过。AVD原包恢复后检查pm path/版本/用户/目录编号并sync再退出，原包缺失只从自己已核对备份覆盖恢复，不能清数据。

#215已将候选98acdea（实现932b7ca/清单文档）快进main；#216只维护合入与清理，未部署。合入源码内容与换行核对以专项证据为准，不把队列备注当源码摘要证明。
