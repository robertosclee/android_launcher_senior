package com.robertosclee.seniorlauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.robertosclee.seniorlauncher.actions.AppCache
import com.robertosclee.seniorlauncher.i18n.Strings

/** Every installed app with a checkbox: which ones the Apps screen shows. */
@Composable
internal fun MultiAppPickerDialog(
    strings: Strings,
    initial: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val iconPx = with(LocalDensity.current) { APP_ICON_SIZE.roundToPx() }
    LaunchedEffect(Unit) { AppCache.refresh(context, iconPx) }
    val apps = AppCache.apps.collectAsState().value.orEmpty()
    var chosen by remember { mutableStateOf(initial) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(20.dp)) {
                Text(strings.chooseAllApps, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Row {
                    TextButton(onClick = { chosen = chosen + apps.map { it.packageName } }) { Text(strings.tickAll) }
                    TextButton(onClick = { chosen = emptySet() }) { Text(strings.tickNone) }
                }
                LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 480.dp)) {
                    items(apps, key = { it.packageName }) { app ->
                        val icon = rememberAppIcon(app.packageName, iconPx)
                        val checked = app.packageName in chosen
                        val toggle = { chosen = if (checked) chosen - app.packageName else chosen + app.packageName }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable(onClick = toggle).padding(vertical = 4.dp),
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { toggle() })
                            if (icon != null) Image(icon, null, Modifier.size(40.dp)) else Spacer(Modifier.size(40.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, fontSize = 18.sp)
                        }
                    }
                }
                Row(Modifier.align(Alignment.End)) {
                    TextButton(onClick = onDismiss) { Text(strings.cancel) }
                    TextButton(onClick = { onSave(chosen) }) { Text(strings.save) }
                }
            }
        }
    }
}
