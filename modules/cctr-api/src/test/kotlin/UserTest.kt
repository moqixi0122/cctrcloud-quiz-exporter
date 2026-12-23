import kotlinx.coroutines.runBlocking
import top.kagg886.cctr.api.CCTRUser
import top.kagg886.cctr.api.modules.getQuestionType
import top.kagg886.cctr.api.modules.getUserPracticeList
import top.kagg886.cctr.api.modules.queryQuestionList
import kotlin.test.BeforeTest
import kotlin.test.Test

/**
 * 在线接口测试：账号信息只从环境变量读取，不写入仓库。
 * 需要运行在线测试时设置 CCTR_SCHOOL_ID / CCTR_USERNAME / CCTR_PASSWORD。
 */
class UserTest {
    private var cctrUser: CCTRUser? = null

    private fun requireUser(): CCTRUser? {
        val user = cctrUser
        if (user == null) println("Skip online test: set CCTR_SCHOOL_ID / CCTR_USERNAME / CCTR_PASSWORD to run")
        return user
    }

    @Test
    fun testQuestionList(): Unit = runBlocking {
        val user = requireUser() ?: return@runBlocking
        println(user.getUserPracticeList())
    }

    @Test
    fun testQuestionType(): Unit = runBlocking {
        val user = requireUser() ?: return@runBlocking
        val pr = user.getUserPracticeList()[0]
        println(pr)
        println(user.getQuestionType(pr))
    }

    @Test
    fun testQuestionAll(): Unit = runBlocking {
        val user = requireUser() ?: return@runBlocking
        val pr = user.getUserPracticeList().firstOrNull() ?: return@runBlocking
        println(pr)
        val (_, qType) = user.getQuestionType(pr)
        val result = user.queryQuestionList(pr) {
            question = listOf(qType.first { it.name == "单选题" || it.cname == "单选题" })
        }
        for (i in result) {
            println(i.subjectHtml)
            println("----------------")
            println(i.answer)
            println("----------------")
            println(i.options.forEach { println(it.html) })
            println("----------------")
        }
    }

    @BeforeTest
    fun setup(): Unit = runBlocking {
        val schoolId = System.getenv("CCTR_SCHOOL_ID").orEmpty()
        val username = System.getenv("CCTR_USERNAME").orEmpty()
        val password = System.getenv("CCTR_PASSWORD").orEmpty()
        if (schoolId.isBlank() || username.isBlank() || password.isBlank()) return@runBlocking
        cctrUser = CCTRUser.newCCTRUser {
            this.schoolId = schoolId
            this.username = username
            this.password = password
        }
    }
}
