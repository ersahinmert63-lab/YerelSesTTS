package com.antigravity.yerelses.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.yerelses.model.ExpressionLevel
import com.antigravity.yerelses.model.ModelDownloadState
import com.antigravity.yerelses.model.PronunciationRule
import com.antigravity.yerelses.model.QualityPreset
import com.antigravity.yerelses.model.ScenePreset
import com.antigravity.yerelses.model.YerelVoice
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BgObsidian = Color(0xFF080A11)
private val CardBg = Color(0xFF111522)
private val PillBg = Color(0xFF181D2E)
private val BorderSoft = Color(0x1DFFFFFF)
private val BorderStrong = Color(0x30FFFFFF)
private val TextPrimary = Color(0xFFF1F4FB)
private val TextSecondary = Color(0xFFA0A9C2)
private val TextMuted = Color(0xFF6B758C)
private val Amber = Color(0xFFE9AA4C)
private val Indigo = Color(0xFF6E8FFF)
private val Mint = Color(0xFF34D399)
private val Coral = Color(0xFFF87171)
private val SheetEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
private fun Modifier.pressBounce(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.93f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "bounce"
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun YerelSesScreen(
    state: YerelSesUiState,
    vm: YerelSesViewModel,
    onOpenSystemTtsSettings: () -> Unit,
    onExportWav: () -> Unit = {},
    onExportDictJson: () -> Unit = {},
    onImportDictJson: () -> Unit = {}
) {
    val isTurkishSelected = state.settings.selectedVoice == YerelVoice.TR_M1
    val haptic = LocalHapticFeedback.current
    val activeAccent by animateColorAsState(
        targetValue = if (isTurkishSelected) Amber else Indigo,
        animationSpec = tween(280),
        label = "accent"
    )
    var showDictSheet by rememberSaveable { mutableStateOf(false) }

    val orbTransition = rememberInfiniteTransition(label = "orb")
    val orbPhase by orbTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(20_000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbPhase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .drawBehind {
                val w = size.width
                val h = size.height
                val c1 = Offset(w * 0.85f + cos(orbPhase) * w * 0.08f, h * 0.12f + sin(orbPhase) * h * 0.04f)
                val r1 = maxOf(w, h) * 0.55f
                drawCircle(
                    brush = Brush.radialGradient(listOf(Amber.copy(alpha = 0.16f), Color.Transparent), c1, r1),
                    radius = r1,
                    center = c1
                )
                val c2 = Offset(w * 0.12f + sin(orbPhase) * w * 0.08f, h * 0.86f + cos(orbPhase) * h * 0.05f)
                val r2 = maxOf(w, h) * 0.52f
                drawCircle(
                    brush = Brush.radialGradient(listOf(Indigo.copy(alpha = 0.18f), Color.Transparent), c2, r2),
                    radius = r2,
                    center = c2
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 128.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                item(key = "header", contentType = "header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "YerelSes TTS",
                                    color = TextPrimary,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(activeAccent.copy(alpha = 0.18f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text("v2.2", color = activeAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                            }
                            Text(
                                text = "Supertonic 3 · 1 Türkçe + 1 İngilizce · ${state.activeBackend}",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiveEqualizer(active = state.isPlaying, color = activeAccent)
                            NeuralVoiceOrb(
                                isPlaying = state.isPlaying,
                                isSynthesizing = state.isSynthesizing,
                                isExporting = state.isExportingWav,
                                accent = activeAccent
                            )
                        }
                    }
                }

                // Model status card
                item(key = "model_status", contentType = "model_status") {
                    ModelStatusCard(modelState = state.modelState, onDownload = { vm.downloadModels() })
                }

                // Strictly 2 voice cards side by side
                item(key = "voices", contentType = "voices") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Ses Profilleri (2 Yerel Ses)",
                            color = TextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            VoiceCard(
                                voice = YerelVoice.TR_M1,
                                selected = state.settings.selectedVoice == YerelVoice.TR_M1,
                                accent = Amber,
                                onSelect = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.selectVoice(YerelVoice.TR_M1)
                                },
                                onPreview = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.toggleTestPlayback(YerelVoice.TR_M1)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            VoiceCard(
                                voice = YerelVoice.EN_F1,
                                selected = state.settings.selectedVoice == YerelVoice.EN_F1,
                                accent = Indigo,
                                onSelect = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.selectVoice(YerelVoice.EN_F1)
                                },
                                onPreview = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.toggleTestPlayback(YerelVoice.EN_F1)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Expression & Quality card
                item(key = "prosody", contentType = "prosody") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CardBg,
                        border = BorderStroke(1.dp, BorderSoft)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Sahne Ön Ayarları", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ScenePreset.entries.forEach { preset ->
                                    val isMatch = state.settings.expressionLevel == preset.expression &&
                                        kotlin.math.abs(state.settings.speechSpeed - preset.speed) < 0.015f &&
                                        state.settings.dialogueVoiceShift == preset.dialogueShift
                                    val pSrc = remember { MutableInteractionSource() }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .pressBounce(pSrc, 0.90f)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (isMatch) activeAccent.copy(alpha = 0.22f) else PillBg)
                                            .border(1.dp, if (isMatch) activeAccent else BorderSoft, RoundedCornerShape(11.dp))
                                            .clickable(pSrc, null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                vm.applyScenePreset(preset)
                                            }
                                            .padding(vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = preset.labelTr,
                                            color = if (isMatch) activeAccent else TextPrimary,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            Text("Duygu & İfade Seviyesi", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExpressionLevel.entries.forEach { level ->
                                    val selected = state.settings.expressionLevel == level
                                    val iSrc = remember { MutableInteractionSource() }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .pressBounce(iSrc, 0.91f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) activeAccent.copy(alpha = 0.2f) else PillBg)
                                            .border(1.dp, if (selected) activeAccent else BorderSoft, RoundedCornerShape(12.dp))
                                            .clickable(iSrc, null) { vm.setExpression(level) }
                                            .padding(vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = level.labelTr,
                                            color = if (selected) activeAccent else TextPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Text("Ses Kalitesi (Diffusion Adımı)", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QualityPreset.entries.forEach { preset ->
                                    val selected = state.settings.qualitySteps == preset.steps
                                    val iSrc = remember { MutableInteractionSource() }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .pressBounce(iSrc, 0.91f)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (selected) activeAccent.copy(alpha = 0.2f) else PillBg)
                                            .border(1.dp, if (selected) activeAccent else BorderSoft, RoundedCornerShape(11.dp))
                                            .clickable(iSrc, null) { vm.setQualitySteps(preset.steps) }
                                            .padding(vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = preset.labelTr,
                                            color = if (selected) activeAccent else TextPrimary,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            SliderRow(
                                label = "Konuşma Hızı",
                                valueText = String.format(Locale.US, "%.2f×", state.settings.speechSpeed),
                                value = state.settings.speechSpeed,
                                range = 0.6f..1.8f,
                                accent = activeAccent,
                                onValueChange = { vm.setSpeed(it) }
                            )

                            ToggleRow(
                                title = "Akıllı Dil Algılama",
                                subtitle = "Metne göre TR (M1) / EN (F1) otomatik geçiş",
                                checked = state.settings.autoDetectLanguage,
                                accent = activeAccent,
                                onCheckedChange = { vm.setAutoDetectLanguage(it) }
                            )
                        }
                    }
                }

                // NEW: Voice Tone Mixer & Dialogue Shift card
                item(key = "mixer", contentType = "mixer") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CardBg,
                        border = BorderStroke(1.dp, BorderSoft)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = activeAccent, modifier = Modifier.size(17.dp))
                                Text("Ses Tonu Mikseri & Diyalog", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            }

                            val blendPct = (state.settings.voiceBlend * 100f).toInt()
                            val oppLabel = if (isTurkishSelected) "F1" else "M1"
                            SliderRow(
                                label = "Ton Karışımı (${if (isTurkishSelected) "M1" else "F1"} ↔ $oppLabel)",
                                valueText = if (blendPct == 0) "Saf %0" else "%$blendPct harman",
                                value = state.settings.voiceBlend,
                                range = 0f..0.45f,
                                accent = activeAccent,
                                onValueChange = { vm.setVoiceBlend(it) }
                            )

                            SliderRow(
                                label = "Ses Yoğunluğu / Vurgu",
                                valueText = String.format(Locale.US, "%.2f×", state.settings.styleIntensity),
                                value = state.settings.styleIntensity,
                                range = 0.80f..1.25f,
                                accent = activeAccent,
                                onValueChange = { vm.setStyleIntensity(it) }
                            )

                            ToggleRow(
                                title = "Diyalog Ses Farkı",
                                subtitle = "Tırnak içi konuşmaları farklı tonda seslendirir",
                                checked = state.settings.dialogueVoiceShift,
                                accent = activeAccent,
                                onCheckedChange = { vm.setDialogueVoiceShift(it) }
                            )
                        }
                    }
                }

                // NEW: Hardware Acceleration (XNNPACK) & Turkish Pronunciation Dictionary card
                item(key = "perf_dict", contentType = "perf_dict") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CardBg,
                        border = BorderStroke(1.dp, BorderSoft)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = Mint, modifier = Modifier.size(17.dp))
                                Text("Performans & Telaffuz Sözlüğü", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            }

                            ToggleRow(
                                title = "XNNPACK Donanım Hızlandırma",
                                subtitle = "Snapdragon ARM64 hızlandırma + çift tamponlu akış",
                                checked = state.settings.useXnnpack,
                                accent = Mint,
                                onCheckedChange = { vm.setUseXnnpack(it) }
                            )

                            ToggleRow(
                                title = "Türkçe Telaffuz Sözlüğü",
                                subtitle = "API, PDF, GitHub, sudo vb. terimleri Türkçe okutur",
                                checked = state.settings.usePronunciationDict,
                                accent = activeAccent,
                                onCheckedChange = { vm.setUsePronunciationDict(it) }
                            )

                            val enabledCount = state.pronunciationRules.count { it.enabled }
                            val dictSrc = remember { MutableInteractionSource() }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressBounce(dictSrc, 0.96f)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(activeAccent.copy(alpha = 0.14f))
                                    .border(1.dp, activeAccent.copy(alpha = 0.45f), RoundedCornerShape(13.dp))
                                    .clickable(dictSrc, null) { showDictSheet = true }
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = activeAccent, modifier = Modifier.size(17.dp))
                                    Text(
                                        text = "Sözlüğü Düzenle ($enabledCount/${state.pronunciationRules.size} kural aktif)",
                                        color = activeAccent,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text("Aç →", color = activeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Live Test Card
                item(key = "test", contentType = "test") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CardBg,
                        border = BorderStroke(1.dp, BorderSoft)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                        ) {
                            LivingWaveBackdrop(
                                active = state.isPlaying || state.isSynthesizing || state.isExportingWav,
                                color = if (state.isExportingWav) Mint else activeAccent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(74.dp)
                                    .align(Alignment.BottomCenter)
                            )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Canlı Test Alanı", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = state.statusText,
                                    color = if (state.isPlaying || state.isSynthesizing) activeAccent else TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            OutlinedTextField(
                                value = state.testText,
                                onValueChange = { vm.setTestText(it) },
                                minLines = 3,
                                maxLines = 5,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = activeAccent,
                                    unfocusedBorderColor = BorderStrong,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = activeAccent
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            state.lastStats?.let { stats ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(PillBg)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.1fs", stats.audioDurationSec)} · ${stats.chunkCount} parça (${stats.dialogueChunks} diyalog)",
                                        color = TextSecondary,
                                        fontSize = 10.5.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = "RTF ${String.format(Locale.US, "%.2f", stats.rtf)} · ${stats.backendName}",
                                        color = Mint,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            // WAV Offline Export Button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.exportMessage ?: "44.1 kHz mono WAV olarak kaydet",
                                    color = if (state.exportMessage != null) Mint else TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                val wavSrc = remember { MutableInteractionSource() }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .pressBounce(wavSrc, 0.91f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Mint.copy(alpha = 0.16f))
                                        .border(1.dp, Mint.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                        .clickable(wavSrc, null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (!state.isExportingWav) onExportWav()
                                        }
                                        .padding(horizontal = 11.dp, vertical = 8.dp)
                                ) {
                                    if (state.isExportingWav) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Mint)
                                    } else {
                                        Icon(Icons.Rounded.Download, contentDescription = null, tint = Mint, modifier = Modifier.size(15.dp))
                                    }
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (state.isExportingWav) "Kaydediliyor…" else "WAV Olarak Kaydet",
                                        color = Mint,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            AnimatedVisibility(visible = state.errorText != null, enter = fadeIn(), exit = fadeOut()) {
                                state.errorText?.let { err ->
                                    Text(
                                        text = err,
                                        color = Coral,
                                        fontSize = 12.sp,
                                        modifier = Modifier.clickable { vm.clearError() }
                                    )
                                }
                            }
                        }
                        }
                    }
                }
            }

            // Bottom Opposite-Corner Action Bar (Sol alt: Sistem TTS Ayarları · Sağ alt: Sesi Dinle / Durdur)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFA101420),
                border = BorderStroke(1.dp, BorderStrong),
                shadowElevation = 20.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sysInteraction = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .pressBounce(sysInteraction, 0.91f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PillBg)
                            .border(1.dp, BorderStrong, RoundedCornerShape(14.dp))
                            .clickable(sysInteraction, null, onClick = onOpenSystemTtsSettings)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "Sistem TTS Ayarları",
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    val playInteraction = remember { MutableInteractionSource() }
                    val busy = state.isSynthesizing || state.isPlaying
                    val ctaCorner by animateDpAsState(
                        targetValue = if (busy) 24.dp else 14.dp,
                        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
                        label = "ctaCorner"
                    )
                    val ctaHaloTransition = rememberInfiniteTransition(label = "ctaHalo")
                    val ctaHalo by ctaHaloTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                        label = "ctaHaloVal"
                    )
                    val ctaBg by animateColorAsState(
                        targetValue = if (busy) Coral else activeAccent,
                        animationSpec = tween(220),
                        label = "ctaBg"
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .drawBehind {
                                if (busy) {
                                    drawRoundRect(
                                        color = Coral.copy(alpha = 0.22f + ctaHalo * 0.16f),
                                        topLeft = Offset(-4.dp.toPx(), -4.dp.toPx()),
                                        size = Size(size.width + 8.dp.toPx(), size.height + 8.dp.toPx()),
                                        cornerRadius = CornerRadius((ctaCorner + 4.dp).toPx(), (ctaCorner + 4.dp).toPx())
                                    )
                                }
                            }
                            .pressBounce(playInteraction, 0.89f)
                            .clip(RoundedCornerShape(ctaCorner))
                            .background(ctaBg)
                            .clickable(playInteraction, null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.toggleTestPlayback()
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        AnimatedContent(
                            targetState = Pair(state.isSynthesizing, busy),
                            transitionSpec = {
                                (scaleIn(tween(160)) + fadeIn(tween(140)))
                                    .togetherWith(scaleOut(tween(120)) + fadeOut(tween(110)))
                            },
                            label = "ctaIcon"
                        ) { (synth, isBusy) ->
                            if (synth) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(17.dp),
                                    strokeWidth = 2.2.dp,
                                    color = Color(0xFF090B12)
                                )
                            } else {
                                Icon(
                                    imageVector = if (isBusy) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isBusy) Color.White else Color(0xFF090B12),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        AnimatedContent(
                            targetState = busy,
                            transitionSpec = { fadeIn(tween(150)).togetherWith(fadeOut(tween(120))) },
                            label = "ctaLabel"
                        ) { isBusy ->
                            Text(
                                text = if (isBusy) "Durdur" else "Sesi Dinle",
                                color = if (isBusy) Color.White else Color(0xFF090B12),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Pronunciation Dictionary Modal Sheet
        AnimatedVisibility(visible = showDictSheet, enter = fadeIn(tween(200)), exit = fadeOut(tween(180))) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .clickable(remember { MutableInteractionSource() }, null) { showDictSheet = false }
            )
        }

        AnimatedVisibility(
            visible = showDictSheet,
            enter = slideInVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { it / 3 } +
                scaleIn(initialScale = 0.96f, animationSpec = tween(250, easing = SheetEasing)) +
                fadeIn(tween(200)),
            exit = slideOutVertically(tween(220, easing = SheetEasing)) { it / 3 } +
                scaleOut(targetScale = 0.97f, animationSpec = tween(180)) +
                fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 680.dp)
        ) {
            PronunciationSheet(
                rules = state.pronunciationRules,
                accent = activeAccent,
                onAdd = { p, r -> vm.addPronunciationRule(p, r) },
                onToggle = { vm.togglePronunciationRule(it) },
                onDelete = { vm.deletePronunciationRule(it) },
                onReset = { vm.resetPronunciationRules() },
                onImportJson = onImportDictJson,
                onExportJson = onExportDictJson,
                onClose = { showDictSheet = false }
            )
        }
    }
}

@Composable
private fun PronunciationSheet(
    rules: List<PronunciationRule>,
    accent: Color,
    onAdd: (String, String) -> Unit,
    onToggle: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onReset: () -> Unit,
    onImportJson: () -> Unit,
    onExportJson: () -> Unit,
    onClose: () -> Unit
) {
    var pattern by rememberSaveable { mutableStateOf("") }
    var replacement by rememberSaveable { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = CardBg,
        border = BorderStroke(1.dp, BorderStrong),
        shadowElevation = 24.dp,
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(BorderStrong)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Türkçe Telaffuz Sözlüğü", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("${rules.count { it.enabled }} aktif / ${rules.size} kural", color = TextMuted, fontSize = 11.5.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val rstSrc = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .pressBounce(rstSrc, 0.88f)
                            .clip(CircleShape)
                            .background(PillBg)
                            .clickable(rstSrc, null, onClick = onReset)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Varsayılanlara sıfırla", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    val clsSrc = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .pressBounce(clsSrc, 0.88f)
                            .clip(CircleShape)
                            .background(PillBg)
                            .clickable(clsSrc, null, onClick = onClose)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Kapat", tint = TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Add new rule row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    placeholder = { Text("Kelime (ör. SDK)", fontSize = 11.5.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = BorderStrong,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = replacement,
                    onValueChange = { replacement = it },
                    placeholder = { Text("Okunuşu (es di key)", fontSize = 11.5.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = BorderStrong,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                val addSrc = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .pressBounce(addSrc, 0.88f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent)
                        .clickable(addSrc, null) {
                            if (pattern.isNotBlank() && replacement.isNotBlank()) {
                                onAdd(pattern, replacement)
                                pattern = ""
                                replacement = ""
                            }
                        }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Kural ekle", tint = Color(0xFF090B12))
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 14.dp)
            ) {
                itemsIndexed(
                    items = rules,
                    key = { _, item -> item.pattern },
                    contentType = { _, _ -> "rule" }
                ) { idx, rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(PillBg)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = rule.enabled,
                            onCheckedChange = { onToggle(idx) },
                            colors = CheckboxDefaults.colors(checkedColor = accent, checkmarkColor = Color(0xFF090B12))
                        )
                        Text(
                            text = rule.pattern,
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("→", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp))
                        Text(
                            text = rule.replacement,
                            color = if (rule.enabled) accent else TextMuted,
                            fontSize = 12.5.sp,
                            modifier = Modifier.weight(1.1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val delSrc = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .pressBounce(delSrc, 0.85f)
                                .clip(CircleShape)
                                .clickable(delSrc, null) { onDelete(idx) }
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Sil", tint = Coral, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }

            // Opposite-corner JSON Import/Export footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val impSrc = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .pressBounce(impSrc, 0.92f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PillBg)
                        .border(1.dp, BorderStrong, RoundedCornerShape(12.dp))
                        .clickable(impSrc, null, onClick = onImportJson)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("JSON İçe Aktar", color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }

                val expSrc = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .pressBounce(expSrc, 0.92f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.2f))
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .clickable(expSrc, null, onClick = onExportJson)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("JSON Dışa Aktar", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            Text(
                valueText,
                color = accent,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = BorderStrong
            )
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(PillBg)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextMuted, fontSize = 10.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent)
        )
    }
}

@Composable
private fun ModelStatusCard(
    modelState: ModelDownloadState,
    onDownload: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardBg,
        border = BorderStroke(
            1.dp,
            when (modelState) {
                is ModelDownloadState.Ready -> Mint.copy(alpha = 0.5f)
                is ModelDownloadState.Error -> Coral.copy(alpha = 0.55f)
                else -> BorderStrong
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (modelState) {
                ModelDownloadState.Checking -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Amber)
                        Spacer(Modifier.width(10.dp))
                        Text("Yerel modeller kontrol ediliyor…", color = TextSecondary, fontSize = 12.5.sp)
                    }
                }
                is ModelDownloadState.Ready -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.OfflinePin, contentDescription = null, tint = Mint, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(9.dp))
                        Column {
                            Text("%100 Çevrimdışı Hazır · 44.1 kHz", color = Mint, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Supertonic 3 ONNX (${String.format(Locale.US, "%.0f MB", modelState.totalSizeMb)}) · Çift tamponlu akış",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
                is ModelDownloadState.Missing -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Modeller eksik (${modelState.missingCount}/${modelState.totalCount})", color = Amber, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("İlk kurulum için ~381 MB indirme gerekir", color = TextMuted, fontSize = 11.sp)
                        }
                        val iSrc = remember { MutableInteractionSource() }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .pressBounce(iSrc, 0.91f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Amber)
                                .clickable(iSrc, null, onClick = onDownload)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = Color(0xFF090B12), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("İndir", color = Color(0xFF090B12), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                is ModelDownloadState.Downloading -> {
                    val progress = if (modelState.bytesTotal > 0) {
                        (modelState.bytesDone.toFloat() / modelState.bytesTotal.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Text(
                        text = "${modelState.fileName} (${modelState.fileIndex}/${modelState.totalFiles})",
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = Indigo,
                        trackColor = PillBg
                    )
                }
                is ModelDownloadState.Error -> {
                    Text(modelState.message, color = Coral, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun VoiceCard(
    voice: YerelVoice,
    selected: Boolean,
    accent: Color,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iSrc = remember { MutableInteractionSource() }
    val bg by animateColorAsState(targetValue = if (selected) accent.copy(alpha = 0.16f) else CardBg, label = "vBg")
    val border by animateColorAsState(targetValue = if (selected) accent else BorderSoft, label = "vBorder")

    Column(
        modifier = modifier
            .pressBounce(iSrc, 0.94f)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.4.dp, border, RoundedCornerShape(20.dp))
            .clickable(iSrc, null, onClick = onSelect)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.22f))
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "Seçili", tint = accent, modifier = Modifier.size(20.dp))
            }
        }
        Column {
            Text(voice.titleTr, color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(voice.subtitleTr, color = TextSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(voice.localeTag, color = TextMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
        val prevSrc = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .pressBounce(prevSrc, 0.92f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) accent.copy(alpha = 0.24f) else PillBg)
                .clickable(prevSrc, null, onClick = onPreview)
                .padding(vertical = 7.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (selected) accent else TextPrimary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(3.dp))
            Text("Önizle", color = if (selected) accent else TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun NeuralVoiceOrb(
    isPlaying: Boolean,
    isSynthesizing: Boolean,
    isExporting: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val active = isPlaying || isSynthesizing || isExporting
    val orbColor by animateColorAsState(
        targetValue = if (isExporting) Mint else accent,
        animationSpec = tween(260),
        label = "orbColor"
    )
    val t = rememberInfiniteTransition(label = "neuralOrb")
    val spin by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "orbSpin"
    )
    val pulse by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orbPulse"
    )
    val scale by animateFloatAsState(
        targetValue = if (active) 1.0f else 0.86f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "orbScale"
    )

    Spacer(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                val c = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                val haloR = maxR * (if (active) 0.80f + pulse * 0.20f else 0.68f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbColor.copy(alpha = if (active) 0.42f else 0.20f), Color.Transparent),
                        center = c,
                        radius = haloR
                    ),
                    radius = haloR,
                    center = c
                )
                val arcInset = 4.dp.toPx()
                val arcSize = Size(size.width - arcInset * 2f, size.height - arcInset * 2f)
                drawArc(
                    color = orbColor.copy(alpha = if (active) 0.90f else 0.45f),
                    startAngle = spin,
                    sweepAngle = 115f,
                    useCenter = false,
                    topLeft = Offset(arcInset, arcInset),
                    size = arcSize,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Indigo.copy(alpha = if (active) 0.72f else 0.30f),
                    startAngle = -spin * 1.25f + 160f,
                    sweepAngle = 95f,
                    useCenter = false,
                    topLeft = Offset(arcInset + 5.dp.toPx(), arcInset + 5.dp.toPx()),
                    size = Size(arcSize.width - 10.dp.toPx(), arcSize.height - 10.dp.toPx()),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(
                    color = orbColor.copy(alpha = if (active) 0.92f else 0.65f),
                    radius = maxR * (if (active) 0.24f + pulse * 0.08f else 0.22f),
                    center = c
                )
            }
    )
}

@Composable
private fun LivingWaveBackdrop(
    active: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val amp by animateFloatAsState(
        targetValue = if (active) 1f else 0.14f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow),
        label = "ysWaveAmp"
    )
    val t = rememberInfiniteTransition(label = "ysWave")
    val phase by t.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "ysWavePhase"
    )
    val path = remember { Path() }

    Spacer(
        modifier = modifier.drawBehind {
            val w = size.width
            val h = size.height
            val midY = h * 0.65f
            val maxAmp = h * 0.28f * amp
            val step = (w / 44f).coerceAtLeast(8f)
            val layers = arrayOf(
                Triple(color.copy(alpha = 0.20f), 1.0f, 0.0f),
                Triple(color.copy(alpha = 0.12f), 1.8f, 2.2f)
            )
            for ((c, freq, shift) in layers) {
                path.reset()
                var x = 0f
                var first = true
                while (x <= w + step) {
                    val nx = (x / w).coerceIn(0f, 1f)
                    val env = sin(nx * PI).toFloat()
                    val y = midY + sin(nx * PI * 2.0 * freq + phase + shift).toFloat() * maxAmp * env
                    if (first) {
                        path.moveTo(x, y)
                        first = false
                    } else {
                        path.lineTo(x, y)
                    }
                    x += step
                }
                drawPath(path, c, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    )
}

@Composable
private fun LiveEqualizer(active: Boolean, color: Color) {
    val t = rememberInfiniteTransition(label = "eq")
    val b0 by t.animateFloat(0.25f, 0.95f, infiniteRepeatable(tween(460, 0, FastOutSlowInEasing), RepeatMode.Reverse), label = "e0")
    val b1 by t.animateFloat(0.35f, 1.0f, infiniteRepeatable(tween(520, 120, FastOutSlowInEasing), RepeatMode.Reverse), label = "e1")
    val b2 by t.animateFloat(0.22f, 0.90f, infiniteRepeatable(tween(430, 240, FastOutSlowInEasing), RepeatMode.Reverse), label = "e2")
    val b3 by t.animateFloat(0.32f, 0.96f, infiniteRepeatable(tween(560, 80, FastOutSlowInEasing), RepeatMode.Reverse), label = "e3")
    val b4 by t.animateFloat(0.20f, 0.78f, infiniteRepeatable(tween(490, 310, FastOutSlowInEasing), RepeatMode.Reverse), label = "e4")

    Spacer(
        modifier = Modifier
            .width(30.dp)
            .height(22.dp)
            .drawBehind {
                val vals = if (active) floatArrayOf(b0, b1, b2, b3, b4) else floatArrayOf(0.28f, 0.50f, 0.34f, 0.56f, 0.28f)
                val barW = 3.2.dp.toPx()
                val gap = (size.width - barW * 5f) / 4f
                val corner = CornerRadius(barW / 2f, barW / 2f)
                for (i in 0 until 5) {
                    val h = (size.height * vals[i]).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(
                        color = color.copy(alpha = if (active) 1f else 0.55f),
                        topLeft = Offset(i * (barW + gap), size.height - h),
                        size = Size(barW, h),
                        cornerRadius = corner
                    )
                }
            }
    )
}
