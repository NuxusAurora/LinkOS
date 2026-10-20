# 0.2.8/code11 · 发布扫描展平与新界面

用户2026-10-20明确授权服务器更新。基线main931fd61804e9903173334c605dea3bf815ba6b1e，独立codex/release-028-flatten；版本实现71028123cbee8fd0e43515b2451ec9580943dcda，只修改八处版本元数据，扫描业务沿用59c6d4b。入口拍照→扫描文档，大预览/裁边/展平/增强，自动纸边＋手动微调。macOS继续待既定环境；未手动安装日常双端、不推送Git。

## 第一阶段 #690

459项规范化运行输入SHA256 6aec95503bc52137400940959ed1bc11194412f391ab56e70903354c37a70900，前后逐项一致。Rust库10/主157（18忽略）、Node27、Python差分5/发布11/路由5、TS/Vite、core143、双APK/lint0错误39警告4提示、原生桥接/相机组件及签名NSIS通过。最终Windows签名/可信版本及篡改拒绝1、Rust实际差分1通过；Python两端实际差分逐字节重建等于完整包。

实际HTTPS下载正式0.2.7基线并核对Windows18232790字节/SHA5d78b4a642dc3a9178d924b6e30f0b4d1b2405f2e1d55bda89ff2b3bb63a2907，APK39066079字节/SHA73a3d3905b2bef0c136977a62b5c1d3e92c23a4d8c1d41d5caad1c3601e4692b。新Windows差分仅省43863字节，APK差分752213字节；客户端仍仅在匹配且更小时使用，否则完整回退。

|载荷|字节|SHA256|
|---|---:|---|
|LinkOS_0.2.8_x64-setup.exe|18267525|b3103310c22685e3c3e99e573de675e4f2ecf47b08fd2f379e5f5e1b5d7512ec|
|LinkOS.apk|39180767|d9b4a457125d0e2ef3fbbe560dac199b7dd6b5a12141b8f58495b482f7750971|
|windows-from-0.2.7.ldp|18223662|24f23092e80bb410fc63b5fcdc49d0ee727c9133e0780000544290641e8fb8c4|
|android-from-0.2.7.ldp|752213|9b11e4a992a6e2fee6fa92eac8efec0c2b726b47729b3836263441d9a633988c|

官方LinkOS_API36/emulator-5580、Android16/API36：DocumentScan5＋UpdateSettings1＋UpdateProgress2＋FileProvider2共10项通过；深色font1.3曲边拖动1、横屏原图/重建/PNG生命周期1、真实0.2.7→0.2.8 APK重建/原签名集合/目标版本code11/坏摘要拒绝1通过。原生浅深/大字/横屏已查看，整表内容保留，曲边节点跟随；真实纸面质量不由合成图案证明。拍照二级菜单/真实相机入口业务源码未变，沿用#687记录。

正式delivery EXE以--test-instance release-028-690启动，runtime SHA与载荷一致，GET /v1/update version=0.2.8、enabled=false，合作退出0；不当作Windows全部视觉/实体联调。原模拟器主题/字体/旋转还原，私有会话由测试清理，自有截图/差分夹具删除，应用/EXE/AVD实际退出后#690 passed释放；没有reverse、root、清数据或重启共享ADB。

限定解耦复查通过：八处身份元数据不改协议、权限、扫描几何/草稿/字节快照、系统确认或更新状态机；构建/签名/差分/发布器仍各自负责，diff/调用链与完整回归/实际重建限定证据。真实卷曲纸张/OEM/可信电脑PNG、NSIS/Android实际更新/系统确认及网络异常仍RD-069/059/060/066待集中。

辅助只读服务器命令首次因跨shell引号失败（远端Python语法错误，无写入），改为base64载入固定脚本后预检通过；未修改产品或重试发布。

## 合入与服务器

发布前已确认服务器0.2.7/code10及旧包SHA正确，新0.2.8/11路径不存在。实际合入和一次发布已完成，结果如下；公网仅两latest/两delta及四HEAD，服务器核对四SHA及旧包不变，按用户要求未完整下载公网四载荷。

#691将固定c98224d082fda8d032a14dff67594b040046939c从931fd61804e9903173334c605dea3bf815ba6b1e快进main；实际HEAD相同且干净，459输入和四载荷摘要一致，Git结束立即释放。

#692沿用既有SSH信任和publish-linkos.py，aurora-release.lock内一次发布返回published，0.2.8/code11，source71028123、first_stage_ticket690、base0.2.7。下载：[Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.8/LinkOS-0.2.8-setup.exe) / [Android](https://nuxusaurora.cn/updates/linkos/android/11/LinkOS.apk)。公网两latest、两delta逐字段一致，四载荷HEAD200与长度正确；服务器四新载荷完整SHA等于上表，旧0.2.7两完整载荷SHA保持。未从公网完整下载新Windows/APK/两patch，不称公网下载SHA通过。

同一服务器发布锁内核对当前清单、精确路径无symlink/活动fd依赖后，删除/home/ubuntu/linkos-release-0-2-8-flatten-20261020及/var/backups/nuxus-homepage/linkos-0.2.8-20261020145622，21文件/76497818逻辑字节，目标均不存在；正式载荷/其他产品/生产数据保持，原始暂存/备份不再可用。发布/核对/清理命令结束后#692 passed释放；无发布重试、日常手动安装或推送。

#693将发布记录固定e089ed786b86187715f5a2c6f138bde2e2f64570从c98224d快进main，459输入与四载荷再次核对不变且main干净，Git结束立即释放。核对无本任务运行依赖/跟踪文件/重解析成员后，删除任务worktree内Android app/build/core/build、Windows dist/gen/target、D:/tool/LinkOS/.builds/release-028-flatten-20261020及唯一release-028-690测试profile，共12889文件/6476402569逻辑字节，精确目标均不存在。仅移除.tools和windows/node_modules两junction入口，保留共享依赖/官方AVD/日常安装/用户数据与正式服务器载荷；未测量实际磁盘净释放。

管理工具归档codex/release-028-flatten，附件archived_worktree，磁盘C:/Users/jacky/.codex/worktrees/release-028/LinkOS及Git worktree登记均已移除，Git历史/恢复快照保留。APK/NSIS/patch、私有备份、原始日志/截图/XML/测试报告/临时脚本均不再可用，后续按源码及不可变服务器载荷重新准备。#694仅四文档收尾和移除活动登记，运行源码未改变，无重发/手动安装/推送。
