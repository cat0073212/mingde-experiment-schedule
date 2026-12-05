package net.mdsy.schedule

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun StartupUpdateDialog(update: UpdateInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current

    fun download(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceColor,
        title = {
            Text("发现新版本 v${update.versionName}", color = TextMain, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                Text("建议更新后继续使用。默认优先使用实测较快的 GitHub 官方线路。", color = TextSub, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Text(update.notes, color = TextMain, fontSize = 14.sp, lineHeight = 21.sp)
                if (update.apkUrls.size > 1) {
                    Spacer(Modifier.height(14.dp))
                    Text("如下载缓慢、中断或无法打开，可直接换用备用线路：", color = TextSub, fontSize = 12.sp, lineHeight = 18.sp)
                    update.apkUrls.drop(1).forEach { url ->
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { download(url) }, modifier = Modifier.fillMaxWidth()) {
                            Text(updateSourceLabel(url))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = update.apkUrls.isNotEmpty(),
                onClick = { download(update.apkUrls.first()) },
            ) { Text("立即更新（官方优先）") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("暂不更新") } },
    )
}
