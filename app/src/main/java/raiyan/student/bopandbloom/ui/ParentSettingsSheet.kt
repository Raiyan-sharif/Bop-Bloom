package raiyan.student.bopandbloom.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import raiyan.student.bopandbloom.audio.SynthTimbre
import raiyan.student.bopandbloom.model.AgeMode
import raiyan.student.bopandbloom.model.DisplayMode
import raiyan.student.bopandbloom.model.VoiceGender
import raiyan.student.bopandbloom.model.WorldType
import raiyan.student.bopandbloom.ui.theme.ParentControlsTheme

// Two columns need roughly 340 dp each; the header puts Exit App beside the title only when it fits
private val WideLayoutMinWidth = 720.dp
private val RoomyHeaderMinWidth = 560.dp
private val ContentMaxWidth = 1080.dp
private const val WORLD_TILE_COLUMNS = 3
private val ShortScreenMaxHeight = 480.dp
private val VoiceTimeLimits = listOf(0, 60, 120, 180)
private val SessionTimerChoices = listOf(0, 5, 10, 15)

@OptIn(ExperimentalMaterial3Api::class)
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
    ParentControlsTheme {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val singleScroll = rememberScrollState()
        val leftScroll = rememberScrollState()
        val rightScroll = rememberScrollState()
        // A phone held sideways is only about 400 dp tall, so every dp above the settings counts
        val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
        val isShortScreen = windowHeight < ShortScreenMaxHeight

        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            sheetMaxWidth = Dp.Unspecified,
            containerColor = MaterialTheme.colorScheme.background,
            dragHandle = if (isShortScreen) null else ({ SheetHandle() })
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= WideLayoutMinWidth
                val isRoomyHeader = maxWidth >= RoomyHeaderMinWidth
                // Derived, so the header recomposes when scrolling starts or stops, not on every pixel
                val isScrolled by remember(isWide) {
                    derivedStateOf {
                        if (isWide) leftScroll.value > 0 || rightScroll.value > 0 else singleScroll.value > 0
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = ContentMaxWidth)
                        .fillMaxWidth()
                ) {
                    // The header stays put while the settings scroll, so Exit and Close are always in reach
                    ParentHeader(
                        summary = "${selectedWorld.title} · ${selectedAgeMode.label} · " +
                            if (isMuted) "Sound off" else "Sound on",
                        isRoomy = isRoomyHeader,
                        isShort = isShortScreen,
                        showDivider = isScrolled,
                        onExitApp = onExitApp,
                        onDismiss = onDismiss
                    )

                    val playCards: @Composable () -> Unit = {
                        PlayWorldCard(
                            selectedWorld = selectedWorld,
                            selectedDisplayMode = selectedDisplayMode,
                            needsVoiceInstall = needsVoiceInstall,
                            onSelectWorld = onSelectWorld,
                            onSelectDisplayMode = onSelectDisplayMode,
                            onInstallVoice = onInstallVoice
                        )
                        LearningModeCard(
                            selectedAgeMode = selectedAgeMode,
                            voiceTimeLimitSeconds = voiceTimeLimitSeconds,
                            isMicrophoneAllowed = isMicrophoneAllowed,
                            voiceProblem = voiceProblem,
                            onSelectAgeMode = onSelectAgeMode,
                            onSelectVoiceTimeLimit = onSelectVoiceTimeLimit,
                            onAllowMicrophone = onAllowMicrophone
                        )
                    }
                    val audioCards: @Composable () -> Unit = {
                        SoundCard(
                            masterVolume = masterVolume,
                            isMuted = isMuted,
                            selectedVoiceGender = selectedVoiceGender,
                            onVolumeChange = onVolumeChange,
                            onMuteToggle = onMuteToggle,
                            onSelectVoiceGender = onSelectVoiceGender
                        )
                        MusicCard(
                            isMuted = isMuted,
                            isHalalModeEnabled = isHalalModeEnabled,
                            isIslamicMusicEnabled = isIslamicMusicEnabled,
                            musicVolume = musicVolume,
                            selectedTimbre = selectedTimbre,
                            onToggleHalalMode = onToggleHalalMode,
                            onToggleIslamicMusic = onToggleIslamicMusic,
                            onMusicVolumeChange = onMusicVolumeChange,
                            onSelectTimbre = onSelectTimbre
                        )
                        TimeAndSafetyCard(
                            isAutoRotateEnabled = isAutoRotateEnabled,
                            sessionTimerMinutes = sessionTimerMinutes,
                            isScreenPinned = isScreenPinned,
                            showPinningGuidance = showPinningGuidance,
                            onToggleAutoRotate = onToggleAutoRotate,
                            onSelectSessionTimer = onSelectSessionTimer,
                            onPinScreenForBaby = onPinScreenForBaby,
                            onUnpinScreen = onUnpinScreen,
                            onReplayTutorial = {
                                onReplayTutorial()
                                onDismiss()
                            }
                        )
                    }

                    if (isWide) {
                        // Each column scrolls on its own, so a short column never leaves a blank half
                        Row(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            ScrollingColumn(leftScroll, Modifier.weight(1f)) { playCards() }
                            ScrollingColumn(rightScroll, Modifier.weight(1f)) { audioCards() }
                        }
                    } else {
                        ScrollingColumn(
                            state = singleScroll,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(horizontal = 20.dp)
                        ) {
                            playCards()
                            audioCards()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScrollingColumn(
    state: ScrollState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .verticalScroll(state)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        content()
        Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

@Composable
private fun SheetHandle() {
    Spacer(
        modifier = Modifier
            .padding(top = 10.dp, bottom = 4.dp)
            .size(width = 36.dp, height = 4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun ParentHeader(
    summary: String,
    isRoomy: Boolean,
    isShort: Boolean,
    showDivider: Boolean,
    onExitApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val dividerColor by animateColorAsState(
        targetValue = if (showDivider) scheme.outlineVariant else Color.Transparent,
        label = "headerDivider"
    )
    val exitButton: @Composable () -> Unit = {
        FilledTonalButton(
            onClick = onExitApp,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = scheme.errorContainer,
                contentColor = scheme.onErrorContainer
            )
        ) {
            Icon(imageVector = Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Exit App")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = if (isShort) 0.dp else 4.dp, bottom = if (isShort) 4.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (isShort) 40.dp else 48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Parent Controls",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isRoomy) exitButton()
            IconButton(onClick = onDismiss) {
                Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close")
            }
        }
        if (!isRoomy) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { exitButton() }
        }
    }
    HorizontalDivider(color = dividerColor)
}

@Composable
private fun PlayWorldCard(
    selectedWorld: WorldType,
    selectedDisplayMode: DisplayMode,
    needsVoiceInstall: Boolean,
    onSelectWorld: (WorldType) -> Unit,
    onSelectDisplayMode: (DisplayMode) -> Unit,
    onInstallVoice: () -> Unit
) {
    SettingsCard(title = "Play & Learn World", icon = Icons.Rounded.SportsEsports, accent = Accent.SKY) {
        ChoiceGrid(items = WorldType.entries, columns = WORLD_TILE_COLUMNS) { world, tileModifier ->
            ChoiceTile(
                symbol = world.emoji,
                title = world.title,
                selected = world == selectedWorld,
                onClick = { onSelectWorld(world) },
                modifier = tileModifier
            )
        }
        HintText(selectedWorld.subtitle)

        if (needsVoiceInstall) {
            NoticeBanner(
                text = "The native ${selectedWorld.title.substringBefore(' ')} voice is not installed on this " +
                    "device, so letters are shown without sound. Install the voice data for native pronunciation.",
                kind = NoticeKind.WARNING,
                action = {
                    Button(onClick = onInstallVoice) {
                        Icon(imageVector = Icons.Rounded.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Install voice data")
                    }
                }
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        SettingLabel("Letters & Colors Display")
        SegmentedChoice(
            options = DisplayMode.entries,
            selected = selectedDisplayMode,
            label = { it.label },
            onSelect = onSelectDisplayMode
        )
        HintText(
            "${selectedDisplayMode.description} Applies to the English, Bengali and Arabic alphabets and Color Rain."
        )
    }
}

@Composable
private fun LearningModeCard(
    selectedAgeMode: AgeMode,
    voiceTimeLimitSeconds: Int,
    isMicrophoneAllowed: Boolean,
    voiceProblem: String,
    onSelectAgeMode: (AgeMode) -> Unit,
    onSelectVoiceTimeLimit: (Int) -> Unit,
    onAllowMicrophone: () -> Unit
) {
    SettingsCard(title = "Age & Learning Mode", icon = Icons.Rounded.ChildCare, accent = Accent.MINT) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AgeMode.entries.forEach { mode ->
                OptionCard(
                    title = mode.label,
                    description = mode.description,
                    selected = mode == selectedAgeMode,
                    onClick = { onSelectAgeMode(mode) }
                )
            }
        }

        if (selectedAgeMode == AgeMode.PRESCHOOL_2_PLUS) {
            SayItGamePanel(
                voiceTimeLimitSeconds = voiceTimeLimitSeconds,
                isMicrophoneAllowed = isMicrophoneAllowed,
                voiceProblem = voiceProblem,
                onSelectVoiceTimeLimit = onSelectVoiceTimeLimit,
                onAllowMicrophone = onAllowMicrophone
            )
        }
    }
}

@Composable
private fun SayItGamePanel(
    voiceTimeLimitSeconds: Int,
    isMicrophoneAllowed: Boolean,
    voiceProblem: String,
    onSelectVoiceTimeLimit: (Int) -> Unit,
    onAllowMicrophone: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.background)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(imageVector = Icons.Rounded.Mic, contentDescription = null, tint = scheme.primary)
            Text(
                text = "Say It Game",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface
            )
        }
        HintText(
            "Your child says the letters or numbers in the English, Bengali and Arabic alphabets and in " +
                "Bubble Pop & Count. Each one said correctly turns green and scores a point. " +
                "Tapping a tile says it aloud."
        )

        SettingLabel("Round time limit")
        SegmentedChoice(
            options = VoiceTimeLimits,
            selected = voiceTimeLimitSeconds,
            label = { seconds -> if (seconds == 0) "No limit" else "${seconds / 60} Min" },
            onSelect = onSelectVoiceTimeLimit
        )

        if (!isMicrophoneAllowed) {
            NoticeBanner(
                text = "The microphone is off, so the game cannot hear your child.",
                kind = NoticeKind.WARNING,
                action = {
                    Button(onClick = onAllowMicrophone) {
                        Icon(imageVector = Icons.Rounded.Mic, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Allow microphone")
                    }
                }
            )
        } else if (voiceProblem.isNotEmpty()) {
            NoticeBanner(text = "$voiceProblem.", kind = NoticeKind.WARNING)
        } else {
            NoticeBanner(
                text = "Microphone allowed. It listens only while the game is on screen.",
                kind = NoticeKind.OK
            )
        }

        NoticeBanner(
            text = "Tip: the phone hears a few said in a row (\"A, B, C\" or \"1, 2, 3\") much better than a " +
                "single one. A single letter may need to be said twice.",
            kind = NoticeKind.INFO
        )
        HintText(
            "Speech is recognised by the phone's speech service (usually Google's), which may use the " +
                "internet. Background music pauses so your child can be heard."
        )
    }
}

@Composable
private fun SoundCard(
    masterVolume: Float,
    isMuted: Boolean,
    selectedVoiceGender: VoiceGender,
    onVolumeChange: (Float) -> Unit,
    onMuteToggle: (Boolean) -> Unit,
    onSelectVoiceGender: (VoiceGender) -> Unit
) {
    SettingsCard(
        title = "Sound & Voice",
        subtitle = if (isMuted) "Sound is off" else "Game sounds and spoken words",
        icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
        accent = Accent.ROSE,
        switchChecked = !isMuted,
        onSwitchChange = { enabled -> onMuteToggle(!enabled) }
    ) {
        VolumeRow(label = "Volume", value = masterVolume, enabled = !isMuted, onChange = onVolumeChange)

        SettingLabel("Speaking Voice")
        SegmentedChoice(
            options = VoiceGender.entries,
            selected = selectedVoiceGender,
            label = { it.label },
            onSelect = onSelectVoiceGender
        )
        HintText(
            "Male uses a male voice when the phone's speech engine labels one; " +
                "otherwise the same voice is spoken at a lower pitch."
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MusicCard(
    isMuted: Boolean,
    isHalalModeEnabled: Boolean,
    isIslamicMusicEnabled: Boolean,
    musicVolume: Float,
    selectedTimbre: SynthTimbre,
    onToggleHalalMode: (Boolean) -> Unit,
    onToggleIslamicMusic: (Boolean) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onSelectTimbre: (SynthTimbre) -> Unit
) {
    SettingsCard(title = "Music & Audio Style", icon = Icons.Rounded.LibraryMusic, accent = Accent.SKY) {
        SwitchRow(
            icon = Icons.Rounded.Mosque,
            title = "Halal Audio Mode",
            description = "Only natural vocal sounds and soft duff knocks. No wind or horn instruments.",
            checked = isHalalModeEnabled,
            onCheckedChange = onToggleHalalMode
        )

        SettingLabel("Instrument Sound")
        val availableTimbres = if (isHalalModeEnabled) {
            listOf(SynthTimbre.SOFT_KNOCK, SynthTimbre.MARIMBA)
        } else {
            listOf(SynthTimbre.MARIMBA, SynthTimbre.MUSIC_BOX, SynthTimbre.KALIMBA, SynthTimbre.SOFT_KNOCK)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            availableTimbres.forEach { timbre ->
                ChoiceChip(
                    label = timbreLabel(timbre, isHalalModeEnabled),
                    selected = timbre == selectedTimbre,
                    onClick = { onSelectTimbre(timbre) }
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        SwitchRow(
            icon = Icons.Rounded.MusicNote,
            title = "Islamic Music (Nasheed-style)",
            description = "A calm vocal hum with a gentle duff drum at 60 BPM. No instruments or lyrics, " +
                "so it works with Halal Audio Mode, and it lowers while words are spoken.",
            checked = isIslamicMusicEnabled,
            onCheckedChange = onToggleIslamicMusic
        )
        if (isIslamicMusicEnabled) {
            VolumeRow(label = "Music volume", value = musicVolume, enabled = !isMuted, onChange = onMusicVolumeChange)
        }
    }
}

private fun timbreLabel(timbre: SynthTimbre, isHalalModeEnabled: Boolean): String =
    if (timbre == SynthTimbre.SOFT_KNOCK && isHalalModeEnabled) {
        "Duff / Soft Knock"
    } else {
        timbre.name.replace("_", " ")
            .lowercase()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

@Composable
private fun TimeAndSafetyCard(
    isAutoRotateEnabled: Boolean,
    sessionTimerMinutes: Int,
    isScreenPinned: Boolean,
    showPinningGuidance: Boolean,
    onToggleAutoRotate: (Boolean) -> Unit,
    onSelectSessionTimer: (Int) -> Unit,
    onPinScreenForBaby: () -> Unit,
    onUnpinScreen: () -> Unit,
    onReplayTutorial: () -> Unit
) {
    SettingsCard(title = "Play Time & Safety", icon = Icons.Rounded.Timer, accent = Accent.MINT) {
        SwitchRow(
            icon = Icons.Rounded.Autorenew,
            title = "Auto-Rotate Worlds",
            description = "Gently switch world scenes every 45 seconds",
            checked = isAutoRotateEnabled,
            onCheckedChange = onToggleAutoRotate
        )

        SettingLabel("Session Play Timer")
        SegmentedChoice(
            options = SessionTimerChoices,
            selected = sessionTimerMinutes,
            label = { minutes -> if (minutes == 0) "Off" else "$minutes Min" },
            onSelect = onSelectSessionTimer
        )
        HintText("When time is up, play ends with a calm \u201CAll Done Playing!\u201D screen.")

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (isScreenPinned) {
            OutlinedButton(onClick = onUnpinScreen, modifier = Modifier.fillMaxWidth()) {
                Icon(imageVector = Icons.Rounded.LockOpen, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Unpin Screen")
            }
            HintText("The screen is pinned, so your child cannot leave the app by accident.")
        } else {
            Button(onClick = onPinScreenForBaby, modifier = Modifier.fillMaxWidth()) {
                Icon(imageVector = Icons.Rounded.PushPin, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pin Screen for Baby")
            }
            HintText("Locks the app on screen to prevent accidental exit.")
        }
        if (showPinningGuidance && !isScreenPinned) {
            NoticeBanner(
                text = "Screen Pinning is disabled in Android settings. To lock the screen, open Android " +
                    "Settings > Security > App Pinning and turn it ON.",
                kind = NoticeKind.WARNING
            )
        }

        OutlinedButton(onClick = onReplayTutorial, modifier = Modifier.fillMaxWidth()) {
            Icon(imageVector = Icons.Rounded.School, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Replay Baby Tutorial")
        }
    }
}
