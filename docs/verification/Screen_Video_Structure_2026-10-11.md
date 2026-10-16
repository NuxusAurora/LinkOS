# 视频第6步独立结构复查（2026-10-11）

本记录保留**修复前**结论和复现。后续770b9f0已修复P2并通过#205回归/实际AVD集成，受影响播放器、精确ID调用方与Runtime生命周期复核见[修复集成记录](Screen_Recovery_Integration_2026-10-11.md)；以下失败不会被删除或改写为历史通过。

完成[视频计划](../plans/Screen_Video_Pipeline.md)第6步的结构复查，结论 **未通过**：发现一项 P2 取消/迟到回调缺陷，纯前端复现确认。职责、依赖方向、身份绑定及应用层媒体预算在下述范围内成立；迟到恢复失败不能影响新代际的约定不成立。第5步第一阶段通过证据保留，不能把其功能通过换成第6步结构通过。

本轮是主代理独立追踪复查，不委派、不修生产代码、不重新构建、不新增设备或视觉验收。只提交证据与交接。Huawei Mate70 Pro同5GHz、实体LAN/端到端延迟、手机/电脑实际硬件编解码、OEM后台/温度和辅助功能继续按唯一[RD-043](Real_Device_Pending.md)待用户集中真机测试。

## 范围与版本

- 设计分支 `codex/phone-screen-mirroring`，worktree `C:/Users/jacky/.codex/worktrees/phone-screen-mirroring/LinkOS`；起始HEAD `d9d670779f0fde79e7b227908d81ec816612ae6b`，实现版本 `626852225c1dadf12d6ec0ff9816772c619d5f66`。相对main共同基线 `c82d5fff12d6cc574d45bbfbc0d38864c9720935` 追踪正式AVC引入及受影响调用方；不把单个HEAD文档提交当整个功能diff。
- 当前目录仍有11修改/3未跟踪JPEG失败候选；读取其diff确认来源。AVC独立模块按磁盘当前源码复查；共用 `ScreenController.kt` 的ScreenState/ID生成和 `main.rs` 组合入口同时读取HEAD原版及未提交diff，结论仅针对已提交候选。14份旧文件与第5步preexisting摘要全部一致，未修改/提交或纳入新验收。
- [来源摘要](Screen_Video_Structure_Source_2026-10-11.json)保存26个入口、直接调用方/测试的HEAD和磁盘SHA及旧候选14份SHA。本轮运行的player及其回归内容与HEAD一致。对#186的241份代码/配置/脚本输入核对，237份HEAD原始字节相同；余4份磁盘字节与#186相同且归一CRLF/LF后与HEAD相同（含混合换行，不能仅把整个文件转成CRLF判断）。
- 实际重新计算#186的应用APK、仪器APK和EXE SHA，全部与[第5步记录](Screen_Video_Acceptance_2026-10-08.md)一致。旧记录的`source-after-186.json`为317份输入/14份旧候选均未变化。复用#179两端自动/构建、#186 API36 B长时与异常矩阵作为相同生产实现的历史功能证据；本轮没有重跑它们。

## P2：旧代际恢复失败会销毁新解码器

位置：`windows/src/screen-video-player.mjs:72`，`ScreenVideoPlayer.error()` 的 `deps.recover(generation).catch(...)`；调用方 `screen-video-viewer.ts:13` 将它接到Tauri `video_recover`。该catch只判断 `!disposed`，没有检查当前generation/epoch或恢复归属。

触发：第1代decoder出错，发出异步恢复请求并退休；原控制/媒体连接使第2代配置和首IDR继续到达。第2代已配置并接收首帧后，第1代恢复invoke的失败响应才到达（例如已处理命令的响应/IPC失败）。旧catch调用 `dispose()` 和 `fail()`，关闭当前第2代decoder、清两幅canvas；viewer再经 `end()` 发出本请求的 `video_stop`，把已恢复的采集一起停止，用户必须重新系统确认。

在真实player类上注入deferred恢复Promise，输出：

```json
{"reproduced":true,"before":{"generation":2,"disposed":false,"decoder":"configured"},"after":{"generation":3,"disposed":true,"decoder":"closed","errors":["Error: retired generation 1 recover response rejected"]}}
```

复现是契约时序测试，不是Huawei/网络故障实测。它证明当前catch允许旧结果操作新资源；现有6项player回归只覆盖旧decoder输出/error、消费epoch和正常恢复，没有覆盖恢复Promise迟到失败。

建议后续最小修复：在reset后的恢复请求处记录该次epoch/generation；失败仅在仍属于这一恢复代际时结束。新配置或另一次退休后忽略旧失败。补“新代已接收IDR后旧恢复失败不销毁/不stop”和“当前恢复失败仍结束”两种回归，连同旧consume/decoder/dispose回归一起检查；按FIFO验证后另提交实现、更新RD-043候选与证据。不要取消当前失败处理、放宽恢复期限或新增全局状态。本次复查不实施修复。

## 解耦约定核对

| 边界 | 实际追踪的归属与清理 | 结论 |
| --- | --- | --- |
| 手机领域状态 | ScreenVideoController持有control/target/request/binding、协商、代际、发送预算和反馈/恢复；StateFlow只读。时钟/closeCapture注入，ScreenVideoAdaptation是纯策略；SessionRouter从认证PairingController接入，finally/closeConnection按connection断开。 | 通过 |
| 平台采集 | ScreenActivity只保存待确认ID和发显式命令；ScreenVideoCaptureService拥有projection/display/encoder/Surface、HandlerThread及IO scope。每次系统授权、非exported且START_NOT_STICKY；首次创建display，后续detach/resize/setSurface，停止cancel scope并在handler移除drain/释放资源。晚操作检查destroyed/current(id)。 | 通过；OEM异常/资源释放仍属真机范围 |
| 独立媒体认证 | VideoConnection复用PairingClient固定TLS1.3/身份/SAN及鲜活挑战签名；媒体只resume。session.rs核对信任、原Wi-Fi控制session、device和Hub的request/binding/完整selection，单transport；Hub Guard/MediaGuard、revoke、服务器abort_all结束对象。媒体不创建信任、不替换control、不接文件/聊天Hub。 | 通过 |
| 协议与状态方向 | Kotlin ScreenMediaProtocol、Rust screen_media只拥有解析/协商/单残片，不引用UI/平台采集；Rust screen_video只依赖契约、领域状态/有限通道和本地Instant，不引用Tauri/WebView。窗口在screen_video_window/main组合，JS不写Hub内部状态。 | 通过 |
| 缓冲与恢复 | 单AU2MiB、片60,000/500ms；手机整AU含header入队前4MiB。Hub 4槽（含Config）/4AU/4MiB，adapter最多预读一个有界WS消息后等待capacity，持续压力退休。每代等配置/首IDR各5秒、3次/10秒、播放活性15秒；心跳不算FPS。 | 通过（应用层预算；不宣称OS/TCP/codec内部零缓存） |
| IPC/decoder/显示 | 精确video-id窗口才可subscribe/consume/recover/stop；订阅任务检查请求ID并在退出时只stop本ID。viewer串行Promise waiting≤5，播放器decodeQueue<8、时间戳≤32、单最新VideoFrame、延迟记录≤2048、错误记录≤8。retire/dispose清decoder、frame、canvas，dispose停RAF；输出/error/consume使用epoch，停止的旧窗口/MediaGuard不误停新request。 | 有界及一般清理通过；recover Promise的迟到失败未通过，见P2 |
| 兼容与授权 | AVC/LPSV独立于JPEG/LPSC，没有自动回退；保留单次系统确认、内存画面、无输入/音频/录像/自动采集。文件/聊天/相机协议未因AVC改写。 | 通过 |

有理由保留的依赖：ScreenVideoController复用纯ScreenState/ScreenProtocol.newId，PairingClient及WS envelope复用SecureConnection/既有传输大小约束，Rust Hub经mpsc/Tungstenite Message发控制。它们是共享契约/认证适配入口；不是跨用JPEG控制器可变状态，不需要为文件拆分另造接口。main与session作为组合层连接各模块。测试通过不替代上表结构证据。

## 本轮验证与限制

FIFO **#201**，owner `screen-video-step6-review-20261011`，2026-10-11 05:35:22–05:36:38 PDT；request返回active/ready=true/exit0后执行。仅运行两个短Node进程，无应用/设备/端口操作；全部退出且没有临时文件后以 `failed` 如实释放，原因是结构契约复现失败。

```powershell
rtk proxy node --test windows/tests/screen-video-player.test.mjs
# 6 tests, 6 passed, 0 failed；播放器源码未变
rtk proxy node --input-type=module -e "<下方完整fixture>"
# exit 0 = 成功复现缺陷，不表示结构通过
```

实际复现fixture（从设计worktree根目录，用Node模块模式执行）：

```javascript
import assert from 'node:assert/strict';
import {ScreenVideoPlayer} from './windows/src/screen-video-player.mjs';
const ctx={drawImage(){},clearRect(){},getImageData(){return {data:[1,2,3]}}};
const canvas={width:0,height:0,getContext(){return ctx}};
globalThis.document={createElement(){return {...canvas}}};
const decoders=[],errors=[];
let lateReject;
class Decoder {
  static async isConfigSupported(){return {supported:true}}
  constructor(callbacks){
    this.callbacks=callbacks;this.state='unconfigured';
    this.decodeQueueSize=0;decoders.push(this);
  }
  configure(){this.state='configured'}
  decode(chunk){this.last=chunk}
  close(){this.state='closed'}
}
const p=new ScreenVideoPlayer({
  Decoder,Chunk:class{constructor(o){Object.assign(this,o)}},canvas,
  consume:async()=>{},
  recover:()=>new Promise((resolve,reject)=>{lateReject=reject}),
  fail:e=>errors.push(String(e)),raf:()=>1,cancel(){},now:()=>100
});
const config={generation:1,width:576,height:1280,
  sps:'000000016742001f',pps:'0000000168aa'};
await p.configure(config);
p.error(Error('generation 1 decoder failure'));
await p.configure({...config,generation:2});
const bytes=new ArrayBuffer(30),v=new DataView(bytes);
v.setUint32(0,2);v.setBigUint64(8,1n);v.setUint8(16,1);
new Uint8Array(bytes,24).set([0,0,0,1,0x65,0xaa]);
assert.equal(p.feed(bytes),true);
const before={generation:p.generation,disposed:p.disposed,decoder:decoders[1].state};
lateReject(Error('retired generation 1 recover response rejected'));
await Promise.resolve();
const after={generation:p.generation,disposed:p.disposed,decoder:decoders[1].state,errors};
assert.equal(before.disposed,false);
assert.equal(after.disposed,true);
assert.equal(after.decoder,'closed');
console.log(JSON.stringify({reproduced:true,before,after}));
```

界面只读核对使用ios-hig-design及accessibility参考（安全区域、48dp/44px停止/焦点、文本状态）、widgetkit及advanced参考（画面比例contain、尺寸/摘要）、activitykit及patterns参考（准备/恢复/结束时清旧帧与取消归属）、avoid-ai-design detect及catalog（inside-design-system，沿用系统字体/项目蓝色和原生控件，不为装饰引入新依赖）。源码具备这些对应约束；P2正是实时资源退休后的回调问题。未改变样式或交互，未启动预览或重新查看运行截图；本轮视觉/动效 **未验证**，第5步实际预览仅按其记录范围保留。非Apple平台不套用原生API/entitlements或iOS评分。

静态/构建：范围、来源、产物摘要及文档静态核对；本轮没有新构建。第一阶段：本轮纯前端6项通过，额外复现使第6步结构门槛失败；#179/#186历史功能结果保留。第二阶段：本轮未执行真机/视觉，RD-043仍待用户集中验收。结束后只本地提交文档、保留设计分支及旧候选，不替换普通客户端、合入main或推送。
