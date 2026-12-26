package com.robertosclee.seniorlauncher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robertosclee.seniorlauncher.i18n.SettingsHelp
import com.robertosclee.seniorlauncher.i18n.Strings

// Colours of the settings tabs and sections; all dark enough for white text.
val SectionBlue = Color(0xFF1565C0)
val SectionSky = Color(0xFF0277BD)
val SectionIndigo = Color(0xFF3949AB)
val SectionPurple = Color(0xFF7B1FA2)
val SectionPink = Color(0xFFAD1457)
val SectionRed = Color(0xFFC62828)
val SectionOrange = Color(0xFFC84310)
val SectionAmber = Color(0xFF9A6200)
val SectionGreen = Color(0xFF2E7D32)
val SectionTeal = Color(0xFF00796B)
val SectionBrown = Color(0xFF6D4C41)
val SectionGrey = Color(0xFF455A64)

/** The settings tabs, in the order of [SettingsHelp.tabs]. */
enum class SettingsTab(val icon: ImageVector, val color: Color) {
    LOOK(Icons.Filled.Palette, SectionBlue),
    HOME(Icons.Filled.Home, SectionGreen),
    TILES(Icons.Filled.Dashboard, SectionOrange),
    CONTACTS(Icons.Filled.People, SectionTeal),
    PHOTOS(Icons.Filled.PhotoLibrary, SectionPink),
    TIME_WEATHER(Icons.Filled.WbSunny, SectionSky),
    SOUND(Icons.AutoMirrored.Filled.VolumeUp, SectionPurple),
    REMINDERS(Icons.Filled.Alarm, SectionAmber),
    SAFETY(Icons.Filled.Sos, SectionRed),
    REPORTS(Icons.Filled.LocationOn, SectionIndigo),
    REMOTE(Icons.Filled.SettingsRemote, SectionBrown),
    SYSTEM(Icons.Filled.Build, SectionGrey),
}

private const val TABS_PER_ROW = 4

/** Back button, search box and all tabs at once, in rows, so that nothing is hidden off the screen. */
@Composable
fun SettingsHeader(
    tab: SettingsTab,
    strings: Strings,
    query: String,
    onQuery: (String) -> Unit,
    onSelect: (SettingsTab) -> Unit,
    onClose: () -> Unit,
) {
    val names = SettingsHelp.tabs(strings.locale)
    Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
            }
            SettingsSearchBox(query, strings, Modifier.weight(1f).padding(end = 4.dp), onQuery)
        }
        // The results get the room of the tabs.
        if (query.isBlank()) Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingsTab.entries.chunked(TABS_PER_ROW).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { TabButton(it, names[it.ordinal], selected = it == tab, Modifier.weight(1f)) { onSelect(it) } }
                }
            }
        }
    }
}

@Composable
private fun TabButton(tab: SettingsTab, name: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color = if (selected) Color.White else onPage(tab.color)
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) tab.color else tinted(tab.color))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(tab.icon, null, tint = color, modifier = Modifier.size(24.dp))
        Text(
            name,
            color = color,
            // Does not grow with the text size, so that every name keeps fitting.
            fontSize = with(LocalDensity.current) { 13.dp.toSp() },
            lineHeight = with(LocalDensity.current) { 17.dp.toSp() },
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * One group of settings: a bar in [color] with the name, and the settings on a light tint of it.
 * Buttons, switches and chips inside have the same colour.
 */
@Composable
fun SettingsSection(
    title: String,
    help: String?,
    icon: ImageVector,
    color: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Outlined for a moment when a search opened the section as a whole.
    val found = LocalFoundSetting.current?.let { it.section == title && it.spot == title } == true
    val outline by animateColorAsState(
        MaterialTheme.colorScheme.onSurface.copy(alpha = if (found) 1f else 0f),
        tween(if (found) 200 else 900),
        label = "found",
    )
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(tinted(color)).border(4.dp, outline, shape)) {
        Row(
            Modifier.fillMaxWidth().background(color).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Text(title, color = Color.White, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
        }
        val accent = onPage(color)
        val scheme = MaterialTheme.colorScheme
        MaterialTheme(
            colorScheme = scheme.copy(
                primary = accent,
                onPrimary = if (LocalSkin.current.light) Color.White else Color(0xFF14161A),
                // Chosen chips
                secondaryContainer = color,
                onSecondaryContainer = Color.White,
            ),
        ) {
            CompositionLocalProvider(LocalSectionTitle provides title) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    if (help != null) HelpText(help)
                    content()
                }
            }
        }
    }
}

/** [color] as a faint background on the page. */
@Composable
private fun tinted(color: Color): Color =
    color.copy(alpha = if (LocalSkin.current.light) 0.09f else 0.22f).compositeOver(MaterialTheme.colorScheme.surface)

/** [color] for text and icons on the page: lighter in the dark version. */
@Composable
internal fun onPage(color: Color): Color = if (LocalSkin.current.light) color else lerp(color, Color.White, 0.55f)

@Composable
fun allowedColor(): Color = onPage(SectionGreen)

@Composable
fun dangerColor(): Color = onPage(SectionRed)
