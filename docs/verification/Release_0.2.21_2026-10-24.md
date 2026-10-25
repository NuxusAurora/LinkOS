# LinkOS 0.2.21/code24 · 2026-10-24

用户要求发布当前构建。基线main 47c2f4d（业务来源946cae8），独立codex/release-021。仅同步八处版本入口和新增唯一公告源；发现phone_update.rs仍为历史code22，本轮与APK/build.rs统一至24。

解耦约定：更新与安装状态仍归原Updates/AppUpdates/PhoneUpdate，版本只通过既有构建字段与清单传递，公告只读打包；复用原签名/差分/发布器及服务器锁，不新增业务状态或依赖，不改变信任、系统确认和失败回滚。后置检查限本次diff与直接调用链。

连续传输与胶囊功能沿用cd8a50b/#1069、Android互连沿用4c481d9/baa7a46/#1064；新版本签名、实际差分与API36更新定向验证待本轮执行。实体RD-097/098/099及更新RD-059/060/066继续待集中，不以服务器发布或版本构建替代。

#1084有效子范围：core171、Node38、公告3/发布13/差分5、双APK与API36更新3项通过。lint因本任务生成local.properties冒号未转义失败，产品源码未变；已释放票，修正ignored本地配置并重新取号，仅强制重跑lint分析/报告与剩余签名差分检查。

## 第一阶段完成

实现 `43d2d44be08afb9e3b4b102f43330d133e4c5937`。#1085强制lint分析/报告通过（0错误/52警告/6提示）、正常优化release签名NSIS构建5m35s、原生组件隔离COM/实际Start取帧Stop回归通过。Rust更新相关23项通过、0忽略，含原pinned公钥/受签版本/篡改拒绝、精确0.2.20 Windows差分、手机更新门槛与内嵌APK缓存；测试主包opt0/依赖release仅验证测试行为，正式NSIS仍正常优化。首个测试命令误传包内不存在的custom-protocol，编译前拒绝，改为原tauri/custom-protocol后通过，产品源码未变。首个API调用误传实例根目录而非state子目录只读失败，正确目录重读成功。

官方LinkOS_API36/emulator-5580、Android16/API36：#1084公告/设置3项，#1085实际0.2.20→0.2.21 APK重建、原完整签名集合/篡改拒绝1项通过。旧release-delta夹具同盘改名保全并原样恢复，未操作实体手机。APK九份公告assets与源逐字节相同。NSIS提取原生EXE/API实际0.2.21，测试实例禁止网络更新且无模拟设备；包内两原生组件与本轮native输出SHA一致。实例/reverse/AVD及构建测试进程已结束后释放资格。

587项归一化输入映射文件SHA `f19ef060673f5c90d8631b4928a92dba747c465b62b0658b4bbd38d88f6e540d`，构建/提交前一致。包内EXE SHA `007f3b1bc43657ae02b7026afd158cca77ee75aa8f5ef3ffb6cd044964ff2228`。APK原证书fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783。

## 固定载荷

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.21_x64-setup.exe | 19042629 | `25c34de1c307345f95495a87a922e2eccea4a06e55b9f3d641bcb7cd63cd03cb` |
| LinkOS.apk | 40876402 | `c4c2c27bb85dc09a917177936d3d49c665849685e3adbd424f8e505eb1e96606` |
| windows-from-0.2.20.ldp | 18999065 | `be3558759d43235e16425244c9daf16b6f635448fb3505e5be4c5f50fa6ba344` |
| android-from-0.2.20.ldp | 7241852 | `664f4926bc2ec2a9d179a6b33124def0b4d6a73626551fd7f5ee06989efc7926` |

精确公开基线NSIS SHA d681761e98ac92e6f6516291f18e420b102a8ac2e7b39c7fd281de82cdb42250、APK SHA ea9c179f01edea932463af0db0602800282bf337e21ed01a21e89d0746b6ad99，取自原服务器不可变路径并核对历史记录。Python双端逐字节重建通过；Windows差分接近完整包，不宣称显著节省。

限定解耦复核通过：最终diff仅既有八处版本字段/phone_update门槛及唯一公告源，更新/签名/差分/安装/信任/回滚仍归原模块，未增加业务状态、反向依赖或资源生命周期。原业务功能沿用已验证来源，不把本轮定向结果扩为实体性能/蓝牙/OEM或新UI视觉通过。

当前状态：0.2.21/code24已正式发布并核验完成；不替换日常客户端、不发布GitHub、不推送Git。

#1089原exporter固定43d2d44/proof1085导出，四载荷SHA/原publisher.validate/587输入/同源notes/Android六字段通过。首个内联文字辅助命令因PowerShell转义失败未执行，#1088等待票撤回，改独立UTF8记录脚本补齐回执及RD后重新取号，未在等待期间导出或操作服务器。

## 正式发布与收尾

#1091将main从47c2f4d固定快进 `ac94bbc2c3479dcdd0492ad82c0523c74fbdee72`，合后实际指针/干净状态/587归一化输入全部通过，立即释放；本轮实现仍为43d2d44。一次SCP上传唯一/home/ubuntu/linkos-release-r021-20261024，原publisher在aurora-release锁下一次返回published，nginx检查和原清单/delta路由核对通过。后续仅远端发布锁及只读静态文件核对、不含本机测试/设备/界面/安装，故撤回多余本机测试等待票#1094，未占用他人的测试资格或绕过测试执行。

同版本Windows/Android官网公告以旧页面SHA90c582df守卫，追加新article后移除可逐字节恢复旧页；新页SHA `f8cf3065e2c99fc2d13ba5a1f7050d867cab2a373d01e86520628265c0fa0af5`，与公网完整正文一致。五公网JSON（两latest、两delta、Windows不可变版本说明）与导出逐字节一致，notes对应唯一源；官网tools下载链接及app/index版本缓存链一致。四公开载荷采用1MiB有界206/Content-Range分段完整读回（19/39/19/7段），全文件SHA均与上表一致，服务器新四/旧两载荷SHA保持。首个本地核验脚本额外请求未公开的Android版本目录latest.json而404；核对原白名单仅公开Windows版本说明后纠正辅助脚本范围，只重做只读核对，没有重发或改服务器路由。

下载：[Windows x64](https://nuxusaurora.cn/updates/linkos/windows/0.2.21/LinkOS-0.2.21-setup.exe)、[Android 12+](https://nuxusaurora.cn/updates/linkos/android/24/LinkOS.apk)、[对应更新公告](https://nuxusaurora.cn/projects/linkos/updates/)。真实安装、数据保持、流式平滑性、安卓互连与OEM胶囊仍按RD-059/060/066/095/097/098/099待用户集中真机测试；本轮未替换日常安装。

正式包和公告核验后，在发布锁下删除本次上传根与/var/backups/nuxus-homepage/linkos-0.2.21-20261025031721，共24文件86,296,908逻辑字节；正式新旧载荷与公告保持。本地核精确绝对路径、无跟踪文件/重解析点/自有运行依赖后，删除D:/tool/LinkOS/.builds/release-021-20261024、worktree自有Gradle/Kotlin/app/core构建/local.properties/dist/gen/target、实例租约和r021-current-build测试profile，共9,496文件2,547,181,508逻辑字节，逐项确认不存在。两自有junction仅解除链接，共享依赖/生产数据/日常安装和他任务Downloads交付保持。原始包/日志/回执/截图/辅助脚本已不可用，后续从源码配方和不可变下载恢复；逻辑字节数不等于精确磁盘净释放。#1096仅本轮七份文档静态收尾，活动登记移除，不推送Git。
