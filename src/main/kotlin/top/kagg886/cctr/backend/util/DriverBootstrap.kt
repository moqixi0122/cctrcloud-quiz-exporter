package top.kagg886.cctr.backend.util

import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.kagg886.cctr.desktop.util.EdgeConfig
import top.kagg886.cctr.desktop.util.checkEdgeDriverExists
import top.kagg886.cctr.desktop.util.edge_config
import top.kagg886.cctr.desktop.util.getEdgeDriverFile
import top.kagg886.cctr.desktop.util.msedgedriverName
import top.kagg886.cctr.driver.WebDriverDispatcher
import java.io.File

private val log = KtorSimpleLogger("DriverBootstrap")

/**
 * 按需初始化无头 Edge WebDriver。
 * 只有 PDF / IMG 导出需要截图时才调用；「导入网页题库」不需要任何浏览器驱动。
 * 返回 null 表示已就绪，否则返回给用户看的失败原因。
 */
suspend fun ensureWebDriver(): String? {
    if (WebDriverDispatcher.inited) return null
    val config = edge_config.get { EdgeConfig(version, binary, pool) }
    if (!checkEdgeDriverExists(config.version)) {
        return "未找到 Edge WebDriver（当前配置版本 ${config.version}）。" +
            "网页题库导出无需驱动；如需导出 PDF/图片，请到首页菜单「Edge 驱动设置」下载配置驱动"
    }
    return try {
        withContext(Dispatchers.IO) {
            WebDriverDispatcher.init {
                driverFile = getEdgeDriverFile(config.version).resolve(msedgedriverName)
                driverPoolSize = config.pool
                executableFile = File(config.binary)
            }
        }
        log.info("edge webdriver init success")
        null
    } catch (e: Throwable) {
        log.warn("edge webdriver init failed", e)
        "Edge WebDriver 初始化失败：${e.message ?: e::class.java.simpleName}。" +
            "网页题库导出无需驱动；如需导出 PDF/图片，请到首页菜单「Edge 驱动设置」重新配置"
    }
}
