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
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.School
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
import raiyan.student.bopandbloom.model.DisplayMode
import raiyan.student.bopandbloom.model.VoiceGender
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
    isIslamicMusicEnabled: Boolean,
    musicVolume: Float,
    selectedVoiceGender: VoiceGender,
    selectedDisplayMode: DisplayMode,
    voiceTimeLimitSeconds: Int,
    isMicrophoneAllowed: Boolean,
    voiceProblem: String,
    needsVoiceInstall: Boolean,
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
    onToggleIslamicMusic: (Boolean) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onSelectVoiceGender: (VoiceGender) -> Unit,
    onSelectDisplayMode: (DisplayMode) -> Unit,
    onSelectVoiceTimeLimit: (Int) -> Unit,
    onAllowMicrophone: () -> Unit,
    onInstallVoice: () -> Unit,
    onReplayTutorial: () -> Unit,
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
            // Exit stays in the header so it is visible without scrolling
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Parent Controls",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Customize play world, age adaptation, halal audio mode, Islamic music, sound, and screen locking.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                OutlinedButton(
                    onClick = onExitApp,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Exit App")
                }
            }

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
                        label = { Text("${world.emoji} ${world.title}") }
                    )
                }
            }
            Text(
                text = selectedWorld.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            if (needsVoiceInstall) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "The native ${selectedWorld.title.substringBefore(' ')} voice is not installed on this device, " +
                        "so letters are shown without sound. Install the voice data for native pronunciation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                OutlinedButton(onClick = onInstallVoice, modifier = Modifier.padding(top = 4.dp)) {
                    Text("Install voice data")
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 1b. Floating or show-all display for the alphabet and color worlds
            Text(
                text = "Letters & Colors Display",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DisplayMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == selectedDisplayMode,
                        onClick = { onSelectDisplayMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }
            Text(
                text = "${selectedDisplayMode.description} Applies to the English, Bengali and Arabic alphabets and Color Rain.",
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
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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

            if (selectedAgeMode == AgeMode.PRESCHOOL_2_PLUS) {
                Spacer(modifier = Modifier.height(14.dp))

                // 3b. "Say it" game for ages 2+
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Rounded.Mic, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Say It Game",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = "In the English, Bengali and Arabic alphabets and in Bubble Pop & Count, your child " +
                        "says the letters or numbers. Each one said correctly turns green and scores a point. " +
                        "Tapping a tile says it aloud.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    text = "Tip: the phone hears a few said in a row (\"A, B, C\" or \"1, 2, 3\") much better " +
                        "than a single one. A single letter may need to be said twice.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Round time limit", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 60, 120, 180).forEach { seconds ->
                        FilterChip(
                            selected = seconds == voiceTimeLimitSeconds,
                            onClick = { onSelectVoiceTimeLimit(seconds) },
                            label = { Text(if (seconds == 0) "No limit" else "${seconds / 60} Min") }
                        )
                    }
                }
                if (!isMicrophoneAllowed) {
                    Text(
                        text = "The microphone is off, so the game cannot hear your child.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Button(onClick = onAllowMicrophone, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(imageVector = Icons.Rounded.Mic, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Allow microphone")
                    }
                } else if (voiceProblem.isNotEmpty()) {
                    Text(
                        text = "$voiceProblem.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                Text(
                    text = "Speech is recognised by the phone's speech service (usually Google's), which may use " +
                        "the internet. The microphone is on only while this game is on screen, and background " +
                        "music pauses so your child can be heard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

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

            // 4b. Islamic Music (calm, voice + duff only)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Rounded.MusicNote, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Islamic Music (Nasheed-style)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Calm background of a soft vocal hum and gentle duff drum at 60 BPM. " +
                                "No instruments or lyrics, so it works with Halal Audio Mode, and it lowers while words are spoken.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = isIslamicMusicEnabled,
                    onCheckedChange = onToggleIslamicMusic
                )
            }
            if (isIslamicMusicEnabled) {
                Text(
                    text = "Music volume",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Slider(
                    value = musicVolume,
                    onValueChange = onMusicVolumeChange,
                    enabled = !isMuted,
                    valueRange = 0.1f..1f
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

            Spacer(modifier = Modifier.height(12.dp))

            // 7b. Speaking voice (female or male)
            Text(
                text = "Speaking Voice",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VoiceGender.entries.forEach { gender ->
                    FilterChip(
                        selected = gender == selectedVoiceGender,
                        onClick = { onSelectVoiceGender(gender) },
                        label = { Text(gender.label) }
                    )
                }
            }
            Text(
                text = "Male uses a male voice when the phone's speech engine labels one; " +
                    "otherwise the same voice is spoken at a lower pitch.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 8a. Replay the first-run tutorials
            OutlinedButton(
                onClick = {
                    onReplayTutorial()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(imageVector = Icons.Rounded.School, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Replay Baby Tutorial")
            }

            Spacer(modifier = Modifier.height(12.dp))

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

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
