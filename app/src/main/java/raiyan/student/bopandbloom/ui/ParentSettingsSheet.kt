package raiyan.student.bopandbloom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import raiyan.student.bopandbloom.audio.SynthTimbre
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.WorldType

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ParentSettingsSheet(
    selectedWorld: WorldType,
    selectedAgeMode: AgeMode,
    selectedTimbre: SynthTimbre,
    masterVolume: Float,
    isMuted: Boolean,
    isHalalModeEnabled: Boolean,
    sessionTimerMinutes: Int,
    isAutoRotateEnabled: Boolean,
    isScreenPinned: Boolean,
    showPinningGuidance: Boolean,
    onSelectWorld: (WorldType) -> Unit,
    onSelectAgeMode: (AgeMode) -> Unit,
    onSelectTimbre: (SynthTimbre) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onMuteToggle: (Boolean) -> Unit,
    onToggleHalalMode: (Boolean) -> Unit,
    onSelectSessionTimer: (Int) -> Unit,
    onToggleAutoRotate: (Boolean) -> Unit,
    onPinScreenForBaby: () -> Unit,
    onUnpinScreen: () -> Unit,
    onExitApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Parent Controls",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Customize play world, age adaptation, halal audio mode, sound, and screen locking.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))

            // 1. World Selector
            Text(
                text = "Play & Learn World",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorldType.entries.forEach { world ->
                    FilterChip(
                        selected = world == selectedWorld,
                        onClick = { onSelectWorld(world) },
                        label = { Text(world.title) }
                    )
                }
            }
            Text(
                text = selectedWorld.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // 2. Auto-Rotate Worlds Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Rotate Worlds",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Gently switch world scenes every 45 seconds",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isAutoRotateEnabled,
                    onCheckedChange = onToggleAutoRotate
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 3. Developmental Age Mode
            Text(
                text = "Visual & Learning Mode",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AgeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == selectedAgeMode,
                        onClick = { onSelectAgeMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }
            Text(
                text = selectedAgeMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // 4. Halal Audio Mode Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Rounded.Mosque, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Halal Audio Mode",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Restricts audio to natural vocal sounds & soft Duff knock percussions (no wind/horn instruments)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = isHalalModeEnabled,
                    onCheckedChange = onToggleHalalMode
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 5. Default Instrument Timbre
            Text(
                text = "Default Instrument Sound",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val availableTimbres = if (isHalalModeEnabled) {
                    listOf(SynthTimbre.SOFT_KNOCK, SynthTimbre.MARIMBA)
                } else {
                    listOf(
                        SynthTimbre.MARIMBA,
                        SynthTimbre.MUSIC_BOX,
                        SynthTimbre.KALIMBA,
                        SynthTimbre.SOFT_KNOCK
                    )
                }
                availableTimbres.forEach { timbre ->
                    FilterChip(
                        selected = timbre == selectedTimbre,
                        onClick = { onSelectTimbre(timbre) },
                        label = {
                            Text(
                                if (timbre == SynthTimbre.SOFT_KNOCK && isHalalModeEnabled) "Duff / Soft Knock"
                                else timbre.name.replace("_", " ")
                                    .lowercase()
                                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 6. Session Timer Options
            Text(
                text = "Session Play Timer",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(0, 5, 10, 15).forEach { min ->
                    FilterChip(
                        selected = min == sessionTimerMinutes,
                        onClick = { onSelectSessionTimer(min) },
                        label = { Text(if (min == 0) "Off" else "$min Min") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 7. Volume & Mute
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sound & Voice",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Switch(
                    checked = !isMuted,
                    onCheckedChange = { enabled -> onMuteToggle(!enabled) }
                )
            }
            Slider(
                value = masterVolume,
                onValueChange = onVolumeChange,
                enabled = !isMuted,
                valueRange = 0.1f..1f
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 8. Baby-Safe Screen Pinning
            if (isScreenPinned) {
                OutlinedButton(
                    onClick = onUnpinScreen,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Rounded.LockOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unpin Screen")
                }
            } else {
                Button(
                    onClick = onPinScreenForBaby,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Rounded.PushPin, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pin Screen for Baby (Prevent Accidental Exit)")
                }
            }

            if (showPinningGuidance && !isScreenPinned) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Screen Pinning is disabled in Android settings. To lock the screen, open Android Settings > Security > App Pinning and turn it ON.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 9. Close / Exit Game Button
            OutlinedButton(
                onClick = onExitApp,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(imageVector = Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Exit Game")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
