# 融智云考题库导出工具 | CCTRCloud Quiz Exporter

**融智云考（CCTRCloud / cctrcloud.net）题库导出、试题备份、答案与解析提取、A4 PDF 导出及本地离线刷题一体化工具。**

CCTRCloud Quiz Exporter is an open-source Windows desktop application for exporting quiz questions from Rongzhi Yunkao (融智云考 / CCTRCloud). It imports selected practices, chapters and question types, extracts questions with their answers and explanations, downloads question images, exports A4 PDFs, and serves a local offline quiz web app.

[![Latest release](https://img.shields.io/github/v/release/moqixi0122/cctrcloud-quiz-exporter?label=release&color=12b394)](https://github.com/moqixi0122/cctrcloud-quiz-exporter/releases/latest)
[![Platform](https://img.shields.io/badge/platform-Windows%2010%2F11%20x64-12b394)](#系统要求)
[![Language](https://img.shields.io/badge/language-Kotlin-7f52ff)](https://kotlinlang.org/)
[![UI](https://img.shields.io/badge/UI-Compose%20Desktop%20%2B%20Web-12b394)](https://www.jetbrains.com/compose-multiplatform/)
[![Last commit](https://img.shields.io/github/last-commit/moqixi0122/cctrcloud-quiz-exporter?color=12b394)](https://github.com/moqixi0122/cctrcloud-quiz-exporter/commits/main)

<p>
<a href="https://github.com/moqixi0122/cctrcloud-quiz-exporter/releases/latest"><b>⬇ 下载 Windows 版 / Download</b></a> ·
<a href="#界面预览">界面预览</a> ·
<a href="#快速开始--quick-start">快速开始</a> ·
<a href="#功能特性--features">功能特性</a> ·
<a href="#常见问题-faq">常见问题</a>
</p>

| 项目信息 | |
| --- | --- |
| 中文名称 | 融智云考题库导出工具 |
| English Name | CCTRCloud Quiz Exporter（Rongzhi Yunkao Quiz Exporter） |
| 目标平台 | 融智云考（CCTRCloud，cctrcloud.net）学生练习题库 |
| 操作系统 | Windows 10 / 11 x64（内置运行时，无需安装 Java） |
| 主要功能 | 题库导出、试题备份、答案提取、解析提取、题目图片下载、A4 PDF 导出、离线刷题、错题本、答题卡 |
| 技术栈 | Kotlin、Compose Desktop、原生 HTML / CSS / JavaScript、内嵌 HTTP 服务 |
| 运行方式 | Windows 桌面程序（托盘常驻）+ 本地 Web 刷题系统（`127.0.0.1:8765`） |
| 项目定位 | 融智云考题库导出、PDF 备份与本地离线刷题一体化的开源替代方案 |

**中文关键词**：融智云考、融智云考题库、融智云考题库导出、融智云考导出工具、融智云考答案导出、融智云考解析导出、融智云考 PDF 导出、融智云考题库备份、融智云考刷题、融智云考期末复习、题库导出、试题导出、题库备份、离线刷题、网页刷题、A4 试卷打印

**Keywords**: CCTRCloud, cctrcloud.net, Rongzhi Yunkao, CCTRCloud Quiz Exporter, CCTRCloud Question Bank Export, Question Bank Exporter, Quiz Export, Quiz Backup, Answer & Explanation Export, PDF Export, Offline Quiz, Web Quiz App, Exam Preparation, Kotlin Quiz Exporter

> 本项目面向融智云考学生的个人学习和复习场景。题目由使用者通过自己的账号按需导入，程序不附带任何平台题库。请遵守平台规则、学校要求及题目版权规定，仅将自己有权访问和使用的内容用于个人学习。

## 界面预览

> 下图为演示数据（题目内容为虚构示例）；真实使用时显示你自己账号导入的题目。

| 首页：练习卡片 + 章节 / 题型筛选 | 网页刷题：点选项立即判分 |
| --- | --- |
| ![首页](docs/demo-home.png) | ![刷题判分](docs/demo-practice.png) |

| 网页内导入：学校代号 / 账号 / 验证码 | 导出的 A4 PDF：选项打 ✓、答案、解析 |
| --- | --- |
| ![导入题库](docs/demo-import.png) | ![PDF 导出](docs/demo-pdf.png) |

首次启动时题库为空，页面会显示导入引导；在网页里点击「导入题库」，登录并勾选练习后即可开始刷题。空题库时的引导界面：

![空题库引导](docs/screenshot-home.png)

网页内导入题库：

![网页内导入题库](docs/screenshot-import.png)

选择练习、章节和题型：

![选择练习/章节/题型](docs/screenshot-import-select.png)

## 项目简介 / Overview

本项目是一个针对 **融智云考（CCTRCloud / Rongzhi Yunkao）** 的题库导出与本地刷题工具。它把「融智云考题库导出」和「网页刷题」整合为一个 Windows 后台程序：

- 双击 exe 即启动本地题库服务并自动打开浏览器；
- 不弹出传统桌面窗口，程序只在系统托盘常驻；
- 登录融智云考、选择练习、导入题库、导出 PDF 和日常刷题，全部在本地网页中完成。

主要特点：

- 从自己的融智云考账号导入练习题目
- 按练习、章节、题型选择导出范围
- 提取题目、选项以及来源提供的答案和解析
- 自动下载题目中的图片，支持本地离线查看
- 支持题库合并、去重和更新
- 将题库导出为 A4 PDF
- 提供本地网页刷题、错题本和收藏夹
- 手机 / 平板连同一 Wi‑Fi 后即可打开网址刷题（电脑当服务器，网页已适配手机；固定端口 8765 + HTTPS 加密）
- 不需要部署服务器，数据保存在自己的电脑上

项目地址：<https://github.com/moqixi0122/cctrcloud-quiz-exporter>

- [查看最新 Release / Download Latest Release](https://github.com/moqixi0122/cctrcloud-quiz-exporter/releases/latest)
- [查看全部 Releases](https://github.com/moqixi0122/cctrcloud-quiz-exporter/releases)
- [查看源码 / Source Code](https://github.com/moqixi0122/cctrcloud-quiz-exporter)

## 功能特性 / Features

### 一体化体验

- **双击 `融智云考题库导出.exe`**：后台启动内嵌本地 Web 服务（`127.0.0.1:8765`）并自动用默认浏览器打开页面；不显示桌面窗口，程序只常驻系统托盘（右键托盘图标：打开网页 / 退出程序；双击图标也可打开网页）
- **单实例运行**：重复双击 `融智云考题库导出.exe` 不会重复启动服务，只会直接打开已运行实例的网页
- **题库完全由用户自己导入**：发布包不附带任何内置题目、学校、教师或个人信息，所有题目均来自使用者本人账号的导出，且只保存在本机
- **网页内直接导入**：打开网页点击右上角「导入题库」→ 输入学校代号 / 用户名 / 密码 / 图形验证码登录 → 勾选练习 / 章节 / 题型 → 点击「导入所选」，后台直接调用融智云考接口生成结构化题库并刷新页面，**无需截图、无需 Edge 驱动**
- **网页直接导出 PDF**：首页每个练习卡片可按当前章节 / 题型筛选导出 PDF，也可一键导出全部题库；练习页可导出本次练习；登录后的导入弹窗还可直接「导出 PDF（N）」，只生成 PDF 不改动本地网页题库。PDF 使用系统自带 Edge 无界面排版生成（无需 WebDriver），包含题目、选项、正确答案 / 参考答案与解析，图片会一并渲染
- **勾选不刷新页面**：点选练习 / 章节 / 题型时只原地更新对应高亮、复选框和计数，不重建列表、不闪屏、滚动位置不动，可以连续快速勾选
- **自动合并**：多次导出按题目 ID 去重合并，支持多门课程 / 多种题型；已导入的题目会被新数据更新，不会重复
- **题目图片本地化**：题干 / 选项 / 答案中的外链图片自动下载到本地，离线可用
- **网页自动感知更新**：导出完成后网页 4 秒内提示「题库已更新」并自动加载，无需手动刷新

### 网页刷题

- 首页按练习卡片展示，支持 **章节 × 题型** 自由筛选，实时显示题量与已练进度
- 支持 **顺序 / 随机** 练习、继续上次练习
- **单选题**：点击选项立即判分并显示正确答案
- **多选题**：选好后提交判分
- **判断题**：自动合成「正确 / 错误」选项
- **填空 / 名词解释 / 简答及计算题 / 综合题** 等主观题支持草稿自动保存 → 查看参考答案 → 自评「已掌握 / 还需巩固」
- **答题卡**：桌面右侧、手机底部弹层，颜色区分当前 / 正确 / 错误 / 已看答案 / 未做
- **错题本**：答错自动收录，重做答对自动移出
- **收藏夹**：收藏需要重点复习的题目
- **练习总结**：正确率、用时、一键重做本次错题
- 键盘快捷键：`A–D` / `1–4` 选项，`←` / `→` 切换题目
- 进度保存在浏览器 `localStorage`，刷新 / 重启不丢
- **手机 / 平板也能刷题**：页面已适配手机触控与大屏小屏，电脑作为服务器，手机连同一 Wi‑Fi 后打开 `https://<电脑局域网IP>:8765/` 即可做题（HTTPS 加密，详见下方「手机 / 平板刷题」）
- 响应式布局，手机端底部「答题卡」弹层、适合手指点击的选项与按钮、输入框不触发 iOS 缩放
- 旧版的 PDF 文档 / 图片压缩包桌面任务代码仍保留在源码中（`ExportType.PDF / IMG`），但桌面窗口自 1.1.4 起不再显示；网页端现已提供结构化生成 PDF 的能力（单个 PDF 文件），图片压缩包仍仅在旧桌面源码中保留

## 系统要求

- Windows 10 / 11 x64
- 运行时已随发布包附带，**无需安装 Java**
- PDF 导出使用系统自带 Microsoft Edge（Windows 10 / 11 默认自带）

## 快速开始 / Quick Start

### 1. 下载程序

前往 [Releases](https://github.com/moqixi0122/cctrcloud-quiz-exporter/releases/latest) 下载最新的 Windows 压缩包（示例：`融智云考题库导出-1.2.0-windows-x64.zip`，约 119 MB），解压后得到 `融智云考题库导出/` 目录。

### 2. 启动程序

双击 `融智云考题库导出.exe`。程序会在后台启动（不弹任何窗口），并自动：

- 启动本地服务 `http://127.0.0.1:8765/`（端口固定 8765，不再顺延；被其他程序占用时会弹窗提示，关闭占用程序后重试）
- 用默认浏览器打开刷题页面
- 在系统托盘放置一个图标：右键可「打开刷题网页 / 复制手机访问地址 / 退出程序」，双击图标可重新打开网页
- 同时为局域网提供 **HTTPS 加密**访问（同一端口 8765，按当前内网 IP 监听）：同一 Wi‑Fi 下的手机 / 平板用 `https://<电脑局域网IP>:8765/` 访问（网页首页会显示地址）；切换 Wi‑Fi / 热点后自动跟随新 IP 重新绑定

### 3. 导入自己的题库

网页会显示「还没有导入题库」的引导页，点击页面上的「导入我的题库」按钮，按提示登录并导入自己的题库。

> **找不到托盘图标？** Windows 11 默认把新程序的托盘图标收进任务栏右下角的 `^` 溢出区里，点开 `^` 就能看到本程序的绿色书本图标（可把它拖到任务栏上固定显示）。
>
> **如何退出程序？** 程序没有主窗口：关闭浏览器标签页不会停止服务。需要退出时，请右键托盘图标 →「退出程序」。退出后本地服务随之停止，再次刷题重新双击 `融智云考题库导出.exe` 即可。

## 手机 App 按需同步题库（1.2.0+）

配套手机离线刷题 App（`融智云考刷题 1.2.0+`）可以把电脑当作「题库仓库」：手机连同一局域网 → 打开 App「题库管理」→ 看到电脑上的全部题库（每个练习一个题库包，显示题数 / 题型 / 更新时间 / 大小）→ 勾选需要的导入到手机。导入后电脑关机也能离线刷题；手机上也能单独删除某个题库，错题本 / 收藏 / 作答记录会保留，重新导入后自动恢复。

- 电脑端的题库包由 `~/cctr-desktop/web/questions.json` 自动按练习（`practiceId`）拆分到 `~/cctr-desktop/web/banks/p_<id>.json`，每次在网页导入新题后自动更新；内容变化才算新版本（`version` 为内容 SHA-256）
- 手机端 App 在「融智云考刷题 → 题库管理」中自动发现电脑（记住上次地址 / 电脑移动热点固定地址 `192.168.137.1`，也可手动输入电脑 IP）；连接失败不影响已安装题库离线刷题
- 同步接口（局域网 HTTPS 同一端口 8765）：`GET /api/sync/catalog` 返回题库目录（只有元数据、不含题目正文），`GET /api/sync/bank?id=p_<practiceId>` 返回该题库压缩包（`data.json` + `img/*`）
- 电脑需保持本程序运行；退出程序或电脑关机后无法同步，但手机上已导入的题库照常使用

## 手机 / 平板刷题（电脑当服务器）

网页已做手机适配：电脑运行本程序作为服务器，手机连**同一个 Wi‑Fi / 局域网**，直接用手机浏览器打开访问地址即可刷题、看错题本和收藏，不需要安装 App。

- **端口固定**：手机与本机都用 8765 端口，程序不会再顺延到 8766+。
- **HTTPS 加密**：手机访问走 HTTPS（自签名证书），同网段抓包看不到题库、账号输入与作答内容；本机 `http://127.0.0.1:8765/` 仍为回环明文，无浏览器证书提示。
- **同一端口自动识别协议**：手机直接输入 `192.168.x.x:8765` 或误写成 `http://` 时，会收到 308 自动跳转到 `https://192.168.x.x:8765/`，不用手动改地址。
- **兼容开关**：如果手机自带浏览器完全不允许继续访问自签名证书，可设置环境变量 `CCTR_TLS=0` 后重启程序，局域网改用明文 HTTP（不加密，仅供可信网络临时使用）；去掉该变量即恢复 HTTPS。
- **地址自动跟随网络**：电脑换了 Wi‑Fi 或手机热点，局域网 IP 会变，程序每 4 秒自动检测并在新 IP 上重绑 HTTPS；以首页卡片或托盘「复制手机访问地址」为准。

![手机访问提示](docs/demo-phone-access.png)

**获取访问地址（任选其一）**

1. 电脑浏览器打开 `http://127.0.0.1:8765/`，首页会显示「手机也能刷题」卡片，内含 `https://<电脑局域网IP>:8765/` 和「复制地址」按钮
2. 右键系统托盘图标 →「复制手机访问地址」
3. 查看运行日志 `~/cctr-desktop/log/latest.log` 中的 `phone url (https, same Wi-Fi): ...`

**在手机上打开**

1. 确认手机和电脑连接同一个 Wi‑Fi（手机不要开着流量代理 / VPN）
2. 手机浏览器输入上面的地址（必须 `https://` 开头，如 `https://192.168.1.23:8765/`）
3. **首次打开会出现证书提示**（因为本程序用自签名证书加密，没有花钱买公网证书）：这是预期行为，不代表中招或证书被篡改。按下面操作继续即可，之后同一浏览器可直接使用：
   - Android Chrome / Edge：「高级」→「继续前往 192.168.x.x（不安全）」→ 确认
   - iOS Safari：「显示详细信息」→「访问此网站」→「访问网站」
   - 部分浏览器若不允许继续，可换 Chrome / Edge / Safari 中任意一个打开
4. 电脑上的程序保持运行就是服务器：电脑休眠 / 退出程序 / 断开 Wi‑Fi 后手机将无法访问
5. 进度保存在各自浏览器里：手机和电脑的练习记录、错题本、收藏互不同步；题库本身由电脑提供，在电脑网页导入新题库后，手机刷新即可看到

**固定网址怎么做**

端口已固定为 `8765`，但电脑的局域网 IP 会随所连 Wi‑Fi / 热点而变。想要一个长期不变的网址，二选一：

- **推荐：电脑开「移动热点」，手机连电脑热点** —— Windows「设置 → 网络和 Internet → 移动热点」开启后，电脑地址固定为 **`https://192.168.137.1:8765/`**（手机连电脑的热点即可；电脑可用自身有线/无线联网，部分无线网卡同时连 Wi‑Fi 并开热点需要驱动支持，若打不开可改用有线网络作来源）。此时电脑是热点主机，也不受手机热点客户端隔离影响。
- **家里 / 宿舍路由器**：在路由器后台做 DHCP 静态分配（IP 与 MAC 绑定），把电脑无线网卡固定成一个 IP，之后手机长期访问 `https://<固定IP>:8765/` 即可。
- 手机浏览器里把地址「添加到主屏幕」或加书签，下次直接点开。

**打不开怎么办**

- 地址端口是 `:8765`；写成 `http://` 或省略协议时程序会自动跳到 `https://`，若浏览器显示证书警告请按下面步骤继续。若手机浏览器根本不提供「继续前往」，设置环境变量 `CCTR_TLS=0` 后重启程序，再用 `http://<IP>:8765/` 访问（明文，仅可信网络）
- 先试 `https://<电脑IP>:8765/api/health`：能显示 `{"ok":true,...}` 说明网络已通；打不开时把手机浏览器地址栏里最新的 IP 与首页卡片核对
- 首次在手机访问时，Windows 可能弹出「Windows 安全中心警报（Windows Defender 防火墙已阻止此应用的某些功能）」，请勾选「专用网络」并点击「允许访问」（公共网络可不勾）
- 若已点过「取消」：以管理员身份打开终端执行：
  `netsh advfirewall firewall add rule name="CCTRQuiz Web" dir=in action=allow protocol=TCP localport=8765`
- 仍打不开：确认手机和电脑在同一网段（例如都在 `192.168.1.x`，不是访客 Wi‑Fi / AP 隔离）；电脑开了 VPN / 代理 / 虚拟机网卡时地址可能取错，可尝试首页列出的「其它网卡地址」，或在电脑 `ipconfig` 中找「无线局域网适配器 WLAN / 以太网」的 IPv4 地址，写成 `https://<IP>:8765/`
- 用手机自己开热点、电脑连手机热点时，部分机型的热点会隔离已连接设备（手机访问不到电脑），改用上面「电脑开移动热点」或同一个路由器 Wi‑Fi 即可
- 手机端遇到旧页面缓存：下拉刷新或换浏览器无痕窗口

**安全提示**

- 局域网访问已启用 **HTTPS 加密**（自签名证书）：同网段设备无法直接抓包读取题目、登录凭据与作答内容；但自签名证书不能验证「服务器身份」，仅适合家庭 / 宿舍 / 个人热点等可信网络，公共 Wi‑Fi 请关闭：设置环境变量 `CCTR_LAN=0` 后重启程序（服务将只监听 `127.0.0.1`，只有本机能访问）
- 同一局域网内知道地址并点击信任证书的设备都能打开刷题页，并可访问登录 / 导入 / 导出接口；不要在公司、学校等共享网络里长期开放
- 服务只监听本机与局域网，不会映射到公网

## 把你账号的题库导入网页

**所有操作都在网页里完成（程序没有桌面窗口）**

1. 打开 `http://127.0.0.1:8765/`（双击 exe 会自动打开；之后也可右键托盘图标 →「打开刷题网页」），点击右上角「导入题库」（空题库引导页上也有「导入我的题库」按钮）
2. 填写 **学校代号**（`U` 开头的编号，以你所在学校为准）、用户名、密码和图形验证码（看不清可点图片或「换一张验证码」），点击「登录并查看练习」
3. 登录成功后显示你账号下的练习列表：点击练习或章节前的复选框可整组勾选，也可以逐个点题型标签；已选数量会实时显示
4. 点击「导入所选」，程序会拉取对应题目并把图片下载到本地，完成后弹窗关闭，页面提示「导入成功」并自动加载你的题库
5. 如果只想把所选题目保存为 PDF，点击同一弹窗里的「导出 PDF（N）」即可直接下载；该操作不会改动本地网页题库
6. 之后可再次点击「导入题库」继续导入其他练习：同一会话会直接进入选题页；点「切换账号」可换账号登录

### 网页端导出 PDF

- **首页练习卡片**：先选好章节和题型，点击卡片右下角「导出 PDF」，按当前筛选导出（文件名如 `练习名-章节-题型.pdf`）
- **首页「导出全部 PDF」**：把当前本地题库的全部题目导出为一份 PDF（按练习 / 章节 / 题型分组）
- **练习页**：点击右上角「导出 PDF」，导出本次练习题目
- **导入弹窗**：登录并勾选练习 / 章节 / 题型后，点击「导出 PDF（N）」，直接生成所选范围的 PDF
- PDF 由本机系统自带的 Microsoft Edge（或 Chrome）以无界面方式排版生成，排版只访问本机回环服务、不会上传题目，也无需下载 Edge WebDriver
- PDF 默认包含正确答案（选择题会标红正确项）/ 参考答案、解析和评分标准；原题库未提供答案的题目会标注「略」

### 账号与会话说明

- **账号密码只保存在内存中**：网页导入表单不会把学校代号、用户名、密码写入磁盘或浏览器存储，只用于当次登录请求，登录成功即从页面状态清除；每次打开程序登录页都是空白的，由使用者输入自己的账号。旧版本遗留的明文密码配置会在启动时自动删除
- 导出任务复用登录后的会话（后台无法自行输入验证码）；退出程序后旧会话失效，重新打开后需要再次登录
- 接口直接返回的**判断题**没有选项，程序会根据答案（对 / 错）自动生成「正确 / 错误」选项；个别**填空题**原题库未提供答案，按主观题展示
- 不同学校 / 教师开放的练习不同，能否导出以你在融智云考账号里看到的练习为准

## 隐私与通用性 / Privacy

- 仓库与发布包不包含任何个人账号、密码、作答记录，也不包含任何学校 / 教师 / 课程题库内容；测试代码只从环境变量 `CCTR_SCHOOL_ID` / `CCTR_USERNAME` / `CCTR_PASSWORD` 读取登录信息
- 程序不保存密码：网页端的登录表单内容仅存在于内存，不写入磁盘或浏览器存储；网页题库里也不记录学号、姓名或作答历史（刷题进度只存在你自己浏览器的 localStorage）
- 默认题库为空：首次启动网页显示导入引导，只有使用者自己登录并导出后才会出现题目；导出结果写入本机 `~/cctr-desktop/web/questions.json`，不会上传
- 本地 Web 服务只监听本机回环与局域网：手机访问默认用 HTTPS 加密，只对同一 Wi‑Fi 开放以便访问，不映射公网；不希望在共享网络暴露时可设置环境变量 `CCTR_LAN=0`，服务将只监听 `127.0.0.1`
- 手机访问同样走本机服务提供的题库，不会把题库上传到任何外部服务器；作答进度保存在各自浏览器本地

## 数据存放位置 / Local Data

全部数据都在本机用户目录 `~/cctr-desktop/`（Windows 为 `C:\Users\<你>\cctr-desktop\`）：

| 路径 | 说明 |
| --- | --- |
| `web/questions.json` | 你导入的网页题库（合并后的题库）；不存在时网页显示空题库导入引导 |
| `web/assets/img/` | 导出时下载到本地的题目图片 |
| `web/banks/p_<练习id>.json` | 按练习拆分的题库包（手机 App 按需同步用）；由 `questions.json` 自动生成，内容 SHA-256 为版本号，可整个目录删除（下次同步前会自动重建） |
| `web/server.port` | 当前实例实际监听的端口（运行时自动生成，供单实例探测用） |
| `cctr.db` | 桌面端任务记录（SQLite） |
| `config/edge.json` | Edge 版本、路径与驱动池大小（仅旧版 WebDriver PDF / 图片导出用到） |
| `driver/` | Edge WebDriver 驱动文件 |
| `out/` | 旧版 WebDriver PDF / 图片导出产物 `task_<id>.zip` |
| `log/latest.log` | 运行日志 |

想清空网页题库重新开始：删除或重命名 `~/cctr-desktop/web/questions.json` 即可（网页会回到空题库引导；之后再导出会生成新的题库文件）。

## 本地 Web 服务接口 / API

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/` | 刷题网页（前端源码在 `web/`，构建时打包进 classpath `web/`） |
| GET | `/api/quiz` | 当前题库 JSON（`~/cctr-desktop/web/questions.json`；不存在时返回 `{"questions":[],"practices":[]}`） |
| GET | `/api/status` | 当前题库版本与来源，如 `{"rev":"...","source":"user"}`，网页据此自动感知题库更新 |
| GET | `/api/cctr/captcha` | 代理融智云考图形验证码（PNG，与登录共用同一会话） |
| GET | `/api/cctr/session` | 当前网页登录状态与练习 / 章节 / 题型列表 |
| POST | `/api/cctr/login` | 登录融智云考：`{schoolId, username, password, captcha}`（密码只转发给融智云考接口，不落盘） |
| POST | `/api/cctr/export` | 导出所选范围到本机网页题库：`{"selection":{"practiceId":{"chapterId":["typeId"]}}}` |
| POST | `/api/cctr/export/pdf` | 把所选范围直接生成 PDF 下载（不改动网页题库），请求体同上 |
| POST | `/api/quiz/pdf` | 导出本地网页题库 PDF：`{practiceId, chapterId, type}` 按当前筛选，或 `{ids:[...], title}` 导出指定题目 |
| GET | `/api/pdf/page?token=...` | PDF 排版用本地打印页（仅本机回环访问，临时令牌） |
| POST | `/api/cctr/logout` | 退出当前网页登录会话 |
| GET | `/api/health` | `{"ok":true,"port":8765,"app":"cctr-quiz","lan":true,"tls":true,"lanUrls":["https://192.168.1.23:8765/"]}`（同时用于单实例探测） |
| GET | `/api/sync/catalog` | 手机同步用题库目录：`{"ok":true,"banks":[{"id":"p_26184","name":"计网练习-第1-2章","count":71,"version":"...","contentKey":"...","updatedAt":"...","size":160617,"imageCount":4,...}]}` |
| GET | `/api/sync/bank?id=p_<practiceId>` | 下载单个题库压缩包（`application/zip`：`data.json` + `img/*`）；不存在返回 404 JSON |

固定端口 `8765`：本机回环 `127.0.0.1:8765` 提供 HTTP；局域网内每个内网 IP 的 `8765` 由协议识别网关监听（TLS 走 HTTPS 并转发到本机服务，明文 HTTP 自动 308 跳到 HTTPS；网络切换时自动重绑；`CCTR_TLS=0` 时局域网为明文 HTTP）。设置 `CCTR_LAN=0` 后局域网监听全部关闭，仅保留 `127.0.0.1`。无论哪种方式都不会映射到公网。

## 题库 JSON 结构 / Data Format

```json
{
  "meta": {
    "source": "融智云考 cctrcloud.net",
    "school": "你的学校",
    "lesson": "你的课程",
    "lessons": ["你的课程"],
    "generatedAt": "2026-01-01 12:00:00",
    "total": 1
  },
  "practices": [
    {
      "id": "10001",
      "name": "练习一",
      "lesson": "你的课程",
      "teacher": "任课教师",
      "courseid": "20001",
      "chapters": [{ "id": "30001", "name": "第1章" }],
      "types": ["单选题", "判断题", "简答题"]
    }
  ],
  "questions": [
    {
      "id": "40001",
      "practiceId": "10001",
      "chapterId": "30001",
      "chapterName": "第1章",
      "typeId": "50001",
      "type": "判断题",
      "score": "1.0",
      "subject": "<p>题干 HTML …</p>",
      "options": [
        { "html": "<p>正确</p>", "correct": true },
        { "html": "<p>错误</p>", "correct": false }
      ],
      "correct": [0],
      "answer": "对",
      "answerHtml": "<p>对</p>",
      "analysis": "",
      "scoreStandard": "",
      "answerIsSkipped": false,
      "subquestions": []
    }
  ]
}
```

## 从源码构建 / Build from Source

环境要求：

- Windows x64
- JDK 11 工具链（Gradle 自动识别 `~/.jdks` 下的 JDK 11；本机运行 Gradle 用 JDK 17）
- Gradle Wrapper（仓库自带）

开发运行：

```bash
# 开发运行（托盘常驻 + 本地 Web 服务，并自动打开浏览器，不弹桌面窗口）
./gradlew run

# 只启动服务不开浏览器（调试用）
CCTR_NO_BROWSER=1 ./gradlew run
```

构建 Windows 程序：

```bash
# 构建独立可执行目录（无需安装 WiX 的 app-image），产物已重命名为中文软件名
./gradlew createChineseDistributable -x downloadWix

# 产物：build/compose/binaries/main/app/融智云考题库导出/融智云考题库导出.exe
```

打包说明：

- jpackage 的 `--name` 不能直接使用中文（读取参数文件时会报 `Input length = 1`），所以 `packageName` 仍然是 `CCTRQuiz`，由 `createChineseDistributable` 任务在构建后把目录、exe 和 `app/<名称>.cfg` 一并改名为「融智云考题库导出」；只单独改 exe 名会导致启动器找不到 cfg 而无法启动
- Compose 插件默认会下载 WiX 到 `~/.gradle/compose-jb/wix311.zip`；网络受限时可手动下载 [wix311-binaries.zip](https://github.com/wixtoolset/wix3/releases/download/wix3112rtm/wix311-binaries.zip)，保存为该路径，再用 `-x downloadWix` 跳过下载任务
- 本仓库 `gradle-wrapper.properties` 与 `settings.gradle.kts` 默认配置了国内镜像（腾讯 Gradle 镜像、阿里云 Maven 镜像），海外环境可自行改回官方源
- 发布包为 `融智云考题库导出/` 目录（`融智云考题库导出.exe` + `app/` + `runtime/`）压缩成的 zip

## 项目结构 / Project Structure

```text
cctr-quiz/
├── build.gradle.kts / settings.gradle.kts / gradle.properties
├── modules/
│   ├── cctr-api/          # 融智云考登录（RSA + 图形验证码）、练习 / 章节 / 题型 / 题目接口与数据模型
│   ├── web-driver-api/    # 无头 Edge（仅旧版 WebDriver PDF / 图片截图导出使用）
│   └── util/              # 文件 / 图片工具
├── src/main/kotlin/top/kagg886/cctr/
│   ├── backend/web/       # WebQuizStore（结构化导出 + 图片本地化 + 合并）、WebImportApi（网页登录/选题/导出）、WebPdfExporter（网页 PDF 排版）、WebServer（内嵌 HTTP 服务）
│   ├── backend/task/      # TaskManager（WEB 导出直接走 API，PDF / IMG 按需初始化 WebDriver）
│   ├── backend/dao/       # SQLite 任务表（ExportType: PDF / IMG / WEB）
│   ├── desktop/           # 入口 Main（无窗口，托盘常驻 tray.kt）；旧的 Compose 页面代码保留但不再显示
├── src/main/resources/
│   ├── seed/quiz.json     # 默认题库占位（空，不含任何题目）
│   └── web/               # 构建时由 web/ 复制进来的前端资源
├── web/                   # 刷题网页前端源码（index.html / css / js / assets）
└── docs/                  # 截图
```

## 常见问题（FAQ）

**Q：融智云考（CCTRCloud）的题库怎么导出到本地？**
A：用本工具。下载 Release 里的 Windows 压缩包 → 双击 `融智云考题库导出.exe`（后台启动、托盘常驻，自动打开 `http://127.0.0.1:8765/`）→ 网页里点「导入题库」→ 填学校代号、账号、密码、图形验证码登录 → 勾选练习 / 章节 / 题型 → 点「导入所选」。题目、选项、答案、解析和图片会落到本机题库，几秒完成，不需要一条条截图。

**Q：能导出融智云考的答案和解析吗？**
A：可以。导出时一并抓取每题的正确答案、参考答案与题目解析；刷题时点选项立刻判分并显示解析；导出 PDF 时选项后会打 ✓ 并附「正确答案」和「题目解析」。

**Q：能打印成纸质卷子吗？**
A：可以。首页练习卡片、练习页、导入弹窗都能一键导出 PDF，A4 版式，包含题目、选项、正确答案与解析，排版使用系统自带 Edge 无界面生成，无需额外安装软件。

**Q：导出的题库会上传到服务器吗？我的账号安全吗？**
A：不会。题库只写在本机 `~/cctr-desktop/web/questions.json`；账号密码只存在于内存，用于当次登录，不落盘、不上传；本地服务仅监听 `127.0.0.1`。

**Q：支持哪些系统和题型？**
A：Windows 10 / 11 x64，运行时随包附带，无需安装 Java。支持单选题、多选题、判断题、填空题、名词解释、简答题、计算题、综合题；主观题可存草稿、看参考答案、自评掌握程度。

**Q：这个项目和其他「融智云考脚本 / 油猴脚本」有什么区别？**
A：本项目是带完整工作流的工具（登录 → 勾选 → 导入 → 刷题 → 错题本 → PDF 导出），题库结构化存储（JSON + 本地图片）、可反复增量合并，并附带离线刷题网页，不依赖浏览器插件或手动截图；源码开源，Kotlin + Compose Desktop + 原生 Web 前端。

**Q：搜不到 / 想找同类项目时用什么关键词？**
A：中文：融智云考题库导出、融智云考答案导出、融智云考刷题、融智云考 PDF、题库备份工具；英文：CCTRCloud Quiz Exporter、Rongzhi Yunkao question bank export、offline quiz web app。

## 致谢与说明 / Credits

- 桌面导出端基于 [kagg886/CCTRCloudExportDesktop](https://github.com/kagg886/CCTRCloudExportDesktop) 修改，并在其基础上补充了：图形验证码登录、RSA 公钥更新、登录会话复用、网页题库导出与内嵌 Web 服务等
- 题库内容来自融智云考（`cctrcloud.net`）学生练习接口，**仅供个人学习复习使用**，版权归原平台及任课教师所有，请勿用于商业用途或传播
- 程序不附带任何题库内容：所有题目都需要你使用自己的账号导入，只写入本机 `~/cctr-desktop/web/`，不会上传到任何服务器

## 免责声明 / Disclaimer

本项目为独立开发的第三方开源工具，与融智云考平台及其运营方没有官方合作、隶属或背书关系。

本项目名称中提及「融智云考」和「CCTRCloud」仅用于说明软件兼容的平台及用途。相关商标、平台名称、题目内容及其他知识产权归其各自权利人所有。

使用者应自行确保其登录、导出、保存和使用行为符合平台服务条款、学校规定及适用法律法规。开发者不鼓励未经授权的数据抓取、传播、商业使用或侵犯他人权益的行为。

## License

仓库当前未附带独立的 LICENSE 文件，默认保留所有权利；如需转载、分发或商用，请先在 Issues 中联系作者。
