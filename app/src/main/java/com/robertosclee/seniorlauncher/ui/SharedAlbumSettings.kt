package com.robertosclee.seniorlauncher.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.config.ConfigRepository
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.i18n.SharedAlbumStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.photos.GoogleAlbumPage
import com.robertosclee.seniorlauncher.photos.SharedAlbums
import kotlinx.coroutines.launch

/** The shared albums in the slideshow: what is in them, add, remove, and read them now. */
@Composable
fun SharedAlbumSettings(config: LauncherConfig, strings: Strings, repo: ConfigRepository) {
    val context = LocalContext.current
    val s = SharedAlbumStrings.of(strings.locale)
    val library = remember { SharedAlbums.get(context) }
    val albums by library.albums.collectAsState()
    val scope = rememberCoroutineScope()
    var typed by remember { mutableStateOf("") }
    var reading by remember { mutableStateOf(false) }
    val read: (List<String>) -> Unit = { links ->
        scope.launch {
            reading = true
            try {
                library.sync(links)
            } finally {
                reading = false
            }
        }
    }

    config.photoAlbums.forEach { link ->
        val album = albums.firstOrNull { it.link == link }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(album?.title ?: link.removePrefix("https://"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                HelpText(
                    listOfNotNull(
                        album?.takeIf { it.readAt > 0 }?.let { s.count.format(it.photos.size) },
                        album?.error?.let(s::error),
                    ).joinToString(". ").ifEmpty { if (reading) s.reading else s.waiting },
                )
            }
            IconButton(onClick = { repo.update { c -> c.copy(photoAlbums = c.photoAlbums - link) } }) {
                Icon(Icons.Filled.Delete, strings.delete)
            }
        }
    }
    OutlinedTextField(
        value = typed,
        onValueChange = { typed = it },
        label = { Text(s.link) },
        placeholder = { Text("https://photos.app.goo.gl/…") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        enabled = !reading && typed.isNotBlank(),
        onClick = {
            val link = GoogleAlbumPage.findLink(typed)
            if (link == null) {
                Toast.makeText(context, s.wrongLink, Toast.LENGTH_LONG).show()
                return@Button
            }
            repo.update { it.copy(photoAlbums = (it.photoAlbums + link).distinct()) }
            typed = ""
            read(listOf(link))
        },
    ) { Text(s.add, fontSize = 18.sp) }
    if (config.photoAlbums.isNotEmpty()) {
        OutlinedButton(enabled = !reading, onClick = { read(config.photoAlbums) }) {
            Text(if (reading) s.reading else s.refresh)
        }
    }
}
