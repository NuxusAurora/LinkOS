# 手机 ADB 信息页（2026-10-26）

用户确认：手机设置增加ADB入口，显示本机Wi-Fi IP并打开系统无线调试；普通APK不显示系统配对码，配对码/端口仍在系统页查看。原电脑组件恢复记录独立保留，本功能不改电脑端。

- 基线：main `4a93d22b8d2082990a326f4b87e061fe99064e59`；分支`codex/phone-adb-info`，独立worktree。
- 入口：`adb/WirelessAdbPlatform.kt`只读取非VPN Wi-Fi网络IPv4及执行固定系统设置Intent；`adb/AdbSetupActivity.kt`展示快照、恢复/显式刷新、处理返回和系统跳转失败；MainActivity/PhoneLayout只组合导航，Manifest非导出Activity。
- 生命周期：无后台线程/网络订阅/新权限/持久化，不读取或保存ADB配对码，不切换调试开关、不扫描/配对/连接/控制。页面按既有foregroundStarted(owner,true/false)计数参与前台行为；IP不是连接端口。
- UI：ios-hig-design及avoid-ai-design按现有设置系统应用。20dp边距、语义字体/浅深色、48dp标准按钮、可选择IP、无装饰面板；字体缩放/滚动按实际预览记录。
- 解耦约定：网络和Intent外部依赖只在适配器；UI仅快照和显式动作，设置页只导航。系统设置不能打开时逐级回退，不依赖LinkOS绑定码/会话/ADB服务。完成前复查上述直接调用链与无后台资源路径。

## 验证状态

实现`697c9af811e65e2b164d33db2ccf890b7485b040`，第一阶段最终#1141通过。Windows本机官方LinkOS_API36 / emulator-5580，Android16/API36，4096MiB、2核、swiftshader、headless/no-snapshot；独立双APK及lintDebug通过，0错误/53警告。Android目录命令：Gradle `:app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process --console=plain`；JDK21.0.12.1+1、既有gradle-home共享依赖，构建输出在本worktree。

实际`am instrument -w -r -e class 'dev.linkos.app.adb.AdbSetupDeviceTest,dev.linkos.app.ui.PhoneLayoutDeviceTest#homeHasOfflineActionsAndSeparateFeatureDestinations' dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`，4项/16.194秒全部通过：地址过滤/去重/断开清空；设置正常/无handler/权限拒绝/开发者关闭回退；设置→ADB/刷新/返回；原五个业务页面及权限入口。旧通知断言仅改为现有页面的“与可信设备同步”，通知业务未修改。

实际Wi-Fi AndroidWifi地址10.0.2.16与系统`cmd wifi`一致；用户点击打开无线调试，在`development_settings_enabled`未设置时进入`com.android.settings/.homepage.SettingsHomepageActivity`，返回刷新正常。最终深色预览通过；#1139浅色1.5倍字体与断Wi-Fi预览复用，其布局/字体/网络读取未受最终系统跳转条件修正影响。没有启用系统无线调试或采集配对码；开发者选项已开启时的OEM直达/开发者页路径仍为实体待测RD-103，原RD-101不因此通过。

最终7份直接源码摘要`3656a02c00918313be068d67e44795cbb9cf59ac1bc94b1ddba96bc2b1064aad`（source-digest路径/哈希映射排序JSON求SHA256）；APK41,563,647字节，SHA256 `edcc3ad04aff41291140504bd19fa4b068fab1ba4c7b6595d4eb513af3887963`；测试APK3,200,017字节，SHA256 `47cdc7ad51d64054692c9c8fee4f84a44065495fd6db48ecce433e52b65c1c97`。

限定解耦复查通过：仅适配器→只读快照/固定Intent→Activity→设置导航直接链；无UI反向依赖、共享ADB控制状态、配对持久化或后台订阅。onStop/onDestroy按同owner移除foreground计数；失败只返回短状态，未修改其他功能。功能测试与此结构检查分别成立。自有AVD19564/5580-5581、仪器和Gradle退出，临时设备XML清理、Wi-Fi恢复关闭后释放#1141。

## 来源和限制

- [Android ADB使用说明](https://developer.android.com/tools/adb#wireless-android11-command-line)：配对码、IP及端口来自手机系统无线调试页。
- [AOSP AdbService](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/adb/AdbService.java)：配对管理及无线端口读取受MANAGE_DEBUGGING约束；本功能不调用。
- 直接无线调试action只作有界尝试，厂商导出情况不可保证；没有直达页时回退公开开发者选项，并提示选择无线调试。

## 产物

#1144将固定候选`9731692e76327dfdce99e87df26416ea4c5c364d`从main `4a93d22b8d2082990a326f4b87e061fe99064e59`快进合入；合后main干净、七份实际源码正文与被测worktree一致，锁已释放。未覆盖日常安装、不发布、不推送源码。

4253文件154,303,084逻辑字节任务产物已实际删除：独占`D:/tool/LinkOS/.builds/phone-adb-info-20261026`，以及本worktree `android/.gradle`、`.kotlin`、`app/build`、`core/build`、`local.properties`。删除前核对精确绝对路径、无跟踪文件/重解析点及无本任务构建/设备占用，删除后确认不存在；原始APK/日志/截图/摘要映射资料不再可用，仅保留本记录中的简短版本/哈希/票号/限制。逻辑大小不等于实测磁盘净释放量。共享JDK/SDK/Gradle依赖、日常安装/用户数据及其他任务保持。

管理归档工具返回`The task's primary checkout cannot be removed.`，因此干净源码工作区`C:/Users/jacky/.codex/worktrees/phone-adb-info/LinkOS`及对应Git登记保留，不强制删除或声称已归档。此前本聊天ADB下载恢复的临时缓存7,287,834逻辑字节也已删除；普通桌面固定官方组件是实际运行依赖，仍保留。

历史：首次纯编译生命周期方法名不匹配，#1138等待票撤回后修正；#1139双APK、新增3项及有效预览通过，旧通知文案断言和ignored local.properties盘符转义导致整票failed释放。发现开发者关闭时系统页立即返回后新增只读检查/设置回退；最终#1141复验通过。两轮AVD启动均遇SystemUI ANR，弹窗在本次页面启动前存在，明确关闭后主界面正常，同包再测通过；未将模拟器系统故障冒作功能通过。真机/OEM仍待集中。
