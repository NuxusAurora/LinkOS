# 电脑本机 API

2026-10-12用户要求电脑LinkOS提供API，后续测试不用Computer Use。首版提供本机连接状态、Wi-Fi/蓝牙设置、停止连接、聊天收发状态及消息发送；用于现有可信设备，无新增绑定或权限授予。之后继续RD-045真实Wi-Fi/热点切换验收。

仅监听127.0.0.1动态端口，HTTP/1.1 JSON，每进程256位随机Bearer令牌；本用户DPAPI加密后连同端口/PID发布到app_local_data_dir/local-api.json，测试实例发布到自己的state目录。拒绝Origin、非精确Host、缺失/错误令牌、重复/歧义长度、chunked与超过16KiB的请求。没有CORS、LAN监听、任意命令执行、配对/解绑/权限修改或媒体采集接口。令牌不输出到日志，退出删除自己的清单，重启轮换；失败仅使API不可用，现有LinkOS连接正常启动。

解耦约定：local_api只拥有HTTP解析、令牌/监听/请求任务和取消；desktop_control拥有命令契约及到现有SessionService/Chat Hub的单向适配。Tauri与API共用连接命令，状态/身份/信任/通道偏好仍归现有服务，API不直接改数据库或维护第二份连接状态。组合层注入共享Arc/handler，退出先关闭API再清理会话；限时请求及有界并发，取消中止所有子请求并等待，不留下端口。DPAPI保护提取为下层protected_storage，身份和API都依赖它；不改变原身份加密格式。脚本读取清单并在本机解密，不打印令牌。

验证：FIFO第一阶段运行Rust安全/真实socket/DPAPI/取消和共享服务回归、前端回归/构建，专用API36模拟器通过真实TLS首次绑定配合本机API观察状态和发送消息。错误令牌、Origin、Host、重复字段/长度、超限、两个实例令牌隔离、退出清单/端口清理必须实际通过。生产身份不复制进测试实例；真机另票保留原身份/信任部署后验证RD-045，不能将API/虚拟机通过视为真实热点通过。#249/#250同源第一阶段及限定解耦复核已通过，证据集中`docs/verification/Desktop_Local_API_2026-10-12.md`；本轮无Android生产代码或手机协议变更。
