# Java 多人聊天室 · 计网实验界面版

基于 [1BIMU/JAVA_course_design](https://github.com/1BIMU/JAVA_course_design) 的 MIT 许可项目修改，保留原作者 BIMU、Yokumi 的署名和 LICENSE。
本版在计网实验功能的基础上更新了 Swing 界面。左侧可切换在线用户、群聊和小组，选中会话后直接在右侧聊天。传输中心可查看图片和文件的收发进度。

## 已实现的实验功能

- Java Socket C/S：私聊文字、群聊文字、图片、文件均通过服务器转发，不建立客户端之间的文件连接。
- 文件与图片采用 64 KiB 分块、后台传输和磁盘暂存，取消原界面 10 MiB 文件限制；协议上限为 10 GiB，已自动测试至 24 MiB + 23 字节。
- 进度按实际字节更新；发送端在所有目标接收端确认分块后推进，最终完成需通过长度与 SHA-256 校验。
- 支持发送端/接收端取消；断线、非法分块、校验失败终止任务，删除未完成临时文件。
- 在线名单实时更新；每 3 秒心跳，默认 15 秒无消息则清理连接（外加最多约 1 秒服务端扫描间隔）。强退/正常关闭的 TCP 断线可更快清理。
- 私聊、从在线用户中选择至少两名其他用户建群；群文字/文件仅发送给该群在线成员，不全员广播。
- 断线或退出清理聊天窗口并回到登录；建立连接在后台执行，连接超时 5 秒。

**不包含断点续传。** 取消/断线后需要重新发送。旧 README 对断点续传的描述不适用于本版。
原项目的小组模块支持文字聊天。图片和文件可以在所属普通群聊发送。
原项目的 P2P 语音默认禁用，启用时才显示入口。

## 快速运行（Windows）

安装 **JDK 17 或更高版本**，确认 java、javac 在 PATH 中，无第三方 Java 库依赖。
完整解压后，先双击 `start-server.cmd`，再双击 `start-client.cmd`。首次启动会自动编译。启动失败时终端会保留错误信息。

也可在项目目录的终端运行以下命令。

~~~powershell
.\start-server.cmd
~~~

另开终端启动客户端，可多开多个进程：

~~~powershell
.\start-client.cmd -Instance alice
.\start-client.cmd -Instance bob
.\start-client.cmd -Instance carol
~~~

每条命令在独立终端中运行。
首次使用请注册，**没有预置账号**。同机连接填 127.0.0.1、6688；不同电脑填服务器的局域网 IPv4 地址、6688，服务器需允许该 TCP 端口入站。

登录后，在「在线用户」点选用户即可发起私聊，或点击「新建群聊」并勾选至少两名其他在线用户。在右侧聊天区按 Enter 发送，按 Shift+Enter 换行。

可选控制台服务端与自定义端口：

~~~powershell
.\start-server.cmd -Headless -Port 6688
~~~

修改源码后重新运行 build.cmd，再重启服务端和所有客户端。**通信协议已升级，客户端和服务端必须来自同一版本，不能混用原项目程序。**

## 数据与文件保存

- 服务端账号/群组与聊天日志：runtime/server/。
- 客户端本地记录：runtime/<Instance>/；多客户端使用不同 Instance，避免记录相互干扰。
- 收到的文件会暂存在系统临时目录，请在退出程序前从会话里点击「另存为…」保存。图片支持直接预览和保存原图。
- runtime/、out/ 和账号/日志文件均不提交 Git。原项目账号存储仍是本地明文文件，建议仅使用实验专用密码。

## 验证

~~~powershell
.\test.cmd
~~~

测试会编译生产代码，在系统临时目录启动真实 TCP 服务端和四个测试连接，退出后清理测试数据，不使用或污染 runtime/server/。
当前 **59 项通信检查通过**：私聊、选人群聊及隔离、24 MiB 文件、中文文件名、空文件、图片、接收端落盘 SHA-256、真实确认进度、取消、错误偏移、坏校验、离线目标、并发传输、心跳超时、强退及重复登录。
另可运行 test.cmd -Gui，自动打开 Swing 窗口并检查注册、登录、内嵌会话、文字和图片交付、退出及断线清理，当前 14 项通过。
这些是本机回环网络测试；跨电脑局域网、防火墙和真实断网仍需按 [验收步骤](docs/lab-enhancements.md) 实测。原项目语音/小组等扩展功能不作已验证承诺。

## 代码定位

- src/io/IOStream.java：带长度的消息帧，处理半包/粘包、并发写同步。
- src/info/Transfer_info.java：文件分块与确认消息。
- src/Server/ServerTransferRelay.java：服务器转发、收件人校验、确认汇总。
- src/client/FileTransferClient.java：后台分块读写、校验和临时文件。
- src/client/view/TransferProgress.java：显示当前登录会话的文件和图片进度、取消操作及近期结果。
- src/Server/ServerHandler.java、src/client/MessageListener.java：心跳、断线及连接生命周期。
- tests/IntegrationChecks.java：无测试框架依赖的通信集成检查。

更多协议说明和手动验收步骤见 [功能改动说明](docs/lab-enhancements.md)。
