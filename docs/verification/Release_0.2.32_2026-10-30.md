# LinkOS 0.2.32/code35

用户明确授权保留已发布0.2.31内容、加入胶囊修复并同步双平台公告发布。独立codex/release-032，基线main b2952a2c9e2bf279356b5254375bb643134636e0，merge --no-commit --no-ff整合codex/release-031（ec0f15e）。三个交接文档冲突逐块保留双方事实，产品源码无冲突；原八版本字段递增，新增唯一公告docs/releases/0.2.32.md。原0.2.31公告保留。

解耦约定及复查范围：只修改版本/公告和发布组合，不改胶囊/选路业务、协议、原签名身份、Android六字段清单、用户安装确认及差分失败回退。Windows原生组件来自SHA已核验的正式0.2.31安装包；本轮不代装日常、不推送Git或重发可选游戏/手柄。

精确0.2.31基线由既有SSH主机111.229.103.70及原已登记主机密钥取回：NSIS SHA256 03ce5f275b1e737e90e2d245d2ba2044b01bae22270614407e9ae284bfd3d37c；APK code34为43d87207a74e38e4beb3272f735bed83d09ba4db0bde8c227c4c427e3c9256e5，与原发布记录一致。原公告页SHA625339e5f758c911765d732518e92314fce30c4871531247d07bd769b7f66825。

## 验证过程

- #1327：Android core198/双APK/lint及API36 CopyGesture2、Clipboard2、UpdateSettings1通过；Node37/38，公告契约要求明确Wi-Fi描述。仅补公告保留说明后释放资源、重新取#1328；未生成或上传失败候选。
- #1328：core198、Node38、发布器13、公告3和差分算法5通过；APK同时包含原0.2.31及当前0.2.32公告且逐字与唯一源一致。
- 官方headless LinkOS_API36 / emulator-5580、Android16/API36，全部ADB显式目标。最终CopyGesture2、原生Clipboard1、更新设置1、ReleaseNotes2共6项通过；Clipboard设置页在组合运行首次未找到消息输入，同一APK单独复测OK(1)，保留首次失败，不称一次OK(7)。胶囊无新内容展开及草稿截图已查看，使用明确协议适配器，不能当作真实配对电脑实收。
- 620项运行/协议/公告输入以相对路径记录LF归一SHA，构建中未变化。Java/Gradle及Rust/npm工具复用既有安装，项目生成物都在本设计worktree。后续签名安装包、精确差分、原生版本和发布结果续记。

## 状态

实现合并提交8b6125a4265484f5641cc6e4b94c550952c3140d，保留0.2.31历史及胶囊修复；#1328第一阶段通过并释放。双端同签完整包/实际差分逐字节重建通过，API36 PackageDeltaDeviceTest OK(1)核实际APK重建/原签名集/code35。实际NSIS提取EXE SHA9a450c89b28a36fd6ba6ace89d0779a241ad21dc1d4368ca7edeae63e88b82b4，隔离实例PID28012 API /v1/update为0.2.32且disabled；stop-request退出且reverse清除，自启AVD退出。首次API目录误指实例根，改为原state子目录后通过，不改客户端。

Rust最初使用signed_宽过滤误运行两个未准备的可选游戏/手柄夹具，二者因缺环境变量失败；主安装包验签/篡改拒绝及实际差分已通过，随后按两个准确全名--ignored --exact分别重跑OK(1)，不把宽过滤整体失败当通过。7z第一次命令参数被PowerShell拆成-o，未提取；按原工具显式参数数组提取成功。产品源码未因这些工具问题修改。

620输入LF归一后逐项SHA字典（json sort_keys=True）SHA256为43f7127e6b55dc19323dc757b40c76152b783589faf08a5a62aba7311ed8277f；最终与已测内容一致。lint0错误/56警告/6提示。限定解耦复查通过：八字段/唯一公告及原构建发布链路，无新增业务状态或跨模块依赖；原六字段Android清单与签名/确认边界保持。

|载荷|字节|SHA256|
|---|---:|---|
|Windows NSIS|19387136|393f247c5888ae7da3b3bd10d91083f3942ba2ab139bdf98d7b55e6da136b316|
|Android APK|41230258|be32329779fcec4f9d3d19ead37efbd4a19e9b08f32a2c0d4c7325e66bb61c92|
|Windows从0.2.31差分|19343743|58cba79ed87281b780ec91daec29a8795a20910c47482f4e48616f8074234efa|
|Android从0.2.31差分|145022|129d1c2e086c102ea5fb417d829e798863f87301f6e4ad6a5be63722dbf9cecd|

## 正式发布

#1329原exporter固定导出53,581,285字节归档，SHA256 a0e9ad380412ee2c788b781261531947c50ac2104e04feefb61b1d63af363be7；#1330将main从b2952a2快进到374a564b9ac28676c0e3547b420528688f7b7ca2，干净且620运行输入逐项一致，保留0.2.31历史和胶囊修复。

#1331原publish-linkos.py及对应publish-linkos-notes.py各执行一次，均published，正式0.2.32/code35已生效。五公网JSON与导出一致，官网入口/双平台公告逐字核对通过；新公告页SHA728d7a0f109f27185449af62a42e319da5fe10538341fc4af7c62738dc3ee6ed，移除新article后原页SHA仍625339e5f758c911765d732518e92314fce30c4871531247d07bd769b7f66825。

APK及两差分由本机完整读取官方HTTPS并核SHA，与上表一致。Windows完整包单连接读取超过180秒上限；随后通过10个206响应逐一校验Content-Range和长度，按序拼回19,387,136全部字节，完整SHA393f247c与候选一致。不是仅HEAD/分段抽样。另发起的服务器普通公网读取很慢，按实际唯一PID1088757/PPID1088756、UID及cmdline核对后停止，未将其称通过；后续SSH引号诊断失败未修改生产。未重试部署。

同aurora-release锁已清理本任务唯一上传目录/归档/公告脚本与精确发布备份23文件133,813,711逻辑字节；19个新旧正式载荷/清单/公告文件清理前后SHA保持，四个临时目标均不存在。正式旧版本不删除。

下载：[Windows x64](https://nuxusaurora.cn/updates/linkos/windows/0.2.32/LinkOS-0.2.32-setup.exe)、[Android 12+](https://nuxusaurora.cn/updates/linkos/android/35/LinkOS.apk)、[更新公告](https://nuxusaurora.cn/projects/linkos/updates/#release-0-2-32)。本轮不代装日常、不推送Git。真实手机/OEM/蓝牙和实际系统升级仍按RD-113、RD-112及RD-059/060/066集中验收。

本地精确八个输出目标与隔离测试profile已清理，10,328文件/2,816,356,606逻辑字节，原始包/日志/截图/报告/源码摘要清单不再可用；node_modules junction已仅解除链接，共享依赖保持。Windows PowerShell Remove-Item删除junction遇空引用，改用已核目标的Directory.Delete(path,false)解除，未遍历共享目标。旧capsule-paste-expand工作区已由管理工具归档且Git登记移除；当前release-032由管理工具因primary保护拒绝归档，保留干净源码、不强行删除；#1332将六项纯文档5c36de6快进main，运行输入未变且锁已释放，无本任务活动登记/缓存。
