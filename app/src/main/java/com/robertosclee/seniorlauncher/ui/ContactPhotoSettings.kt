package com.robertosclee.seniorlauncher.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.background.PhotoRepoSync
import com.robertosclee.seniorlauncher.config.ConfigRepository
import com.robertosclee.seniorlauncher.config.LauncherConfig
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.i18n.ContactPhotoStrings
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.photos.ContactPhotos
import com.robertosclee.seniorlauncher.photos.CutResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PhotoShape = RoundedCornerShape(12.dp)

/** The photo of a contact as chosen in Settings; follows changes right away. */
@Composable
fun rememberContactPhoto(contactId: Long?): ImageBitmap? {
    val library = ContactPhotos.get(LocalContext.current)
    val choices by library.choices.collectAsState()
    val choice = choices[contactId]
    return remember(contactId, choice) { contactId?.let { library.photoOf(it, choice) } }
}

/** One row per contact on the Contacts screen; tap it to choose the photo. */
@Composable
fun ContactPhotoChooser(config: LauncherConfig, strings: Strings) {
    val s = ContactPhotoStrings.of(strings.locale)
    val library = ContactPhotos.get(LocalContext.current)
    val choices by library.choices.collectAsState()
    val favorites by rememberFavorites(config.showFavorites)
    val people = contactPeople(contactTiles(favorites, config))
    var choosing by remember { mutableStateOf<Pair<Long, String>?>(null) }

    if (people.isEmpty()) HelpText(s.noContacts)
    people.forEach { (id, name) ->
        Row(
            Modifier.fillMaxWidth().clip(PhotoShape).clickable { choosing = id to name },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PhotoBox(rememberContactPhoto(id), Modifier.size(64.dp))
            Column(Modifier.weight(1f)) {
                Text(name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                HelpText(if (id in choices) s.fromLibrary else s.fromContacts)
            }
            Icon(Icons.Filled.Edit, s.photoFor.format(name))
        }
    }

    choosing?.let { (id, name) ->
        ChoosePhotoDialog(id, name, choices[id], library, s, strings) { choosing = null }
    }
}

/** Contact id and name of everyone, once per person. */
internal fun contactPeople(tiles: List<Tile>): List<Pair<Long, String>> =
    tiles.mapNotNull { tile -> tile.contactId?.let { it to tile.label } }.distinctBy { it.first }

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun ChoosePhotoDialog(
    contactId: Long,
    name: String,
    chosen: String?,
    library: ContactPhotos,
    s: ContactPhotoStrings,
    strings: Strings,
    onDismiss: () -> Unit,
) {
    val photos by library.photos.collectAsState()
    val own = remember(contactId) { library.photoOf(contactId, null) }
    val pick: (String?) -> Unit = { library.choose(contactId, it); onDismiss() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.photoFor.format(name)) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(s.fromContacts, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                PhotoBox(own, Modifier.size(76.dp).clickable { pick(null) }, selected = chosen == null)
                Text(s.fromLibrary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (photos.isEmpty()) HelpText(s.empty)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    photos.forEach { photo ->
                        LibraryPhoto(library, photo, Modifier.size(76.dp).clickable { pick(photo) }, selected = photo == chosen)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
    )
}

/** The photos themselves: add pictures (sheets are cut into separate photos), tap one to remove it. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
fun PhotoLibrarySettings(config: LauncherConfig, strings: Strings) {
    val context = LocalContext.current
    val s = ContactPhotoStrings.of(strings.locale)
    val library = ContactPhotos.get(context)
    val photos by library.photos.collectAsState()
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    /** Sheets that wait for the choice between separate photos and one photo. */
    var sheets by remember { mutableStateOf(emptyList<CutResult>()) }
    var removing by remember { mutableStateOf<String?>(null) }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    suspend fun add(bitmaps: List<Bitmap>) {
        val added = runCatching { library.add(bitmaps).added }.getOrElse { return toast(s.cannotSave) }
        toast(if (added == 0) s.alreadyThere else s.added.format(added))
    }

    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        working = true
        scope.launch {
            try {
                val single = mutableListOf<Bitmap>()
                for (uri in uris) {
                    val result = library.cut(uri)
                    when {
                        result == null -> toast(s.cannotRead)
                        result.cut.isEmpty() -> single += result.whole
                        else -> sheets = sheets + result
                    }
                }
                if (single.isNotEmpty()) add(single)
            } finally {
                working = false
            }
        }
    }

    if (photos.isEmpty()) HelpText(s.empty)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEach { photo -> LibraryPhoto(library, photo, Modifier.size(76.dp).clickable { removing = photo }) }
    }
    Button(onClick = { pickImages.launch("image/*") }, enabled = !working) {
        Icon(Icons.Filled.AddPhotoAlternate, null)
        Text(if (working) s.working else s.add, fontSize = 18.sp, modifier = Modifier.padding(start = 8.dp))
    }

    sheets.firstOrNull()?.let { sheet ->
        val finish: (List<Bitmap>) -> Unit = { bitmaps ->
            sheets = sheets.drop(1)
            if (bitmaps.isNotEmpty()) scope.launch { add(bitmaps) }
        }
        SheetDialog(sheet, s, strings, finish)
    }

    removing?.let { photo ->
        val choices by library.choices.collectAsState()
        val favorites by rememberFavorites(config.showFavorites)
        val users = contactPeople(contactTiles(favorites, config)).filter { choices[it.first] == photo }.map { it.second }
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(s.remove) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LibraryPhoto(library, photo, Modifier.size(200.dp))
                    if (users.isNotEmpty()) Text(s.usedBy.format(users.joinToString(", ")), fontSize = 16.sp)
                }
            },
            confirmButton = { TextButton(onClick = { library.remove(photo); removing = null }) { Text(strings.delete, color = dangerColor()) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(strings.cancel) } },
        )
    }
}

/** Repository name and token, with a button to save them and download right away. */
@Composable
fun PhotoRepoSettings(config: LauncherConfig, strings: Strings, repo: ConfigRepository) {
    val context = LocalContext.current
    val s = ContactPhotoStrings.of(strings.locale)
    val saved = config.contactPhotoRepo
    val scope = rememberCoroutineScope()
    var name by remember(saved) { mutableStateOf(PhotoRepoSync.repositoryOf(saved)) }
    var token by remember(saved) { mutableStateOf(PhotoRepoSync.tokenOf(saved)) }
    var result by remember { mutableStateOf(PhotoRepoSync.lastResult(context)) }
    var working by remember { mutableStateOf(false) }

    KeyField(name, s.repoName, "owner/photos") { name = it }
    KeyField(token, s.repoToken, "github_pat_…") { token = it }
    Button(
        enabled = !working,
        onClick = {
            val target = if (name.isBlank()) null else PhotoRepoSync.target(name, token)
            if (target == null && name.isNotBlank()) {
                Toast.makeText(context, s.repoWrong, Toast.LENGTH_LONG).show()
                return@Button
            }
            repo.update { it.copy(contactPhotoRepo = target) }
            if (target != null) scope.launch {
                working = true
                try {
                    result = PhotoRepoSync.sync(context, again = true)
                } finally {
                    working = false
                }
            }
        },
    ) { Text(if (working) "…" else s.repoDownload, fontSize = 18.sp) }
    if (saved != null) HelpText("${strings.lastRun}: ${result ?: "–"}")
}

@Composable
internal fun KeyField(value: String, label: String, example: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { typed -> onChange(typed.filterNot { it.isWhitespace() }) },
        label = { Text(label) },
        placeholder = { Text(example) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Shows the photos that were cut out of a sheet, before they are added. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun SheetDialog(sheet: CutResult, s: ContactPhotoStrings, strings: Strings, onDone: (List<Bitmap>) -> Unit) {
    AlertDialog(
        onDismissRequest = { onDone(emptyList()) },
        title = { Text(s.sheetFound.format(sheet.cut.size)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sheet.cut.forEach { PhotoBox(remember(it) { it.asImageBitmap() }, Modifier.size(76.dp)) }
                }
            }
        },
        confirmButton = { Button(onClick = { onDone(sheet.cut) }) { Text(s.addSeparately) } },
        dismissButton = {
            Row {
                TextButton(onClick = { onDone(emptyList()) }) { Text(strings.cancel) }
                TextButton(onClick = { onDone(listOf(sheet.whole)) }) { Text(s.addWhole) }
            }
        },
    )
}

@Composable
private fun LibraryPhoto(library: ContactPhotos, photo: String, modifier: Modifier, selected: Boolean = false) {
    val image by produceState<ImageBitmap?>(null, photo) { value = withContext(Dispatchers.IO) { library.load(photo) } }
    PhotoBox(image, modifier, selected)
}

/** A square photo, or a person icon when there is none. */
@Composable
private fun PhotoBox(image: ImageBitmap?, modifier: Modifier, selected: Boolean = false) {
    Box(
        Modifier
            .clip(PhotoShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(if (selected) 4.dp else 0.dp, if (selected) allowedColor() else Color.Transparent, PhotoShape)
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(image, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Filled.Person, null, modifier = Modifier.fillMaxSize(0.7f))
        }
    }
}
