# Wi-Fi / 热点后台恢复

2026-10-16：所属旧工作区释放，历史原文件已迁至上述稳定根，保持原相对路径；归档状态/清单及复跑限制见[归档记录](Seamless_Network_Recovery_Archive_2026-10-16.md)。本次没有重新执行功能测试。

用户要求自动恢复、单一设备和电脑API，热点为“末光的移动设备”。独立codex/seamless-network-recovery，基线main dc895ebbe61cc27fcffef237f5b08c64c60a91d8。电脑保持13c860c/fe66c42f API，未使用Computer Use。第二阶段尚未验证，当前状态只维护RD-045/046。

## 根因及边界

#255/256 Huawei API31实际后台诊断：automaticActive=true、paused=false、blockedCount=0；TrustedDeviceClient查询局部变量interfaceName=tun0、Network1495，系统该网络为WIFI|VPN。物理Wi-Fi为1500/wlan0，热点wlan1。旧实现绑定VPN且排除并存AP，后台热点180秒未认证。只读JDI每次暂停约200–360ms且finally resume/dispose，不调用app方法、不写字段、不导出密钥/聊天，forward已移除。诊断不作为恢复延迟证据。

TrustedDiscoveryRoutes.kt排除VPN，枚举物理WIFI Network及wlan/swlan/wifi/softap/ap数字后缀网卡IPv4。每出口独立UDP socket：STA绑定非VPN Network与本地地址，AP绑定自身IPv4；最多8出口/8候选，1200ms查询、400ms重发、50ms轮询。一条出口失败仍查询其他出口，完成/异常/取消关闭本次全部socket。地址仍是不可信候选，原TLS pin/SAN/签名/ready/Room保存、暂停/撤销约束保持。

## 第一阶段

证据根：D:/tool/LinkOS/.builds/old-worktree-release-20261016/seamless-network-recovery-preserved/.builds/seamless-network-recovery-20261012。辅助commands/build.ps1、device.py、snapshot.py不提交。

- #258有效RED：行为保持的基线提取在官方API36 B/emulator-5582得到3个真实AssertionError，分别为VPN误选、STA/AP漏选、AP-only混入其他出口。
- #259：从android执行`gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process --console=plain`。core84通过，双APK成功，lint0错误/21既有警告。
- #261最终：AOSP Android16/API36 B连接已保存官方AndroidWifi、wlan0 10.0.2.16。TrustedDiscoveryNetworkTest 5通过，含三项选择契约、实际平台本地IPv4/非VPN出口、实际UDP错误身份拒绝与取消。PairingKeyDeviceTest 1及隔离Rust宿主1通过，含UDP/SPAKE、Keystore、Room、错误pin/消费密码拒绝、原编号旧地址恢复、稳定公钥/名称及撤销。初始TLS使用自有动态ADB reverse，发现使用10.0.2.2，不代表物理热点。

191个源码/契约/配置输入LF归一SHA256：c02164d2de7ea6d9b33751f438bb1469d6898acf105d059b5478d7d02179a0c7，冻结/构建/测试后相同。

| 产物 | SHA256 |
| --- | --- |
| app-debug.apk | 0f0e22890ff45b37ec48b3ab788e2a80b4ec63f854dae842d8114627c6402063 |
| app-debug-androidTest.apk | f12c744fdceeb0e73b75d5ed5ae3685c491f6e4cb04d4f21ce74ef5602578a9f |
| 复用隔离Rust宿主 | ebe7fc1ca4c89b566c744ff3579d5e80eb861480037c096c6317ccd01a6767ca |

宿主由先前API测试构建，a91ba63至本轮windows/src-tauri diff为空，未替换普通EXE。green4-device-result.json/log及green4-key-device/host.log为最终证据。B原6个DB/prefs逐字节恢复、原Wi-Fi开启状态保持；自有reverse移除，host/instrument/AVD结束，5582/5583监听消失；未重启ADB或操作生产手机。

## 失败/夹具修正

#257使用SDK隐藏addTransportType导致编译失败，不是有效RED，改为适配器读入的transport布尔契约。辅助red2不在ValidateSet中未启动构建，改用red。#259 Wi-Fi未连接，4项通过/平台前置失败；早启动备份0文件，不声称此轮恢复6文件。#260先等待网络超时，连接已保存官方SSID后5项通过，但遗漏原scripts/pairing-key-device-test.ps1要求的动态TCP reverse，25秒TLS等待失败。依原脚本补齐后#261全范围通过，业务源码/APK未改。每轮失败均清理并如实释放，再排队。

## 限定解耦复查

通过。主代理检查最终diff、Routes/Client及PairingController直接调用/取消路径：系统路由和socket仍属Android适配层，Controller是认证、暂停、代数和可信存储唯一所有者；resolver契约未变，UI/Keystore/Room格式/协议/Windows未变。多socket登记、取消/finally关闭；迟到结果仍由continuation及Controller代数拒绝。边界证据与功能测试分别成立，不声称独立代理审查或历史架构全量审计。

## 第二阶段

待用同签名APK保留原安装/Keystore/可信记录，手机Home且ChatService前台服务运行，重复同Wi-Fi→“末光的移动设备”→原Wi-Fi。电脑用API/命令切网，暂关蓝牙证明实际Wi-Fi，结束恢复原偏好。核对新认证/当前TCP、专用消息ack、每段连续60秒、两端单记录/稳定公钥。锁屏、长期功耗、OEM、外设/视觉另留唯一清单，目前不声称无感完成。
