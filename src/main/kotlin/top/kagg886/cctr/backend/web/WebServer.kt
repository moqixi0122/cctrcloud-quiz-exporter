package top.kagg886.cctr.backend.web

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.sun.net.httpserver.HttpsConfigurator
import com.sun.net.httpserver.HttpsServer
import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.awt.Desktop
import java.io.File
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext

/**
 * 内嵌本地 Web 服务：
 * - 电脑本机固定使用 http://127.0.0.1:8765/（仅回环，无需证书提示）
 * - 局域网（手机）固定使用 8765 端口并强制 HTTPS（自签名证书，传输加密）：https://<电脑局域网IP>:8765/
 * 端口不再顺延：8765 被其他程序占用时启动失败并提示，保证访问地址的端口始终固定。
 */
object WebServer {
    const val DEFAULT_PORT = 8765
    const val APP_ID = "cctr-quiz"
    private const val LOCK_PORT = 18765
    private const val TLS_RESOURCE = "tls/server.p12"
    private const val TLS_PASSWORD = "cctr-quiz-tls"
    private val log = KtorSimpleLogger("WebServer")

    @Volatile
    var port: Int = DEFAULT_PORT
        private set

    private var server: HttpServer? = null
    private var lockSocket: java.net.ServerSocket? = null
    private val portFile: File get() = WebQuizStore.webRoot.resolve("server.port")

    /** 当前局域网 IP -> HTTPS 服务；网络切换（Wi‑Fi / 手机热点）时由看门狗自动调整监听 */
    private val httpsServers = ConcurrentHashMap<String, HttpsServer>()

    private val webExecutor = Executors.newFixedThreadPool(10) { r ->
        Thread(r, "cctr-web").apply { isDaemon = true }
    }

    private val lanWatcher = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "cctr-lan-watch").apply { isDaemon = true }
    }

    private val tlsContext: SSLContext by lazy { buildTlsContext() }

    val isRunning: Boolean get() = server != null

    val url: String get() = "http://127.0.0.1:$port/"

    /** 默认对局域网开放（HTTPS），手机连同一 Wi‑Fi 后可访问；设置环境变量 CCTR_LAN=0 可关闭 */
    val lanEnabled: Boolean get() = System.getenv("CCTR_LAN") != "0"

    /**
     * 本机可被手机 / 其他设备访问的局域网地址（https://<内网IP>:8765/）。
     * 过滤回环、未启用、常见虚拟网卡与 169.254 等非内网地址，优先 Windows 移动热点地址与 192.168.x.x。
     */
    fun lanUrls(): List<String> {
        if (!lanEnabled) return emptyList()
        return lanAddresses().map { "https://$it:$port/" }
    }

    private fun lanAddresses(): List<String> {
        val found = LinkedHashSet<String>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList() ?: emptyList()
            for (nif in interfaces) {
                if (!nif.isUp || nif.isLoopback || nif.isPointToPoint) continue
                val name = (nif.displayName ?: nif.name ?: "").lowercase()
                if (VIRTUAL_NIC_KEYWORDS.any { name.contains(it) }) continue
                // Windows 移动热点用的 "Microsoft Wi‑Fi Direct Virtual Adapter" 显示为「本地连接* N」，不属于要过滤的第三方虚拟网卡
                val isWindowsHostedNic = name.startsWith("本地连接*") || name.startsWith("local area connection*")
                if (nif.isVirtual && !isWindowsHostedNic) continue
                for (addr in nif.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        found += addr.hostAddress
                    }
                }
            }
        }.onFailure { log.warn("enumerate lan addresses failed", it) }
        return found.sortedBy { host ->
            when {
                host.startsWith("192.168.137.") -> 0 // Windows 移动热点固定网段，地址固定为 192.168.137.1
                host.startsWith("192.168.") -> 1
                host.startsWith("10.") -> 2
                else -> 3
            }
        }
    }

    private val VIRTUAL_NIC_KEYWORDS = listOf(
        "vmware", "virtualbox", "vethernet", "hyper-v", "wsl", "docker", "loopback", "tap-", "openvpn",
        "zerotier", "tailscale", "wireguard", "radmin", "hamachi", "bluetooth", "clash", "mihomo", "sing-box"
    )

    fun start() {
        if (server != null) return
        // 固定端口 8765：不再顺延，保证本机与手机访问地址的端口始终一致；被其他程序占用时启动失败并提示
        try {
            val s = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), DEFAULT_PORT), 0)
            s.createContext("/") { exchange -> handle(exchange) }
            // PDF 导出时有一个线程等待无界面浏览器，浏览器又会回连本服务加载打印页和图片，
            // 因此线程数需要留出余量，避免并发导出时互相占满。
            s.executor = webExecutor
            s.start()
            server = s
            port = DEFAULT_PORT
            runCatching { portFile.writeText(port.toString()) }
            log.info("web quiz server started: $url (bind=127.0.0.1, fixed port=$port)")
            if (lanEnabled) {
                refreshHttpsServers()
                if (lanUrls().isEmpty()) log.info("no LAN address found yet, keep watching for phone url")
                lanUrls().forEach { log.info("phone url (https, same Wi-Fi): $it") }
                // 网络切换（Wi‑Fi 与手机热点互换、移动热点开启/关闭）时 IP 会变：每 4 秒核对并自动重绑 HTTPS
                lanWatcher.scheduleWithFixedDelay({ runCatching { refreshHttpsServers() }.onFailure { log.warn("refresh https servers failed", it) } }, 4, 4, TimeUnit.SECONDS)
            }
        } catch (e: Throwable) {
            log.warn("web quiz server start failed on fixed port $DEFAULT_PORT (occupied?)", e)
        }
    }

    private fun buildTlsContext(): SSLContext {
        val ks = KeyStore.getInstance("PKCS12")
        val stream = javaClass.classLoader.getResourceAsStream(TLS_RESOURCE)
            ?: error("TLS keystore $TLS_RESOURCE not found in resources")
        stream.use { ks.load(it, TLS_PASSWORD.toCharArray()) }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        kmf.init(ks, TLS_PASSWORD.toCharArray())
        return SSLContext.getInstance("TLS").apply { init(kmf.keyManagers, null, null) }
    }

    /**
     * 为当前每个局域网 IP 绑定 8765 的 HTTPS 监听（只接受 TLS，局域网内明文 HTTP 无法访问）；
     * 已消失的 IP 自动关闭监听，新出现的 IP 自动补上。多 IP、多服务共用同一个线程池与 HTTPS 证书配置。
     */
    @Synchronized
    private fun refreshHttpsServers() {
        if (server == null || !lanEnabled) return
        val want = lanAddresses().toSet()
        for (ip in httpsServers.keys.filter { it !in want }) {
            httpsServers.remove(ip)?.let { old ->
                runCatching { old.stop(0) }
                log.info("https (lan) server stopped: $ip:$port")
            }
        }
        for (ip in want - httpsServers.keys) {
            try {
                val hs = HttpsServer.create(InetSocketAddress(InetAddress.getByName(ip), port), 0)
                hs.httpsConfigurator = HttpsConfigurator(tlsContext)
                hs.createContext("/") { exchange -> handle(exchange) }
                hs.executor = webExecutor
                hs.start()
                httpsServers[ip] = hs
                log.info("https (lan) server started: https://$ip:$port/")
            } catch (e: Throwable) {
                log.warn("start https server on $ip failed", e)
            }
        }
    }

    /**
     * 单实例锁：用固定回环端口做互斥（不依赖可能被占用的业务端口）。
     * @return true 表示当前进程是唯一实例；false 表示已有实例在运行
     */
    fun acquireSingleInstanceLock(): Boolean {
        if (lockSocket != null) return true
        return try {
            lockSocket = ServerSocket().apply {
                reuseAddress = false
                bind(InetSocketAddress(InetAddress.getLoopbackAddress(), LOCK_PORT), 1)
            }
            true
        } catch (e: Throwable) {
            lockSocket = null
            false
        }
    }

    /** 已有实例在运行时，读取它写下的实际端口并确认存活，返回其网址 */
    fun runningInstanceUrl(): String? {
        val candidates = buildList {
            runCatching { portFile.readText().trim().toInt() }.getOrNull()?.let { add(it) }
            add(DEFAULT_PORT)
        }.distinct()
        for (p in candidates) {
            val found = runCatching {
                val conn = (java.net.URL("http://127.0.0.1:$p/api/health").openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 200
                    readTimeout = 400
                    requestMethod = "GET"
                }
                try {
                    if (conn.responseCode == 200) {
                        conn.inputStream.use { it.readNBytes(4096).toString(StandardCharsets.UTF_8) }
                    } else {
                        null
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
            if (found != null && found.contains("\"app\":\"$APP_ID\"")) {
                return "http://127.0.0.1:$p/"
            }
        }
        return null
    }

    fun openInBrowser(target: String = url) {
        runCatching {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI(target))
            } else {
                // 兜底：Windows 下直接调用 rundll32 打开默认浏览器
                ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", target).start()
            }
        }.onFailure { log.warn("open browser failed", it) }
    }

    private fun handle(ex: HttpExchange) {
        try {
            val method = ex.requestMethod ?: "GET"
            val path = ex.requestURI.path.ifEmpty { "/" }

            // 网页端 PDF 导出（返回 application/pdf；失败时返回 JSON）
            if (path == "/api/quiz/pdf" || path == "/api/cctr/export/pdf") {
                if (method != "POST") {
                    respond(ex, 405, "text/plain; charset=utf-8", "Method Not Allowed".toByteArray())
                    return
                }
                val body = ex.requestBody.use { it.readNBytes(2 * 1024 * 1024).toString(StandardCharsets.UTF_8) }
                val result = if (path == "/api/quiz/pdf") WebPdfExporter.exportLocalBank(body) else WebImportApi.exportPdf(body)
                respondPdf(ex, result)
                return
            }

            // 网页端内置导入题库接口（POST JSON）
            if (path == "/api/cctr/login" || path == "/api/cctr/export" || path == "/api/cctr/logout") {
                if (method != "POST") {
                    respond(ex, 405, "text/plain; charset=utf-8", "Method Not Allowed".toByteArray())
                    return
                }
                val body = ex.requestBody.use { it.readNBytes(2 * 1024 * 1024).toString(StandardCharsets.UTF_8) }
                val result = when (path) {
                    "/api/cctr/login" -> WebImportApi.login(body)
                    "/api/cctr/export" -> WebImportApi.export(body)
                    else -> WebImportApi.logout()
                }
                respond(ex, 200, "application/json; charset=utf-8", result.toByteArray(StandardCharsets.UTF_8), noCache = true)
                return
            }

            if (method != "GET" && method != "HEAD") {
                respond(ex, 405, "text/plain; charset=utf-8", "Method Not Allowed".toByteArray())
                return
            }
            when (path) {
                "/api/quiz", "/api/quiz/" -> respond(
                    ex, 200, "application/json; charset=utf-8",
                    WebQuizStore.loadForWeb().toByteArray(StandardCharsets.UTF_8), noCache = true
                )

                "/api/status" -> respond(
                    ex, 200, "application/json; charset=utf-8",
                    WebQuizStore.statusJson().toByteArray(StandardCharsets.UTF_8), noCache = true
                )

                "/api/cctr/captcha" -> {
                    val bytes = WebImportApi.captcha()
                    if (bytes == null) {
                        respond(ex, 502, "text/plain; charset=utf-8", "验证码获取失败，请稍后重试".toByteArray(StandardCharsets.UTF_8), noCache = true)
                    } else {
                        respond(ex, 200, "image/png", bytes, noCache = true)
                    }
                }

                "/api/cctr/session" -> respond(
                    ex, 200, "application/json; charset=utf-8",
                    WebImportApi.session().toByteArray(StandardCharsets.UTF_8), noCache = true
                )

                "/api/pdf/page" -> {
                    val token = queryParam(ex.requestURI.rawQuery, "token").orEmpty()
                    val html = WebPdfExporter.pageHtml(token)
                    if (html == null) {
                        respond(ex, 404, "text/plain; charset=utf-8", "Not Found".toByteArray(), noCache = true)
                    } else {
                        respond(ex, 200, "text/html; charset=utf-8", html.toByteArray(StandardCharsets.UTF_8), noCache = true)
                    }
                }

                "/favicon.ico" -> {
                    ex.sendResponseHeaders(204, -1)
                }

                "/api/health" -> {
                    val json = buildJsonObject {
                        put("ok", true)
                        put("port", port)
                        put("app", APP_ID)
                        put("lan", lanEnabled)
                        putJsonArray("lanUrls") { lanUrls().forEach { add(it) } }
                    }.toString()
                    respond(ex, 200, "application/json; charset=utf-8", json.toByteArray(StandardCharsets.UTF_8), noCache = true)
                }

                else -> serveStatic(ex, path)
            }
        } catch (e: Throwable) {
            log.warn("handle ${ex.requestURI} failed", e)
            runCatching {
                respond(ex, 500, "text/plain; charset=utf-8", "Internal Server Error".toByteArray())
            }
        } finally {
            runCatching { ex.close() }
        }
    }

    private fun serveStatic(ex: HttpExchange, rawPath: String) {
        val rel = rawPath.removePrefix("/").ifEmpty { "index.html" }
        if (rel.contains("..") || rel.contains("\\")) {
            respond(ex, 404, "text/plain; charset=utf-8", "Not Found".toByteArray())
            return
        }
        // 导出时下载的题目图片优先从用户目录读取
        if (rel.startsWith("assets/img/")) {
            val name = rel.removePrefix("assets/img/")
            if (!name.contains('/')) {
                val userFile = File(WebQuizStore.assetsDir, name)
                if (userFile.isFile) {
                    respond(ex, 200, mimeOf(name), userFile.readBytes(), cacheSeconds = 86400)
                    return
                }
            }
        }
        val bytes = javaClass.classLoader.getResourceAsStream("web/$rel")?.use { it.readBytes() }
        if (bytes == null) {
            respond(ex, 404, "text/plain; charset=utf-8", "Not Found".toByteArray())
            return
        }
        val noCache = rel.endsWith(".html") || rel.endsWith(".js") || rel.endsWith(".css") || rel == "index.html"
        respond(ex, 200, mimeOf(rel), bytes, noCache = noCache, cacheSeconds = if (noCache) 0 else 86400)
    }

    private fun respondPdf(ex: HttpExchange, result: PdfExportResult) {
        when (result) {
            is PdfExportResult.Success -> {
                val encoded = URLEncoder.encode(result.fileName, StandardCharsets.UTF_8.name()).replace("+", "%20")
                ex.responseHeaders.add(
                    "Content-Disposition",
                    "attachment; filename=\"cctr-quiz.pdf\"; filename*=UTF-8''$encoded"
                )
                respond(ex, 200, "application/pdf", result.bytes, noCache = true)
            }
            is PdfExportResult.Failure -> {
                val body = buildJsonObject {
                    put("ok", false)
                    put("error", result.error)
                    if (result.needLogin) put("needLogin", true)
                }.toString()
                respond(
                    ex,
                    if (result.needLogin) 401 else 400,
                    "application/json; charset=utf-8",
                    body.toByteArray(StandardCharsets.UTF_8),
                    noCache = true
                )
            }
        }
    }

    private fun queryParam(rawQuery: String?, name: String): String? {
        if (rawQuery.isNullOrBlank()) return null
        for (part in rawQuery.split("&")) {
            val kv = part.split("=", limit = 2)
            val key = runCatching { URLDecoder.decode(kv[0], StandardCharsets.UTF_8.name()) }.getOrDefault(kv[0])
            if (key == name) {
                val value = if (kv.size > 1) kv[1] else ""
                return runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)
            }
        }
        return null
    }

    private fun respond(
        ex: HttpExchange,
        code: Int,
        mime: String,
        bytes: ByteArray,
        noCache: Boolean = false,
        cacheSeconds: Int = 0,
    ) {
        ex.responseHeaders.apply {
            add("Content-Type", mime)
            when {
                noCache -> add("Cache-Control", "no-store, no-cache, must-revalidate")
                cacheSeconds > 0 -> add("Cache-Control", "public, max-age=$cacheSeconds")
                else -> add("Cache-Control", "no-cache")
            }
            add("X-Content-Type-Options", "nosniff")
        }
        if (ex.requestMethod == "HEAD") {
            ex.sendResponseHeaders(code, -1)
            return
        }
        ex.sendResponseHeaders(code, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }

    private fun mimeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "text/html; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "js", "mjs" -> "application/javascript; charset=utf-8"
        "json" -> "application/json; charset=utf-8"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "svg" -> "image/svg+xml"
        "ico" -> "image/x-icon"
        "woff2" -> "font/woff2"
        "woff" -> "font/woff"
        "txt" -> "text/plain; charset=utf-8"
        else -> "application/octet-stream"
    }
}
