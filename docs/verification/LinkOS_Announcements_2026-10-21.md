# LinkOS 首次发布公告

用户授权发布到NuxusAurora/LinkOS_release和官网，并指定当前基准说明为“首次发布”；其他项目不放入LinkOS仓库。公告正文只含LinkOS，源文档docs/releases/0.2.11.md。官网URL为https://nuxusaurora.cn/projects/linkos/updates/，GitHub为https://github.com/NuxusAurora/LinkOS_release/releases/tag/v0.2.11，正式Release ID420338409。

实现a32aa69：scripts/server/publish-linkos.py提取tool_card，保留LinkOS标题/公告链接以及linkos-download稳定ID；公告标记data-project-announcement，放在copy区域以保持原下载按钮权限。后续产品发布不丢失入口。仅LinkOS公告和自身发布器/测试进入本仓库；官网通用页面、其他作品数据及导航补丁源码在D:/Code/codex/codex-work/personalpage/proflie/announcements/，依该工程规则保留本地未提交，不推送到本仓库。

#744发布器12项通过，官网实际桌面/320px呈现及游客公告跳转通过；#745公网字节和实际浏览器复查通过、GitHub正文正式发布，未新增Release附件，下载链接复用已发布0.2.11不可变载荷，旧v0.2.10保持。公告含首次基准和通知预览闪动修复，不增加应用功能/真机验收结论；未重新构建/安装客户端或改更新清单。凭据通过现有Credential Manager仅内存调用REST，未写入仓库/日志。

用户追加的“前往下载定位到对应项目”仅修改官网导航呈现；#747第一阶段与#748公网1280/320实际点击LinkOS按钮后对应下载卡片可见、焦点为linkos-download通过。源码2项/语法沿用#746，原开场动画的inert等待通过减少动态效果隔离，未声称修复或验收该动画。完整官网记录在其工程docs/project-announcements-2026-10-21.md，其他作品内容不进入本仓库。

限定解耦复查通过：tool_card只生成LinkOS展示标记，由既有发布器拥有版本/签名/下载路径；不改变打包集合、协议或业务状态。已通过测试覆盖后续版本仍保留公告与版本化下载。源码仓库未推送；官网/GitHub公告发布与源码Git推送分离。

任务原始临时资料清理完成：D:/tool/LinkOS/.builds/release-announcements-20261021内50文件425842逻辑字节已删除并确认目录不存在，截图/回执/临时脚本不再可用；服务器两轮自有暂存/备份分别10文件70172及6文件59045逻辑字节已删除，实际网站和公开公告保留。活动登记已移除，实际源文件和文字结论保持。
