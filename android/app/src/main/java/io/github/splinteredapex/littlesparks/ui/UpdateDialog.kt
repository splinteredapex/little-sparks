package io.github.splinteredapex.littlesparks.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.splinteredapex.littlesparks.util.UpdateInfo
import io.github.splinteredapex.littlesparks.util.Updater
import kotlinx.coroutines.launch

/** Podhaven's update dialog, in Little Sparks colours. Only ever shown inside the grown-ups panel. */
@Composable
fun UpdateDialog(info: UpdateInfo, onDismiss: () -> Unit) {
    val ctx = LocalContext.current.applicationContext
    val pal = T.pal
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (progress == null) onDismiss() },
        containerColor = pal.paper,
        title = { Text("Update to ${info.versionName}", style = display(24.sp)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (info.notes.isNotBlank()) {
                    Text("What's new", style = display(17.sp, color = pal.c("yellow")))
                    Text(info.notes, style = body(16.sp))
                }
                progress?.let { LinearProgressIndicator(progress = { it / 100f }, color = pal.c("green"), trackColor = pal.cell); Text("Downloading… $it%", style = body(15.sp)) }
                error?.let { Text(it, style = body(15.sp, color = pal.c("red"))) }
                Text("Her progress and settings are kept.", style = body(14.sp, color = pal.muted))
            }
        },
        confirmButton = {
            TextButton(enabled = progress == null, onClick = {
                progress = 0; error = null
                scope.launch {
                    runCatching { Updater.download(ctx, info) { progress = it } }
                        .onSuccess { Updater.install(ctx, it); onDismiss() }
                        .onFailure { error = "Download failed: ${it.message}"; progress = null }
                }
            }) { Text("Update", style = display(18.sp, color = pal.c("green"))) }
        },
        dismissButton = { TextButton(enabled = progress == null, onClick = onDismiss) { Text("Later", style = display(18.sp, color = pal.muted)) } },
    )
}
