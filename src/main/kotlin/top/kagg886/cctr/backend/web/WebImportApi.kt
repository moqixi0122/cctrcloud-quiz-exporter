package top.kagg886.cctr.backend.web

import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import top.kagg886.cctr.api.CCTRLoginSession
import top.kagg886.cctr.api.CCTRUser
import top.kagg886.cctr.api.CCTRUserBuilder
import top.kagg886.cctr.api.CCTRUserPool
import top.kagg886.cctr.api.modules.ChapterType
import top.kagg886.cctr.api.modules.Practice
import top.kagg886.cctr.api.modules.Question
import top.kagg886.cctr.api.modules.QuestionType
import top.kagg886.cctr.api.modules.QueryModel
import top.kagg886.cctr.api.modules.getQuestionType
import top.kagg886.cctr.api.modules.getUserPracticeList
import top.kagg886.cctr.api.modules.queryQuestionList
import java.util.concurrent.ConcurrentHashMap

/**
 * 网页端内置的「导入题库」接口：
 * 把原先桌面端 登录 → 选练习/章节/题型 → 导出网页题库 的流程通过本机 HTTP 提供给浏览器。
 * 账号密码只用于当次登录请求，不落盘、不记录日志。
 */
object WebImportApi {
    private val log = KtorSimpleLogger("WebImportApi")
    private val json = Json { ignoreUnknownKeys = true }

    private val lock = Any()

    @Volatile
    private var loginSession: CCTRLoginSession? = null

    @Volatile
    private var loggedInUser: CCTRUser? = null

    private var practicesCache: List<Practice> = emptyList()
    private val chaptersByPractice = ConcurrentHashMap<String, List<ChapterType>>()
    private val typesByPractice = ConcurrentHashMap<String, List<QuestionType>>()

    private fun msg(t: Throwable): String {
        val raw = t.message?.trim().orEmpty()
        return when {
            raw.isBlank() -> "操作失败，请稍后重试"
            raw.contains("timeout", true) || raw.contains("failed to connect", true) || raw.contains("Connect") -> "网络连接失败，请检查网络后重试"
            else -> raw.take(200)
        }
    }

    private fun errorJson(message: String, needLogin: Boolean = false): String = buildJsonObject {
        put("ok", false)
        put("error", message)
        if (needLogin) put("needLogin", true)
    }.toString()

    private suspend fun ensureLoginSession(): CCTRLoginSession {
        loginSession?.let { return it }
        val created = CCTRUser.newLoginSession()
        synchronized(lock) {
            val existing = loginSession
            if (existing != null) return existing
            loginSession = created
        }
        return created
    }

    /** 获取图形验证码 PNG（与登录共用同一 Cookie 会话） */
    fun captcha(): ByteArray? = runBlocking {
        runCatching {
            ensureLoginSession().captchaImage()
        }.onFailure { log.warn("captcha failed: ${msg(it)}") }.getOrNull()
    }

    /** 登录：成功后拉取练习列表并缓存章节 / 题型 */
    fun login(body: String): String = runBlocking {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return@runBlocking errorJson("请求格式错误")
        fun field(name: String) = root[name]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val schoolId = field("schoolId")
        val username = field("username")
        val password = root["password"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val captcha = field("captcha")
        if (schoolId.isBlank() || username.isBlank() || password.isBlank()) return@runBlocking errorJson("请填写学校代号、用户名和密码")
        if (captcha.isBlank()) return@runBlocking errorJson("请输入验证码")

        runCatching {
            val session = ensureLoginSession()
            val user = session.login(CCTRUserBuilder().apply {
                this.schoolId = schoolId
                this.username = username
                this.password = password
                this.captcha = captcha
            })
            CCTRUserPool.remember(user)
            synchronized(lock) {
                loggedInUser = user
                loginSession = null
                chaptersByPractice.clear()
                typesByPractice.clear()
            }
            val practices = user.getUserPracticeList()
            practicesCache = practices
            log.info("web import login success, practices=${practices.size}")
            practicesJson(user)
        }.getOrElse { t ->
            log.warn("web import login failed: ${msg(t)}")
            errorJson(msg(t))
        }
    }

    /** 当前网页登录状态 */
    fun session(): String = runBlocking {
        val user = loggedInUser ?: return@runBlocking buildJsonObject {
            put("ok", true); put("loggedIn", false)
        }.toString()
        runCatching { practicesJson(user) }.getOrElse { errorJson(msg(it)) }
    }

    private suspend fun practicesJson(user: CCTRUser): String {
        val out = ArrayList<JsonObject>()
        for (p in practicesCache) {
            val pid = p.practiseId
            val chapters = chaptersByPractice[pid] ?: runCatching {
                val pair = user.getQuestionType(p)
                chaptersByPractice[pid] = pair.first
                typesByPractice[pid] = pair.second
                pair.first
            }.getOrNull() ?: emptyList()
            val types = typesByPractice[pid] ?: emptyList()
            out += buildJsonObject {
                put("id", pid)
                put("name", p.practiceName)
                put("lesson", p.lessonName)
                put("teacher", p.teacherName)
                putJsonArray("chapters") {
                    chapters.forEach { c ->
                        add(buildJsonObject { put("id", c.id); put("name", c.name) })
                    }
                }
                putJsonArray("types") {
                    types.forEach { t ->
                        add(buildJsonObject { put("id", t.id); put("name", t.name) })
                    }
                }
            }
        }
        return buildJsonObject {
            put("ok", true)
            put("loggedIn", true)
            put("schoolId", user.schoolId)
            put("userName", user.userName)
            putJsonArray("practices") { out.forEach { add(it) } }
        }.toString()
    }

    private data class SelectionQuery(
        val selectedConfig: LinkedHashMap<Practice, Map<ChapterType, List<QuestionType>>>,
        val questionsMap: LinkedHashMap<Practice, Map<ChapterType, List<Question>>>,
        val pdfGroups: List<PdfQuestionGroup>,
    )

    /**
     * 按网页勾选的练习 / 章节 / 题型查询题目。
     * 同时保留按章节合并的题目（导入网页题库用）和按题型分组的题目（导出 PDF 用）。
     */
    private suspend fun querySelection(user: CCTRUser, selectionEl: JsonObject): SelectionQuery {
        val selectedConfig = LinkedHashMap<Practice, Map<ChapterType, List<QuestionType>>>()
        val questionsMap = LinkedHashMap<Practice, Map<ChapterType, List<Question>>>()
        val pdfGroups = ArrayList<PdfQuestionGroup>()
        val practicesById = practicesCache.associateBy { it.practiseId }

        for ((pid, chEl) in selectionEl) {
            val practice = practicesById[pid] ?: continue
            val chapterMap = chEl as? JsonObject ?: continue
            val chapterList = chaptersByPractice[pid] ?: emptyList()
            val typeList = typesByPractice[pid] ?: emptyList()

            val chosenChapters = LinkedHashMap<ChapterType, List<QuestionType>>()
            val chosenQuestions = LinkedHashMap<ChapterType, List<Question>>()
            for ((cid, tidsEl) in chapterMap) {
                val ch = chapterList.firstOrNull { it.id == cid } ?: continue
                val ids = (tidsEl as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }?.toSet() ?: emptySet()
                val types = typeList.filter { it.id in ids }
                if (types.isEmpty()) continue
                val chapterQuestions = ArrayList<Question>()
                val typeGroups = LinkedHashMap<QuestionType, List<Question>>()
                for (qt in types) {
                    val a = user.queryQuestionList(practice) {
                        chapter = listOf(ch)
                        question = listOf(qt)
                    }
                    val b = runCatching {
                        user.queryQuestionList(practice) {
                            chapter = listOf(ch)
                            question = listOf(qt)
                            practiceType = QueryModel.PracticeType.PRACTICED
                        }
                    }.getOrDefault(emptyList())
                    val unique = (a + b).distinctBy { it.id }
                    if (unique.isEmpty()) continue
                    chapterQuestions += unique
                    typeGroups[qt] = unique
                }
                val uniqueChapter = chapterQuestions.distinctBy { it.id }
                if (uniqueChapter.isEmpty()) continue
                chosenChapters[ch] = types
                chosenQuestions[ch] = uniqueChapter
                for ((qt, list) in typeGroups) {
                    val typeName = qt.name.ifBlank { "未分类" }
                    val groupQuestions = list.map { q ->
                        WebQuizStore.buildQuestionJson(practice, ch, q, typeName) {}
                    }
                    pdfGroups += PdfQuestionGroup(
                        practiceName = practice.practiceName.ifBlank { "练习" },
                        chapterName = ch.name.ifBlank { "未分章节" },
                        typeName = typeName,
                        questions = groupQuestions,
                    )
                }
            }
            if (chosenChapters.isNotEmpty()) {
                selectedConfig[practice] = chosenChapters
                questionsMap[practice] = chosenQuestions
            }
        }
        return SelectionQuery(selectedConfig, questionsMap, pdfGroups)
    }

    /** 导出所选练习/章节/题型到本机网页题库 */
    fun export(body: String): String = runBlocking {
        val user = loggedInUser ?: return@runBlocking errorJson("登录会话已失效，请重新登录", needLogin = true)
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return@runBlocking errorJson("请求格式错误")
        val selectionEl = root["selection"] as? JsonObject
            ?: return@runBlocking errorJson("请先勾选要导入的练习")

        runCatching {
            val bundle = querySelection(user, selectionEl)
            if (bundle.selectedConfig.isEmpty()) return@runCatching errorJson("所选范围内没有题目，请换一个选择")

            val result = WebQuizStore.export(bundle.selectedConfig, bundle.questionsMap) { log.info("web export: $it") }
            log.info("web import export done: exported=${result.exported}, total=${result.total}")
            buildJsonObject {
                put("ok", true)
                put("exported", result.exported)
                put("added", result.added)
                put("updated", result.updated)
                put("total", result.total)
                put("totalPractices", result.totalPractices)
            }.toString()
        }.getOrElse { t ->
            log.warn("web import export failed: ${msg(t)}")
            errorJson(msg(t))
        }
    }

    /** 把所选练习/章节/题型直接生成 PDF（不会改动本地网页题库） */
    fun exportPdf(body: String): PdfExportResult = runBlocking {
        val user = loggedInUser
            ?: return@runBlocking PdfExportResult.Failure("登录会话已失效，请重新登录", needLogin = true)
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return@runBlocking PdfExportResult.Failure("请求格式错误")
        val selectionEl = root["selection"] as? JsonObject
            ?: return@runBlocking PdfExportResult.Failure("请先勾选要导出的练习、章节和题型")

        runCatching {
            val bundle = querySelection(user, selectionEl)
            if (bundle.pdfGroups.isEmpty()) {
                return@runCatching PdfExportResult.Failure("所选范围内没有题目，请换一个选择")
            }
            val total = bundle.pdfGroups.sumOf { it.questions.size }
            val practiceNames = bundle.selectedConfig.keys
                .map { it.practiceName.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val title = if (practiceNames.size == 1) {
                practiceNames.first()
            } else {
                "融智云考题库（已选 $total 题）"
            }
            val fileBase = if (practiceNames.size == 1) {
                "${practiceNames.first()}-已选题目"
            } else {
                "融智云考题库-已选题目"
            }
            log.info("web pdf export start: groups=${bundle.pdfGroups.size}, questions=$total")
            WebPdfExporter.render(bundle.pdfGroups, title, fileBase)
        }.getOrElse { t ->
            log.warn("web pdf export failed: ${msg(t)}")
            PdfExportResult.Failure(msg(t))
        }
    }

    fun logout(): String {
        synchronized(lock) {
            loggedInUser = null
            loginSession = null
            practicesCache = emptyList()
            chaptersByPractice.clear()
            typesByPractice.clear()
        }
        return """{"ok":true}"""
    }
}
