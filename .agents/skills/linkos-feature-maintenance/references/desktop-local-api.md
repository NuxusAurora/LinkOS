# 电脑本机 API

2026-10-13 #266使用原fe66c42f普通API完成Huawei后台两轮真实Wi-Fi/热点恢复与消息子范围；手机新版0f0e2289，原DPAPI/信任权限及通道保持。端口占用处理必须先核对所属并具备结束无关程序的明确授权。准确证据与历史失败见[后台复测](../../../../docs/verification/Background_Network_Retest_2026-10-13.md)，当前范围只维护RD-045/046，不扩大本轮到长时/视觉或其他硬件。

用户2026-10-12要求API替代Computer Use。源码：`windows/src-tauri/src/local_api.rs`及安全/socket测试、`desktop_control.rs`共享连接适配、`protected_storage.rs`当前用户DPAPI；`main.rs`仅组合共享Sessions和监听生命周期。契约[desktop-api-v1](../../../../protocol/desktop-api-v1.json)，调用脚本`scripts/desktop-api.py`；设计/边界见[计划](../../../../docs/plans/Desktop_Local_API.md)。第一阶段#249/#250及限定解耦复核通过，准确命令、摘要、失败与清理见[验证记录](../../../../docs/verification/Desktop_Local_API_2026-10-12.md)。#252候选a91ba63已快进main，#253普通fe66c42f EXE已部署，原身份/可信公钥/权限保持、前台两网消息/各1条通过；后台热点110秒未恢复，整票failed。电脑原通道已恢复；后续网络/OEM异常仍按RD-045/046复测，不能称无感通过。

- 仅127.0.0.1动态端口，每进程随机令牌，DPAPI加密发布`local-api.json`；隔离实例放各自state，普通实例放app_local_data_dir。无Origin/CORS/重定向/代理，精确Host+Bearer认证。不要打印令牌或复制生产身份；脚本不自动重试修改请求。
- 只读状态、聊天状态、Wi-Fi/蓝牙开关、停止连接和既有可信设备消息发送；不提供授信、撤销、权限修改或采集。UI/API共用desktop_control→SessionService/Chat，设备身份和偏好不由HTTP层修改；返回设备状态删除public_key。手机协议未改变。
- 有界头/body/并发/时间，重复HTTP/JSON字段与传输歧义拒绝。监听退出取消/等待子请求，自己的清单按PID/端口核对后删除；重启令牌轮换。API启动失败不阻断原连接服务。DPAPI提取保持原identity.dpapi格式，不能顺带重建身份。
- 更新顺序：契约→解析和拒绝测试→共享后端操作→main组合→脚本与socket/生命周期回归→FIFO第一阶段API36联通→真机独立部署/原信任与RD-045切网验收。安全/权限范围扩展须明确授权，不以本地API存在绕过安全验证。
- 标准回归为Python客户端2项、npm test、cargo test和Android core/APK/lint。平台联测用`DesktopApiDeviceTest.kt`专用Room/Keystore，`android_desktop_api_host`通过既有`LINKOS_BRIDGE_OUTPUT`隔离宿主输出；真实HTTP脚本读取认证状态并发`api-reply`，手机/电脑都核对回执及单记录。发行EXE必须另以`--test-instance <独立id>`验证main组合、通道操作、重启轮换与runtime合作退出；不得只测HTTP替身。
