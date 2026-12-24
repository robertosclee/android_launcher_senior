package com.robertosclee.seniorlauncher.ui

import android.widget.Toast
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.background.PhotoRepoSync
import com.robertosclee.seniorlauncher.background.SettingsBackup
import com.robertosclee.seniorlauncher.config.ConfigRepository
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.i18n.ContactPhotoStrings
import com.robertosclee.seniorlauncher.i18n.SettingsBackupStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import kotlinx.coroutines.launch

/** Repository name and token, with a button that saves the settings there without secrets. */
@Composable
fun SettingsBackupSettings(config: LauncherConfig, strings: Strings, repo: ConfigRepository) {
    val context = LocalContext.current
    val fields = ContactPhotoStrings.of(strings.locale)
    val saved = config.settingsRepo
    val scope = rememberCoroutineScope()
    var name by remember(saved) { mutableStateOf(PhotoRepoSync.repositoryOf(saved)) }
    var token by remember(saved) { mutableStateOf(PhotoRepoSync.tokenOf(saved)) }
    var result by remember { mutableStateOf(SettingsBackup.lastResult(context)) }
    var working by remember { mutableStateOf(false) }

    KeyField(name, fields.repoName, "owner/launcher-settings") { name = it }
    KeyField(token, fields.repoToken, "github_pat_…") { token = it }
    Button(
        enabled = !working,
        onClick = {
            val target = if (name.isBlank()) null else PhotoRepoSync.target(name, token)
            if (target == null && name.isNotBlank()) {
                Toast.makeText(context, fields.repoWrong, Toast.LENGTH_LONG).show()
                return@Button
            }
            repo.update { it.copy(settingsRepo = target) }
            if (target != null) scope.launch {
                working = true
                try {
                    result = SettingsBackup.save(context)
                } finally {
                    working = false
                }
            }
        },
    ) { Text(if (working) "…" else SettingsBackupStrings.of(strings.locale).save, fontSize = 18.sp) }
    if (saved != null) HelpText("${strings.lastRun}: ${result ?: "–"}")
}
