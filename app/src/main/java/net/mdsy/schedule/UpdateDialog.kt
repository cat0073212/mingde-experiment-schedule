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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceColor,
        title = {
            Text("发现新版本 v${update.versionName}", color = TextMain, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                Text("GitHub 已发布新版本，建议更新后继续使用。", color = TextSub, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Text(update.notes, color = TextMain, fontSize = 14.sp, lineHeight = 21.sp)
            }
        },
        confirmButton = {
            Button(onClick = {
                val url = update.apkUrls.firstOrNull() ?: return@Button
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                onDismiss()
            }) { Text("立即更新") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("暂不更新") } },
    )
}
