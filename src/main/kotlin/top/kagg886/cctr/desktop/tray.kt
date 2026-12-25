package top.kagg886.cctr.desktop

import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.coroutines.channels.Channel
import java.awt.Color
import java.awt.Font
import java.awt.GraphicsEnvironment
import java.awt.Image
import java.awt.MouseInfo
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.datatransfer.StringSelection
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import javax.swing.JMenuItem
import javax.swing.JPopupMenu
import javax.swing.JWindow
import javax.swing.SwingUtilities
import javax.swing.UIManager
import javax.swing.event.PopupMenuEvent
import javax.swing.event.PopupMenuListener
import top.kagg886.cctr.backend.web.WebServer
import kotlin.system.exitProcess

/** 后台任务（自动导出题库等）的通知队列，由托盘气泡消费 */
val trayChannel = Channel<String>(Channel.UNLIMITED)

/**
 * 无窗口运行：程序常驻系统托盘，所有操作（导入题库 / 刷题 / 导出）都在浏览器网页里完成。
 * 托盘菜单：打开刷题网页 / 退出程序；双击托盘图标也会打开刷题网页。
 * 菜单使用 Swing 弹出菜单而不是 AWT PopupMenu：AWT 托盘菜单在中文 Windows 下会把汉字渲染成方块。
 */
object TrayApp {
    private val log = KtorSimpleLogger("TrayApp")

    @Volatile
    private var trayIcon: TrayIcon? = null

    /** 弹出菜单需要一个可见的宿主窗口做定位锚点，用 1x1 的隐藏 JWindow 承担 */
    @Volatile
    private var menuHost: JWindow? = null

    val hasTray: Boolean get() = trayIcon != null

    fun install(onOpenWeb: () -> Unit) {
        if (!SystemTray.isSupported()) {
            log.warn("system tray not supported, running headless")
            return
        }
        runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
        val phoneUrl = WebServer.lanUrls().firstOrNull()
        val tooltip = if (phoneUrl != null) "融智云考题库导出 · 双击打开网页（手机访问：$phoneUrl）" else "融智云考题库导出 · 双击打开网页"
        val icon = TrayIcon(loadIcon(), tooltip).apply {
            isImageAutoSize = true
            addActionListener { runCatching { onOpenWeb() } }
        }
        icon.addMouseListener(object : MouseAdapter() {
            override fun mouseReleased(e: MouseEvent) {
                if (e.isPopupTrigger) showPopupMenu(onOpenWeb)
            }

            override fun mousePressed(e: MouseEvent) {
                if (e.isPopupTrigger) showPopupMenu(onOpenWeb)
            }
        })
        runCatching {
            SystemTray.getSystemTray().add(icon)
            trayIcon = icon
        }.onFailure { log.warn("add tray icon failed", it) }
        Runtime.getRuntime().addShutdownHook(Thread {
            runCatching { trayIcon?.let { SystemTray.getSystemTray().remove(it) } }
        })
    }

    fun notify(msg: String) {
        log.info("notify: $msg")
        val icon = trayIcon ?: return
        runCatching {
            icon.displayMessage("融智云考题库导出", msg, TrayIcon.MessageType.INFO)
        }.onFailure { log.warn("tray notify failed", it) }
    }

    fun exit() {
        log.info("exit by tray")
        runCatching { menuHost?.dispose() }
        runCatching { trayIcon?.let { SystemTray.getSystemTray().remove(it) } }
        exitProcess(0)
    }

    private fun copyPhoneUrl(url: String) {
        runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(url), null)
            log.info("phone url copied: $url")
            trayIcon?.displayMessage("融智云考题库导出", "已复制手机访问地址（HTTPS 加密）：$url\n手机连接同一 Wi-Fi 后打开，首次需信任自签名证书", TrayIcon.MessageType.INFO)
        }.onFailure { log.warn("copy phone url failed", it) }
    }

    private fun showPopupMenu(onOpenWeb: () -> Unit) {
        val loc = runCatching { MouseInfo.getPointerInfo()?.location }.getOrNull() ?: return
        SwingUtilities.invokeLater {
            runCatching {
                menuHost?.dispose()
                val font = uiFont()
                val popup = JPopupMenu().apply { this.font = font }
                popup.add(JMenuItem("打开刷题网页").apply {
                    this.font = font
                    addActionListener { runCatching { onOpenWeb() } }
                })
                val phone = WebServer.lanUrls().firstOrNull()
                if (phone != null) {
                    popup.add(JMenuItem("复制手机访问地址").apply {
                        this.font = font
                        addActionListener { copyPhoneUrl(phone) }
                    })
                }
                popup.addSeparator()
                popup.add(JMenuItem("退出程序").apply {
                    this.font = font
                    addActionListener { exit() }
                })
                val host = JWindow().apply {
                    isAlwaysOnTop = true
                    setBounds(loc.x, loc.y, 1, 1)
                }
                popup.addPopupMenuListener(object : PopupMenuListener {
                    override fun popupMenuWillBecomeVisible(e: PopupMenuEvent) = Unit
                    override fun popupMenuWillBecomeInvisible(e: PopupMenuEvent) {
                        runCatching { host.dispose() }
                    }

                    override fun popupMenuCanceled(e: PopupMenuEvent) {
                        runCatching { host.dispose() }
                    }
                })
                host.isVisible = true
                menuHost = host
                popup.show(host, 0, 0)
            }.onFailure { log.warn("show tray menu failed", it) }
        }
    }

    /** 显式指定带中文字形的字体，避免托盘菜单出现方块字 */
    private fun uiFont(): Font {
        val available = runCatching {
            GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet()
        }.getOrDefault(emptySet())
        val family = listOf("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "Noto Sans CJK SC", "SimSun")
            .firstOrNull { it in available } ?: Font.DIALOG
        return Font(family, Font.PLAIN, 12)
    }

    private fun loadIcon(): Image {
        val raw = runCatching {
            TrayApp::class.java.classLoader.getResourceAsStream("tray.png")?.use { ImageIO.read(it) }
        }.getOrNull()
        if (raw != null) return raw
        // 兜底：资源缺失时画一个纯色图标，保证托盘仍可操作
        return BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB).also { img ->
            val g = img.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.color = Color(0x0F, 0x76, 0x6E)
            g.fillRoundRect(0, 0, 16, 16, 6, 6)
            g.dispose()
        }
    }
}
