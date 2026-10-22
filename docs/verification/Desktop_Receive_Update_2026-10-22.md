# 电脑更新到收件入口版本（2026-10-22）

用户最初要求双端更新并保留数据，随后明确“不用手机端”。最终仅覆盖日常Windows主程序；没有向手机发APK、调用安装、卸载/清数据、修改绑定或服务器发布。USB只读检测无设备；原手机通过可信Wi-Fi在线。最初已启动的Android APK编译完成，但该新APK未发送/嵌入或安装，已随缓存删除。

## 来源与构建

固定源码main `940e0f8bff356c0f83d63316be0bdd781e09cfa1`，包含收件入口实现bffa558和集成cd08644。独立codex/deploy-receive-file工作区构建，生产源码与固定HEAD无差异；版本仍0.2.12，为同版本本地更新，不覆盖已公开载荷。FIFO #801内Vite/TypeScript、`cargo build --offline --release --features tauri/custom-protocol --bin linkos`通过（8个既有warning）；独立target，不影响其他任务。

原日常缓存配套0.2.12/code15 APK SHA `86a14d5b880cc3e0f85639f8847c21ca73a2463b35b97ef4a9fbdf1f7fca1d96`与上次已验记录一致。复用原package-phone-update验证包名/版本/min31/签名并重新嵌入，原系统helper/DLL不变。候选唯一Tauri包类型标记UNK→NSS，保持原NSIS更新路径。实际交付EXE **71461376字节**，SHA256 **`e5180fdb4de835355c0a4c3d353113548381d4df878e9e329522a004c35fa406`**。

实际隔离EXE `check-shell-send-native.mjs` 15项通过，实例shell-147c540f0d2c正确停止；实际嵌入WebView冷/热发送框截图已预览。测试目录未附helper，因此其“请构建共享音频组件”提示不作为日常组件损坏；日常原组件随后逐字节核对保持。不重复#793功能/Android设备验收。

## 原位更新与保全

复用普通桌面上下文和本机API读取状态，确认无活动传输/采集/更新，聊天为空。更新前内存有1条已完成剪贴板传输任务，私有导出随本轮保全，重启不声称内存任务历史持久化。由API描述符取原PID32416，再用进程句柄核实际安装路径，精确停止后创建私有ACL保护备份：状态、全部收件及旧EXE逐项SHA验证后，才暂存并原子替换主EXE并普通启动。未调用会改变通道偏好的connection/stop。

- 实际普通新PID **46920**，路径 **C:/Users/jacky/AppData/Local/LinkOS/linkos.exe**，实际EXE SHA与候选相同；启动器短暂PID4244不是日常业务进程。API版本0.2.12，自动更新原enabled=true保持。
- 原**43个持久文件**保持；仅trusted_devices.json的last_seen正常更新，剔除该时间字段后完整对象相同。identity.dpapi/server_id、原1条绑定/公钥/权限、名称、设置保持，原手机已自动Wi-Fi重连。
- 原收件**29文件/153223842字节**，相对路径、大小、SHA全部相同；WebView原目录不替换，clipboard-media、配套APK及更新缓存原位保持。所有其他安装文件/系统helper/DLL/卸载器逐字节保持，未重新注册摄像头。
- HKCU原verb标签为“发送到手机”，本机shell-send配置available/enabled/registered均true。原绑定重连及注册不是实体Explorer发送/OEM收件验收，RD-085/086继续待集中；手机新自动打开功能因未更新手机而未部署。

本轮无业务代码修改，沿用#793/#798限定解耦结论；没有新增依赖或API。正式EXE启动/本机API/数据保全通过，不扩大为手机、音频/视频或完整实体功能通过。

## 清理

构建与测试进程结束后释放#801，仅日常程序按用户要求继续运行。任务私有备份/旧EXE/候选包/原始日志截图、独占Cargo与Gradle项目缓存、dist及唯一测试profile已删，**6825文件/2740955504逻辑字节**，七目标均确认不存在；共享node_modules junction仅移除入口、目标保持，不报物理净释放量。首次跨worktree Git跟踪检查误用main根报outside repository，后续按各自worktree检查无跟踪删除/生成物跟踪，清理范围均为本轮已核归属产物；不删除用户实际安装/数据。原始证据和临时备份不再可用，保留本记录摘要。无发布或Git推送。

合入前另清除普通桌面Python加载在主区生成的两个自有pycache（30043字节），合计6827文件2740985547逻辑字节。#803尚在等待时预检因未跟踪缓存拒绝，未发生合入；误填#802的结束请求被owner校验拒绝，未改变他票。取消本人的#803、修正记录后重新排队，不绕过测试占用。
