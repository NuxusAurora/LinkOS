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
