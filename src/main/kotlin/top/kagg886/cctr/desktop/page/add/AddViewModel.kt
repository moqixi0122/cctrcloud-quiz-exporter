package top.kagg886.cctr.desktop.page.add

import io.ktor.util.logging.*
import kotlinx.coroutines.flow.MutableStateFlow
import top.kagg886.cctr.api.CCTRLoginSession
import top.kagg886.cctr.api.CCTRUser
import top.kagg886.cctr.api.CCTRUserBuilder
import top.kagg886.cctr.api.CCTRUserPool
import top.kagg886.cctr.api.modules.ChapterType
import top.kagg886.cctr.api.modules.Practice
import top.kagg886.cctr.api.modules.QuestionType
import top.kagg886.cctr.backend.dao.Tasks
import top.kagg886.cctr.desktop.LocalNavigation
import top.kagg886.cctr.desktop.util.BaseAction
import top.kagg886.cctr.desktop.util.BaseState
import top.kagg886.cctr.desktop.util.BaseViewModel
import top.kagg886.cctr.desktop.util.cctr_last_modifier


private val log = KtorSimpleLogger("AddViewModel")

class AddViewModel : BaseViewModel<AddViewModelState, AddViewModelAction>() {
    private var session: CCTRLoginSession? = null

    /** 验证码图片字节（PNG） */
    val captcha = MutableStateFlow<ByteArray?>(null)
    val captchaLoading = MutableStateFlow(false)

    override fun initState(): AddViewModelState = AddViewModelState.LoginToCCTR()

    private suspend fun refreshCaptcha() {
        captchaLoading.value = true
        runCatching {
            val s = session ?: CCTRUser.newLoginSession().also { session = it }
            s.captchaImage()
        }.onSuccess {
            captcha.value = it
        }.onFailure {
            log.warn("fetch captcha failed", it)
        }
        captchaLoading.value = false
    }

    override suspend fun onAction(state: AddViewModelState, action: AddViewModelAction) {
        when (action) {
            AddViewModelAction.RefreshCaptcha -> refreshCaptcha()

            is AddViewModelAction.LoginToCCTR -> {
                val captchaText = action.captcha.trim()
                if (captchaText.isEmpty()) {
                    setState(AddViewModelState.LoginToCCTR("请输入验证码"))
                    return
                }
                setState(AddViewModelState.Loading)
                val login = cctr_last_modifier.value()
                log.info("start to login CCTR: schoolId=${login.schoolId}, userName=${login.userName}")
                kotlin.runCatching {
                    val s = session ?: CCTRUser.newLoginSession().also { session = it }
                    s.login(CCTRUserBuilder().apply {
                        schoolId = login.schoolId
                        username = login.userName
                        password = login.password
                        this.captcha = captchaText
                    })
                }.onFailure {
                    log.warn("login CCTR failed", it)
                    // 验证码一次有效，失败后清空并自动换一张（由页面重新进入登录态时触发刷新）
                    captcha.value = null
                    setState(AddViewModelState.LoginToCCTR(it.message ?: "登录失败"))
                }.onSuccess {
                    log.info("login to CCTR successful")
                    session = null
                    // 记住当前登录会话，供后台导出任务复用（后台无法输入验证码）
                    CCTRUserPool.remember(it)
                    setState(AddViewModelState.WaitChoose(it))
                }
            }

            is AddViewModelAction.SendConfig -> {
                setState(AddViewModelState.SelectExportType(action.config))
            }
        }
    }

}

sealed interface AddViewModelState : BaseState {
    data object Loading : AddViewModelState
    data class LoginToCCTR(val msg: String = "") : AddViewModelState
    data class WaitChoose(val client: CCTRUser) : AddViewModelState
    data class SelectExportType(val config: Map<Practice, Map<ChapterType, List<QuestionType>>>) : AddViewModelState
}

sealed interface AddViewModelAction : BaseAction {
    data object RefreshCaptcha : AddViewModelAction
    data class LoginToCCTR(val captcha: String = "") : AddViewModelAction
    data class SendConfig(val user: CCTRUser,val config: Map<Practice, Map<ChapterType, List<QuestionType>>>) : AddViewModelAction
}