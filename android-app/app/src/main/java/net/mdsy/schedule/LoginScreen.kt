package net.mdsy.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(onSuccess: (String, User) -> Unit) {
    var isAdmin by remember { mutableStateOf(false) }
    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(48.dp))
        Surface(
            modifier = Modifier.size(64.dp),
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 8.dp,
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.mipmap.ic_launcher),
                contentDescription = "实践教学中心图标",
                modifier = Modifier.fillMaxSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text("明德书院实践教学中心", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextMain)
        Spacer(Modifier.height(6.dp))
        Text("排课软件", fontSize = 14.sp, color = TextSub)
        Spacer(Modifier.height(32.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceColor),
        ) {
            Column(Modifier.padding(20.dp)) {
                // 角色切换
                Surface(color = Color(0xFFF1F5F9), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(4.dp)) {
                        listOf(false to "教师登录", true to "管理员登录").forEach { (admin, label) ->
                            val active = isAdmin == admin
                            Surface(
                                modifier = Modifier.weight(1f).height(40.dp),
                                shape = RoundedCornerShape(9.dp),
                                color = if (active) Color.White else Color.Transparent,
                                shadowElevation = if (active) 2.dp else 0.dp,
                                onClick = { isAdmin = admin; error = "" },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (active) Primary else TextSub)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))

                Text(if (isAdmin) "管理员账号" else "工号", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextMain)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(if (isAdmin) "请输入管理员账号" else "请输入教师工号", fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = TextFaint) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(16.dp))

                Text("密码", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextMain)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("请输入密码", fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = TextFaint) },
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "隐藏" else "显示", fontSize = 12.sp, color = TextFaint)
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors(),
                )

                if (error.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Surface(color = Color(0xFFFEF2F2), shape = RoundedCornerShape(8.dp)) {
                        Text(error, color = ExamRed, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(10.dp))
                    }
                }
                Spacer(Modifier.height(20.dp))

                Button(
                    onClick = {
                        when {
                            account.isBlank() -> error = if (isAdmin) "请输入管理员账号" else "请输入工号"
                            password.isBlank() -> error = "请输入密码"
                            else -> {
                                error = ""
                                submitting = true
                                scope.launch {
                                    try {
                                        val (token, user) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            Api.login(account.trim(), password, isAdmin)
                                        }
                                        onSuccess(token, user)
                                    } catch (e: Exception) {
                                        error = e.message ?: "登录失败，请稍后重试"
                                    } finally {
                                        submitting = false
                                    }
                                }
                            }
                        }
                    },
                    enabled = !submitting,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary),
                ) {
                    if (submitting) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (submitting) "登录中…" else "登 录", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "与电脑端排课系统共用同一数据库\n课程数据实时同步",
            fontSize = 12.sp, color = TextFaint, textAlign = TextAlign.Center, lineHeight = 20.sp,
        )
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Primary,
    unfocusedBorderColor = BorderGray,
    focusedContainerColor = SurfaceColor,
    unfocusedContainerColor = FieldBg,
    focusedPlaceholderColor = TextFaint.copy(alpha = 0.65f),
    unfocusedPlaceholderColor = TextFaint.copy(alpha = 0.65f),
    disabledPlaceholderColor = TextFaint.copy(alpha = 0.5f),
    cursorColor = Primary,
)
