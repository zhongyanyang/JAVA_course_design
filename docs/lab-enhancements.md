# 计网实验功能改动与验收

## 来源与范围

上游为 1BIMU/JAVA_course_design，MIT License；保留 LICENSE 与原作者署名。实验代码在 feat/network-lab-requirements 分支。
现有登录、联系人、聊天和服务端窗口的布局/样式不重做。对 view 文件的改动仅涉及：在线数据绑定、至少选择两位其他在线群成员、取消旧 10 MiB 限制、小组附件入口提示、退出关闭窗口、默认停用旧 P2P 语音入口；新增独立 TransferProgress 小窗满足进度和取消需求。

## 要求对应

| 实验要求 | 实现位置 | 自动验证 |
| --- | --- | --- |
| Java Socket、服务端中转 | IOStream、ChatServer、ServerTransferRelay | 真实回环 TCP 连接，文件不使用 P2P |
| 私聊与选人群聊 | ServerController、ContactListView | 群成员收到、群外连接收不到、非成员不能发入 |
| 任意文件/图片与进度 | FileTransferClient、TransferProgress | 24 MiB + 23 字节、空文件、PNG、中文名、数百次字节确认 |
| 传输不阻塞界面 | 文件读写/缩略图/保存均后台执行 | 传输时其他连接正常聊天；需手工拖动/点击实际窗口确认 |
| 在线名单与意外离线 | ServerHandler、MessageListener | 无心跳的存活连接、TCP reset、重复登录 |
| 取消与出错清理 | 两端取消、finally 断线清理 | 取消、错误偏移/校验、中途断开、离线目标 |

## 协议

每条消息是 4 字节大端长度 + 独立 Java 序列化对象；最大消息帧 1 MiB。
IOStream 通过 readFully 取完整帧，socket 级同步保证心跳/文本/文件线程不会交叉写坏帧。
反序列化仅允许 info.* 和 java.base 中的类型，并限制深度、引用数、数组大小。

保留原消息类型 1–8；9 是心跳请求/回声；10 是 Transfer_info。
文件生命周期：BEGIN → DATA × N → END。接收者以 RECEIVED 确认阶段和字节偏移；服务器等所有目标确认后向发送者发 ACK。
服务器和接收者分别计算 SHA-256，接收者只有在长度/校验通过后才把 .part 发布为已完成文件。
CANCEL/ERROR 终止整个任务；群传输中任一参与者取消或中途断开会终止该任务，已完成并交付给其他成员的副本不做远程撤回。
传输开始时固定当时在线的群成员，之后上线的人不会收到该次历史文件。发送端等待每次确认上限 30 秒。
服务端不把整个文件存入内存或写入磁盘；客户端使用 64 KiB 分块和系统临时文件。

## 给 UI 组员的接口

继续使用 MessageSender.sendPrivateFile/sendGroupFile/sendPrivateImage/sendGroupImage 即可。
它们的 boolean 返回值代表“后台任务已排队”，不代表对方已收完；真正完成由最终确认和进度窗口表示。
FileMessageHandler 保留 getFileInfo、getImage、downloadFile；原聊天文本中的图片/下载标识仍可用。
不要把传输循环、图片解码或文件复制移到 Swing EDT。
TransferProgress 可后续按团队风格重新设计，现阶段仅实现必要功能。
（UI 升级补充：`TransferProgress` 已适配接入统一队列窗口 `TransferCenter` 并新增 `attachFile(String)`；`FileMessageHandler` 新增带父窗口参数的 `downloadFile(String, Component)`；`ChatController` 新增 `sendImageFile(boolean, String, File)` 与 `openPrivateChat(String)`。）

## 手动验收（建议四个客户端）

1. 编译，先启动一个服务端，再启动 alice、bob、carol、outsider 四个独立客户端，各自注册登录。
2. 私聊发送文字、中文文字及多行文字，确认只有目标与发送者看到消息。
3. alice 选择 bob、carol 建群。少于两位其他成员时应不能创建。群里发文字，outsider 应收不到。
4. 私聊/群聊分别发图片和大于 10 MiB 的文件，观察字节进度；同时拖动窗口、继续发文字，确认无长时间卡顿。
5. 从下载链接保存接收文件，使用 Get-FileHash -Algorithm SHA256 对比原文件。群里两名接收者均验证。
6. 双方分别尝试取消一个尚未完成的大文件；确认任务失败且不会出现可下载的完整文件。
7. 任务管理器结束一个客户端，观察其他用户名单刷新；拔网线/禁用网络后最多约 16 秒应移除失联用户。
8. 传输期间中断任一接收端，发送端应显示失败，不应停在假成功状态。
9. 关闭服务端，客户端应返回登录界面并关闭旧聊天窗口；重启服务端后重新登录。
10. 同一客户端退出后换账号登录，确认名单、群和未读记录不会串号。另开进程登录同账号，旧连接应退出且新连接保留。

## 已知边界

本地编译使用 JDK 21，目标字节码 --release 17。59 项通信检查及 13 项 Swing 生命周期检查通过；后者可用 test.ps1 -Gui 复现。自动测试不覆盖真实多电脑网络或全套鼠标交互。
默认 3 秒心跳、15 秒失联判断不是操作系统级实时保证。弱网下可能需调整两端 chat.timeout.ms。
取消后重新发送，无断点续传；协议单文件上限 10 GiB，当前最大自动测试文件为 24 MiB + 23 字节。
收到的临时文件只保证当前进程内可用，请在退出前另存。聊天记录中的旧文件 ID 在程序重启后可能无法下载。
上游语音是 P2P，默认未启用；仅在客户端和服务端显式设置 -Dchat.voice.enabled=true 才能使用旧模块，该模式不满足本实验所有通信经服务端的约束，也未纳入验证。
上游小组模块不是普通群聊的必要部分，仅保留文本等原实现；实验演示使用普通选人群聊。
