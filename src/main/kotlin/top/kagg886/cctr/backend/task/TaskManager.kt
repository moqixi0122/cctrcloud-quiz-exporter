package top.kagg886.cctr.backend.task

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import top.kagg886.cctr.api.CCTRUser
import top.kagg886.cctr.api.CCTRUserPool
import top.kagg886.cctr.api.modules.QueryModel
import top.kagg886.cctr.api.modules.queryQuestionList
import top.kagg886.cctr.backend.dao.Task
import top.kagg886.cctr.backend.dao.Tasks
import top.kagg886.cctr.backend.dao.Tasks.ExportType.IMG
import top.kagg886.cctr.backend.dao.Tasks.ExportType.PDF
import top.kagg886.cctr.backend.dao.Tasks.ExportType.WEB
import top.kagg886.cctr.backend.service.TaskService
import top.kagg886.cctr.backend.util.ensureWebDriver
import top.kagg886.cctr.backend.util.error
import top.kagg886.cctr.backend.util.info
import top.kagg886.cctr.backend.web.WebQuizStore
import top.kagg886.cctr.backend.web.WebServer
import top.kagg886.cctr.desktop.trayChannel
import top.kagg886.cctr.desktop.util.convertToPDF
import top.kagg886.cctr.desktop.util.root_file
import top.kagg886.cctr.driver.WebDriverDispatcher
import top.kagg886.cctr.driver.captchaImage
import top.kagg886.cctr.util.mergeVertical
import top.kagg886.cctr.util.useTempDictionary
import top.kagg886.cctr.util.useTempDictionarySuspend
import top.kagg886.cctr.util.zip
import java.awt.image.BufferedImage
import java.time.LocalDateTime
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.reflect.jvm.jvmName

private val divider = BufferedImage(10, 50, BufferedImage.TYPE_INT_ARGB)

object TaskManager {

    private val dispatcher = CoroutineScope(
        context = ThreadPoolExecutor(
            2, 5, 60, TimeUnit.SECONDS, ArrayBlockingQueue(1000), ThreadPoolExecutor.AbortPolicy()
        ).asCoroutineDispatcher() + SupervisorJob()
    )

    fun start() {
        dispatcher.launch {
            // 旧版本会把登录密码明文写进任务表，启动时统一清空
            TaskService.query { this }.forEach {
                if (it.password.isNotEmpty()) {
                    TaskService.update(it.copy(password = ""))
                }
            }

            // 登录会话只保存在内存里，程序重启后旧任务无法复用会话（后台登录需要图形验证码），
            // 因此把未完成的任务统一标记为失败并提示重新登录
            listOf(Tasks.TaskStatus.PROCESSING, Tasks.TaskStatus.WAITING).forEach { status ->
                TaskService.query {
                    where { Tasks.status eq status }
                }.forEach {
                    it.error("程序重启，登录会话已失效，任务自动失败；请重新登录后重新提交")
                    TaskService.update(it.copy(status = Tasks.TaskStatus.FAILED))
                }
            }
        }
    }

    suspend fun commitTask(vm: Task): Task {
        val dbTask = checkNotNull(
            TaskService.insert(
                Task(
                    id = -1,
                    schoolId = vm.schoolId,
                    username = vm.username,
                    // 密码只保留在内存会话中，不写入数据库
                    password = "",
                    config = vm.config,
                    status = Tasks.TaskStatus.WAITING,
                    createTime = LocalDateTime.now(),
                    exportType = vm.exportType,
                )
            )
        ) {
            "添加任务失败"
        }
        dbTask.info("成功添加任务记录")
        submitTask(task = dbTask)
        dbTask.info("任务已进入队列")
        return dbTask
    }

    private fun submitTask(task: Task) = dispatcher.launch {
        check(task.id != -1) {
            "请规范化taskId!"
        }
        check(TaskService.update(task.copy(status = Tasks.TaskStatus.PROCESSING))) {
            "修改数据库内任务状态失败!"
        }
        try {
            task.info("任务开始执行")
            // 复用界面登录成功的会话（登录需要图形验证码，后台无法自行登录）
            val cctr = CCTRUserPool.obtain(task.schoolId, task.username)
                ?: throw IllegalStateException("登录会话已失效，请在添加任务页面重新登录后再重新提交任务")
            task.info("复用当前登录会话")

            val questions = buildMap big@{
                task.config.filter { (_, map) -> map.isNotEmpty() }.map { (pr, map) ->
                    async(Dispatchers.IO) {
                        this@big[pr] = buildMap small@{
                            map.map { (cType, qType) ->
                                async(Dispatchers.IO) {
                                    val a = cctr.queryQuestionList(pr) {
                                        chapter = listOf(cType)
                                        question = qType
                                    }
                                    val b = cctr.queryQuestionList(pr) {
                                        chapter = listOf(cType)
                                        question = qType
                                        practiceType = QueryModel.PracticeType.PRACTICED
                                    }
                                    val c = a.plus(b)
                                    this@small[cType] = c
                                }
                            }.awaitAll()
                        }
                    }
                }.awaitAll()
            }
            val all = questions.toMap().flatMap { it.value.flatMap { it1 -> it1.value } }.size
            task.info("查询需要导出的题目成功，共${all}个")

            // 网页题库：直接使用结构化接口数据生成 JSON，无需截图，也不需要 Edge 驱动
            if (task.exportType == WEB) {
                task.info("开始生成网页题库（结构化导入，跳过截图）")
                val result = WebQuizStore.export(
                    selectedConfig = task.config,
                    questions = questions,
                    log = { msg -> task.info(msg) }
                )
                task.info("网页题库导入完成：本次导出 ${result.exported} 题（新增 ${result.added}，更新 ${result.updated}），题库共 ${result.total} 题 / ${result.totalPractices} 个练习")
                task.info("打开 ${WebServer.url} 即可刷题")
                check(TaskService.update(task.copy(status = Tasks.TaskStatus.SUCCESS)))
                task.info("任务记录更新成功")
                trayChannel.send("任务id:${task.id}已导入网页题库，打开 ${WebServer.url} 即可刷题")
                return@launch
            }

            // PDF / 图片导出依赖无头 Edge 截图，按需初始化驱动
            ensureWebDriver()?.let { throw IllegalStateException(it) }

            val progressChannel = Channel<Int>()
            var progress = 0
            val percentArr = (1..10).map {
                (all / 10) * it
            }
            dispatcher.launch receiver@{
                kotlin.runCatching {
                    while (true) {
                        progressChannel.receive()
                        progress++
                        val k = percentArr.indexOf(progress) + 1
                        if (k == 0) {
                            continue
                        }
                        task.info("进度:${k}0%")
                    }
                }
            }
            useTempDictionarySuspend { root ->
                //download image
                questions.map { (pr, map) ->
                    async(Dispatchers.IO) {
                        map.map { (cType, list) ->
                            async(Dispatchers.IO) {
                                list.map {
                                    WebDriverDispatcher.useDriver { driver ->
                                        val i2 = mutableListOf<BufferedImage>().apply {
                                            add(driver.captchaImage(it.subjectHtml))
                                        }

                                        if (it.hasOptions) {
                                            for (option in it.options) {
                                                if (option.isTrue) {
                                                    i2.add(
                                                        driver.captchaImage(
                                                            """
                                                        <div style="padding-left: 20px;padding-top: 10px;display: flex;align-items: baseline;color: red">
                                                            <span>√</span>
                                                            ${option.html.trim()}
                                                        </div>
                                                    """.trimIndent()
                                                        )
                                                    )
                                                } else {
                                                    i2.add(
                                                        driver.captchaImage(
                                                            """
                                                        <div style="padding-left: 20px;padding-top: 10px;">
                                                            ${option.html}
                                                        </div>
                                                    """.trimIndent()
                                                        )
                                                    )
                                                }
                                            }
                                        } else {
                                            i2.add(
                                                driver.captchaImage(
                                                    """
                                                        <div style="padding: 30px">
                                                        <span>答：</span>
                                                        ${it.answer}
                                                        </div>
                                                    """.trimIndent()
                                                )
                                            )
                                        }
                                        i2.add(divider)
                                        val img = i2.mergeVertical()
                                        val file =
                                            //windows尾部空格会删除，导致mkdirs成功但是createNewFile失败
                                            root.resolve(pr.practiceName.trim())
                                                .resolve(cType.name.trim())
                                                .resolve(it.questionType.trim())
                                                .resolve(it.id + ".png")
                                                .apply {
                                                    if (!exists()) {
                                                        parentFile.mkdirs()
                                                        createNewFile()
                                                    }
                                                }
                                        ImageIO.write(img, "PNG", file)
                                        progressChannel.send(0)
                                    }
                                }
                            }
                        }.awaitAll()
                    }
                }.awaitAll()

                when (task.exportType) {
                    PDF -> {
                        //root/练习名/章节名/题型名/图片
                        useTempDictionary { tmp ->
                            for (prFile in root.listFiles()!!) { //练习名
                                for (cpFile in prFile.listFiles()!!) { //章节名
                                    for (qFile in cpFile.listFiles()!!) { //题型名
                                        qFile.listFiles()!!.toList().convertToPDF(
                                            tmp.resolve(prFile.name).resolve(cpFile.name).resolve(qFile.name + ".pdf")
                                                .apply {
                                                    parentFile.mkdirs()
                                                    createNewFile()
                                                }
                                        )
                                    }
                                }
                            }
                            tmp.zip(
                                out = root_file.resolve("out").resolve("task_" + task.id.toString() + ".zip")
                                    .apply {
                                        if (exists()) {
                                            delete()
                                        }
                                        parentFile.mkdirs()
                                        createNewFile()
                                    }
                            )
                        }
                    }

                    IMG -> {
                        root.zip(
                            out = root_file.resolve("out").resolve("task_" + task.id.toString() + ".zip")
                                .apply {
                                    if (exists()) {
                                        delete()
                                    }
                                    parentFile.mkdirs()
                                    createNewFile()
                                }
                        )
                    }

                    WEB -> Unit // 已在前面直接生成网页题库并返回
                }
            }
            progressChannel.close()
        } catch (e: Throwable) {
            e.printStackTrace()
            task.error("任务执行失败:${e::class.jvmName} ${e.message}")
            check(TaskService.update(task.copy(status = Tasks.TaskStatus.FAILED))) {
                "修改数据库内任务状态失败!"
            }
            trayChannel.send("任务id:${task.id}执行失败，原因请打开对应任务日志查看")
            return@launch
        }
        check(TaskService.update(task.copy(status = Tasks.TaskStatus.SUCCESS)))
        task.info("任务记录更新成功")
        trayChannel.send("任务id:${task.id}执行成功")
    }
}
