# 融智云考刷题（CCTRQuiz）

把「融智云考题库导出」和「网页刷题」合并为一个 Windows 桌面程序：**双击 exe 即启动本地题库服务并自动打开浏览器**，在固定网址 `http://127.0.0.1:8765/` 刷题；也可以在程序里登录融智云考，把自己账号下的练习一键导出并导入到网页题库。

> 本项目合并自两个项目：
> - 桌面导出端：[kagg886/CCTRCloudExportDesktop](https://github.com/kagg886/CCTRCloudExportDesktop)（Kotlin + Compose Desktop）
> - 网页刷题端：本地纯静态 HTML/CSS/JS 单页应用（前端源码已并入本仓库 `web/`）

![首页预览](docs/screenshot-home.png)

> 首次启动时题库为空，页面会显示导入引导；导出自己账号下的练习后即可刷题（上图为导入后的效果示意）。

## 功能特性

### 一体化体验
- **双击 `CCTRQuiz.exe`**：启动桌面窗口 + 内嵌本地 Web 服务（`127.0.0.1:8765`），并自动用默认浏览器打开刷题页面
- **题库完全由用户自己导入**：发布包不附带任何内置题目、学校、教师或个人信息，所有题目均来自使用者本人账号的导出，且只保存在本机
- **自动导出导入**：在桌面端用验证码登录 → 勾选练习 / 章节 / 题型 → 导出方式选「导入网页题库（推荐）」，后台直接调用融智云考接口生成结构化题库，**无需截图、无需 Edge 驱动**，几秒完成
- **自动合并**：多次导出按题目 ID 去重合并，支持多门课程 / 多种题型；已导入的题目会被新数据更新，不会重复
- **题目图片本地化**：题干 / 选项 / 答案中的外链图片自动下载到本地，离线可用
- **网页自动感知更新**：导出完成后网页 4 秒内提示「题库已更新」并自动加载，无需手动刷新

### 网页刷题
- 首页按练习卡片展示，支持 **章节 × 题型** 自由筛选，实时显示题量与已练进度
- 支持 **顺序 / 随机** 练习、继续上次练习
- **单选题**点击选项立即判分并显示正确答案；**多选题**选好后提交判分；**判断题**自动合成「正确 / 错误」选项；**填空 / 名词解释 / 简答及计算题 / 综合题**等主观题支持草稿自动保存 → 查看参考答案 → 自评「已掌握 / 还需巩固」
- **答题卡**（桌面右侧、手机底部弹层，颜色区分当前 / 正确 / 错误 / 已看答案 / 未做）
- **错题本**（答错自动收录，重做答对自动移出）、**收藏夹**、**练习总结**（正确率、用时、一键重做本次错题）
- 键盘快捷键：`A–D` / `1–4` 选项，`←` / `→` 切换题目
- 进度保存在浏览器 `localStorage`，刷新 / 重启不丢；响应式布局，手机访问同一局域网地址也可用
- 原有导出方式 **PDF 文档**、**图片压缩包**保留（需要 Edge WebDriver，可在首页菜单「Edge 驱动设置」中配置）

## 快速开始（使用发布包）

1. 到本仓库的 **Releases** 页面下载 `CCTRQuiz-1.1.2-windows-x64.zip` 并解压（约 226 MB，解压后目录 `CCTRQuiz/`）
2. 双击 `CCTRQuiz.exe`
3. 程序会自动：
   - 启动本地服务 `http://127.0.0.1:8765/`（被占用时自动顺延到 8766~8784）
   - 用默认浏览器打开刷题页面
   - 显示桌面窗口（任务管理 / 添加导出任务）
4. 此时网页会显示「还没有导入题库」的引导页；按下面「把自己账号的题库导入网页」的步骤导出一次，页面会自动加载你的题库

> 系统要求：Windows 10 / 11 x64。运行时已随包附带，无需安装 Java。
> 程序关闭后本地服务随之停止；再次刷题重新双击 `CCTRQuiz.exe` 即可。

## 把自己账号的题库导入网页

1. 在桌面窗口右下角点击 `≡` 菜单按钮，再点击绿色 `+` 号进入「添加任务」
2. 输入 **学校代号**（`U` 开头的编号，以你所在学校为准）、用户名、密码和图形验证码，点击箭头登录
3. 在练习列表里勾选需要的 **练习 → 章节 → 题型**（左上角有「全选 / 反选」；勾选练习或章节可直接全选其下题型）
4. 点击右下角箭头，进入「选择你的导出方式」，默认已选中 **导入网页题库（推荐）**
5. 点击箭头提交任务；首页任务列表会显示进度，完成后状态变为 `SUCCESS`
6. 回到浏览器页面，几秒内会提示「题库已更新」，首页题量、题型、练习卡片自动更新

说明：
- **账号密码只保存在内存中**：程序不会把学校代号、用户名、密码写入磁盘，也不会回填上次的登录信息；每次打开程序登录页都是空白的，由使用者输入自己的账号。旧版本遗留的明文密码配置会在启动时自动删除
- 导出任务复用界面登录后的会话（后台无法自行输入验证码）。**关闭程序后旧会话失效**，旧任务重试前需要重新在「添加任务」页登录
- 接口直接返回的 **判断题** 没有选项，程序会根据答案（对 / 错）自动生成「正确 / 错误」选项；个别 **填空题** 原题库未提供答案，按主观题展示
- 不同学校 / 教师开放的练习不同，能否导出以你在融智云考账号里看到的练习为准

## 隐私与通用性

- 仓库与发布包**不包含任何个人账号、密码、作答记录，也不包含任何学校 / 教师 / 课程题库内容**；测试代码只从环境变量 `CCTR_SCHOOL_ID` / `CCTR_USERNAME` / `CCTR_PASSWORD` 读取登录信息
- 程序不保存密码：登录表单内容仅存在于内存，关闭程序即清空；网页题库里也不记录学号、姓名或作答历史（刷题进度只存在你自己浏览器的 localStorage）
- **默认题库为空**：首次启动网页显示导入引导，只有使用者自己登录并导出后才会出现题目；导出结果写入本机 `~/cctr-desktop/web/questions.json`，不会上传
- 本地 Web 服务只监听 `127.0.0.1`，仅在当前电脑可访问，不会对局域网或外网开放

## 数据存放位置

全部数据都在本机用户目录 `~/cctr-desktop/`（Windows 为 `C:\Users\<你>\cctr-desktop\`）：

| 路径 | 说明 |
|---|---|
| `web/questions.json` | 你导入的网页题库（合并后的题库）；不存在时网页显示空题库导入引导 |
| `web/assets/img/` | 导出时下载到本地的题目图片 |
| `cctr.db` | 桌面端任务记录（SQLite） |
| `config/edge.json` | Edge 版本、路径与驱动池大小（仅 PDF / 图片导出用到） |
| `driver/` | Edge WebDriver 驱动文件 |
| `out/` | PDF / 图片导出产物 `task_<id>.zip` |
| `log/latest.log` | 运行日志 |

> 想清空网页题库重新开始：删除或重命名 `~/cctr-desktop/web/questions.json` 即可（网页会回到空题库引导；之后再导出会生成新的题库文件）。

## 本地 Web 服务接口

| 路径 | 说明 |
|---|---|
| `GET /` | 刷题网页（前端源码在 `web/`，构建时打包进 classpath `web/`） |
| `GET /api/quiz` | 当前题库 JSON（`~/cctr-desktop/web/questions.json`；不存在时返回空题库 `{"questions":[],"practices":[]}`） |
| `GET /api/status` | `{"rev":"...","source":"user|seed","total":0}`，前端据此轮询题库是否更新 |
| `GET /api/health` | `{"ok":true,"port":8765}` |

服务只监听 `127.0.0.1`，不对局域网 / 外网开放。

## 题库 JSON 结构

```jsonc
{
  "meta": { "source": "融智云考 cctrcloud.net", "school": "你的学校", "lesson": "你的课程",
            "lessons": ["你的课程"], "generatedAt": "2026-01-01 12:00:00", "total": 1 },
  "practices": [
    { "id": "10001", "name": "练习一", "lesson": "你的课程", "teacher": "任课教师",
      "courseid": "20001", "chapters": [{ "id": "30001", "name": "第1章" }],
      "types": ["单选题", "判断题", "简答题"] }
  ],
  "questions": [
    { "id": "40001", "practiceId": "10001", "chapterId": "30001", "chapterName": "第1章",
      "typeId": "50001", "type": "判断题", "score": "1.0",
      "subject": "<p>题干 HTML …</p>",
      "options": [{ "html": "<p>正确</p>", "correct": true }, { "html": "<p>错误</p>", "correct": false }],
      "correct": [0],
      "answer": "对", "answerHtml": "<p>对</p>", "analysis": "", "scoreStandard": "",
      "answerIsSkipped": false, "subquestions": [] }
  ]
}
```

## 从源码构建

环境：Windows x64、JDK 11 工具链（Gradle 自动识别 `~/.jdks` 下的 JDK 11；本机运行 Gradle 用 JDK 17）、Gradle Wrapper 自带。

```bash
# 开发运行（会同时启动桌面窗口、本地 Web 服务并打开浏览器）
./gradlew run

# 只启动服务不开浏览器（调试用）
CCTR_NO_BROWSER=1 ./gradlew run

# 构建独立可执行目录（无需安装 WiX 的 app-image）
./gradlew createDistributable -x downloadWix
# 产物：build/compose/binaries/main/app/CCTRQuiz/CCTRQuiz.exe
```

打包说明：
- Compose 插件默认会下载 WiX 到 `~/.gradle/compose-jb/wix311.zip`；网络受限时可手动下载
  [wix311-binaries.zip](https://github.com/wixtoolset/wix3/releases/download/wix3112rtm/wix311-binaries.zip)
  保存为该路径，再用 `-x downloadWix` 跳过下载任务
- 本仓库 `gradle-wrapper.properties` 与 `settings.gradle.kts` 默认配置了国内镜像（腾讯 Gradle 镜像、阿里云 Maven 镜像），海外环境可自行改回官方源
- 发布包为 `CCTRQuiz/` 目录（`CCTRQuiz.exe` + `app/` + `runtime/`）压缩成的 zip

## 项目结构

```
cctr-quiz/
├── build.gradle.kts / settings.gradle.kts / gradle.properties
├── modules/
│   ├── cctr-api/          # 融智云考登录（RSA + 图形验证码）、练习 / 章节 / 题型 / 题目接口与数据模型
│   ├── web-driver-api/    # 无头 Edge（仅 PDF / 图片截图导出使用）
│   └── util/              # 文件 / 图片工具
├── src/main/kotlin/top/kagg886/cctr/
│   ├── backend/web/       # WebQuizStore（结构化导出 + 图片本地化 + 合并）、WebServer（内嵌 HTTP 服务）
│   ├── backend/task/      # TaskManager（WEB 导出直接走 API，PDF / IMG 按需初始化 WebDriver）
│   ├── backend/dao/       # SQLite 任务表（ExportType: PDF / IMG / WEB）
│   └── desktop/           # Compose Desktop 界面（首页 / 添加任务 / 日志 / 驱动设置）
├── src/main/resources/
│   ├── seed/quiz.json     # 默认题库占位（空，不含任何题目）
│   └── web/               # 构建时由 web/ 复制进来的前端资源
├── web/                   # 刷题网页前端源码（index.html / css / js / assets）
└── docs/                  # 截图
```

## 致谢与说明

- 桌面导出端基于 [kagg886/CCTRCloudExportDesktop](https://github.com/kagg886/CCTRCloudExportDesktop) 修改，并在其基础上补充了：图形验证码登录、RSA 公钥更新、登录会话复用、网页题库导出与内嵌 Web 服务等
- 题库内容来自融智云考（`cctrcloud.net`）学生练习接口，**仅供个人学习复习使用**，版权归原平台及任课教师所有，请勿用于商业用途或传播
- 程序不附带任何题库内容：所有题目都需要你使用自己的账号在桌面端导出，只写入本机 `~/cctr-desktop/web/`，不会上传到任何服务器
