package top.kagg886.cctr.desktop

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import io.ktor.util.logging.*
import kotlinx.coroutines.runBlocking
import moe.tlaster.precompose.navigation.NavHost
import moe.tlaster.precompose.navigation.Navigator
import top.kagg886.cctr.backend.task.TaskManager
import top.kagg886.cctr.backend.web.WebServer
import top.kagg886.cctr.desktop.component.Navigation
import top.kagg886.cctr.desktop.page.add.configureAddPage
import top.kagg886.cctr.desktop.page.home.HOME_ROUTE
import top.kagg886.cctr.desktop.page.home.configureHomePage
import top.kagg886.cctr.desktop.page.log.configureLogPage
import top.kagg886.cctr.desktop.page.welcome.configureWelcomePage
import top.kagg886.cctr.desktop.util.cleanupLegacyCredentials
import top.kagg886.cctr.desktop.util.root_file
import javax.swing.JOptionPane

val LocalNavigationShower = compositionLocalOf<MutableState<Boolean>> { error("LocalNavigationShower not provided") }
val LocalNavigation = compositionLocalOf<Navigator> { error("LocalNavigation not provided") }
val LocalSnackBar = compositionLocalOf<SnackbarHostState> { error("LocalSnackBar not provided") }

private var log = KtorSimpleLogger("log")

/**
 * 程序入口：不再弹出桌面窗口，以系统托盘程序方式常驻。
 * 启动内嵌网页服务并自动打开浏览器，登录 / 选题 / 导入题库 / 刷题全部在网页里完成。
 */
fun main() {
    System.setProperty("log.path", "$root_file/log")
    log.info("""
        Application prepare start
        
        java-info:
            version: ${System.getProperty("java.version")}
            vendor: ${System.getProperty("java.vendor")}(${System.getProperty("java.vendor.url")})
            home: ${System.getProperty("java.home")}
        user-info:
            root: ${System.getProperty("user.home")}
    """.trimIndent())

    cleanupLegacyCredentials()

    // 单实例：重复双击 exe 时不重复启动服务，直接打开已运行实例的刷题网页
    if (!WebServer.acquireSingleInstanceLock()) {
        val existing = WebServer.runningInstanceUrl()
        if (existing != null) {
            log.info("another instance is running: $existing")
            if (System.getenv("CCTR_NO_BROWSER") != "1") {
                WebServer.openInBrowser(existing)
            }
            return
        }
        log.warn("instance lock port is busy but no running instance responded, continue starting")
    }

    if ((root_file.canRead() && root_file.canWrite()).not()) {
        showError("请授予程序在${root_file.absolutePath}的读写权限！")
        return
    }

    TaskManager.start()
    WebServer.start()
    if (!WebServer.isRunning) {
        showError("本地刷题服务启动失败：端口 ${WebServer.DEFAULT_PORT}-${WebServer.DEFAULT_PORT + 19} 均被占用，请关闭占用端口的程序后重试。")
        return
    }
    log.info("web quiz url: ${WebServer.url}")
    WebServer.lanUrls().forEach { log.info("phone url (same Wi-Fi): $it") }

    if (System.getenv("CCTR_NO_BROWSER") != "1") {
        Thread {
            runCatching {
                Thread.sleep(600)
                WebServer.openInBrowser()
            }
        }.apply {
            isDaemon = true
            name = "open-quiz-browser"
            start()
        }
    }

    // 不创建任何桌面窗口：常驻系统托盘，所有信息都在前端网页展示
    TrayApp.install { WebServer.openInBrowser() }
    log.info("running in tray mode (tray=${TrayApp.hasTray}), url=${WebServer.url}")

    // 阻塞主线程保持进程常驻，同时把后台任务通知转成托盘气泡
    runBlocking {
        for (msg in trayChannel) {
            TrayApp.notify(msg)
        }
    }
    log.info("Application finished")
}

private fun showError(msg: String) {
    runCatching {
        JOptionPane.showMessageDialog(null, msg, "融智云考题库导出", JOptionPane.ERROR_MESSAGE)
    }.onFailure { log.warn("show error dialog failed: $msg", it) }
}

@Composable
fun App() {
    val isShowNavigation by LocalNavigationShower.current

    Row {
        Navigation()
        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = LocalSnackBar.current
                )
            }
        ) {
            NavHost(
                modifier = Modifier.fillMaxWidth().padding(it),
                navigator = LocalNavigation.current,
                initialRoute = HOME_ROUTE,
            ) {
                configureWelcomePage()
                configureHomePage()
                configureAddPage()
                configureLogPage()
            }
        }
    }
}
