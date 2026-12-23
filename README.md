融智云考题库导出工具 | CCTRCloud Quiz Exporter

融智云考（CCTRCloud / cctrcloud.net）题库导出、试题备份、答案与解析提取、PDF 导出及本地离线刷题工具。

""Platform" (https://img.shields.io/badge/platform-Windows%2010%2F11-blue)" (https://github.com/moqixi0122/rz-yk-export/releases)
""Language" (https://img.shields.io/badge/language-Kotlin-purple)" (https://kotlinlang.org/)
""UI" (https://img.shields.io/badge/UI-Compose%20Desktop-orange)" (https://www.jetbrains.com/compose-multiplatform/)
""Release" (https://img.shields.io/github/v/release/moqixi0122/rz-yk-export)" (https://github.com/moqixi0122/rz-yk-export/releases/latest)

English: CCTRCloud Quiz Exporter is an open-source Windows desktop application for exporting quiz questions from Rongzhi Yunkao (融智云考 / CCTRCloud). It supports importing selected practices, chapters and question types, extracting questions and available answers and explanations, downloading question images, exporting PDFs, and practicing with a local offline question bank.

- 中文名称： 融智云考题库导出工具
- English Name: CCTRCloud Quiz Exporter
- 目标平台： 融智云考（CCTRCloud，cctrcloud.net）
- 操作系统： Windows 10 / 11 x64
- 主要功能： 题库导出、题目备份、答案提取、解析提取、PDF 导出、离线刷题
- 技术栈： Kotlin、Compose Desktop、HTML、CSS、JavaScript
- 运行方式： Windows 桌面程序 + 本地 Web 刷题系统

关键词 / Keywords：

融智云考、融智云考题库、融智云考题库导出、融智云考导出工具、融智云考答案导出、融智云考解析导出、融智云考 PDF 导出、融智云考题库备份、融智云考刷题、CCTRCloud、Rongzhi Yunkao、CCTRCloud Quiz Exporter、CCTRCloud Question Bank Export、Question Bank Exporter、Quiz Export、Quiz Backup、PDF Export、Offline Quiz、Kotlin Quiz Exporter。

«本项目面向融智云考学生个人学习和复习场景。题目由使用者通过自己的账号按需导入，程序不附带平台题库。请遵守平台规则、学校要求及题目版权规定，仅将自己有权访问和使用的内容用于个人学习。»

---

项目简介 / Overview

本项目是一个针对 融智云考（CCTRCloud / Rongzhi Yunkao） 的题库导出与本地刷题工具。

它将融智云考题库导出功能和网页刷题系统整合为一个 Windows 后台程序：

双击 exe 即可启动本地题库服务并自动打开浏览器。

不弹出传统桌面窗口，程序只在系统托盘常驻。登录融智云考、选择练习、导入题库、导出 PDF 和日常刷题全部在本地网页中完成。

主要特点：

- 从自己的融智云考账号导入练习题目
- 按练习、章节、题型选择导出范围
- 提取题目、选项以及来源提供的答案和解析
- 自动下载题目中的图片，支持本地离线查看
- 支持题库合并、去重和更新
- 将题库导出为 PDF 文件
- 提供本地网页刷题、错题本和收藏夹
- 不需要部署服务器，数据保存在自己的电脑上

项目地址： https://github.com/moqixi0122/rz-yk-export

"查看最新 Release / Download Latest Release" (https://github.com/moqixi0122/rz-yk-export/releases/latest)

"查看全部 Releases" (https://github.com/moqixi0122/rz-yk-export/releases)

"查看源码 / Source Code" (https://github.com/moqixi0122/rz-yk-export)

项目截图 / Screenshots

"首页预览" (docs/screenshot-home.png)

首次启动时题库为空，页面会显示导入引导。在网页里点击「导入题库」，登录并勾选练习后即可开始刷题。

网页内导入题库：

"网页内导入题库" (docs/screenshot-import.png)

选择练习、章节和题型：

"选择练习/章节/题型" (docs/screenshot-import-select.png)

功能特性 / Features

一体化体验

- 双击 "融智云考题库导出.exe"：后台启动内嵌本地 Web 服务（"127.0.0.1:8765"）并自动用默认浏览器打开页面；不显示桌面窗口，程序只常驻系统托盘（右键托盘图标：打开网页 / 退出程序；双击图标也可打开网页）。
- 单实例运行：重复双击 "融智云考题库导出.exe" 不会重复启动服务，只会直接打开已运行实例的网页。
- 题库完全由用户自己导入：发布包不附带任何内置题目、学校、教师或个人信息，所有题目均来自使用者本人账号的导出，且只保存在本机。
- 网页内直接导入：打开网页点击右上角「导入题库」→ 输入学校代号 / 用户名 / 密码 / 图形验证码登录 → 勾选练习 / 章节 / 题型 → 点击「导入所选」，后台直接调用融智云考接口生成结构化题库并刷新页面，无需截图、无需 Edge 驱动。
- 网页直接导出 PDF：首页每个练习卡片可按当前章节 / 题型筛选导出 PDF，也可一键导出全部题库；练习页可导出本次练习；登录后的导入弹窗还可直接「导出 PDF（N）」，只生成 PDF 不改动本地网页题库。PDF 使用系统自带 Edge 无界面排版生成，包含题目、选项、正确答案 / 参考答案与解析，图片会一并渲染。
- 勾选不刷新页面：点选练习 / 章节 / 题型时只原地更新对应高亮、复选框和计数，不重建列表、不闪屏、滚动位置不动，可以连续快速勾选。
- 自动合并：多次导出按题目 ID 去重合并，支持多门课程 / 多种题型；已导入的题目会被新数据更新，不会重复。
- 题目图片本地化：题干 / 选项 / 答案中的外链图片自动下载到本地，离线可用。
- 网页自动感知更新：导出完成后网页 4 秒内提示「题库已更新」并自动加载，无需手动刷新。

网页刷题

- 首页按练习卡片展示，支持 章节 × 题型 自由筛选，实时显示题量与已练进度。
- 支持 顺序 / 随机 练习、继续上次练习。
- 单选题：点击选项立即判分并显示正确答案。
- 多选题：选好后提交判分。
- 判断题：自动合成「正确 / 错误」选项。
- 填空 / 名词解释 / 简答及计算题 / 综合题等主观题支持草稿自动保存 → 查看参考答案 → 自评「已掌握 / 还需巩固」。
- 答题卡：桌面右侧、手机底部弹层，颜色区分当前 / 正确 / 错误 / 已看答案 / 未做。
- 错题本：答错自动收录，重做答对自动移出。
- 收藏夹：收藏需要重点复习的题目。
- 练习总结：正确率、用时、一键重做本次错题。
- 键盘快捷键："A–D" / "1–4" 选项，"←" / "→" 切换题目。
- 进度保存在浏览器 "localStorage"，刷新 / 重启不丢。
- 响应式布局，手机访问同一局域网地址也可用。
- 旧版的 PDF 文档 / 图片压缩包 桌面任务代码仍保留在源码中（"ExportType.PDF / IMG"），但桌面窗口自 1.1.4 起不再显示；网页端现已提供结构化生成 PDF 的能力（单个 PDF 文件），图片压缩包仍仅在旧桌面源码中保留。

快速开始 / Quick Start

1. 下载程序

前往本仓库的 Releases 页面下载：

"融智云考题库导出-1.1.6-windows-x64.zip"

"点击下载最新版本 / Download" (https://github.com/moqixi0122/rz-yk-export/releases/latest)

下载后解压，得到 "融智云考题库导出/" 目录。

2. 启动程序

双击：

"融智云考题库导出.exe"

程序会在后台启动（不弹任何窗口），并自动：

- 启动本地服务 "http://127.0.0.1:8765/"（被占用时自动顺延到 8766~8784）。
- 用默认浏览器打开刷题页面。
- 在系统托盘放置一个图标：右键可「打开刷题网页 / 退出程序」，双击图标可重新打开网页。

3. 导入自己的题库

网页会显示「还没有导入题库」的引导页。

点击页面上的「导入我的题库」按钮，按照提示登录并导入自己的题库。

«系统要求：Windows 10 / 11 x64。运行时已随包附带，无需安装 Java。»

找不到托盘图标？

Windows 11 默认把新程序的托盘图标收进任务栏右下角的 "^" 溢出区里，点开 "^" 就能看到本程序的绿色书本图标（可把它拖到任务栏上固定显示）。

如何退出程序？

程序没有主窗口：关闭浏览器标签页不会停止服务。需要退出时，请右键托盘图标 →「退出程序」。退出后本地服务随之停止，再次刷题重新双击 "融智云考题库导出.exe" 即可。

把你账号的题库导入网页

所有操作都在网页里完成（程序没有桌面窗口）。

1. 打开 "http://127.0.0.1:8765/"（双击 exe 会自动打开；之后也可右键托盘图标 →「打开刷题网页」），点击右上角「导入题库」（空题库引导页上也有「导入我的题库」按钮）。
2. 填写 学校代号（"U" 开头的编号，以你所在学校为准）、用户名、密码和图形验证码（看不清可点图片或「换一张验证码」），点击「登录并查看练习」。
3. 登录成功后显示你账号下的练习列表：点击练习或章节前的复选框可整组勾选，也可以逐个点题型标签；已选数量会实时显示。
4. 点击「导入所选」，程序会拉取对应题目并把图片下载到本地，完成后弹窗关闭，页面提示「导入成功」并自动加载你的题库。
5. 如果只想把所选题目保存为 PDF，点击同一弹窗里的 「导出 PDF（N）」 即可直接下载；该操作不会改动本地网页题库。
6. 之后可再次点击「导入题库」继续导入其他练习：同一会话会直接进入选题页；点「切换账号」可换账号登录。

网页端导出 PDF

- 首页练习卡片：先选好章节和题型，点击卡片右下角「导出 PDF」，按当前筛选导出（文件名如 "练习名-章节-题型.pdf"）。
- 首页「导出全部 PDF」：把当前本地题库的全部题目导出为一份 PDF（按练习 / 章节 / 题型分组）。
- 练习页：点击右上角「导出 PDF」，导出本次练习题目。
- 导入弹窗：登录并勾选练习 / 章节 / 题型后，点击「导出 PDF（N）」，直接生成所选范围的 PDF。
- PDF 由本机系统自带的 Microsoft Edge（或 Chrome）以无界面方式排版生成，排版只访问本机回环服务、不会上传题目，也无需下载 Edge WebDriver；Windows 10 / 11 默认自带 Edge。
- PDF 默认包含正确答案（选择题会标红正确项）/ 参考答案、解析和评分标准；原题库未提供答案的题目会标注「略」。

账号与会话说明

- 账号密码只保存在内存中：网页导入表单不会把学校代号、用户名、密码写入磁盘或浏览器存储，只用于当次登录请求，登录成功即从页面状态清除；每次打开程序登录页都是空白的，由使用者输入自己的账号。旧版本遗留的明文密码配置会在启动时自动删除。
- 导出任务复用登录后的会话（后台无法自行输入验证码）；退出程序后旧会话失效，重新打开后需要再次登录。
- 接口直接返回的 判断题 没有选项，程序会根据答案（对 / 错）自动生成「正确 / 错误」选项；个别 填空题 原题库未提供答案，按主观题展示。
- 不同学校 / 教师开放的练习不同，能否导出以你在融智云考账号里看到的练习为准。

隐私与通用性 / Privacy

- 仓库与发布包不包含任何个人账号、密码、作答记录，也不包含任何学校 / 教师 / 课程题库内容；测试代码只从环境变量 "CCTR_SCHOOL_ID" / "CCTR_USERNAME" / "CCTR_PASSWORD" 读取登录信息。
- 程序不保存密码：网页端的登录表单内容仅存在于内存，不写入磁盘或浏览器存储；网页题库里也不记录学号、姓名或作答历史（刷题进度只存在你自己浏览器的 localStorage）。
- 默认题库为空：首次启动网页显示导入引导，只有使用者自己登录并导出后才会出现题目；导出结果写入本机 "~/cctr-desktop/web/questions.json"，不会上传。
- 本地 Web 服务只监听 "127.0.0.1"，仅在当前电脑可访问，不会对局域网或外网开放。

数据存放位置 / Local Data

全部数据都在本机用户目录 "~/cctr-desktop/"（Windows 为 "C:\Users\<你>\cctr-desktop\"）：

路径| 说明
"web/questions.json"| 你导入的网页题库（合并后的题库）；不存在时网页显示空题库导入引导
"web/assets/img/"| 导出时下载到本地的题目图片
"web/server.port"| 当前实例实际监听的端口（运行时自动生成，供单实例探测用）
"cctr.db"| 桌面端任务记录（SQLite）
"config/edge.json"| Edge 版本、路径与驱动池大小（仅旧版 WebDriver PDF / 图片导出用到）
"driver/"| Edge WebDriver 驱动文件
"out/"| 旧版 WebDriver PDF / 图片导出产物 "task_<id>.zip"
"log/latest.log"| 运行日志

想清空网页题库重新开始：删除或重命名 "~/cctr-desktop/web/questions.json" 即可（网页会回到空题库引导；之后再导出会生成新的题库文件）。

本地 Web 服务接口 / API

路径| 说明
"GET /"| 刷题网页（前端源码在 "web/"，构建时打包进 classpath "web/"）
"GET /api/quiz"| 当前题库 JSON（"~/cctr-desktop/web/questions.json"；不存在时返回空题库 "{"questions":[],"practices":[]}"）
"GET /api/status"| `{"rev":"...","source":"user
"GET /api/cctr/captcha"| 代理融智云考图形验证码（PNG，与登录共用同一会话）
"GET /api/cctr/session"| 当前网页登录状态与练习 / 章节 / 题型列表
"POST /api/cctr/login"| 登录融智云考："{schoolId, username, password, captcha}"（密码只转发给融智云考接口，不落盘）
"POST /api/cctr/export"| 导出所选范围到本机网页题库："{selection: {practiceId: {chapterId: [typeId]}}}"
"POST /api/cctr/export/pdf"| 把所选范围直接生成 PDF 下载（不改动网页题库）；请求体同上
"POST /api/quiz/pdf"| 导出本地网页题库 PDF："{practiceId, chapterId, type}" 按当前筛选，或 "{ids: [...], title}" 导出指定题目
"GET /api/pdf/page?token=..."| PDF 排版用本地打印页（仅本机回环访问，临时令牌）
"POST /api/cctr/logout"| 退出当前网页登录会话
"GET /api/health"| "{"ok":true,"port":8765,"app":"cctr-quiz"}"（同时用于单实例探测）

服务只监听 "127.0.0.1"，不对局域网 / 外网开放。

题库 JSON 结构 / Data Format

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
      "chapters": [
        { "id": "30001", "name": "第1章" }
      ],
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

从源码构建 / Build from Source

环境要求

- Windows x64
- JDK 11 工具链（Gradle 自动识别 "~/.jdks" 下的 JDK 11；本机运行 Gradle 用 JDK 17）
- Gradle Wrapper（仓库自带）

开发运行

# 开发运行（托盘常驻 + 本地 Web 服务，并自动打开浏览器，不弹桌面窗口）
./gradlew run

# 只启动服务不开浏览器（调试用）
CCTR_NO_BROWSER=1 ./gradlew run

构建 Windows 程序

# 构建独立可执行目录（无需安装 WiX 的 app-image），产物已重命名为中文软件名
./gradlew createChineseDistributable -x downloadWix

# 产物：
# build/compose/binaries/main/app/融智云考题库导出/融智云考题库导出.exe

打包说明

- jpackage 的 "--name" 不能直接使用中文（读取参数文件时会报 "Input length = 1"），所以 "packageName" 仍然是 "CCTRQuiz"，由 "createChineseDistributable" 任务在构建后把目录、exe 和 "app/<名称>.cfg" 一并改名为「融智云考题库导出」；只单独改 exe 名会导致启动器找不到 cfg 而无法启动。
- Compose 插件默认会下载 WiX 到 "~/.gradle/compose-jb/wix311.zip"；网络受限时可手动下载 "wix311-binaries.zip" (https://github.com/wixtoolset/wix3/releases/download/wix3112rtm/wix311-binaries.zip)，保存为该路径，再用 "-x downloadWix" 跳过下载任务。
- 本仓库 "gradle-wrapper.properties" 与 "settings.gradle.kts" 默认配置了国内镜像（腾讯 Gradle 镜像、阿里云 Maven 镜像），海外环境可自行改回官方源。
- 发布包为 "融智云考题库导出/" 目录（"融智云考题库导出.exe" + "app/" + "runtime/"）压缩成的 zip。

项目结构 / Project Structure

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

致谢与说明 / Credits

- 桌面导出端基于 "kagg886/CCTRCloudExportDesktop" (https://github.com/kagg886/CCTRCloudExportDesktop) 修改，并在其基础上补充了：图形验证码登录、RSA 公钥更新、登录会话复用、网页题库导出与内嵌 Web 服务等。
- 题库内容来自融智云考（"cctrcloud.net"）学生练习接口，仅供个人学习复习使用，版权归原平台及任课教师所有，请勿用于商业用途或传播。
- 程序不附带任何题库内容：所有题目都需要你使用自己的账号在桌面端导出，只写入本机 "~/cctr-desktop/web/"，不会上传到任何服务器。

---

免责声明 / Disclaimer

本项目为独立开发的第三方开源工具，与融智云考平台及其运营方没有官方合作、隶属或背书关系。

本项目名称中提及「融智云考」和「CCTRCloud」仅用于说明软件兼容的平台及用途。相关商标、平台名称、题目内容及其他知识产权归其各自权利人所有。

使用者应自行确保其登录、导出、保存和使用行为符合平台服务条款、学校规定及适用法律法规。开发者不鼓励未经授权的数据抓取、传播、商业使用或侵犯他人权益的行为。

License

请以仓库根目录中的 LICENSE 文件为准。
