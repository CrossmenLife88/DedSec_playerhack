package com.example.dedsec_playerhack.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Settings model — persist via whatever DataStore/Room prefs you already use
 * for the star/delete window's isPinned-style state.
 */
data class PlayerSettingsState(
    val equalizerAboveMiniPlayer: Boolean = false,
    val tallFolderRows: Boolean = false,
)

/**
 * Settings floating window, same overlay pattern as the star/delete popup:
 * full-screen clickable scrim to dismiss, centered 280dp bordered box,
 * ">> " header with "[X]" close, cAccent for header/accents.
 *
 * Opened on long-press of ">> DEDSEC_PLAYER.BAT" (5-tap easter egg is unchanged).
 */
@Composable
fun SettingsWindow(
    settings: PlayerSettingsState,
    cAccent: Color,
    onEqualizerAboveMiniPlayerChange: (Boolean) -> Unit,
    onTallFolderRowsChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var page by remember { mutableStateOf(0) }
    val pageCount = 2 // bump as more settings pages get added

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onDismiss() }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .width(280.dp)
                .border(1.dp, Color.White)
                .background(Color.Black)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { }
                .padding(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ">> SETTINGS.CFG",
                        style = MaterialTheme.typography.titleMedium,
                        color = cAccent
                    )
                    Text(
                        text = "[X]",
                        color = cAccent,
                        modifier = Modifier
                            .clickable { onDismiss() }
                            .padding(4.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                AnimatedContent(
                    targetState = page,
                    label = "settings_page"
                ) { p ->
                    when (p) {
                        0 -> SettingsPageDisplay(
                            settings = settings,
                            onEqualizerAboveMiniPlayerChange = onEqualizerAboveMiniPlayerChange,
                            onTallFolderRowsChange = onTallFolderRowsChange,
                        )
                        else -> SettingsPagePlaceholder("PLAYBACK.CFG")
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "<",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (page > 0) cAccent else Color.DarkGray,
                        modifier = Modifier
                            .clickable(enabled = page > 0) { page-- }
                            .padding(8.dp)
                    )
                    Text(
                        text = "${page + 1}/$pageCount",
                        color = Color.Gray,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = ">",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (page < pageCount - 1) cAccent else Color.DarkGray,
                        modifier = Modifier
                            .clickable(enabled = page < pageCount - 1) { page++ }
                            .padding(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsPageDisplay(
    settings: PlayerSettingsState,
    onEqualizerAboveMiniPlayerChange: (Boolean) -> Unit,
    onTallFolderRowsChange: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "DISPLAY.CFG",
            color = Color.Gray,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))

        SettingsToggleRow(
            label = "EQUALIZER // MINI PLAYER",
            checked = settings.equalizerAboveMiniPlayer,
            onCheckedChange = onEqualizerAboveMiniPlayerChange,
        )

        SettingsToggleRow(
            label = "FOLDER ROWS // TALL COVERS",
            checked = settings.tallFolderRows,
            onCheckedChange = onTallFolderRowsChange,
        )
    }
}

@Composable
private fun SettingsPagePlaceholder(label: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, color = Color.Gray, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        Text(text = "// nothing here yet", color = Color.DarkGray)
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color.DarkGray,
                uncheckedThumbColor = Color.Gray,
                uncheckedTrackColor = Color.Black,
            ),
        )
    }
}