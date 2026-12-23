import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.assertThrows
import top.kagg886.cctr.api.CCTRUser
import top.kagg886.cctr.api.util.CCTRException
import kotlin.test.Test

/**
 * 登录相关测试：真实账号信息只从环境变量读取，不写入仓库。
 * 需要运行在线测试时设置 CCTR_SCHOOL_ID / CCTR_USERNAME / CCTR_PASSWORD。
 */
class UserLoginTest {

    @Test
    fun testInvalidCredentials() {
        assertThrows<CCTRException> {
            runBlocking {
                CCTRUser.newCCTRUser {
                    schoolId = "U0"
                    username = "not-a-real-user"
                    password = "not-a-real-password"
                }
            }
        }
    }

    @Test
    fun testLogin() {
        val schoolId = System.getenv("CCTR_SCHOOL_ID").orEmpty()
        val username = System.getenv("CCTR_USERNAME").orEmpty()
        val password = System.getenv("CCTR_PASSWORD").orEmpty()
        if (schoolId.isBlank() || username.isBlank() || password.isBlank()) {
            println("Skip testLogin: set CCTR_SCHOOL_ID / CCTR_USERNAME / CCTR_PASSWORD to run")
            return
        }
        runBlocking {
            CCTRUser.newCCTRUser {
                this.schoolId = schoolId
                this.username = username
                this.password = password
            }
        }
    }
}
