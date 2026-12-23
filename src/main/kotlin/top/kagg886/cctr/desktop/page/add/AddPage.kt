package top.kagg886.cctr.desktop.page.add

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.skia.Image as SkiaImage
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import moe.tlaster.precompose.navigation.RouteBuilder
import moe.tlaster.precompose.navigation.transition.NavTransition
import moe.tlaster.precompose.viewmodel.viewModel
import top.kagg886.cctr.api.modules.ChapterType
import top.kagg886.cctr.api.modules.Practice
import top.kagg886.cctr.api.modules.QuestionType
import top.kagg886.cctr.backend.dao.Task
import top.kagg886.cctr.backend.service.TaskService
import top.kagg886.cctr.backend.dao.Tasks
import top.kagg886.cctr.backend.dao.Tasks.exportType
import top.kagg886.cctr.backend.dao.Tasks.schoolId
import top.kagg886.cctr.backend.task.TaskManager
import top.kagg886.cctr.backend.web.WebServer
import top.kagg886.cctr.desktop.LocalNavigation
import top.kagg886.cctr.desktop.LocalNavigationShower
import top.kagg886.cctr.desktop.LocalSnackBar
import top.kagg886.cctr.desktop.page.home.HOME_ROUTE
import top.kagg886.cctr.desktop.util.cctr_last_modifier
import java.time.LocalDateTime

@Composable
fun AddPage(goBack: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colors.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            IconButton(onClick = {goBack()}) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "go_back")
            }

            val model = viewModel {
                AddViewModel()
            }

            val _state by model.state.collectAsState()
            AnimatedContent(_state, modifier = Modifier.fillMaxSize()) {state->
                when(state) {
                    is AddViewModelState.LoginToCCTR -> {
                        val scope = rememberCoroutineScope()
                        val snack = LocalSnackBar.current
                        LaunchedEffect(Unit) {
                            if (model.captcha.value == null) {
                                model.dispatch(AddViewModelAction.RefreshCaptcha)
                            }
                        }
                        LaunchedEffect(Unit) {
                            if (state.msg.isNotBlank()) {
                                scope.launch {
                                    snack.showSnackbar(state.msg)
                                }
                            }
                        }
                        Column(modifier = Modifier.fillMaxWidth(0.8f),horizontalAlignment = Alignment.CenterHorizontally) {
                            val cctr = cctr_last_modifier.collectAsState().value
                            var schoolId by remember(cctr) { mutableStateOf(cctr.schoolId) }
                            var userName by remember(cctr) { mutableStateOf(cctr.userName) }
                            var password by remember(cctr) { mutableStateOf(cctr.password) }
                            val captchaBytes by model.captcha.collectAsState()
                            val captchaLoading by model.captchaLoading.collectAsState()
                            var captchaInput by remember { mutableStateOf("") }

                            // 换了一张新验证码后清空输入框
                            LaunchedEffect(captchaBytes) { captchaInput = "" }

                            LaunchedEffect(schoolId,userName,password) {
                                cctr_last_modifier.set {
                                    this.schoolId = schoolId
                                    this.userName = userName
                                    this.password = password
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            OutlinedTextField(
                                value = schoolId,
                                onValueChange = { schoolId = it },
                                label = { Text("学校代号") },
                            )
                            OutlinedTextField(
                                value = userName,
                                onValueChange = { userName = it },
                                label = { Text("用户名") }
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("密码") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = captchaInput,
                                    onValueChange = { captchaInput = it },
                                    label = { Text("验证码") },
                                    singleLine = true,
                                )
                                Spacer(Modifier.width(12.dp))
                                val bitmap = remember(captchaBytes) {
                                    captchaBytes?.let {
                                        runCatching { SkiaImage.makeFromEncoded(it).toComposeImageBitmap() }.getOrNull()
                                    }
                                }
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = "验证码，点击刷新",
                                        modifier = Modifier
                                            .size(width = 100.dp, height = 44.dp)
                                            .clickable { model.dispatch(AddViewModelAction.RefreshCaptcha) }
                                    )
                                } else {
                                    TextButton(onClick = { model.dispatch(AddViewModelAction.RefreshCaptcha) }) {
                                        Text(if (captchaLoading) "加载中..." else "获取验证码")
                                    }
                                }
                                TextButton(onClick = { model.dispatch(AddViewModelAction.RefreshCaptcha) }) {
                                    Text("换一张")
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            FloatingActionButton(onClick = {
                                model.dispatch(AddViewModelAction.LoginToCCTR(captchaInput))
                            }){
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "")
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    AddViewModelState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(),contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Text("Loading...")
                            }
                        }
                    }
                    is AddViewModelState.WaitChoose -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            val conf = remember {
                                mutableStateOf<Map<Practice,Map<ChapterType,List<QuestionType>>>>(mapOf())
                            }
                            ChooseConfig(user = state.client, config = conf)
                            FloatingActionButton(
                                onClick = {
                                   model.dispatch(AddViewModelAction.SendConfig(user = state.client,config = conf.value))
                                },
                                modifier = Modifier.align(Alignment.BottomEnd).padding(32.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "next")
                            }
                        }
                    }

                    is AddViewModelState.SelectExportType -> {
                        //TODO 导出方式
                        Column(modifier = Modifier.fillMaxWidth(0.8f),horizontalAlignment = Alignment.CenterHorizontally) {

                            Spacer(modifier = Modifier.weight(1f))
                            val radioOptions = listOf(Tasks.ExportType.WEB, Tasks.ExportType.PDF, Tasks.ExportType.IMG)
                            val (selectedOption, onOptionSelected) = remember { mutableStateOf(Tasks.ExportType.WEB) }
                            Text("选择你的导出方式")
                            Column(Modifier.selectableGroup()) {
                                radioOptions.forEach { text ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(56.dp)
                                            .selectable(
                                                selected = (text == selectedOption),
                                                onClick = { onOptionSelected(text) },
                                                role = Role.RadioButton
                                            )
                                            .padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = (text == selectedOption),
                                            onClick = null
                                        )
                                        Text(
                                            text = exportTypeTitle(text),
                                            style = MaterialTheme.typography.body1.merge(),
                                            modifier = Modifier.padding(start = 16.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                when (selectedOption) {
                                    Tasks.ExportType.WEB -> "题库会写入本地网页题库，并与已导入的题目自动合并（无需 Edge 驱动）。完成后打开 ${WebServer.url} 即可刷题。"
                                    Tasks.ExportType.PDF -> "逐题截图后生成 PDF 并打包为 zip（需要 Edge WebDriver，速度较慢）。"
                                    Tasks.ExportType.IMG -> "逐题截图后打包为图片 zip（需要 Edge WebDriver，速度较慢）。"
                                },
                                fontSize = 13.sp,
                                color = Color.Gray,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            Spacer(Modifier.weight(1f))
                            val navigator = LocalNavigation.current
                            val scope = rememberCoroutineScope()
                            val snack = LocalSnackBar.current
                            FloatingActionButton(onClick = {
                                scope.launch {
                                    val config = cctr_last_modifier.value()
                                    val task = TaskManager.commitTask(Task(
                                        id = -1,
                                        schoolId = config.schoolId,
                                        username = config.userName,
                                        password = config.password,
                                        status = Tasks.TaskStatus.WAITING,
                                        exportType = selectedOption,
                                        createTime = LocalDateTime.now(),
                                        config = state.config
                                    ))
                                    launch {
                                        snack.showSnackbar("提交成功!，任务id为：${task.id}")
                                    }
                                    navigator.navigate(HOME_ROUTE)
                                }
//                                model.dispatch(AddViewModelAction.StartToExport(state.client,state.config,selectedOption))
                            }){
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "")
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

}

const val ADD_ROUTE = "ADD_ROUTE"

private fun exportTypeTitle(type: Tasks.ExportType): String = when (type) {
    Tasks.ExportType.WEB -> "导入网页题库（推荐）"
    Tasks.ExportType.PDF -> "PDF 文档（zip 打包）"
    Tasks.ExportType.IMG -> "图片压缩包（zip 打包）"
}

fun RouteBuilder.configureAddPage() {
    scene(ADD_ROUTE, navTransition = NavTransition(
        createTransition = slideInHorizontally { it } + fadeIn(),
        destroyTransition = slideOutHorizontally { it }  + fadeOut()
    )) {
        val nav = LocalNavigation.current
        var show by LocalNavigationShower.current
        DisposableEffect(Unit) {
            show = false
            onDispose {
                show = true
            }
        }
        AddPage {
            nav.goBack()
        }
    }
}