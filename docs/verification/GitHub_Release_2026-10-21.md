# GitHub 安装包发布

## 2026-12-15 迁入公开主仓库

[主仓库 Releases](https://github.com/NuxusAurora/LinkOS/releases) 现为公开手动下载入口。[旧仓库](https://github.com/NuxusAurora/LinkOS_release/releases)保留原发布、附件及下载链接。迁入的标签分别指向当时的打包源码。下方 10 月记录中的私有仓库描述为当时状态。

| 版本 | 主仓库 Release ID | 源码提交 | 附件 |
| --- | --- | --- | --- |
| [v0.2.12](https://github.com/NuxusAurora/LinkOS/releases/tag/v0.2.12) | 483291807 | `6f9cbf563ad4d9f1ec79b3c039043b072b2a080f` | Windows、Android 和 SHA256SUMS.txt |
| [v0.2.11](https://github.com/NuxusAurora/LinkOS/releases/tag/v0.2.11) | 483290804 | `ed50e2048e4ec5fc9ea91eee2d3a24d7702e5524` | 原公告无附件，两个官网包的 HEAD 均为 200 |
| [v0.2.10](https://github.com/NuxusAurora/LinkOS/releases/tag/v0.2.10) | 483291667 | `9603d62eeda58471db67dd2acaa8f5bb49abad98` | Windows、Android 和 SHA256SUMS.txt |

#1635 核对远端标签、Windows 版本及 Android code 13、14、15。完整下载旧库六个文件，共 114,937,671 字节，核对原发布记录和校验文件。新旧库长度与 GitHub SHA-256 全部匹配。转正式后用匿名 API 和 Git 核验，还分别读取新库四个安装包的前 4 KiB 和两份完整校验文件。两个仓库的 Latest 都返回 v0.2.12。已删除本次下载、临时脚本和回执共 12 个文件，逻辑大小 114,973,664 字节。

此次未推送分支，远端 main 为 `5c7df9d5`。官网 [0.2.46](Release_0.2.46_2026-12-12.md) 的版本提交仍在本地。未改变应用更新服务、签名、差分和安装状态，未重建或新增设备验收。

后续经授权在 `NuxusAurora/LinkOS` 创建发布。先核对远端完整提交号、双端版本、已有标签及草稿。若有同名标签，先确认它指向正确提交。使用对应版本的说明和正式载荷，先上传草稿，对照原始字节数、SHA-256 与 GitHub 的 `digest` 再公开。中断后重新读取草稿和已上传附件，复用核对一致的内容。发布后匿名核对源码标签、下载和 Latest。应用内更新继续沿用官网。

## 0.2.12更新（本地2026-10-22）

[v0.2.12](https://github.com/NuxusAurora/LinkOS_release/releases/tag/v0.2.12)已正式发布，Release ID420402523，#769先上传Windows/Android/SHA256SUMS三个附件并逐项核对服务端digest与长度，再从草稿转正式，匿名读取通过。复用同一已验证官网载荷，完整SHA集中[0.2.12记录](Release_0.2.12_2026-10-21.md)，说明源docs/releases/0.2.12.md；旧v0.2.11/0.2.10保持，私有源码没有推送。GitHub连接器无Release附件操作，沿用原Credential Manager内存认证和REST/curl，不保存凭据；未下载GitHub附件重复验收。当前电脑已更新0.2.12及原数据保持，手机不安装，#769实际范围/公网续读与本轮原始资料清理同版本记录。

## 0.2.11首次发布基准公告

用户指定当前基准说明为“首次发布”。正式[v0.2.11](https://github.com/NuxusAurora/LinkOS_release/releases/tag/v0.2.11)，Release ID420338409；正文只有LinkOS功能与原官网下载链接，未新增安装包附件，未上传其他作品或私有源码。官网入口/projects/linkos/updates/，具体实现/验证/范围见[公告记录](LinkOS_Announcements_2026-10-21.md)。

## 0.2.10安装包发布（历史记录）

用户于 2026-10-21 授权发布到公开仓库 `NuxusAurora/LinkOS_release`；源码仓库保持私有，本轮不推送源码。公开仓库只放使用说明、更新记录及 Release 附件，不添加开源许可证。

目标为现有正式 0.2.10 / Android code13；复用官网不可变载荷，下载后对照 [原发布记录](Release_0.2.10_2026-10-20.md) 核对完整 SHA256 与长度，不重新构建、安装或增加功能验收结论。GitHub 附件另用服务端 digest 对照本地 SHA256。

已正式发布：[v0.2.10](https://github.com/NuxusAurora/LinkOS_release/releases/tag/v0.2.10)，Release ID `420247152`；匿名 REST latest 返回正式版本及三个附件，公开文档提交 `83a3143` 已通过 SSH 一次正常推送。Windows 18,281,083 字节 / `34aef5b9a13c3637695b6fdab83f4dd57ad65cf431ee5daa4139a3025e37378d`，Android 39,180,767 字节 / `f3301ef5717f3f1b0aa3f594f22c429c9339b39230efd0383ce0ea61a04cb103`，完整下载 SHA 与原版本一致，GitHub 服务端 digest 一致。`SHA256SUMS.txt` 176字节 / `6eaaf05700a3bbd7e62c1081e0fe5dc24e17f53ba90570156df48fd81500cb20` 也一致。未重新下载 GitHub 附件；无业务代码、构建、安装或新增功能/真机测试。

Python urllib 访问 GitHub API 出现 TLS EOF，改用现有系统 curl 的代理/TLS路径完成；创建草稿回执最初因本机GBK解码失败，改显式UTF-8后先读取并复用唯一空草稿，没有重复创建。所有附件核对后才转正式。

#725仅准备文档提交812a407；#726在修改结果文档前以not-run释放，未持main锁发布或清理；#727保存最终交接。独立缓存 `D:/tool/LinkOS/.builds/public-release-20261021` 已核对自有、无重解析点和上传进程后删除，38文件 / 57,507,428逻辑字节，路径确认不存在。临时安装包、脚本、回执及临时公开仓库clone均不再可用，远端公开文档/附件和官网原正式载荷保持。私有源码仓库没有推送。

维护：SSH 负责公开文档推送，REST API 负责草稿、附件和转正式；本机 Credential Manager 凭据仅在内存传递，不写入日志或仓库。先核对仓库可见性及已有 Releases；附件全部上传并核摘要后才公开。失败保留草稿并检查状态，不重复创建或覆盖既有版本。应用内更新仍走官网，不改固定域、签名或自动更新配置。
