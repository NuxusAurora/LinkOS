# 0.2.4 Windows / Android 最新功能发布

用户要求“推送服务器最新”。基线main d3bd5ff998800992164a0f55bc3bc01b13882f24，独立codex/release-024；本轮0.2.4/code7，包含已合入的拍照实时画面/成片展示、设备名称同步、任一端操作、聊天等高及更新进度。未纳入其他未合入设计，macOS沿用等待环境的决定，不代理日常安装、不推送Git。

仅修改八处版本/打包元数据。限定解耦复查通过：更新器继续拥有签名/同签与版本、下载/回退、业务空闲门槛和系统安装确认；差分只转换候选，服务器仅处理LinkOS不可变版本、原子清单及原下载条目。本轮不新增业务状态/资源所有者或依赖方向，不扩展为全仓库结论。

## 第一阶段 #609 通过

版本实现`20fe424afb48bcc615ab2a7958e898c4194e2853`；406输入冻结摘要fd1a6f41f2517b0b033fdb27dc0b47f16850a99b1a4006e66e28893e05d6d91d，测试后逐项不变。前端25/TS/Vite、Rust库5+二进制140（18手动/硬件项ignored）、Android core119/应用与测试APK/lint、Python差分5/发布11/路由5/API客户端3、原生组件及正式签名NSIS构建全部通过。

公开0.2.3/code6两个完整包与历史SHA精确匹配后作为基线。Android实际差分重建/版本与原签名集合、Windows实际完整NSIS重建和minisign可信版本/篡改拒绝通过。Windows完整17,722,897字节，差分17,678,826字节，仅省44,071字节；APK完整38,751,504字节，差分649,848字节，约完整包1.68%。客户端只在精确基线且patch更小时用差分，否则完整回退。

| 产物 | SHA-256 |
| --- | --- |
| Windows完整NSIS | `698e34446dd66d107c69a1c83d3d10a559661b2a5ac3d47cd23514cc3b94617f` |
| Android完整APK | `9b5f6e5626723acdbceefc4329822e24daec23c28d5c166628754b01682a3704` |
| Windows从0.2.3差分 | `4173c90bef12b7affc38cc812729ac3cace7ad2cc9975f9c43f883134c5bcfea` |
| Android从0.2.3差分 | `6d1d6fcaf82fe435c0ad88c499b105efcae7a3b514021badb1b46037a9d58159` |

官方API36 x86_64/emulator-5580使用任务独立userdata/cache/SD镜像，无wipe/reset原AVD。首次六项中差分因ADB所建release-delta目录属shell UID2000触发EACCES，其余五项通过；明确cmd package UID10150后只将本任务目录归属修正，APK/源码不变，原六项重跑OK (6 tests)，3.612秒。覆盖真实APK重建及损坏SHA拒绝、更新设置、两个Provider双root互拒、照片JPEG/名称约束；不是实体系统安装通过。

正式release/custom-protocol EXE显式--test-instance release-024-609，独立身份/状态；GET update为0.2.4/disabled，status及通知中心API通过。运行SHA与候选一致，按绑定pid/started_unix_ms的原stop-request合作退出；没有访问或安装线上更新。所属AVD/qemu及空闲Gradle/Kotlin已结束，其他进程和原AVD数据保持，#609清理释放后立即提交版本。

业务源码/界面不变，原#606拍照真实系统相机/AVC/照片呈现与单端TLS等证据保持其原范围；本轮不冒充重新执行实体对焦/OEM/真实Wi-Fi/蓝牙或所有视觉矩阵。实体新版本更新/异常继续RD-059/060，功能RD-066/067/068/070/071及原未通过项按唯一清单集中测试。

## main / 发布与清理

当前仅候选及第一阶段完成；尚未上传/发布，后续合入、四公网下载SHA和清理按实际结果补记。任务缓存D:/tool/LinkOS/.builds/release-024-20261019仍为活动发布依赖，不能提前删除。
