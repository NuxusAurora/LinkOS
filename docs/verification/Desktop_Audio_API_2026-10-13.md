# 共享耳机本机 API（2026-10-13）

用户要求补建缺失 API 并写入 md。独立 `codex/desktop-audio-api`，基线 main `fa14d1368950339a20149e761dfd386974f85308`，工作区 `C:/Users/jacky/.codex/worktrees/desktop-audio-api/LinkOS`。必要日志、命令副本、来源及发行产物集中保存在稳定目录 `D:/tool/LinkOS/.builds/desktop-audio-api-20261013-01a13565`，不依赖工作区缓存作为唯一证据。

新增五个音频接口：status/devices/configuration/volume/stop，准确请求/返回集中在 `protocol/desktop-api-v1.json`，使用方法在 RUNBOOK“共享耳机本机 API”。长期规则在 AGENTS“电脑 API 维护规则”。Tauri/API 同用 desktop_control→原 Audio Hub，保持手机采集发起与适用系统确认；不切默认设备、不打开麦克风、不提供原始 PCM 或音频 start API。Android 生产/测试源码逐文件核对与已提交 main 相同，本轮复用同源 APK，不改变手机协议。

## 来源、构建与第一阶段

最终运行输入摘要：git ls-files 下 android/windows/protocol/scripts，逐文件 CRLF→LF 后 SHA256，排序紧凑 JSON 再 SHA256，`05ac71ed3b3356505e24ce7d8025aec10a697961a1aa833e493cc91a4ca83f34`，明细 `source.json`；#285结束前全部文件重新核对一致。便携 Cargo/Rustup 使用 D盘共享工具，独立 CARGO_TARGET_DIR 指向证据根 cargo-target，CARGO_BUILD_JOBS=2；release 显式 `tauri/custom-protocol`，内嵌升级包指向 #277 同源已验 phone-package。构建前完成本 worktree npm build。

| 范围 | 实际结果 |
| --- | --- |
| RED #280 | cargo test --bin linkos audio_routes_are_explicit_and_strict：1项实际失败于缺少 GET /v1/audio/status 路由。#278工具路径未找到未启动；#279误选仅screen-media的lib，0项不能作RED，均not-run，已纠正 |
| 自动 #281 | Cargo lib5/bin87通过，8项专用测试/child fixture ignored；Python客户端3、npm15通过，TS/Vite build通过。真实 socket 验证共享 Hub、严格参数/认证、活跃时拒绝换端、旧id不误停新会话、跨实例令牌和停止隔离；枚举挂起/超量输出在清理后结束 |
| 最终自动 #285 | 新增退出排空专项后 Cargo全目标 lib5/bin88通过，8 ignored。请求输入可取消，已派发阻塞操作完成后才结束服务/清单；#281未改变客户端/前端证据复用 |
| 实际 API36 #285 | 官方 LinkOS_API36_B / emulator-5582，Android16/API36 AOSP x86_64。DesktopApiDeviceTest实际 Room/Keystore/TLS初次认证，手机消息与API回执、唯一信任记录1通过；同时五个真实音频HTTP调用成功且未发起采集，连接保持。instrument与Rust host各exit0；原AVD数据库/偏好逐字节恢复 |
| 发行 #285 | 隔离 release build成功，5项已有未使用代码警告。实际EXE --test-instance audio-api-01a13565：五音频API、真实render枚举/配置读回/音量和空闲按id停止通过，原生产身份/信任字节保持；合作退出0，API清单/监听关闭、自有profile移除 |

命令副本在 commands/run.py、avd.py、bridge.py、delivery.py、smoke.py、finish-proof.py；结果 rust/python/npm/frontend/build-result.json、bridge-result.json、release-smoke.json、stage1-cleanup.json，原命令输出日志同目录。实际虚拟机测试不证明实体AirPods、无reverse的LAN、媒体内容或听感；没有复制生产身份进入隔离实例。

发行产物在证据根 `delivery`：

| 文件 | SHA256 |
| --- | --- |
| linkos.exe | c3ed026ce37685d13a0996693706eaa25b9135c56a597530ca3b5c7a8b9a1c26 |
| linkos-media-bridge.exe | d93b9890a87c4a961bc2f9f9a1d78c219eb72d633f2d5594cb3917969c4dac08 |
| LinkOSCameraSource.dll | 3efe94ea82e1255aefa54b2c5d981cf2044f2d61280ca7870f4f57621318abfd |
| 同源手机 APK（#277发行包） | c2417111e7089a5dff5370c157681f36e148bea04e876bb1bc955593ab1ce1bb |
| 同源 Android instrumentation APK | d8939772f5171567ce075799a2840f6968a98de6a3e7e93a761eecd687854167 |

## 失败记录、解耦与清理

#283等待他人#282缓存清理资格时提前启动本轮B模拟器，这是调度错误：立即关闭精确自有AVD，启动器exit1，无安装/仪器/宿主执行，撤票。启动脚本增加active+owner+worktree检查；#284审查发现阻塞worker退出清理需要补强，未启动测试，撤票后修复并最终#285复验。不能把两张撤回票算通过。

限定解耦结论：**通过，本轮diff及直接调用链**，与功能测试分别评估。HTTP拥有认证/严格解析/监听和请求生命周期，单向调用共享desktop_control；后者只复制既有Hub并释放Sessions锁，再执行阻塞工作，不持全局Sessions锁等待枚举或音频停止。Hub继续唯一拥有配置、音量、活动id与Stream；UI/API无第二份状态。现有Access/Stream是原生替换入口，HTTP无UI依赖，Tauri返回类型保持兼容。原生枚举3秒/64KiB/128设备限额，成功、超时、超限、失败均先kill/wait后join；监听退出取消待输入请求、排空已派发操作，原30秒操作/3秒写入限制保持。证据：最终diff、五Tauri直接调用方、共享Hub/跨代/跨实例socket回归、枚举故障与退出排空测试、实际发行组合/合作退出。未扩大旧媒体历史架构重构范围。

#285释放前确认自有AVD PID及5582/5583退出、host TLS端口关闭、API清单不存在，发行profile已核对真实绝对路径后移除；MSIX虚拟化路径仅允许本任务精确profile，未删除普通状态。源码摘要未变。无UI新增/布局变更，本轮不新增视觉/动效通过结论；声音继续唯一 RD-047。归档、合入与真实部署记录随后追加。不推送。

## 本轮先前共享耳机部署 #277

此API工作前，用户已授权“开始”且选择耳机连手机。#277隔离全发行构建成功，Huawei PLA-AL10/API31 serial 3EV0225618004634 覆盖同签名 c2417111 APK，原安装时间、Room唯一电脑/Keystore及偏好保持；普通电脑部署 f3df672f EXE、上表helper/DLL，原DPAPI及信任字节保持。API当时无音频配置路由，用户要求补建，整票interrupted收尾，无音频共享发起/听感结论。私有回执、备份、APK/完整包及当时实际手机页面见 `D:/tool/LinkOS/.builds/shared-headphones-deploy-20261013-01a13565`。首次隔离profile路径断言失败后查明MSIX实际路径，再精确清理成功，回执已纠正；未把过早清理备注作为成功证据。

## 第二阶段#287与电脑外放修正

发行c3ed026c与配套helper/DLL已覆盖普通电脑，原身份/通道偏好保留；首次旧进程退出后CopyFile WinError32，经核对文件/状态未改变及精确旧进程已退出后一次恢复复制成功。原绑定同Wi-Fi恢复，手机选AirPods Max/耳机连手机并开始，API streaming id d69de684ac1bfc77517075255bb99298。两次五秒低幅660Hz提示音；用户报告“听到了，但是电脑也同时外放”，只证明此单向提示音到达。精确新API停止成功，采集/提示音helper均结束，#287按failed释放；追加要求电脑自动静音/结束恢复。原信任JSON的last_seen正常更新，须按固定身份/公钥/权限核对，不以文件全字节相等作真实连接验收。必要私有证据在 .builds/desktop-audio-api-20261013-01a13565。

修正范围与解耦约定见workbook及Shared_Headphones计划新增小节，静音租约只由Windows平台Bridge管理；既有Audio Hub、UI/API共享边界不增加可变系统状态。未把原#285或#287声音到达自动算作静音通过。

## 自动静音修正：第一阶段 #295

被测运行输入摘要 `55d808fe7860f38b352019c8fa0bb5f5e903df378d01bb8018205080d0dfb236`，289文件含新header/检查脚本，规范同上，明细mute-source.json。#295实际取得active/ready/exit0后执行，结束前逐文件重新核对一致；所有操作启动器均检查精确owner/worktree的active票，不满足即退出。此前#289新管道fixture实际失败于Windows CRLF，清理释放后修复STATE/READY行末规范；#291等待状态下误调度Rust/native，马上清理、撤票，结果移入unqualified-291文件，**不作为验收证据**。#294未执行、撤回后精简空闲状态及加入无STATE超时回归，再申请#295。

| 范围 | #295实际结果 |
| --- | --- |
| Rust自动 | lib5/bin89通过，8 ignored；STATE0/1、CRLF、EOF精确子进程回收、非法启动、无STATE超时通过 |
| Windows虚拟WASAPI | 显式CABLE render；原mute false/true各自恢复，标量音量0.424138不变；静音时采得合成PCM peak241；并发租约拒绝、用户取消静音保留、父进程异常退出恢复通过 |
| 原生Bridge | 实际play/capture，播放不静音、采集静音；强制采集子进程故障及强制guardian结束后Drop fallback恢复通过 |
| 前端/发行 | npm15、TS/Vite通过；release构建成功，5项已有警告；真实隔离EXE五API、合作退出、清单/监听/profile清理、生产身份/信任保持通过 |
| API36 B | 第三次同源运行Room/Keystore/TLS实际认证、双向消息回执、五音频API通过，host/instrument各exit0；原AVD数据库/偏好逐字节恢复 |

API36初次runner读到上轮隔离host历史phone-api，误以为新连接已就绪，断言失败并force-stop仪器；第二次新host遇到遗留测试DB，25秒连接等待失败，finally清理测试DB。归档已结束的自有host状态后第三次成功，未修改产品/测试源码、未清空普通手机数据。前两次日志分别保留bridge-stale-295、bridge-timeout-295；测试专用Keystore alias在首轮强制结束时可能残留，未声称完整Keystore恢复。原AVD生产身份/信任不受此alias影响。清理检查脚本首次只因摘要字段名不一致失败，在所有清理断言完成后更正输出字段再通过。

发行：EXE `e83d9ab7049b9de56004cb699e9e7b278b63d6a3f14a6c99c9a62a7423330abb`；helper `5006821b2b74e61bee8125c83cb5e56ce952c049efbf0e8f1b859ea3338aef64`；DLL仍为上表3efe94ea。同源Android APK未改变。必要产物delivery、mute-*-result.json/log、mute-virtual.json、mute-bridge-result.json、release-smoke.json、mute-stage1-cleanup.json及commands/mute-*.py保留稳定证据根；自有AVD及5582/5583、host TLS端口、API清单、隔离profile已实际清理，虚拟端恢复原mute/volume。

限定解耦复查：**通过，本轮mute/UI文案diff及直接调用链**。Bridge独占capture进程、读取worker与MuteLease，按采集停止→worker join→lease释放顺序销毁；lease只调用native adapter，3秒有界握手/回收，启动失败也由Drop释放。原生endpoint mutex在还原后释放，stdin EOF适配父进程退出；HTTP/UI仍只复用Hub，没有新增静音状态副本或反向依赖。协议HTTP形状保持兼容，仅补充capture静音和停止恢复语义。范围证据为最终diff、现有Hub停止/断连清理调用方、管道及真实WASAPI故障回归，与音频验收分开判断。离线设备/驱动失败或同时强杀主进程和guardian不能保证即时恢复，保留系统限制。

UI实际采用原有苹果风格层级/控件与可访问状态，仅保留标题、标签、操作及短状态，移除说明段落；ios-hig/widgetkit/activitykit适用原则与avoid-ai-design精简指导落实在audio-share.ts，未改变布局/动效。本轮没有Windows真实界面预览，不把build当作视觉通过。真实Realtek静音及AirPods听感留到用户已授权的第二阶段单项复测。

## 最新main文档集成

静音实现3a3faea之后单独d4b2975登记RD-047。同步时main归档/删除记录前进：#300等待票撤回，未执行；放弃尚未提交的旧文档合并，重新merge --no-commit --no-ff main e47d146，逐项保留HANDOFF/workbook双方条目，并接受已静态核对的当前归档路径。全部运行输入289文件仍为55d808fe，无源码/协议/测试/依赖交集变化；#301取得active资格后Cargo5+89通过8ignored，无残留测试进程，释放后立即提交合并38703de。原#295虚拟WASAPI/API36/前端/发行证据按相同输入与相同产物复用，不新增声音/视觉结论。
