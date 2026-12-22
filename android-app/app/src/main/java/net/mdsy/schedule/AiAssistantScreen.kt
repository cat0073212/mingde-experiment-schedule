package net.mdsy.schedule

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal data class AiChatMessage(
    val id: Long,
    val role: String,
    val content: String,
    val result: JSONObject? = null,
    val error: Boolean = false,
    val saved: Boolean = false,
)

internal data class PendingAiConfirmation(
    val messageId: Long,
    val draft: JSONObject,
    val update: Boolean,
)

private fun emptyAiState() = JSONObject()
    .put("weekLabels", JSONArray())
    .put("weekdays", JSONArray())
    .put("periods", JSONArray())
    .put("rooms", JSONArray())

/** 服务端可选字段可能返回 null；再次请求前移除，避免 Zod 将 null 误判为已提供字段。 */
private fun sanitizeAiValue(value: Any?): Any? = when (value) {
    null, JSONObject.NULL -> null
    is JSONObject -> {
        val cleaned = JSONObject()
        for (key in value.keys()) {
            val item = sanitizeAiValue(value.opt(key))
            if (item != null) cleaned.put(key, item)
        }
        cleaned
    }
    is JSONArray -> {
        val cleaned = JSONArray()
        for (index in 0 until value.length()) {
            val item = sanitizeAiValue(value.opt(index))
            if (item != null) cleaned.put(item)
        }
        cleaned
    }
    else -> value
}

private fun sanitizeAiState(source: JSONObject?): JSONObject {
    val cleaned = sanitizeAiValue(source) as? JSONObject ?: JSONObject()
    for (key in listOf("weekLabels", "weekdays", "periods", "rooms")) {
        if (!cleaned.has(key)) cleaned.put(key, JSONArray())
    }
    return cleaned
}

private fun JSONObject.strings(key: String): List<String> {
    val array = optJSONArray(key) ?: return emptyList()
    return List(array.length()) { array.optString(it) }.filter { it.isNotBlank() }
}

private fun displayValue(value: Any?): String = when (value) {
    is JSONArray -> List(value.length()) { value.opt(it).toString() }.joinToString("、")
    null, JSONObject.NULL -> "未修改"
    else -> value.toString()
}

/** 会话仅保存在本次 App 运行期间，页面销毁重建不会丢失，退出进程后自然清空。 */
internal class AiAssistantViewModel : ViewModel() {
    val nextIdState = mutableLongStateOf(1L)
    val messagesState = mutableStateOf(listOf(AiChatMessage(0, "assistant", "您好，我是 AI 排课助手。可以查询课程或空闲机房，也可以生成排课、调课确认单。语音可在松开后发送，也可上滑选择转文字后编辑，任何保存操作都需要您再次确认。")))
    val aiStateHolder = mutableStateOf(emptyAiState())
    val inputState = mutableStateOf("")
    val sendingState = mutableStateOf(false)
    val transcribingState = mutableStateOf(false)
    val selectedRoomsState = mutableStateOf(listOf<String>())
    val editingCourseState = mutableStateOf<JSONObject?>(null)
    val pendingState = mutableStateOf<PendingAiConfirmation?>(null)
}

@Composable
fun AiAssistantScreen(
    canSchedule: Boolean,
    onCoursesChanged: () -> Unit,
    onError: (String) -> Unit,
) {
    val model = viewModel<AiAssistantViewModel>()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val scope = model.viewModelScope
    val recordingScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var nextId by model.nextIdState
    var messages by model.messagesState
    var aiState by model.aiStateHolder
    var input by model.inputState
    var sending by model.sendingState
    var transcribing by model.transcribingState
    var selectedRooms by model.selectedRoomsState
    var editingCourse by model.editingCourseState
    var pending by model.pendingState
    var showNewConversationDialog by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var recording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var recordTicker by remember { mutableStateOf<Job?>(null) }
    var voiceSelectionActive by remember { mutableStateOf(false) }
    var voiceCancelSelected by remember { mutableStateOf(false) }
    var voiceEditSelected by remember { mutableStateOf(false) }
    var transcribeForEdit by remember { mutableStateOf(false) }

    fun addMessage(message: AiChatMessage): Long {
        val id = nextId++
        messages = messages + message.copy(id = id)
        return id
    }

    fun sendMessage(raw: String) {
        val text = raw.trim()
        if (text.isEmpty() || sending || transcribing || recording) return
        if (text.length > 2000) {
            onError("单次消息不能超过 2000 字")
            return
        }
        val requestState = sanitizeAiState(aiState)
        val history = JSONArray()
        messages.filter { it.id != 0L && !it.error }.takeLast(4).forEach {
            history.put(JSONObject().put("role", it.role).put("content", it.content.take(600)))
        }
        addMessage(AiChatMessage(0, "user", text))
        input = ""
        sending = true
        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) { Api.aiChat(text, history, requestState) }
                val newState = sanitizeAiState(response.optJSONObject("state") ?: requestState)
                aiState = newState
                val validRooms = newState.strings("rooms")
                selectedRooms = selectedRooms.filter { validRooms.contains(it) }
                addMessage(AiChatMessage(0, "assistant", response.optString("message", "已完成查询"), response))
            } catch (e: Exception) {
                addMessage(AiChatMessage(0, "assistant", e.message ?: "AI 服务暂时不可用，请稍后重试", error = true))
            } finally {
                sending = false
            }
        }
    }

    fun stopRecording(send: Boolean, edit: Boolean = false) {
        val active = recorder ?: return
        val file = recordingFile
        recorder = null
        recordingFile = null
        recording = false
        voiceSelectionActive = false
        voiceCancelSelected = false
        voiceEditSelected = false
        recordTicker?.cancel()
        recordTicker = null
        val stopped = runCatching { active.stop() }.isSuccess
        active.release()
        if (!send || !stopped || file == null || file.length() == 0L) {
            file?.delete()
            if (send) onError("录音时间太短或没有录到声音，请重新按住说话")
            return
        }
        transcribeForEdit = edit
        transcribing = true
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { Api.transcribeAudio(file) }
                transcribing = false
                when {
                    text.isBlank() -> onError("没有识别到有效内容，请重试")
                    edit -> input = text
                    else -> sendMessage(text)
                }
            } catch (e: Exception) {
                onError(e.message ?: "语音识别失败，请重试或直接输入文字")
            } finally {
                file.delete()
                transcribing = false
                transcribeForEdit = false
            }
        }
    }

    fun startRecording() {
        if (sending || transcribing || recording) return
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        runCatching {
            val file = File.createTempFile("ai_voice_", ".m4a", context.cacheDir)
            val mediaRecorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64000)
                setAudioSamplingRate(16000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recordingFile = file
            recorder = mediaRecorder
            recordSeconds = 0
            voiceSelectionActive = false
            voiceCancelSelected = false
            voiceEditSelected = false
            recording = true
            recordTicker = recordingScope.launch {
                while (isActive && recording) {
                    delay(1000)
                    recordSeconds++
                    if (recordSeconds >= 60) {
                        stopRecording(send = !voiceCancelSelected, edit = voiceEditSelected)
                        break
                    }
                }
            }
        }.onFailure {
            recorder?.release()
            recorder = null
            recordingFile?.delete()
            recordingFile = null
            recording = false
            voiceSelectionActive = false
            voiceCancelSelected = false
            voiceEditSelected = false
            onError("无法开始录音，请检查麦克风后重试")
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onError("麦克风已授权，请再次按住说话") else onError("未获得麦克风权限，可继续使用文字输入")
    }

    DisposableEffect(Unit) {
        onDispose {
            recordTicker?.cancel()
            runCatching { recorder?.stop() }
            recorder?.release()
            recordingFile?.delete()
        }
    }

    LaunchedEffect(messages.size, sending) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    if (showNewConversationDialog) {
        AlertDialog(
            onDismissRequest = { showNewConversationDialog = false },
            title = { Text("开启新对话？") },
            text = { Text("当前会话内容将被清空，此操作无法撤销。") },
            dismissButton = { TextButton(onClick = { showNewConversationDialog = false }) { Text("取消") } },
            confirmButton = {
                TextButton(onClick = {
                    showNewConversationDialog = false
                    messages = listOf(AiChatMessage(0, "assistant", "新对话已开启。请描述新的排课问题或需求。"))
                    nextId = 1L
                    aiState = emptyAiState()
                    selectedRooms = emptyList()
                    editingCourse = null
                    pending = null
                    input = ""
                }) { Text("清空并开启") }
            },
        )
    }

    if (pending != null) {
        val confirmation = pending!!
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(if (confirmation.update) "确认保存课程修改？" else "确认保存这门课程？") },
            text = {
                Text(
                    if (confirmation.update) {
                        val ids = confirmation.draft.optJSONArray("ids")?.length() ?: 0
                        "本次将正式修改 $ids 条课表记录，保存前会再次检查课程归属、占用与禁排规则。"
                    } else {
                        val d = confirmation.draft
                        "《${d.optString("courseName")}》\n${d.optString("classInfo")} · ${d.optInt("studentCount")} 人\n机房 ${d.strings("rooms").joinToString("、")}\n${d.strings("weekdays").joinToString("、")} · ${d.strings("periods").joinToString("、")}\n${d.strings("weekLabels").joinToString("、")}"
                    }
                )
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("返回检查") } },
            confirmButton = {
                TextButton(onClick = {
                    val current = confirmation
                    pending = null
                    sending = true
                    scope.launch {
                        try {
                            val savedMessage = withContext(Dispatchers.IO) {
                                if (current.update) {
                                    val count = Api.confirmAiUpdate(current.draft)
                                    "已确认并保存 $count 条课程修改，课表已刷新。"
                                } else {
                                    val count = Api.confirmAiCreate(current.draft)
                                    "已确认并保存课程，共新增 $count 条课程记录，课表已刷新。"
                                }
                            }
                            messages = messages.map { if (it.id == current.messageId) it.copy(saved = true) else it }
                            addMessage(AiChatMessage(0, "assistant", savedMessage))
                            aiState = emptyAiState()
                            selectedRooms = emptyList()
                            editingCourse = null
                            onCoursesChanged()
                        } catch (e: Exception) {
                            addMessage(AiChatMessage(0, "assistant", e.message ?: "保存失败，请检查后重试", error = true))
                        } finally {
                            sending = false
                        }
                    }
                }) { Text("确认保存") }
            },
        )
    }

    Box(Modifier.fillMaxSize().padding(bottom = 76.dp).imePadding()) {
        Column(Modifier.fillMaxSize()) {
        if (!canSchedule) {
            Surface(color = Color(0xFFFFF7ED), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text("当前仅可查询课程和空闲机房，不能通过 AI 新增或修改课程。", color = Color(0xFF9A3412), fontSize = 12.sp, modifier = Modifier.padding(10.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AssistChip(
                onClick = { showNewConversationDialog = true },
                label = { Text("新对话", fontSize = 12.sp, color = Primary) },
                enabled = !sending && !recording && !transcribing,
            )
            listOf(
                "查空机房" to "查询第18周星期三上午可容纳60人的空闲机房",
                "排课示例" to "帮我排课：Java程序设计，班级计科2501，45人，第16到17周，星期二第3、4节",
                "修改课程" to "修改课程",
                "修改示例" to "把Java程序设计第16周星期二第3、4节的课改到第17周星期三中午",
            ).forEach { (label, text) ->
                AssistChip(onClick = { input = text }, label = { Text(label, fontSize = 12.sp) }, enabled = !sending && !recording && !transcribing)
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(messages, key = { it.id }) { message ->
                AiMessageView(
                    message = message,
                    canSchedule = canSchedule,
                    selectedRooms = selectedRooms,
                    selectedCourseId = editingCourse?.optLong("id"),
                    onToggleRoom = { room ->
                        selectedRooms = if (selectedRooms.contains(room)) selectedRooms - room else selectedRooms + room
                        aiState = aiState.put("rooms", JSONArray(selectedRooms))
                    },
                    onSelectRoomGroup = { group ->
                        val alreadySelected = selectedRooms.size == group.size && group.all { it in selectedRooms }
                        selectedRooms = if (alreadySelected) emptyList() else group
                        aiState = aiState.put("rooms", JSONArray(selectedRooms))
                    },
                    onUseRooms = { if (selectedRooms.isNotEmpty()) sendMessage("使用机房${selectedRooms.joinToString("、")}生成排课确认单") },
                    onSelectCourse = { course ->
                        editingCourse = course
                        val changes = course.optJSONObject("pendingChanges")
                        aiState = emptyAiState()
                            .put("lastIntent", "update_course")
                            .put("editingCourseId", course.optLong("id"))
                            .put("editingCourseIds", course.optJSONArray("ids") ?: JSONArray())
                            .put("weekLabels", changes?.optJSONArray("weekLabels") ?: JSONArray())
                            .put("weekdays", changes?.optString("weekday")?.takeIf { it.isNotBlank() }?.let { JSONArray().put(it) } ?: JSONArray())
                            .put("periods", changes?.optString("period")?.takeIf { it.isNotBlank() }?.let { JSONArray().put(it) } ?: JSONArray())
                            .put("rooms", changes?.optString("room")?.takeIf { it.isNotBlank() }?.let { JSONArray().put(it) } ?: JSONArray())
                        selectedRooms = emptyList()
                        if (changes != null) {
                            sendMessage("按上述修改要求生成课程修改确认单")
                        } else {
                            focusRequester.requestFocus()
                        }
                    },
                    onConfirm = { update, draft ->
                        if (canSchedule) pending = PendingAiConfirmation(message.id, draft, update)
                    },
                )
            }
            if (sending) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Primary)
                        Spacer(Modifier.width(8.dp))
                        Text("正在理解需求并核对真实课表…", fontSize = 12.sp, color = TextSub)
                    }
                }
            }
        }
        editingCourse?.let { course ->
            Surface(color = Primary.copy(alpha = 0.08f), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                    Text("正在修改《${course.optString("courseName")}》，请输入要修改的内容", fontSize = 12.sp, color = Primary, modifier = Modifier.weight(1f))
                    TextButton(onClick = { editingCourse = null; aiState = emptyAiState() }) { Text("取消", fontSize = 12.sp) }
                }
            }
        }
        if (transcribing) {
            Text(if (transcribeForEdit) "正在识别语音，完成后填入输入框…" else "正在识别语音，成功后直接发送…", fontSize = 12.sp, color = Primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp))
        }
        Surface(color = SurfaceColor, shadowElevation = 3.dp) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.length <= 2000) input = it },
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp, max = 112.dp).focusRequester(focusRequester).pointerInput(sending, transcribing) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val released = withTimeoutOrNull(350L) {
                                waitForUpOrCancellation(PointerEventPass.Initial)
                            }
                            val longPress = currentEvent.changes.firstOrNull { it.id == down.id }
                            if (released != null || longPress == null || !longPress.pressed) {
                                focusRequester.requestFocus()
                                return@awaitEachGesture
                            }
                            longPress.consume()
                            if (!sending && !transcribing) {
                                if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    focusManager.clearFocus()
                                    startRecording()
                                }
                            }
                            if (recording) {
                                var shouldSend = true
                                val selectionThreshold = 48.dp.toPx()
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null) {
                                        shouldSend = false
                                        break
                                    }
                                    val offset = change.position - down.position
                                    voiceSelectionActive = offset.y < -selectionThreshold
                                    voiceCancelSelected = voiceSelectionActive && offset.x <= 0
                                    voiceEditSelected = voiceSelectionActive && offset.x > 0
                                    if (!change.pressed) {
                                        shouldSend = change.changedToUp() && !voiceCancelSelected
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                }
                                if (recording) stopRecording(send = shouldSend, edit = shouldSend && voiceEditSelected)
                            }
                        }
                    },
                    placeholder = { Text(if (editingCourse != null) "修改内容，长按语音" else "输入问题，长按语音", fontSize = 13.sp, color = TextFaint) },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    shape = RoundedCornerShape(22.dp),
                    enabled = !transcribing && !recording,
                )
                IconButton(onClick = { sendMessage(input) }, enabled = input.isNotBlank() && !sending && !transcribing && !recording) {
                    Icon(Icons.Default.Send, contentDescription = "发送", tint = if (input.isBlank()) TextFaint else Primary)
                }
            }
        }
        }
        if (recording) {
            AiVoiceOverlay(
                seconds = recordSeconds,
                selectionActive = voiceSelectionActive,
                cancelSelected = voiceCancelSelected,
                editSelected = voiceEditSelected,
            )
        }
    }
}

@Composable
private fun AiVoiceOverlay(seconds: Int, selectionActive: Boolean, cancelSelected: Boolean, editSelected: Boolean) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 94.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            shadowElevation = 18.dp,
        ) {
            Column(
                Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Mic, contentDescription = null, tint = Primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("正在录音 ${seconds}s", color = Primary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    if (selectionActive) "继续左右移动选择，松手执行" else "松开发送 · 上滑选择取消或编辑",
                    color = TextSub,
                    fontSize = 12.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AiVoiceOption(
                        title = "取消",
                        selected = selectionActive && cancelSelected,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    AiVoiceOption(
                        title = "转文字后编辑",
                        selected = selectionActive && editSelected,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AiVoiceOption(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        contentColor = if (selected) Color.White else TextMain,
    ) {
        Column(
            Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            icon()
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun AiMessageView(
    message: AiChatMessage,
    canSchedule: Boolean,
    selectedRooms: List<String>,
    selectedCourseId: Long?,
    onToggleRoom: (String) -> Unit,
    onSelectRoomGroup: (List<String>) -> Unit,
    onUseRooms: () -> Unit,
    onSelectCourse: (JSONObject) -> Unit,
    onConfirm: (Boolean, JSONObject) -> Unit,
) {
    val userMessage = message.role == "user"
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (userMessage) Alignment.End else Alignment.Start) {
        Surface(
            color = if (userMessage) Primary else if (message.error) Color(0xFFFEF2F2) else SurfaceColor,
            shape = RoundedCornerShape(14.dp),
            border = if (!userMessage) androidx.compose.foundation.BorderStroke(1.dp, if (message.error) ExamRed.copy(alpha = 0.25f) else BorderGray) else null,
            modifier = Modifier.widthIn(max = 340.dp),
        ) {
            Text(message.content, color = if (userMessage) Color.White else if (message.error) ExamRed else TextMain, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
        }
        val result = message.result ?: return
        result.optJSONObject("availability")?.let { availability ->
            Card(Modifier.fillMaxWidth().padding(top = 6.dp), colors = CardDefaults.cardColors(containerColor = SurfaceColor)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("机房可用性", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextMain)
                    Text("每间机房可按座位数 +5 人推荐；单机房可多选，连排组合可整组选择", fontSize = 11.sp, color = TextSub, lineHeight = 16.sp)
                    val rooms = availability.optJSONArray("rooms") ?: JSONArray()
                    for (index in 0 until rooms.length()) {
                        val room = rooms.optJSONObject(index) ?: continue
                        val number = room.optString("room")
                        val available = room.optBoolean("available")
                        val selected = selectedRooms.contains(number)
                        val reasons = room.strings("unavailabilityReasons").ifEmpty { room.strings("reasons") }
                        val seats = room.optInt("seats")
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleRoom(number) },
                            enabled = available,
                            modifier = Modifier.fillMaxWidth(),
                            label = {
                                Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                    Text("$number · ${seats}座")
                                    Text("空闲${room.optInt("freeSlots")}/${room.optInt("totalSlots")} · ${if (available) "可选择" else "不可用"}", fontSize = 12.sp, color = if (available) TextSub else ExamRed)
                                    reasons.forEach { reason ->
                                        Text(
                                            "• $reason",
                                            color = ExamRed,
                                            fontSize = 11.sp,
                                            lineHeight = 17.sp,
                                            modifier = Modifier.padding(top = 3.dp),
                                        )
                                    }
                                }
                            },
                        )
                    }
                    val roomGroups = availability.optJSONArray("roomGroups") ?: JSONArray()
                    if (roomGroups.length() > 0) {
                        Text("连排实验室组合推荐", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextMain, modifier = Modifier.padding(top = 4.dp))
                        Text("组合内所有机房在全部时段同时空闲，合计容量按每间座位数 +5 人计算", fontSize = 11.sp, color = TextSub, lineHeight = 16.sp)
                        for (index in 0 until roomGroups.length()) {
                            val group = roomGroups.optJSONObject(index) ?: continue
                            val groupRooms = group.strings("rooms")
                            if (groupRooms.isEmpty()) continue
                            val selected = selectedRooms.size == groupRooms.size && groupRooms.all { it in selectedRooms }
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectRoomGroup(groupRooms) },
                                modifier = Modifier.fillMaxWidth(),
                                label = {
                                    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                        Text("机房 ${groupRooms.joinToString("、")} · 合计${group.optInt("seats")}座")
                                        Text("共同空闲${group.optInt("freeSlots")}/${group.optInt("totalSlots")}", fontSize = 12.sp, color = TextSub)
                                    }
                                },
                            )
                        }
                    }
                    if (selectedRooms.isNotEmpty()) {
                        Button(onClick = onUseRooms, modifier = Modifier.fillMaxWidth()) { Text("使用所选机房生成确认单") }
                    }
                }
            }
        }
        result.optJSONArray("courses")?.let { courses ->
            Card(Modifier.fillMaxWidth().padding(top = 6.dp), colors = CardDefaults.cardColors(containerColor = SurfaceColor)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("选择要修改的课程（同课程同班级将整组修改）", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextMain)
                    for (index in 0 until courses.length()) {
                        val course = courses.optJSONObject(index) ?: continue
                        val selected = selectedCourseId == course.optLong("id")
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCourse(course) },
                            modifier = Modifier.fillMaxWidth(),
                            label = {
                                Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                    Text("《${course.optString("courseName")}》 ${course.optString("teacherName")} · ${course.optString("classInfo")}\n机房 ${course.strings("rooms").joinToString("、")} · ${course.optInt("recordCount")}条记录", fontSize = 12.sp)
                                    Text(if (selected) "已选择，请在下方输入修改内容" else "点击选择后修改，可只修改一个属性", fontSize = 11.sp, color = if (selected) Primary else TextSub)
                                }
                            },
                        )
                    }
                }
            }
        }
        result.optJSONObject("draft")?.let { draft ->
            AiDraftCard(draft, false, message.saved, canSchedule, onConfirm)
        }
        result.optJSONObject("updateDraft")?.let { draft ->
            AiDraftCard(draft, true, message.saved, canSchedule, onConfirm)
        }
    }
}

@Composable
private fun AiDraftCard(
    draft: JSONObject,
    update: Boolean,
    saved: Boolean,
    canSchedule: Boolean,
    onConfirm: (Boolean, JSONObject) -> Unit,
) {
    Card(Modifier.fillMaxWidth().padding(top = 6.dp), colors = CardDefaults.cardColors(containerColor = Primary.copy(alpha = 0.06f))) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (saved) Icons.Default.CheckCircle else Icons.Default.AutoAwesome, contentDescription = null, tint = Primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (update) "课程修改确认单" else "排课确认单", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextMain)
                Spacer(Modifier.weight(1f))
                Text(if (saved) "已保存" else "待确认", fontSize = 11.sp, color = Primary)
            }
            if (update) {
                val original = draft.optJSONObject("original") ?: JSONObject()
                Text("原课程：《${original.optString("courseName")}》 · ${original.optString("classInfo")}", fontSize = 12.sp, color = TextSub)
                val changes = draft.optJSONObject("changes") ?: JSONObject()
                val labels = mapOf("courseName" to "课程", "teacherName" to "教师", "classInfo" to "班级", "studentCount" to "人数", "room" to "机房", "weekday" to "星期", "period" to "节次", "weekLabels" to "周次")
                labels.forEach { (key, label) ->
                    if (changes.has(key)) Text("$label：${displayValue(changes.opt(key))}", fontSize = 13.sp, color = TextMain)
                }
            } else {
                Text("《${draft.optString("courseName")}》 · ${draft.optString("teacherName")}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                Text("${draft.optString("classInfo")} · ${draft.optInt("studentCount")}人", fontSize = 12.sp, color = TextSub)
                Text("机房 ${draft.strings("rooms").joinToString("、")}", fontSize = 13.sp, color = TextMain)
                Text("${draft.strings("weekdays").joinToString("、")} · ${draft.strings("periods").joinToString("、")}", fontSize = 13.sp, color = TextMain)
                Text(draft.strings("weekLabels").joinToString("、"), fontSize = 12.sp, color = TextSub)
            }
            if (canSchedule) {
                Button(onClick = { onConfirm(update, draft) }, enabled = !saved, modifier = Modifier.fillMaxWidth()) {
                    Text(if (saved) "课程已保存" else if (update) "核对无误，确认修改" else "核对无误，确认排课")
                }
            } else {
                Text("当前账号无排课权限，仅可查看此预览。", fontSize = 12.sp, color = ExamRed)
            }
        }
    }
}
