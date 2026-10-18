# 0.2.0 双端更新与独立界面复查

客户端日期2026-10-18（America/Los_Angeles）。用户要求先将两端更新至0.2.0，再由原 `ui_first_use_review` 子代理只通过界面复查。未修改运行源码，main基线bfebc08b2bf7f2b5b823b8deecf0a4f9e566f8d9；复用实现9a4bb97及[第一阶段#473](Automatic_Experience_2026-10-18.md)的正式安装包、同签APK和原生组件，没有重建或重新发布。

持久证据根：`D:/tool/LinkOS/.builds/ui-review-020-20261018-01a14e6b`。本次FIFO **#479为interrupted**：安装子项通过，手机主要界面入口完成，Windows界面复查被明确物理Escape信号停止，不能把整票当作全项通过。#480仅维护本记录及交接的纯文档。

## 两端安装与原绑定

Windows签名NSIS的SHA256为 `e9a520d4262933f6c3d2caac2a3e4356b153658c6761b4e9c90621b213b81ec9`。无活动文件/媒体任务时停止旧普通PID31604，正式安装器运行一次、退出0；安装记录、文件ProductVersion及普通实例更新API均为0.2.0。新普通PID31904，非test-instance；helper及DLL与#473逐字节一致。系统摄像头组件经管理员流程更新，实际ProgramFiles DLL SHA为 `8ec3b1501904b3c5660f46a3418c82786edaf7635cc63141fab471140bc1a9b7`，不是仅更新旁置文件。

安装后EXE SHA为 `5101f2b38e71ac05fa2437ac7c4cb68a043f0dbdc3280b8b07ea4fc04c1d81a1`。与#473 delivery裸EXE只差Tauri的 `__TAURI_BUNDLE_TYPE_VAR_UNK`→`__TAURI_BUNDLE_TYPE_VAR_NSS` 三个字节；仅归一该标记后逐字节相同，SHA为f18b21d8415e45f87b38d8486112df4c38651cdc998e3e29501d0e5bc5c23be2。未修改已安装二进制。证据：release-verified.json、desktop-installer.json、camera-registration.json。

逻辑安装路径为 `C:/Users/jacky/AppData/Local/LinkOS/linkos.exe`。本次打包Codex进程存在路径重定向，Win32与Computer Use实际返回 `C:/Users/jacky/AppData/Local/Packages/OpenAI.Codex_2p2nqsd0c76g0/LocalCache/Local/LinkOS/linkos.exe`；准确值保存在desktop-installer.json。HKCU Run登记逻辑路径加 `--background`，没有注销/登录验证，不能宣称登录启动或独立于本次宿主的路径解析已经通过。

手机由用户确认USB连接并解锁；明确目标3EV0225618004634，HUAWEI PLA-AL10、Android12/API31、user0。原APK和新APK证书集合相同：fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783。显式目标 `adb install -r --user 0` 返回Success，从0.1.1/code2覆盖为 **0.2.0/code3**；实际base.apk SHA为 `3e1ff01932a32124adfcf1f5f79eb4e597d8e41c6105e2dbff80d6aed9194e4e`，与正式载荷相同。未卸载、清数据、降级或重新绑定。

手机首次安装时间2026-09-28 19:15:11、ceDataInode515924及user0保持；安装前停止后与覆盖后首次前台启动前，信任DB/WAL/SHM摘要全部保持。电脑安装后首次启动前四个原身份/偏好/信任文件摘要保持；启动后identity.dpapi不变，trusted_devices.json随认证重连更新，不宣称启动后仍整文件相同。手机MainActivity启动Status ok；原server_id/device_id集合保持，实际原绑定Wi-Fi认证连接1台，子代理也在两端看到已连接。phone-installed.json、desktop-postlaunch.json、original-binding-reconnected.json分别记录这些范围。

部署辅助命令曾在Get-FileHash不可用时于停止旧程序前退出；随后安装成功，但因安装记录路径含引号而在后置检查退出。改用.NET摘要、只读去引号及限定Tauri标记比较后验证，没有重复运行安装器；未将中间比较失败当成功。完整事实集中证据根installation-summary.md。

## 同一子代理只看界面的结果

子代理未读取源码、协议或实现指导；本轮使用真实新版界面，不复用历史截图。实际应用检查采用ios-hig-design、avoid-ai-design detect、widgetkit及activitykit的入口、层级、短状态与下一步可理解性原则；不修改UI。主代理另行查看真实手机版本页、手机工具页及最终恢复页。

| 实际路径 | 观察及限制 |
| --- | --- |
| 手机设备卡→设备管理→详情 | 找到“重试连接”，仍藏在详情；未制造离线或执行重试 |
| 手机设备→屏幕投屏 | 目标电脑和“开始投屏”明确，未启动 |
| 手机设备→共享耳机 | 位置、声音方向及开始按钮明确，未共享 |
| 手机设备→摄像头与麦克风 | 仅提示“电脑可请求拍照；采集需要在手机确认”，未指出电脑操作位置，“采集”偏技术 |
| 手机设备→共享剪贴板/通知同步 | 明确提示去电脑为此手机开启、通知访问未就绪及权限入口；未同步或授权 |
| 手机聊天→收到的文件；设置→应用更新 | 入口易找，更新页实际显示0.2.0/已是最新版本，未打开文件或执行更新 |
| 电脑聊天→连接设备→连接设置 | 看见当前手机版本0.2.0及配套新版、电脑已是最新版本；同页“请先开启电脑蓝牙”与“已连接·Wi-Fi”可能误导 |

子代理总体判断“**部分能独立使用**”。手机主要入口完成实时导航；Windows桌面工具、附件、收件、通知等余项未完成本轮复查，旧版结论不能直接沿用为0.2.0已验证。手机原始截图1316×2832、UI树和actions.jsonl位于证据根phone-live-ui；关键文件21-app-update.png、12-phone-tools.png、26-final-device-restored.png。

一次手机观察过期后误入其他应用，未操作该应用、未保留其截图，不能推断用户接管；用户随后明确“已回到LinkOS，可以继续”，之后每次动作前重新截图并完成手机部分。Windows工具最终明确返回物理Escape停止信号，依Computer Use指导立即停止，无后续UI输入。

## 清理、当前状态及后续

手机已恢复初始设备页/详情收起/聊天消息标签，Wi-Fi连接保持；自己的远端临时XML已删除。Windows停在连接页、连接设置展开，明确停止信号后未再恢复。没有发送、采集、修改业务开关或授予系统权限；两端保留运行。自己的临时旧APK缓存38800346字节已删除并核对缓存目录不存在，必要日志/摘要/界面证据保留，cleanup.json。

RD-055仅关闭首次0.2.0安装、实际版本、数据/组件保留及本次原绑定恢复子项；RD-054只新增本次安装后原Wi-Fi认证连接证据。实际登录启动、后续版本自动替换、Android系统安装确认/拒绝及原耳机、通知、蓝牙、切网、锁屏/OEM异常矩阵继续按[唯一真机清单](Real_Device_Pending.md)验收。Windows完整界面复查待用户再次允许Computer Use时继续；本轮不恢复或绕过停止信号。
