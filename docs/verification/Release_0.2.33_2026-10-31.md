# LinkOS 0.2.33/code36

用户明确授权将“使用我的电脑”发布到服务器。独立普通Git worktree `codex/release-033`，基线main `3af7e46131e3dee2135a8cf63e95c7f98adf5dfe`；管理工具因当前聊天workspace限制不能创建，按项目指导使用Git入口。只改原八处版本字段及唯一公告 `docs/releases/0.2.33.md`，不改反向链路业务。

## 约定与基线

版本、公告、签名及差分仍归原构建发布链路；Android六字段清单、原签名身份、安装确认、业务状态、协议及可选游戏/手柄保持。反向链路功能证据复用#1345及#1344未变范围，真实手机仍RD-114；本轮不代装日常、不推送Git、不发布GitHub。

精确0.2.32/code35正式基线经既有SSH主机与已登记host key取回并与历史发布记录核对：Windows NSIS 19387136字节，SHA256 `393f247c5888ae7da3b3bd10d91083f3942ba2ab139bdf98d7b55e6da136b316`；APK 41230258字节，SHA256 `be32329779fcec4f9d3d19ead37efbd4a19e9b08f32a2c0d4c7325e66bb61c92`。原公告页SHA256 `728d7a0f109f27185449af62a42e319da5fe10538341fc4af7c62738dc3ee6ed`。Windows媒体/相机组件直接来自该已核NSIS，未重新改变组件。

## 第一阶段

#1348 global-exclusive，730项源码/协议/脚本/公告构建输入以相对路径排序、LF归一后逐项SHA字典（json sort_keys=True）摘要 `5fcdadad69d7572da284f1743d0977ae89d953bd7554e797cae2a76b673ba83c`；冻结后不改运行输入。

已通过：Android双APK/lint（0 errors、57 warnings、6 hints）、core204/app3、Node38、发布器13、公告3、差分算法5、Rust反向链路7和更新/差分普通回归5。Windows正式签名NSIS、原APK签名连续性、精确双端差分逐字节重建、签名/篡改拒绝及Rust实际差分两个准确全名各OK(1)。APK内0.2.32/0.2.33公告与唯一源逐字一致。

官方headless LinkOS_API36 / emulator-5580、Android16/API36，所有ADB显式目标：PackageDeltaDeviceTest、ReleaseNotesDeviceTest、UpdateSettingsDeviceTest共OK(4)，实际APK包名/原签名集合/versionName0.2.33/code36、真实重建与篡改拒绝通过；实际更新页截图已查看，0.2.33双平台说明可见，不冒充系统安装/业务真机成功。实际NSIS提取EXE SHA256 `9437c83bcc41ac230727217f3e986e94c78992344c59861f0479326d9db537aa`，原test-instance启动PID44388，API /v1/update为0.2.33且disabled，反向链路状态可读；正常stop-request退出且自有reverse清理。媒体/相机组件与基线逐字相同。自启AVD已退出，#1348通过释放。

7-Zip第一次由PowerShell直接传-o参数被拆分，未提取；改为明确参数数组后提取成功。没有改变产品源码或重复构建失败候选。

临时签名测试包装器把--manifest-path放在测试参数分隔符之后，Cargo未找到manifest，未执行测试；随后直接运行同一已编译测试EXE的两个准确全名及明确环境变量，各OK(1)。产品源码未改变。730项实际输入构建后逐项一致。

限定解耦复查通过：diff只涉及八处版本入口、唯一公告与交接，未改变更新/反向链路职责、协议、六字段Android清单、签名或确认流程，无新增依赖。

|载荷|字节|SHA256|
|---|---:|---|
|Windows NSIS|19476662|aeb900a4064396900277397774d9c6f048bf8fff8077c9985a1e4290553b1845|
|Android APK|41361570|d6650d4b21f39267341bd61208e5bc334b0666d8f2bd71659453869c41364810|
|Windows从0.2.32差分|19433299|1205dc45c65640644de1b66ccc8c9c3155e5ff177fd37ff2bdabc05458611bf0|
|Android从0.2.32差分|922633|b998d4c4fc788a4710e4429994b219d8ad88ecefe48718e14771dc7abb757619|

## 后续与状态

发布实现提交ae8af4a，第一阶段#1348通过后另行更新RD-114及原更新RD-059/060/066的候选版本；实体继续待用户集中真机测试。

签名/实际重建及模拟器检查已通过并清理资源释放#1348，随后提交实现与更新唯一真机清单。后续按原 `package-release.py --base-candidate` 固定导出、FIFO main快进、原 `publish-linkos.py` 和 `publish-linkos-notes.py` 各一次；对应下载包、双平台公告、五JSON、完整载荷SHA与旧公告保留核对通过后才报告服务器发布完成。

当前未发布、未更新日常安装。实际产物摘要、发布与清理结果随执行补记；不保留已结束任务的大包或原始验证资料。
