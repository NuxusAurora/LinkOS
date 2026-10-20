# 0.2.7/code10 · 发布手机文件扫描

用户于2026-10-20要求更新服务器并发布扫描。基线main b683ae94f2b52ae358b97a17ac68efff8491ae22，独立codex/release-027-scan，版本实现75849290d9f4acb563f0249d0b90c231020ef378。仅八处版本/打包元数据；扫描业务沿用已合入2950e831/#674，不改算法、权限、更新状态机、签名或系统确认。macOS仍待既定环境，本轮不代理日常双端安装、不推送Git。

## 第一阶段 #678

456项Android/Windows/protocol/scripts输入规范化聚合SHA256 319d6d84be9c8e935bb463011a734e974e6631b35ae8f360cc65b542e9d5117e，前后逐项一致。Rust库10/主157（18忽略）、Node27+6、Python差分5/发布11/路由5/API3、TS/Vite、Android core136、双APK/lint（0 Error/39 Warning/4 Hint）、原生组件及签名正式NSIS通过。Windows最终签名/可信版本与篡改拒绝、Rust最终差分各1项通过；双端实际差分逐字节重建等于完整包，同签APK校验通过。

公开0.2.6基线均实际HTTPS完整下载核对：Windows18208311字节/SHA6871f31d3b2aaa808d76661289f9936e64a5990927a6f89fff3a7edc54f34db6；APK39000463字节/SHAd432d93f0895398e399f0fd6731fd7909f16a694045de580d5e1ba155ed6fe15。新Windows差分仅省43867字节，Android差分599120字节；客户端仍仅在基线匹配且差分更小时使用，否则完整回退。

| 载荷 | 大小（字节） | SHA256 |
| --- | --- | --- |
| Windows完整NSIS | 18232790 | 5d78b4a642dc3a9178d924b6e30f0b4d1b2405f2e1d55bda89ff2b3bb63a2907 |
| Android APK | 39066079 | 73a3d3905b2bef0c136977a62b5c1d3e92c23a4d8c1d41d5caad1c3601e4692b |
| Windows从0.2.6差分 | 18188923 | a2d7dfbaabde494a26a01635c8254907e6408b979af8f65414a918d4e56bfc11 |
| Android从0.2.6差分 | 599120 | fb494de997367626b6daa806ff28b6dcc9df1a1e01c97af65df262d66f1cb246 |

官方LinkOS_API36/emulator-5580、Android16/API36，以原AVD正常启动，不清除/替换用户数据、无root/主机ADB重启。UpdateSettingsDeviceTest、UpdateProgressDeviceTest、FileProviderIsolationDeviceTest、DocumentScanDeviceTest共OK (9 tests)，包含系统相机取消/重拍/确认、原图/扫描效果/重建及清理后PNG快照复读；原生扫描/原图截图已实际查看，表格细线与数字保留。PackageDeltaDeviceTest另OK (1 test)，验证真实0.2.6→0.2.7 APK重建、原签名集合、目标版本/code10与坏摘要拒绝。深色大字原#674同扫描业务源码证据保持，不重复宣称本版本新做该项。

正式delivery EXE以--test-instance release-027-678b运行，实际GET /v1/update为version=0.2.7、enabled=false；runtime SHA与载荷一致，合作退出0。不把API启动检查当成本轮Windows视觉或物理双端功能验收。首次辅助宿主误用current字段，已依据Snapshot.version改正，原实例同样合作退出；未改产品代码。

辅助命令问题：PowerShell将未引用的Gradle -P参数拆成任务名，构建前退出，引用完整参数后完成4m31s构建；成功的Rust/Node/Python不重复执行。run-as缺外部目录附加组，9项测试通过后清理报Permission denied；核对ADB shell正常可访问后，仅用shell清理自有三截图，并以正常ADB push准备自有release-delta夹具，差分1项和最终清理退出0。无提权或源码修复。原night/font恢复、扫描私有cache为空、仅自有夹具/截图删除，其他原外部文件保持；应用/仪器/两个自有EXE实例及AVD/qemu/watchdog实际退出后，#678 passed释放，未创建reverse。

限定解耦复查通过：八处版本改动不引入依赖，扫描仍经普通SelectedFile(content=null)传PNG，既有Updater、Provider、系统安装确认、状态/密钥及publisher/Aurora职责保持；代码diff与完整回归/实际差分/源清单共同限定证据。真实纸张/OEM/实体PNG收件、真实NSIS/Android安装和网络异常继续RD-069及RD-059/060/066，不能因发布或模拟器通过关闭。

## 合入、发布与清理

第一阶段已通过，候选和发布元数据已生成；固定候选main合入及一次服务器发布待执行，实际票号/公网验证和清理随后记录。临时根D:/tool/LinkOS/.builds/release-027-scan-20261020，任务产物/原始证据在发布核对后按默认规则清理，不长期保留。
