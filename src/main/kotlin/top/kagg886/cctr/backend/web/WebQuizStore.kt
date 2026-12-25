package top.kagg886.cctr.backend.web

import kotlinx.serialization.json.*
import top.kagg886.cctr.api.modules.ChapterType
import top.kagg886.cctr.api.modules.Practice
import top.kagg886.cctr.api.modules.Question
import top.kagg886.cctr.api.modules.QuestionType
import top.kagg886.cctr.desktop.util.root_file
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class WebExportResult(
    val exported: Int,
    val added: Int,
    val updated: Int,
    val total: Int,
    val totalPractices: Int,
)

/**
 * 网页题库存储：
 * - 用户数据：~/cctr-desktop/web/questions.json（多批次导出按题目 id 合并）
 * - 默认种子：classpath:/seed/quiz.json（默认是空题库，不附带任何学校 / 课程 / 题目数据）
 * - 题目里的外链图片会下载到 ~/cctr-desktop/web/assets/img/ 并改写为本地相对路径
 */
object WebQuizStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val timeFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    val webRoot: File = root_file.resolve("web").apply { mkdirs() }
    val assetsDir: File = webRoot.resolve("assets").resolve("img").apply { mkdirs() }
    val dataFile: File = webRoot.resolve("questions.json")

    val hasUserData: Boolean get() = dataFile.isFile && dataFile.length() > 0

    @Volatile
    private var seedCache: String? = null

    @Volatile
    private var countCacheRev: String? = null

    @Volatile
    private var countCache: Int = 0

    fun loadSeed(): String {
        seedCache?.let { return it }
        val text = runCatching {
            javaClass.classLoader.getResourceAsStream("seed/quiz.json")
                ?.use { String(it.readBytes(), StandardCharsets.UTF_8) }
        }.getOrNull() ?: """{"meta":{"total":0},"practices":[],"questions":[]}"""
        seedCache = text
        return text
    }

    fun loadForWeb(): String {
        if (hasUserData) {
            runCatching { dataFile.readText(StandardCharsets.UTF_8) }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return loadSeed()
    }

    fun revision(): String = if (hasUserData) "${dataFile.lastModified()}:${dataFile.length()}" else "seed"

    fun totalCount(): Int {
        val rev = revision()
        if (rev == countCacheRev) return countCache
        val n = runCatching {
            json.parseToJsonElement(loadForWeb()).jsonObject["questions"]?.jsonArray?.size
        }.getOrNull() ?: 0
        countCache = n
        countCacheRev = rev
        return n
    }

    fun statusJson(): String = buildJsonObject {
        put("rev", revision())
        put("source", if (hasUserData) "user" else "seed")
        put("total", totalCount())
    }.toString()

    /**
     * 将本次任务查询到的结构化题目合并进网页题库。
     */
    fun export(
        selectedConfig: Map<Practice, Map<ChapterType, List<QuestionType>>>,
        questions: Map<Practice, Map<ChapterType, List<Question>>>,
        log: (String) -> Unit = {},
    ): WebExportResult {
        val base = runCatching { json.parseToJsonElement(loadForWeb()).jsonObject }.getOrElse {
            buildJsonObject {
                putJsonArray("practices") {}
                putJsonArray("questions") {}
                put("meta", buildJsonObject {})
            }
        }
        val practices = LinkedHashMap<String, JsonObject>()
        base["practices"]?.let { el ->
            if (el is JsonArray) el.forEach { item ->
                runCatching {
                    val o = item.jsonObject
                    val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@runCatching
                    practices[id] = o
                }
            }
        }
        val questionMap = LinkedHashMap<String, JsonObject>()
        base["questions"]?.let { el ->
            if (el is JsonArray) el.forEach { item ->
                runCatching {
                    val o = item.jsonObject
                    val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@runCatching
                    questionMap[id] = o
                }
            }
        }
        val oldSchool = (base["meta"] as? JsonObject)?.get("school")?.jsonPrimitive?.contentOrNull

        var exported = 0
        var added = 0
        var updated = 0
        var imgOk = 0
        var imgFail = 0
        val seen = HashSet<String>()

        for ((practice, chapterMap) in selectedConfig) {
            val qChapterMap = questions[practice] ?: continue
            val typeNameById = HashMap<String, String>()
            chapterMap.values.forEach { types -> types.forEach { t -> typeNameById[t.id] = t.name } }

            val usedChapters = LinkedHashMap<String, String>()
            val usedTypes = LinkedHashSet<String>()
            var practiceHasQuestion = false

            for ((chapter, list) in qChapterMap) {
                if (list.isEmpty()) continue
                for (q in list) {
                    if (!seen.add(q.id)) continue
                    val typeName = (q.questionTypeId?.let { typeNameById[it] }).orEmpty().ifBlank {
                        q.questionType.ifBlank { "未分类" }
                    }
                    val imgCb: (Boolean) -> Unit = { ok -> if (ok) imgOk++ else imgFail++ }
                    val qo = buildQuestionJson(practice, chapter, q, typeName, imgCb)
                    val isNew = q.id !in questionMap
                    questionMap[q.id] = qo
                    exported++
                    practiceHasQuestion = true
                    if (isNew) added++ else updated++
                    usedChapters[chapter.id] = chapter.name
                    usedTypes.add(typeName)
                }
            }
            if (!practiceHasQuestion) continue

            val newMeta = buildJsonObject {
                put("id", practice.practiseId)
                put("name", practice.practiceName)
                put("lesson", practice.lessonName)
                put("teacher", practice.teacherName)
                put("courseid", practice.courseid)
                putJsonArray("chapters") {
                    usedChapters.forEach { (id, name) ->
                        add(buildJsonObject { put("id", id); put("name", name) })
                    }
                }
                putJsonArray("types") { usedTypes.forEach { add(it) } }
            }
            practices[practice.practiseId] = mergePractice(practices[practice.practiseId], newMeta)
        }

        val allQ = questionMap.values.toList()
        val allP = practices.values.toList()
        val lessons = allP.mapNotNull { it["lesson"]?.jsonPrimitive?.contentOrNull }
            .filter { it.isNotBlank() }.distinct()

        val out = buildJsonObject {
            put("meta", buildJsonObject {
                put("source", "融智云考 cctrcloud.net")
                oldSchool?.takeIf { it.isNotBlank() }?.let { put("school", it) }
                put("lesson", lessons.joinToString("、"))
                putJsonArray("lessons") { lessons.forEach { add(it) } }
                put("generatedAt", LocalDateTime.now().format(timeFmt))
                put("total", allQ.size)
                put("duplicatesMerged", 0)
            })
            putJsonArray("practices") { allP.forEach { add(it) } }
            putJsonArray("questions") { allQ.forEach { add(it) } }
        }

        val tmp = File(webRoot, "questions.json.tmp")
        tmp.writeText(out.toString(), StandardCharsets.UTF_8)
        Files.move(tmp.toPath(), dataFile.toPath(), StandardCopyOption.REPLACE_EXISTING)

        log("网页题库已写入: ${dataFile.absolutePath}")
        runCatching { ensureBanks() }.onFailure { log("更新同步题库包失败: ${it.message}") }
        if (imgOk > 0) {
            log("已本地化题目图片 $imgOk 张" + if (imgFail > 0) "（$imgFail 张下载失败，保留原始链接）" else "")
        } else if (imgFail > 0) {
            log("有 $imgFail 张题目图片下载失败，已保留原始链接")
        }
        return WebExportResult(exported, added, updated, allQ.size, allP.size)
    }

    fun buildQuestionJson(
        practice: Practice,
        chapter: ChapterType,
        q: Question,
        typeName: String,
        imgCb: (Boolean) -> Unit,
    ): JsonObject {
        val subject = localizeImages(q.subjectHtml, imgCb)

        val rawAnswerHtml = q.answerHtmlText
        val rawAnswer = q.answerRaw
        val answerPlain = cleanText(rawAnswerHtml).ifBlank { rawAnswer }
        val answerSkipped = answerPlain == "略"
        val answerHtml = if (answerSkipped) "" else localizeImages(rawAnswerHtml, imgCb)
        val answer = if (answerSkipped) "略" else rawAnswer

        // 选项类题目：至少有一个正确选项才按选择题处理（有的填空题会返回一串“略”占位选项）
        val rawOptions = if (q.hasOptions) q.options else emptyList()
        val judgeYes = answerPlain in setOf("对", "正确", "√", "是", "T", "TRUE", "True", "true")
        val judgeNo = answerPlain in setOf("错", "错误", "×", "✗", "否", "F", "FALSE", "False", "false")
        val optionPairs: List<Pair<String, Boolean>> = when {
            rawOptions.isNotEmpty() && rawOptions.any { it.isTrue } ->
                rawOptions.map { localizeImages(it.html, imgCb) to it.isTrue }

            typeName == "判断题" && judgeYes -> listOf("正确" to true, "错误" to false)
            typeName == "判断题" && judgeNo -> listOf("正确" to false, "错误" to true)
            else -> emptyList()
        }
        val optionJson = optionPairs.map { (html, right) ->
            buildJsonObject {
                put("html", html)
                put("correct", right)
            }
        }
        val correct = optionPairs.indices.filter { optionPairs[it].second }

        var analysis = localizeImages(q.analysisHtmlText, imgCb)
        val analysisPlain = cleanText(analysis)
        if (analysis.contains("submitBtn") || analysisPlain == "保存" || analysisPlain.length < 2) {
            analysis = ""
        }

        val scoreStandard = localizeImages(q.scoreStandardHtmlText, imgCb)

        return buildJsonObject {
            put("id", q.id)
            put("practiceId", practice.practiseId)
            put("chapterId", chapter.id)
            put("chapterName", chapter.name)
            put("typeId", q.questionTypeId.orEmpty())
            put("type", typeName)
            put("score", q.score)
            put("subject", subject)
            putJsonArray("options") { optionJson.forEach { add(it) } }
            put("answer", answer)
            put("answerHtml", answerHtml)
            put("analysis", analysis)
            put("scoreStandard", scoreStandard)
            put("scoredimensions", q.scoredimensionsText)
            putJsonArray("subquestions") {}
            putJsonArray("correct") { correct.forEach { add(it) } }
            put("answerIsSkipped", answerSkipped)
            put("answerText", if (answerSkipped) "" else rawAnswer)
        }
    }

    private fun mergePractice(old: JsonObject?, new: JsonObject): JsonObject {
        if (old == null) return new
        val chapters = LinkedHashMap<String, JsonObject>()
        fun collect(src: JsonObject?) {
            val arr = src?.get("chapters")
            if (arr is JsonArray) arr.forEach { item ->
                runCatching {
                    val o = item.jsonObject
                    val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@runCatching
                    chapters[id] = o
                }
            }
        }
        collect(old)
        collect(new)
        val types = LinkedHashSet<String>()
        fun collectTypes(src: JsonObject?) {
            val arr = src?.get("types")
            if (arr is JsonArray) arr.forEach { item ->
                runCatching { types.add(item.jsonPrimitive.content) }
            }
        }
        collectTypes(old)
        collectTypes(new)
        return buildJsonObject {
            new.forEach { (k, v) -> if (k != "chapters" && k != "types") put(k, v) }
            putJsonArray("chapters") { chapters.values.forEach { add(it) } }
            putJsonArray("types") { types.forEach { add(it) } }
        }
    }

    private val imgTagRegex =
        Regex("""(<img\b[^>]*?\bsrc\s*=\s*)(["'])(https?://[^"']+)\2""", RegexOption.IGNORE_CASE)

    private fun localizeImages(html: String?, onResult: (Boolean) -> Unit = {}): String {
        if (html.isNullOrBlank()) return html.orEmpty()
        return imgTagRegex.replace(html) { m ->
            val prefix = m.groupValues[1]
            val quote = m.groupValues[2]
            val url = m.groupValues[3]
            val local = downloadImage(url)
            if (local != null) {
                onResult(true)
                "$prefix$quote$local$quote"
            } else {
                onResult(false)
                m.value
            }
        }
    }

    private fun downloadImage(url: String): String? {
        val httpsUrl = if (url.startsWith("http://")) "https://" + url.removePrefix("http://") else url
        val cleanPath = httpsUrl.substringBefore('?').substringBefore('#')
        var ext = cleanPath.substringAfterLast('.', "").lowercase()
        if (ext !in setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "svg")) ext = "png"
        val name = "img_" + md5(httpsUrl).take(10) + "." + ext
        val dest = File(assetsDir, name)
        if (dest.isFile && dest.length() > 0) return "assets/img/$name"
        return try {
            val conn = (URL(httpsUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            if (conn is HttpsURLConnection) {
                conn.sslSocketFactory = trustAllFactory
                conn.hostnameVerifier = HostnameVerifier { _, _ -> true }
            }
            conn.inputStream.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            conn.disconnect()
            if (dest.length() <= 0) {
                dest.delete()
                null
            } else {
                "assets/img/$name"
            }
        } catch (_: Throwable) {
            runCatching { if (dest.length() <= 0) dest.delete() }
            null
        }
    }

    private val trustAllFactory by lazy {
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        }
        SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
        }.socketFactory
    }

    private fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun cleanText(html: String?): String {
        if (html.isNullOrBlank()) return ""
        return html.replace(Regex("(?is)<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    // ==================== 手机同步：按练习（practiceId）拆分的题库包 ====================
    // 一个“题库”= questions.json 中同一 practiceId 的全部题目（如「计网练习-第1-2章」「2026-2027-1单片机」）。
    // 保存在 ~/cctr-desktop/web/banks/p_<practiceId>.json，手机可浏览目录并按需拉取/删除。

    val banksDir: File = webRoot.resolve("banks").apply { mkdirs() }

    private val bankIdRegex = Regex("^p_[A-Za-z0-9_-]+$")
    private val bankImageNameRegex = Regex("^[A-Za-z0-9_.\\-]+$")
    private val bankImageRefRegex = Regex("""assets/img/([A-Za-z0-9_.\-]+)""")

    private fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /**
     * 把合并的 questions.json 按 practiceId 拆成独立题库文件：
     * - version 为题库内容（练习信息 + 题目）的 SHA-256，内容变化才更新 updatedAt
     * - contentKey 为题目 id 集合的 SHA-256，供手机端把内置题库与电脑题库做“是否为同一份”的快速比较
     */
    @Synchronized
    fun ensureBanks() {
        if (!hasUserData) return
        val root = runCatching { json.parseToJsonElement(loadForWeb()).jsonObject }.getOrNull() ?: return
        val practices = LinkedHashMap<String, JsonObject>()
        (root["practices"] as? JsonArray)?.forEach { el ->
            runCatching {
                val o = el.jsonObject
                val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@runCatching
                practices[id] = o
            }
        }
        val grouped = LinkedHashMap<String, MutableList<JsonObject>>()
        (root["questions"] as? JsonArray)?.forEach { el ->
            runCatching {
                val o = el.jsonObject
                val pid = o["practiceId"]?.jsonPrimitive?.contentOrNull ?: return@runCatching
                grouped.getOrPut(pid) { ArrayList() }.add(o)
            }
        }
        val now = LocalDateTime.now().format(timeFmt)
        for ((pid, qs) in grouped) {
            val practice = practices[pid] ?: buildJsonObject {
                put("id", pid)
                put("name", "题库 $pid")
                put("lesson", "")
                put("teacher", "")
            }
            val sortedQs = qs.sortedBy { it["id"]?.jsonPrimitive?.contentOrNull ?: "" }
            val canonical = buildJsonObject {
                put("practice", practice)
                putJsonArray("questions") { sortedQs.forEach { add(it) } }
            }.toString()
            val version = sha256Hex(canonical)
            val contentKey = sha256Hex(
                sortedQs.mapNotNull { it["id"]?.jsonPrimitive?.contentOrNull }.sorted().joinToString(",")
            )
            val bankFile = File(banksDir, "p_$pid.json")
            val old = runCatching {
                json.parseToJsonElement(bankFile.readText(StandardCharsets.UTF_8)).jsonObject
            }.getOrNull()
            val oldVersion = old?.get("version")?.jsonPrimitive?.contentOrNull
            // 内容没变：保留旧文件（updatedAt 不变），手机端不会看到无意义的更新
            if (oldVersion == version && bankFile.isFile) continue

            val oldUpdated = old?.get("updatedAt")?.jsonPrimitive?.contentOrNull
            val updatedAt = if (oldVersion == version && !oldUpdated.isNullOrBlank()) oldUpdated else now
            val typeCounts = buildJsonObject {
                val counts = LinkedHashMap<String, Int>()
                sortedQs.forEach { q ->
                    val t = q["type"]?.jsonPrimitive?.contentOrNull
                    if (!t.isNullOrBlank()) counts[t] = (counts[t] ?: 0) + 1
                }
                counts.forEach { (k, v) -> put(k, v) }
            }
            val images = bankImageRefRegex.findAll(canonical).map { it.groupValues[1] }.distinct().sorted().toList()
            val bank = buildJsonObject {
                put("schema", 1)
                put("id", "p_$pid")
                put("practiceId", pid)
                put("name", practice["name"]?.jsonPrimitive?.contentOrNull ?: "题库 $pid")
                put("lesson", practice["lesson"]?.jsonPrimitive?.contentOrNull ?: "")
                put("teacher", practice["teacher"]?.jsonPrimitive?.contentOrNull ?: "")
                put("count", sortedQs.size)
                put("typeCounts", typeCounts)
                put("version", version)
                put("contentKey", contentKey)
                put("updatedAt", updatedAt)
                putJsonArray("images") { images.forEach { add(it) } }
                putJsonArray("practices") { add(practice) }
                putJsonArray("questions") { sortedQs.forEach { add(it) } }
            }
            val tmp = File(banksDir, "p_$pid.json.tmp")
            tmp.writeText(bank.toString(), StandardCharsets.UTF_8)
            Files.move(tmp.toPath(), bankFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /** 同步目录：电脑上可供手机选择的题库清单（不含题目正文） */
    @Synchronized
    fun syncCatalogJson(): String {
        runCatching { ensureBanks() }
        val files = banksDir.listFiles { f -> f.isFile && bankIdRegex.matches(f.name.removeSuffix(".json")) && f.name.endsWith(".json") }
            ?.sortedBy { it.name } ?: emptyList()
        val bankArr = JsonArray(
            files.mapNotNull { f ->
                val o = runCatching {
                    json.parseToJsonElement(f.readText(StandardCharsets.UTF_8)).jsonObject
                }.getOrNull() ?: return@mapNotNull null
                val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                buildJsonObject {
                    put("id", id)
                    put("name", o["name"]?.jsonPrimitive?.contentOrNull ?: "")
                    put("lesson", o["lesson"]?.jsonPrimitive?.contentOrNull ?: "")
                    put("teacher", o["teacher"]?.jsonPrimitive?.contentOrNull ?: "")
                    put("count", o["count"]?.jsonPrimitive?.intOrNull ?: 0)
                    (o["typeCounts"] as? JsonObject)?.let { put("typeCounts", it) }
                    put("version", o["version"]?.jsonPrimitive?.contentOrNull ?: "")
                    put("contentKey", o["contentKey"]?.jsonPrimitive?.contentOrNull ?: "")
                    put("updatedAt", o["updatedAt"]?.jsonPrimitive?.contentOrNull ?: "")
                    put("size", f.length())
                    put("imageCount", (o["images"] as? JsonArray)?.size ?: 0)
                }
            }
        )
        return buildJsonObject {
            put("ok", true)
            put("app", "cctr-quiz")
            put("serverTime", LocalDateTime.now().format(timeFmt))
            put("banks", bankArr)
        }.toString()
    }

    /** 单个题库压缩包：data.json（题库 JSON）+ img/<图片名> */
    @Synchronized
    fun bankZipBytes(id: String): ByteArray? {
        if (!bankIdRegex.matches(id)) return null
        runCatching { ensureBanks() }
        val file = File(banksDir, "$id.json")
        if (!file.isFile) return null
        val text = runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull() ?: return null
        val o = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        val images = (o["images"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
        val bout = ByteArrayOutputStream()
        ZipOutputStream(bout).use { zos ->
            zos.putNextEntry(ZipEntry("data.json"))
            zos.write(text.toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
            for (name in images) {
                if (!bankImageNameRegex.matches(name)) continue
                val img = File(assetsDir, name)
                if (!img.isFile) continue
                zos.putNextEntry(ZipEntry("img/$name"))
                img.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
        return bout.toByteArray()
    }
}
