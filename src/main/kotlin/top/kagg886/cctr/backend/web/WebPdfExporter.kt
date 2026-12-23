package top.kagg886.cctr.backend.web

import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.serialization.json.*
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.SecureRandom
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap

data class PdfQuestionGroup(
    val practiceName: String,
    val chapterName: String,
    val typeName: String,
    val questions: List<JsonObject>,
)

sealed class PdfExportResult {
    class Success(val bytes: ByteArray, val fileName: String) : PdfExportResult()
    class Failure(val error: String, val needLogin: Boolean = false) : PdfExportResult()
}

/**
 * 网页题库 PDF 导出：
 * 把结构化题目渲染为一份打印友好的 HTML，再调用系统自带 Edge / Chrome 的无界面打印生成 PDF。
 * 不依赖 WebDriver，也不需要额外下载驱动；题目图片由本地 Web 服务提供。
 */
object WebPdfExporter {
    private val log = KtorSimpleLogger("WebPdfExporter")
    private val json = Json { ignoreUnknownKeys = true }
    private val random = SecureRandom()
    private val timeFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val pages = ConcurrentHashMap<String, CachedPage>()

    private data class CachedPage(val html: String, val createdAt: Long)

    private val scriptBlockRegex = Regex("(?is)<(script|style|iframe|object|embed|form)\\b[^>]*>.*?</\\1\\s*>")
    private val dangerousTagRegex = Regex("(?is)</?(script|style|iframe|object|embed|form|meta|link|base)\\b[^>]*>")
    private val eventAttrRegex = Regex("(?is)\\s+on[a-z0-9_-]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)")
    private val jsUrlRegex = Regex("(?is)\\b(href|src)\\s*=\\s*([\"'])\\s*javascript:[^\"']*\\2")

    /** PDF 渲染页（由无界面浏览器访问，不暴露给外网） */
    fun pageHtml(token: String): String? {
        if (!token.matches(Regex("[a-f0-9]{32}"))) return null
        val entry = pages[token] ?: return null
        if (System.currentTimeMillis() - entry.createdAt > 5 * 60_000L) {
            pages.remove(token)
            return null
        }
        return entry.html
    }

    private fun registerPage(html: String): String {
        val now = System.currentTimeMillis()
        pages.entries.removeIf { now - it.value.createdAt > 5 * 60_000L }
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        val token = bytes.joinToString("") { "%02x".format(it) }
        pages[token] = CachedPage(html, now)
        return token
    }

    private fun releasePage(token: String) {
        pages.remove(token)
    }

    /** 导出本地网页题库中的题目。请求体可为空，或 {practiceId, chapterId, type} / {ids:[...], title} */
    fun exportLocalBank(body: String): PdfExportResult {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: buildJsonObject {}
        val data = runCatching { json.parseToJsonElement(WebQuizStore.loadForWeb()).jsonObject }.getOrNull()
            ?: return PdfExportResult.Failure("本地题库为空，请先导入题库")
        val practices = (data["practices"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
        val allQuestions = (data["questions"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
        if (allQuestions.isEmpty()) return PdfExportResult.Failure("本地题库为空，请先导入题库")

        val practiceById = LinkedHashMap<String, JsonObject>()
        practices.forEach { p ->
            val id = p.str("id")
            if (id.isNotBlank()) practiceById[id] = p
        }
        val questionById = LinkedHashMap<String, JsonObject>()
        allQuestions.forEach { q ->
            val id = q.str("id")
            if (id.isNotBlank()) questionById[id] = q
        }

        val reqIds = (root["ids"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val titleOverride = root.str("title").trim()

        if (reqIds.isNotEmpty()) {
            val chosen = reqIds.mapNotNull { questionById[it] }.distinctBy { it.str("id") }
            if (chosen.isEmpty()) return PdfExportResult.Failure("没有找到要导出的题目")
            val title = titleOverride.ifBlank { "本次练习" }
            val group = PdfQuestionGroup(title, "", "", chosen)
            return render(listOf(group), title, title)
        }

        val practiceId = root.str("practiceId").ifBlank { "all" }
        val chapterId = root.str("chapterId").ifBlank { "all" }
        val type = root.str("type").ifBlank { "all" }
        val filtered = allQuestions.filter { q ->
            (practiceId == "all" || q.str("practiceId") == practiceId) &&
                (chapterId == "all" || q.str("chapterId") == chapterId) &&
                (type == "all" || q.str("type") == type)
        }
        if (filtered.isEmpty()) return PdfExportResult.Failure("当前筛选下没有题目")

        val practiceIndex = practiceById.keys.toList().withIndex().associate { it.value to it.index }
        val chapterIndex = HashMap<String, Map<String, Int>>()
        val typeIndex = HashMap<String, Map<String, Int>>()
        for ((pid, p) in practiceById) {
            val chapters = (p["chapters"] as? JsonArray)
                ?.mapNotNull { (it as? JsonObject)?.str("id") }
                ?.withIndex()?.associate { it.value to it.index }
                ?: emptyMap()
            val types = (p["types"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                ?.withIndex()?.associate { it.value to it.index }
                ?: emptyMap()
            chapterIndex[pid] = chapters
            typeIndex[pid] = types
        }

        val ordered = filtered.withIndex().sortedWith(
            compareBy(
                { practiceIndex[it.value.str("practiceId")] ?: Int.MAX_VALUE },
                { chapterIndex[it.value.str("practiceId")]?.get(it.value.str("chapterId")) ?: Int.MAX_VALUE },
                { typeIndex[it.value.str("practiceId")]?.get(it.value.str("type")) ?: Int.MAX_VALUE },
                { it.index },
            )
        ).map { it.value }

        data class GroupKey(val pid: String, val cid: String, val type: String)
        val grouped = LinkedHashMap<GroupKey, MutableList<JsonObject>>()
        ordered.forEach { q ->
            val key = GroupKey(q.str("practiceId"), q.str("chapterId"), q.str("type"))
            grouped.getOrPut(key) { ArrayList() }.add(q)
        }

        val groups = grouped.map { (key, qs) ->
            val practice = practiceById[key.pid]
            val pName = practice?.str("name").orEmpty().ifBlank { "练习" }
            val chName = qs.firstOrNull()?.str("chapterName").orEmpty().ifBlank {
                ((practice?.get("chapters") as? JsonArray)
                    ?.mapNotNull { it as? JsonObject }
                    ?.firstOrNull { it.str("id") == key.cid }
                    ?.str("name"))
                    .orEmpty()
                    .ifBlank { "未分章节" }
            }
            PdfQuestionGroup(pName, chName, key.type.ifBlank { "未分类" }, qs)
        }

        val selectedPractice = if (practiceId != "all") practiceById[practiceId] else null
        val selectedChapterName = if (chapterId == "all") {
            "全部章节"
        } else {
            ((selectedPractice?.get("chapters") as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.firstOrNull { it.str("id") == chapterId }
                ?.str("name"))
                .orEmpty()
                .ifBlank { chapterId }
        }
        val selectedTypeName = if (type == "all") "全部题型" else type
        val practiceLabel = selectedPractice?.str("name").orEmpty().ifBlank { "练习" }
        val title = titleOverride.ifBlank {
            if (selectedPractice != null) {
                "$practiceLabel · $selectedChapterName · $selectedTypeName"
            } else {
                "融智云考题库 · 全部题目（${filtered.size} 题）"
            }
        }
        val fileBase = titleOverride.ifBlank {
            if (selectedPractice != null) {
                "$practiceLabel-$selectedChapterName-$selectedTypeName"
            } else {
                "融智云考题库-全部"
            }
        }
        return render(groups, title, fileBase)
    }

    fun render(groups: List<PdfQuestionGroup>, title: String, fileBase: String): PdfExportResult {
        val nonEmpty = groups.filter { it.questions.isNotEmpty() }
        val total = nonEmpty.sumOf { it.questions.size }
        if (total <= 0) return PdfExportResult.Failure("所选范围内没有题目")

        val browser = findBrowser()
            ?: return PdfExportResult.Failure("未找到 Microsoft Edge 或 Chrome，无法生成 PDF（Windows 10/11 默认自带 Edge）")

        val html = buildPrintHtml(nonEmpty, title)
        val token = registerPage(html)
        var tempDir: File? = null
        try {
            tempDir = Files.createTempDirectory("cctr-pdf-").toFile()
            val outFile = File(tempDir, "out.pdf")
            val profileDir = File(tempDir, "profile")
            val logFile = File(tempDir, "browser.log")
            val pageUrl = "http://127.0.0.1:${WebServer.port}/api/pdf/page?token=$token"
            val args = listOf(
                browser.absolutePath,
                "--headless=new",
                "--no-sandbox",
                "--disable-gpu",
                "--disable-extensions",
                "--no-first-run",
                "--no-default-browser-check",
                "--disable-background-networking",
                "--disable-component-update",
                "--disable-sync",
                "--disable-default-apps",
                "--metrics-recording-only",
                "--mute-audio",
                "--hide-scrollbars",
                "--no-pdf-header-footer",
                "--user-data-dir=${profileDir.absolutePath}",
                "--print-to-pdf=${outFile.absolutePath}",
                pageUrl,
            )
            val process = ProcessBuilder(args)
                .redirectErrorStream(true)
                .redirectOutput(logFile)
                .start()
            val timeoutMs = (20_000L + total * 100L).coerceAtMost(180_000L)
            val bytes = waitForPdf(outFile, timeoutMs)
            if (bytes == null) {
                runCatching { process.destroyForcibly() }
                val browserLog = runCatching {
                    logFile.takeIf { it.isFile }?.readText(StandardCharsets.UTF_8)?.take(1200).orEmpty()
                }.getOrDefault("")
                log.warn("pdf render failed: total=$total browser=${browser.name} log=$browserLog")
                return PdfExportResult.Failure("PDF 生成失败，请重试；如果多次失败请确认系统自带 Edge 可以正常打开")
            }
            val fileName = safeFileName(fileBase) + ".pdf"
            log.info("pdf rendered: total=$total bytes=${bytes.size} file=$fileName")
            return PdfExportResult.Success(bytes, fileName)
        } catch (t: Throwable) {
            log.warn("pdf export error: ${t.message}")
            return PdfExportResult.Failure(t.message?.take(160)?.ifBlank { "PDF 生成失败，请稍后重试" } ?: "PDF 生成失败，请稍后重试")
        } finally {
            releasePage(token)
            tempDir?.let { cleanupLater(it) }
        }
    }

    private fun waitForPdf(file: File, timeoutMs: Long): ByteArray? {
        val deadline = System.currentTimeMillis() + timeoutMs
        var lastSize = -1L
        var stable = 0
        while (System.currentTimeMillis() < deadline) {
            if (file.isFile) {
                val len = file.length()
                if (len > 1024 && len == lastSize) {
                    stable++
                    if (stable >= 2) {
                        val bytes = runCatching { file.readBytes() }.getOrNull()
                        if (bytes != null && bytes.size == len.toInt() && bytes.size > 1024 &&
                            bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
                            bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte()
                        ) return bytes
                    }
                } else {
                    stable = 0
                }
                lastSize = len
            }
            runCatching { Thread.sleep(120) }
        }
        return null
    }

    private fun cleanupLater(dir: File) {
        if (runCatching { dir.deleteRecursively() }.getOrDefault(false)) return
        Thread {
            repeat(24) {
                runCatching { Thread.sleep(250) }
                if (!dir.exists() || runCatching { dir.deleteRecursively() }.getOrDefault(false)) return@Thread
            }
        }.apply {
            isDaemon = true
            name = "cctr-pdf-cleanup"
            start()
        }
    }

    private fun findBrowser(): File? {
        val env = System.getenv()
        val programFiles = env["ProgramFiles"] ?: "C:\\Program Files"
        val programFilesX86 = env["ProgramFiles(x86)"] ?: "C:\\Program Files (x86)"
        val localAppData = env["LOCALAPPDATA"].orEmpty()
        val candidates = buildList {
            env["CCTR_EDGE_PATH"]?.takeIf { it.isNotBlank() }?.let { add(it) }
            add("$programFilesX86\\Microsoft\\Edge\\Application\\msedge.exe")
            add("$programFiles\\Microsoft\\Edge\\Application\\msedge.exe")
            if (localAppData.isNotBlank()) add("$localAppData\\Microsoft\\Edge\\Application\\msedge.exe")
            add("$programFiles\\Google\\Chrome\\Application\\chrome.exe")
            add("$programFilesX86\\Google\\Chrome\\Application\\chrome.exe")
            if (localAppData.isNotBlank()) add("$localAppData\\Google\\Chrome\\Application\\chrome.exe")
        }
        return candidates.map(::File).firstOrNull { it.isFile }
    }

    private fun buildPrintHtml(groups: List<PdfQuestionGroup>, title: String): String {
        val total = groups.sumOf { it.questions.size }
        val generated = LocalDateTime.now().format(timeFmt)
        val sb = StringBuilder(1024 * 64)
        sb.append("<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">")
        sb.append("<base href=\"http://127.0.0.1:${WebServer.port}/\">")
        sb.append("<title>").append(escHtml(title)).append("</title><style>")
        sb.append(PRINT_CSS)
        sb.append("</style></head><body>")
        sb.append("<header class=\"doc-head\"><div class=\"doc-brand\">融智云考题库导出</div>")
        sb.append("<h1>").append(escHtml(title)).append("</h1>")
        sb.append("<div class=\"doc-meta\">共 ").append(total).append(" 题 · 生成时间 ").append(escHtml(generated))
            .append(" · 仅供个人学习复习使用</div></header>")

        var no = 0
        for (group in groups) {
            val hideGroupHead = groups.size == 1 && group.practiceName == title &&
                group.chapterName.isBlank() && group.typeName.isBlank()
            sb.append("<section class=\"group\">")
            if (!hideGroupHead) {
                sb.append("<div class=\"group-head\"><h2>")
                    .append(escHtml(group.practiceName.ifBlank { "练习" })).append("</h2><div class=\"group-sub\">")
                val parts = listOf(group.chapterName, group.typeName, "${group.questions.size} 题").filter { it.isNotBlank() }
                sb.append(escHtml(parts.joinToString(" · "))).append("</div></div>")
            }
            for (q in group.questions) {
                no++
                sb.append(questionHtml(q, no))
            }
            sb.append("</section>")
        }
        sb.append("</body></html>")
        return sb.toString()
    }

    private fun questionHtml(q: JsonObject, no: Int): String {
        val type = q.str("type").ifBlank { "题目" }
        val score = q.str("score").trim().removeSuffix(".0")
        val subject = sanitizeRich(q.str("subject"))
        val options = (q["options"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
        val correct = (q["correct"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }
            ?.toSet()
            ?: emptySet()
        val rawSize = subject.length +
            options.sumOf { it.str("html").length } +
            q.str("answerHtml").length +
            q.str("analysis").length +
            q.str("scoreStandard").length
        val keepTogether = rawSize < 3500 && !subject.contains("<table", ignoreCase = true)

        val sb = StringBuilder()
        sb.append("<article class=\"q ").append(if (keepTogether) "keep" else "long")
            .append("\"><div class=\"q-head\"><span class=\"q-no\">").append(no).append(".</span>")
        sb.append("<span class=\"q-type\">").append(escHtml(type)).append("</span>")
        if (score.isNotBlank()) sb.append("<span class=\"q-score\">").append(escHtml(score)).append(" 分</span>")
        sb.append("</div>")
        sb.append("<div class=\"rich subject\">").append(subject).append("</div>")

        if (options.isNotEmpty()) {
            sb.append("<div class=\"opts\">")
            options.forEachIndexed { idx, opt ->
                val letter = if (idx < 26) ('A' + idx).toString() else (idx + 1).toString()
                val isRight = idx in correct
                val optHtml = sanitizeRich(opt.str("html"))
                sb.append("<div class=\"opt").append(if (isRight) " correct" else "").append("\">")
                sb.append("<span class=\"opt-letter\">").append(letter).append(".</span>")
                sb.append("<div class=\"rich opt-body\">").append(optHtml).append("</div>")
                if (isRight) sb.append("<span class=\"opt-mark\">✓</span>")
                sb.append("</div>")
            }
            sb.append("</div>")
        }

        if (correct.isNotEmpty() && options.isNotEmpty()) {
            val letters = correct.sorted().map { idx ->
                if (idx < 26) ('A' + idx).toString() else (idx + 1).toString()
            }.joinToString("、")
            sb.append("<div class=\"answer-line\"><b>正确答案：</b>").append(escHtml(letters)).append("</div>")
        } else {
            sb.append("<div class=\"answer-block\"><div class=\"answer-label\">参考答案</div>")
            sb.append(referenceAnswerHtml(q))
            sb.append("</div>")
        }

        val analysis = sanitizeRich(q.str("analysis"))
        if (analysis.isNotBlank()) {
            sb.append("<div class=\"answer-block analysis\"><div class=\"answer-label\">题目解析</div><div class=\"rich\">")
                .append(analysis).append("</div></div>")
        }
        val standard = sanitizeRich(q.str("scoreStandard"))
        if (standard.isNotBlank()) {
            sb.append("<div class=\"answer-block analysis\"><div class=\"answer-label\">评分标准</div><div class=\"rich\">")
                .append(standard).append("</div></div>")
        }
        sb.append("</article>")
        return sb.toString()
    }

    private fun referenceAnswerHtml(q: JsonObject): String {
        val skipped = (q["answerIsSkipped"] as? JsonPrimitive)?.booleanOrNull == true
        val answerHtml = sanitizeRich(q.str("answerHtml"))
        val answer = q.str("answer").trim()
        val answerText = q.str("answerText").trim()
        return when {
            skipped -> "<span class=\"muted\">略（原题库未提供详细答案）</span>"
            answerHtml.isNotBlank() -> "<div class=\"rich\">$answerHtml</div>"
            answer.isNotBlank() && answer != "略" -> "<div class=\"rich\">${escHtml(answer).replace("\n", "<br>")}</div>"
            answerText.isNotBlank() && answerText != "略" -> "<div class=\"rich\">${escHtml(answerText).replace("\n", "<br>")}</div>"
            answer == "略" || answerText == "略" -> "<span class=\"muted\">略（原题库未提供详细答案）</span>"
            else -> "<span class=\"muted\">（原题库未提供参考答案）</span>"
        }
    }

    private fun sanitizeRich(html: String?): String {
        if (html.isNullOrBlank()) return ""
        var s = scriptBlockRegex.replace(html, "")
        s = dangerousTagRegex.replace(s, "")
        s = eventAttrRegex.replace(s, "")
        s = jsUrlRegex.replace(s) { m -> "${m.groupValues[1]}=\"#\"" }
        return s
    }

    private fun escHtml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    private fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun safeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("""[\\/:*?"<>|\r\n\t]"""), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
            .take(90)
        return cleaned.ifBlank { "融智云考题库" }
    }

    private val PRINT_CSS = """
        @page { size: A4; margin: 14mm 12mm 15mm 12mm; }
        * { box-sizing: border-box; }
        html, body { margin: 0; padding: 0; }
        body {
            font-family: "Microsoft YaHei", "Microsoft YaHei UI", "PingFang SC", "Noto Sans CJK SC", "SimSun", Arial, sans-serif;
            font-size: 10.5pt;
            line-height: 1.6;
            color: #111827;
            -webkit-print-color-adjust: exact;
            print-color-adjust: exact;
        }
        .doc-head {
            border-bottom: 2px solid #0f766e;
            padding-bottom: 10px;
            margin-bottom: 16px;
        }
        .doc-brand { font-size: 9pt; color: #0f766e; font-weight: 700; letter-spacing: .5px; }
        .doc-head h1 { margin: 4px 0 4px; font-size: 18pt; line-height: 1.35; color: #0f172a; }
        .doc-meta { font-size: 8.5pt; color: #6b7280; }
        .group { margin-top: 16px; }
        .group-head {
            border-left: 4px solid #0f766e;
            padding: 2px 0 2px 10px;
            margin: 0 0 10px;
            break-after: avoid;
            page-break-after: avoid;
        }
        .group-head h2 { margin: 0; font-size: 13pt; color: #0f172a; }
        .group-sub { font-size: 8.5pt; color: #6b7280; margin-top: 2px; }
        .q {
            border: 1px solid #d7e2df;
            border-radius: 8px;
            padding: 11px 13px 10px;
            margin: 0 0 10px;
            break-inside: auto;
            page-break-inside: auto;
            background: #ffffff;
        }
        .q.keep { break-inside: avoid; page-break-inside: avoid; }
        .q-head { display: flex; align-items: center; gap: 7px; margin-bottom: 5px; font-size: 8.5pt; color: #4b5563; break-after: avoid; page-break-after: avoid; }
        .q-no { font-weight: 700; color: #0f766e; font-size: 10pt; }
        .q-type { background: #e6f4f1; color: #0f5f58; border-radius: 999px; padding: 1px 8px; font-weight: 600; }
        .q-score { color: #6b7280; }
        .rich, .rich * {
            font-family: "Microsoft YaHei", "Microsoft YaHei UI", "PingFang SC", "Noto Sans CJK SC", "SimSun", Arial, sans-serif !important;
            font-size: 10.5pt !important;
            line-height: 1.62 !important;
            color: #111827 !important;
        }
        .rich p { margin: 0 0 4px !important; padding: 0 !important; }
        .rich p:last-child { margin-bottom: 0 !important; }
        .rich img { max-width: 100% !important; height: auto !important; vertical-align: middle; }
        .rich table { border-collapse: collapse !important; width: 100% !important; margin: 6px 0 !important; table-layout: auto !important; }
        .rich td, .rich th { border: 1px solid #9ca3af !important; padding: 4px 6px !important; vertical-align: middle !important; }
        .rich ul, .rich ol { margin: 4px 0 4px 18px !important; padding: 0 !important; }
        .rich a { color: #0f5f58 !important; text-decoration: none !important; }
        .subject { margin-bottom: 7px; }
        .opts { display: flex; flex-direction: column; gap: 4px; margin: 2px 0 7px; }
        .opt { display: flex; align-items: flex-start; gap: 6px; padding: 4px 8px; border-radius: 6px; border: 1px solid transparent; }
        .opt-letter { font-weight: 700; color: #374151; flex-shrink: 0; min-width: 18px; }
        .opt-body { flex: 1; min-width: 0; }
        .opt-mark { color: #b91c1c; font-weight: 700; flex-shrink: 0; }
        .opt.correct { background: #fef2f2; border-color: #fecaca; }
        .opt.correct .rich, .opt.correct .rich * { color: #b91c1c !important; font-weight: 600 !important; }
        .answer-line {
            font-size: 9.5pt;
            color: #0f5f58;
            background: #f0fdfa;
            border: 1px solid #c7ebe5;
            border-radius: 6px;
            padding: 5px 9px;
            margin-top: 6px;
        }
        .answer-line b { color: #0f5f58; }
        .answer-block {
            margin-top: 7px;
            padding: 7px 9px;
            border-radius: 6px;
            background: #f8fafc;
            border: 1px solid #e2e8f0;
            break-inside: auto;
        }
        .answer-label { font-size: 8.5pt; font-weight: 700; color: #475569; margin-bottom: 3px; letter-spacing: .3px; }
        .answer-block.analysis { background: #fafaf9; }
        .muted { color: #6b7280; }
    """.trimIndent()
}
