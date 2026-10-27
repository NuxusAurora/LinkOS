# 游戏更新与单人开局（2026-10-26）

实现233d1b8ad8d4118167b3f67974da222d1f399759，基线main e47e895；独立codex/game-module-update。Windows/Android游戏页增加更新及版本，固定官方清单验签、拒绝降级/同版本换包、同版不取载荷。Windows版本目录与原子active记录兼容旧安装；Android准备/激活检查代次及原记录，保留aim.json，失败保留旧组件。Arena统一可开始查询，单人无须人机且不立即结算，多人仍至少两队。

## 第一阶段

- #1222：Node游戏29、前端38，Rust games5/game_packages6及显式真实签名旧→新测试1通过；Android core与SkyGyroMotion JVM10、两APK、lint、仪器APK，Tauri实际debug主EXE和游戏release EXE构建通过。Windows紧凑行1000/360宽度真实浏览器检查、实际独立游戏EXE/stdio renderer单人开局、持续移动跳跃射击、离开结束与返回大厅通过；这些fixture不假称实体手机或联网输入。
- 实际独立gum-1222主EXE/API：公网签名1.2下载→同版更新且文件不变→实际原生游戏打开/停止→运行中更新拒绝→独立卸载，原核心持久文件保持。实例及reverse已停止，日常安装未动。
- 官方LinkOS_API36 / Android16 AOSP x86_64 / emulator-5580，read-only/no-snapshot：原游戏宿主3与手柄宿主8全通过；新更新测试5项中3项通过，2项为测试方法失败，#1222整体failed释放。UI截图实际可见更新按钮，原accessibility按文本查询未找到Compose虚拟树；空installed.json.new目录被AtomicFile读路径移除，不能制造写失败。没有将失败计为通过。
- 释放后仅改测试：递归accessibility节点文本/description，写失败使用非空目录。#1223重新构建仪器APK，新更新5/5及字体1.3实际同版HTTPS UI 1/1通过；截图确认版本、短状态及所有按钮可见。真实签名1.2→1.3/code4 DEX加载、旧APK清理、灵敏度175保持、坏签名/坏载荷拒绝、卸载/其他激活取消迟到更新、写失败旧版可加载均通过。字体恢复，AVD退出，构建结束后释放。
- 713个非Markdown输入核对：#1223与#1222仅GameUpdateDeviceTest不同，其余生产输入一致；最终规范LF摘要02c1e0ef95c19821d314146d98719d0b434d18aff213d583006b91cb16b8ad09。后续发布版本字段与公告另验，不能直接扩展此摘要。

## 解耦复查

通过，范围为计划的直接调用链。UI只调用包管理命令/读版本快照，包管理不依赖Activity或游戏规则；Android在组合层关闭自身控制器/房间后激活。Windows复用signed_payload与trust原子写，不增加URL/路径API；不动手柄数据。单人状态与胜负由Arena拥有，screen仅查询canStart，主程序不包含玩法。真实签名更新/取消、配置与原核心数据保持为相应边界证据；签名动态模块仍同UID，职责边界不冒称安全沙箱。

## 第二阶段及发布

正式候选0.2.29/code32补验#1225通过：原build-release签名NSIS/同签手机包、精确0.2.28双端差分逐字节重建；原Rust phone_update8/update_delta2/原公钥签名与篡改拒绝1共11通过。API36实际APK差分重建、原签名集合、目标包名/code32/版本0.2.29和篡改拒绝1通过，主APK与#1224八项一致。包内提取EXE实际API0.2.29、测试更新禁用，真实HTTPS游戏1.2安装/同版无写入/运行中更新拒绝/原生打开停止/卸载及核心数据保持通过；gum-1225最后保留旧1.2用于发布后新版本真实更新，进程/reverse/AVD已停止。730个发布输入原始SHA核对一致，汇总dc666d8ed4b867d7081a4c77d823daeb0e05278144bf14b9dfa158e696b54698。

| 固定候选 | 字节 | SHA256 |
| --- | ---: | --- |
| Windows主安装包0.2.29 | 19362980 | e150dd4a7a232a877f192763197f86515178bb4607b597fb98ed36f8214dac81 |
| Android主包code32 | 41211138 | c577b3ac90e03909bc531d90aec986ef1cd104062d17eebf2dd9bcb84b78e3f2 |
| Windows差分from0.2.28 | 19319532 | 6ab0acbaa1d889b5a0f5ba1e04c83657572d047351e79eeac0a6dd1e3af7970c |
| Android差分from0.2.28 | 281723 | 066c6f90dc007df59331e1433cec1cce380b792dbd3427069a9780167d617dd0 |
| Windows游戏1.3 | 1799168 | 6ef583bdb6dcb378d7fca3867e927cfac97ca3049f275db5616ceb61e203701d |
| Android控制器1.3/code4 | 2502828 | a26c2964fd20f214c8dfb9e426287448be1af4911fafdfa69b7aeb55aa8bc7ec |

实际包内EXE 75653632字节，SHA256 2ccaee82443e1ee9d3449899b987f7f81bc1b5824c015412936045345c4a6dcd。Windows差分接近完整包，不宣称显著节省；重建与发布均不能当作用户系统覆盖安装通过。

#1224发布候选：Node29/前端38、原发布器13/游戏发布器12/差分5、Android0.2.29/code32主APK/lint及API36游戏更新5+公告2+设置1共8通过。原0.2.28 APK/NSIS从已知服务器读取后完整SHA匹配历史正式载荷；native helper/DLL只取自该已验证原安装包，不混用未知目录。初次公网读取慢，基线读取改SSH并核相同SHA；仅重试读取，无发布重放。Windows正式签名构建被build.rs旧code31断言拦截，#1224整体failed，已停止构建/AVD后释放；随后统一32并由新票#1225补验，前述无关输入不变的有效子范围复用。漏改版本字段是构建准备错误，不能算正式包已通过。

RD-105/106/107与RD-108待用户集中真机测试：真实OEM体感/配置保留、手机扫码、单人手感及多人、日常主包更新/系统安装和网络异常。主包0.2.29/code32、游戏1.3/code4及配套双平台公告已发布，无日常安装或Git推送。

## 固定导出、合入与正式发布

- 发布实现3c5347e3b49482837614c55e25dbaac49caf107e；#1226原package-release绑定#1225和精确0.2.28，再次重建双端差分，原主/游戏发布器严格validate通过。固定归档55300277字节，SHA256 f6c27a5cde7c3c5a3b46e144e0de6b0935ce986e07e8a2e3d8da6dd4fc2f93d4。
- #1227固定将main e47e895快进94c4b8b7dccbfa008a1bcc38afdcaf8c96a5daba，730输入规范LF一致、主线干净并立即释放。后续仅文字记录及protocol.status描述更新，协议其余字段不变，单独静态核对，不扩称新功能测试。
- #1228上传归档后服务器完整SHA相同；原主发布器、同版主公告脚本和成对游戏发布器各执行一次且均published。原Android六字段、签名、不可变版本、手柄1.3与既有旧正式载荷保持。
- 公网五主JSON、四组件原始manifest/signature字节、六完整载荷SHA与上表完全匹配，206/Content-Range有界分段完整读取，无仅HEAD冒称完整下载。首页index→app→tools版本与双平台下载链接正确；公告页SHA256 2fac38ed55a18571d50da275b6b1b56b268e01e25cdf701a5ffd1f865fd5216c。主公告插入后700f846d4a3ed917a437027a8b5c98e469163449fac5ccf08a95b540bd1226b9，原页592383cd6965977049e375578e173df7840ed1e3268101626347b203a64c248c；逐次追加移除可恢复原字节。
- 实际包内0.2.29 EXE重新启动独立gum-1225，经正式HTTPS把已有1.2更新至1.3，随后同版检查、原生打开/停止新版及卸载通过，原两份顶层核心文件摘要保持。已停止进程/reverse/AVD后释放票，不代表真实手机系统安装/OEM/多人通过。
- 服务器同aurora-release锁下核对并删除本轮两上传目录、公告/清理脚本、上传归档和精确linkos-0.2.29-20261027053634备份：35文件139919628逻辑字节；6目标实际不存在，17正式文件和公告删除前后摘要保持。正式新旧载荷保留。

下载：[Windows x64](https://nuxusaurora.cn/updates/linkos/windows/0.2.29/LinkOS-0.2.29-setup.exe) / [Android 12+](https://nuxusaurora.cn/updates/linkos/android/32/LinkOS.apk) / [对应公告](https://nuxusaurora.cn/projects/linkos/updates/)。先更新两端主程序，再在游戏页更新游戏组件；无需人机即可一人开局。

## 本地收尾

已核精确绝对路径、任务归属、进程停止、无Git跟踪与重解析内容，删除本轮cache、Android/Windows生成目录及gum-1222/gum-1225两个隔离profile，共14344文件5212889572逻辑字节；11目标均实际不存在。两依赖junction解除，共享.tools/node_modules目标保持。原始APK/EXE、日志、截图/XML、回执、临时脚本及构建缓存已不可用，后续按源码/原配方与正式不可变URL重建；逻辑字节不是实测净磁盘释放量。管理工具归档返回“The task's primary checkout cannot be removed.”，未绕行，保留干净game-module-update源码worktree；不动日常安装/正式服务器载荷。

#1229已将收尾323d08d487903efdc9b0d7ee72bc4b81089c011b固定快进main，8份Markdown及protocol.status描述之外无变化，协议其余字段/向量相等，main干净。归档工具拒绝后的最终记录仅三份文字，按独立main纯文档票保存。
