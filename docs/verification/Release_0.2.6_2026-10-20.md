# 0.2.6/code9 服务器更新

用户于2026-10-20要求“更新服务器”，范围为最新已提交main的交互镜像和媒体剪贴板；基线f0dd640098b2ef71f86ff4ba98b54d5e48c38b0a，版本实现b54fc519e5127ccd2bc60affe1e09d08439eb23e，独立codex/release-026。仅八处版本/打包元数据，保留签名/差分/完整回退、系统确认/空闲门槛和原业务边界；不代理日常双端安装，不推送Git。macOS继续等待既定构建环境，未生成或声称发布。

## 第一阶段#668

449运行输入聚合SHA256 bd445190c64f069cd8bf4bd352efe342732041de3c14a24af37268b1ff50f6f4，测试前后逐项一致。Rust库10/主157（18忽略）、Android core130、Node33、Python差分5/发布11/路由5/API3、TS/Vite、双APK/lint、原生组件和签名正式NSIS通过。实际双端差分重建逐字节等于完整包，Windows实际NSIS签名/可信版本与篡改拒绝、Rust最终差分两项通过；APK与不可变公开0.2.5的原签名集合一致。

公开0.2.5基线：Windows17716250字节/SHA072b70ab4339c564f45a9a6673ba82cc956bf8f1b104531e5f6b52f17c90a748；APK38751504字节/SHA855d29dedc7d9be4e8fbab90c48f6f8cd8538823a4aaef8cf3baa09988b4eed7，均实际HTTPS完整下载核对。新Windows完整18208311字节，patch18164424，仅省43887；新APK39000463字节，patch931244。客户端仍仅选择基线匹配且更小的patch，否则完整包。

| 载荷 | SHA256 |
| --- | --- |
| Windows完整NSIS | 6871f31d3b2aaa808d76661289f9936e64a5990927a6f89fff3a7edc54f34db6 |
| Android APK | d432d93f0895398e399f0fd6731fd7909f16a694045de580d5e1ba155ed6fe15 |
| Windows从0.2.5差分 | 5bec27a75e7da971dcf66d55759f387879c47ec811613780b024e1f26e3766fe |
| Android从0.2.5差分 | 11903017a550c116c28b6817a7fccb50a22592978c093475b9aad061f3f1addf |

官方API36/emulator-5580使用本任务独立data/cache/SD/encryption镜像，原AVD qcow2用户数据不复制/写入；实际hardware-qemu各可写路径均指向任务avd。更新设置/流式进度/Provider双root隔离共5项通过；真实APK差分、目标版本/code9及原签名集合/坏摘要拒绝另1项通过。仅为外部夹具在此fresh userdata临时root目标adbd，准确包UID后chown自己的release-delta目录，再unroot；实际仪器仍普通应用UID，未重启主机ADB或操作真手机。

正式0.2.6 delivery EXE以--test-instance release-026-668启动，实际GET /v1/update版本0.2.6、enabled=false、嵌入前端主窗及合作退出通过，真实截图已查看；这只是无设备产品页，未扩展为新一轮镜像/实体功能验证。原交互与媒体TLS证据复用同业务源码#663，API31及600秒范围仍见Interactive_Mirroring记录。

辅助准备问题：域名SSH无已信任HostKey，未绕过校验；从Aurora只读RUNBOOK核实并沿用known_hosts已知111.229.103.70及既有pem。SDK API36不带userdata.img，改用AVD小型初始lower layer和SDK初始加密镜像，不复制现有qcow2。原生宿主初次误从/v1/status取version，修正读/v1/update；随后与目标adbd重启并行导致ready读不到设备，串行等待fixture完成后同一产品源码重验通过。上述仅cache辅助脚本，不改被测源码；两次宿主均合作清理，未掩盖为产品缺陷或真实安装成功。

所有仪器/正式EXE/媒体子进程、专用AVD9280/watchdog与自有reverse均已清理；#668 passed释放，日常PID11624未替换。限定解耦复核通过：只版本/包常量，现有Updater/平台适配/签名/业务状态/UI所有权保持，无新增反向依赖；publisher与Aurora业务仍隔离。

## 发布与实体边界

待固定候选排队合入main后，复用scripts/package-release.py与scripts/server/publish-linkos.py，沿用aurora-release.lock一次发布，再核对两latest、两delta.json及四个公网完整下载SHA。当前尚未发布，公开仍0.2.5/code8；失败停止，不自动重试上传或部署。

唯一真机清单RD-059/060/066后续安装/网络异常及RD-074–079交互/媒体矩阵保持待用户集中验收。签名、重建、正式EXE与模拟器通过不等于物理系统安装、Explorer/常用App、OEM、声学同步或听感通过。测试包/备份/原始证据为活动发布依赖，结束后按默认规则删除并记录实际结果。
