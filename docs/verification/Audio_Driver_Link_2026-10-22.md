# 安装器虚拟音频驱动官方链接（2026-10-22）

## 范围与决定

用户最终选择由用户从供应商官网自行下载安装；暂停 SysVAD / 自签驱动路线。LinkOS 不打包、代理下载或自动安装 VB-CABLE，不购买证书、不移除当前 VB-CABLE、不改变系统默认音频设备。现有手机麦克风仍通过原可信会话和媒体桥工作。

驱动只用于“手机作为电脑麦克风”。共享耳机 `audio-share.ts → audio_share.rs → audio_bridge.rs → shared_audio.h` 直接用 WASAPI，不依赖 VB-CABLE。现有外设页 `peripherals.ts` 已显示缺少麦克风组件并禁用按钮，高级音频设置可重检；共享耳机页面独立显示 row.detail/设备读取错误，不能把共享耳机失败归因于未安装此驱动。安装器文案明确“手机麦克风所需”，不混用两个功能。

基线 main `a67a15c9a64704e5287beab10898235ad2a40d70`；分支 `codex/optional-audio-driver`，工作区 `C:/Users/jacky/.codex/worktrees/optional-audio-driver/LinkOS`。最初只在任务缓存获取 Microsoft Windows-driver-samples 的上游 `bb68ed5e770bce04dc5395ec9258dafab034184d` 和 WDK 开发包，没有修改或安装驱动；这些缓存随本任务收尾清理。

## 实现与边界

- `scripts/check-audio-driver.ps1` 只读查询 Win32_SoundDevice，按硬件适配器制造商和产品名称识别已有 VB-CABLE / Voicemeeter。禁用或故障设备仍是“已安装”，不提示重复安装；查询失败返回 unknown。退出码：0 已安装，10 缺失，20 查询失败。
- `scripts/installer-hooks.nsh` 的 `LINKOS_AUDIO_DRIVER_PROMPT` 在交互安装后运行有 5 秒输出等待上限的检测。仅明确缺失时显示原生可选提示，默认“否”；选择“是”才打开固定 `https://vb-audio.com/Cable/`。浏览器无法打开时给出同一地址。静默模式在检测前直接跳过；查询异常不打开网页、不阻止安装。
- `scripts/build-release.ps1` 仅将只读检测脚本加入现有 NSIS 资源；缓存/卸载宏保持原职责。无驱动二进制、无下载执行、无新增提权、无手机协议/应用状态/API变更。

官网由用户自行确认供应商使用许可并下载；官网下载页明确要求解压、管理员运行供应商安装程序，并在安装后重启。LinkOS 不代替这些系统/供应商步骤。商业使用许可与我们不分发驱动是不同问题，不承诺所有终端用途永久免费。

## 验证

实现 `58d6cbd`。第一阶段 #794 / Windows 宿主通过：`scripts/test-audio-driver.ps1 -OutputDirectory D:/tool/LinkOS/.builds/open-audio-20261022/test-4` 的 8 个硬件分类用例、缺失 10 / 查询失败 20 退出码、实际 NSIS 宏编译，以及静默不调用检测、交互已安装/未知状态不弹提示均通过。另直接 `-File` 运行本机真实检测返回 0，对应现有 VB-Audio Virtual Cable / VB-Audio Software。仅编译/运行独立安装宏夹具，不重建无关两端、不覆盖日常安装/更新缓存。无新 Windows 虚拟机或完整签名安装测试，不称该子范围已通过。

首次 #789：8 个分类用例通过，子进程测试经 `powershell -Command` 调用脚本时将退出码 10 规范化为 1，测试断言提前失败，尚未执行 NSIS。生产钩子直接用 `-File`，不经这层封装。测试夹具改为显式转发 `$LASTEXITCODE` 后重新排队；未在失败票内修改代码。

#791静态复核时主动撤回，补充 NSIS 寄存器保护和交互已装/未知分支执行；#792因用户追问共享耳机依赖而撤回，核对后只明确安装器“手机麦克风”文案，未修改共享耳机。#794的模拟查询失败产生 query.exe 用法输出，随后按预期进入 catch 并退出20；其他结果无异常。它不代表真实 WMI 错误，也未安装驱动。

四个被测脚本原始字节 SHA256（Git换行规范化后另以blob核对）：check-audio-driver `85e1ef9cf5f00905ed93babcd8cee785a1fc809a01da7b4eeffc6e56d37b3195`；installer-hooks `c3a39c75df05fea29645c9bad1a03d3487c5ce6071d5d6daacc203ec4f2ac195`；build-release `cef2cbf0b8fbf64eb0258e8d7978a9489c659982e5c05335aa9f2e15651dc06d`；test-audio-driver `0eb5b5a8ecc9283f6ed1282ce78e09ac192178e37dd1e85456fe122542caa2df`。

完整正式签名 NSIS 的资源布局/普通交互缺失提示、浏览器打开/失败、用户下载/系统安装和重启后组件刷新，仍需 RD-087 集中验收；本轮不把夹具或静态核对当作完整安装和视觉验收。

## 解耦复核与收尾

限定解耦复核通过：最终 diff 及 build-release→安装根资源→NSIS→只读检测链路已核对。检测只返回状态，NSIS 拥有选择与固定页面跳转并保护调用者寄存器，打包只登记资源；业务会话/媒体桥/默认设备不依赖此可选提示。没有逆向业务引用或新增共享可变状态。未将这一结论扩展为全仓库审查或完整安装验收。

本轮未公开发布、未安装日常程序、未卸载驱动、不推送。已删除最初自研路线临时上游和 WDK 下载/解压缓存 2601 文件 / 445371214 逻辑字节，以及测试夹具/剩余缓存 3 文件 / 44018 逻辑字节；任务缓存根确认不存在，原始测试夹具不可再读取，仅保留本文结论/摘要，按源码配方可取号重建。没有任务后台或驱动载荷依赖，不引入微软驱动代码；工作区在本地合入确认后管理归档。

本地合入 #795：干净且无本仓库测试EXE占用的 main 从 `a67a15c9a64704e5287beab10898235ad2a40d70` 快进到固定候选 `c244b0e1a0d2bfbe13209b4eb12273b3502f3319`。合后 HEAD 完全匹配、工作区干净，四脚本与被测实现 `58d6cbde79b46ebd1f185ffb090e0b11eab0338a` 的 Git 内容一致；Git结束后立即释放票，没有安装/运行业务测试，也不推送。
