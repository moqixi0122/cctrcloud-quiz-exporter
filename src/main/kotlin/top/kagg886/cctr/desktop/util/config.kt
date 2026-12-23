package top.kagg886.cctr.desktop.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import top.kagg886.cctr.driver.execWithArgs
import java.io.File

@Serializable
data class EdgeConfig(
    var version: String,
    var binary: String,
    var pool: Int = 3
)

val edge_config = PreferenceManager.decodeFromFile<EdgeConfig>("edge") {
    EdgeConfig("1.0.0", findEdgeBinary())
}

private fun findEdgeBinary() = when (os) {
    Platform.WINDOWS -> listOf(
        "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe",
        "C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe"
    ).first { File(it).exists() }

    Platform.LINUX -> listOf(
        arrayOf("which", "microsoft-edge-stable"),
        arrayOf("which", "microsoft-edge-beta"),
        arrayOf("which", "microsoft-edge-dev"),
        arrayOf("which", "microsoft-edge")
    ).firstNotNullOfOrNull { runCatching { execWithArgs(it).trim() }.getOrNull() } ?: "unknown"
}

data class CCTRConfig(
    var schoolId:String,
    var userName:String,
    var password:String,
)

/**
 * 当前登录表单：只保存在内存中，供界面登录与本次提交任务使用。
 * 不写入磁盘、不跨会话保留，确保任何人打开程序看到的都是空白表单，也不会留下明文密码。
 */
class SessionLoginConfig {
    private val state = MutableStateFlow(CCTRConfig("", "", ""))

    suspend fun set(block: CCTRConfig.() -> Unit) {
        state.update { it.copy().apply(block) }
    }

    suspend fun value(): CCTRConfig = state.value

    @Composable
    fun collectAsState(): State<CCTRConfig> = state.collectAsState()
}

val cctr_last_modifier = SessionLoginConfig()

/** 旧版本会把账号、明文密码保存在 cctr_last_modifier.json，启动时清理掉。 */
fun cleanupLegacyCredentials() {
    runCatching {
        root_config_file.resolve("cctr_last_modifier.json").delete()
    }
}