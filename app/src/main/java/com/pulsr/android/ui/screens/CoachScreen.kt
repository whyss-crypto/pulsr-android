package com.pulsr.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsr.android.store.CloudProvider
import com.pulsr.android.store.CoachConfig
import com.pulsr.android.store.CoachEngine
import com.pulsr.android.store.CoachMessage
import com.pulsr.android.store.CoachMode
import com.pulsr.android.store.CoachUiState
import com.pulsr.android.store.DataSourceMode
import com.pulsr.android.store.JournalStore
import com.pulsr.android.store.MetricsUiState
import com.pulsr.android.store.NanoStatus
import com.pulsr.android.ui.components.AuroraBackground
import com.pulsr.android.ui.components.Eyebrow
import com.pulsr.android.ui.components.GlassCard
import com.pulsr.android.ui.components.HaloOrb
import com.pulsr.android.ui.components.OrbPalette
import com.pulsr.android.ui.theme.PulsrColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachScreen(
    metricsState: MetricsUiState,
    journalStore: JournalStore,
    coachState: CoachUiState,
    coachEngine: CoachEngine
) {
    var draft by remember { mutableStateOf("") }
    var showConfigSheet by remember { mutableStateOf(false) }
    var copiedMessageId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    val impacts = remember(metricsState.days, metricsState.source) {
        journalStore.impacts(
            days = metricsState.days.takeLast(90),
            demo = metricsState.source == DataSourceMode.DEMO
        )
    }
    val suggestions = remember(metricsState.days, impacts) {
        CoachEngine.dynamicSuggestions(metricsState.days, impacts)
    }

    LaunchedEffect(Unit) {
        coachEngine.refreshNanoStatus()
    }

    fun send(text: String) {
        val q = text.trim()
        if (q.isEmpty() || coachState.isThinking) return
        draft = ""
        scope.launch {
            coachEngine.ask(
                question = q,
                days = metricsState.days,
                bodyAge = metricsState.bodyAge,
                profile = metricsState.profile,
                impacts = impacts
            )
        }
    }

    LaunchedEffect(coachState.messages.size, coachState.isThinking) {
        if (coachState.messages.isNotEmpty()) {
            listState.animateScrollToItem(coachState.messages.size + 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground(accent = Color(0xFF8B5CFF), secondary = Color(0xFF2FD4FF))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .padding(bottom = 86.dp)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HaloOrb(
                            palette = OrbPalette.Spectral,
                            diameter = 96.dp,
                            energy = 1.0f,
                            speed = if (coachState.isThinking) 2.2f else 1.3f,
                            modifier = Modifier.padding(vertical = 18.dp)
                        )
                        Text(
                            text = "PULSR COACH",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 3.sp,
                            color = PulsrColors.primaryText
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(PulsrColors.glassSurface)
                                .border(1.dp, PulsrColors.glassBorder, CircleShape)
                                .clickable { showConfigSheet = true }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = coachState.activeBadge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = PulsrColors.secondaryText
                            )
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Configure Coach",
                                tint = PulsrColors.secondaryText,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                coachState.statusNotice?.let { notice ->
                    item {
                        Text(
                            text = notice,
                            fontSize = 12.sp,
                            color = PulsrColors.yellow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(PulsrColors.yellow.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                item {
                    CoachBubble(
                        message = CoachMessage(
                            id = "greeting",
                            fromUser = false,
                            text = "How can I help? I can analyze your recovery, HRV, sleep stages, strain target, stress, Health Monitor vitals, and journal habits."
                        ),
                        copied = false,
                        onCopy = {}
                    )
                }

                items(coachState.messages, key = { it.id }) { msg ->
                    CoachBubble(
                        message = msg,
                        copied = copiedMessageId == msg.id,
                        onCopy = {
                            clipboard.setText(AnnotatedString(msg.text))
                            copiedMessageId = msg.id
                        }
                    )
                }

                if (coachState.isThinking) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CoachAvatar()
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF6E7BFF)
                            )
                        }
                    }
                }

                if (coachState.messages.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            suggestions.forEach { s ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(PulsrColors.glassSurface)
                                        .border(1.dp, PulsrColors.glassBorder, CircleShape)
                                        .clickable { send(s) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = s,
                                        fontSize = 14.sp,
                                        color = PulsrColors.primaryText
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(6.dp)) }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { coachEngine.reset() },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(PulsrColors.glassSurface)
                        .border(1.dp, PulsrColors.glassBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = "New chat",
                        tint = PulsrColors.primaryText
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(PulsrColors.glassSurface)
                        .border(1.dp, PulsrColors.glassBorder, RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = "Ask anything about your data",
                            fontSize = 15.sp,
                            color = PulsrColors.tertiaryText
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        textStyle = TextStyle(
                            color = PulsrColors.primaryText,
                            fontSize = 15.sp
                        ),
                        cursorBrush = SolidColor(Color(0xFF6E7BFF)),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send(draft) }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                val canSend = draft.trim().isNotEmpty() && !coachState.isThinking
                IconButton(
                    onClick = { send(draft) },
                    enabled = canSend,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) Color(0xFF6E7BFF) else PulsrColors.glassSurface
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Send",
                        tint = if (canSend) Color.White else PulsrColors.tertiaryText
                    )
                }
            }
        }
    }

    if (showConfigSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showConfigSheet = false },
            sheetState = sheetState,
            containerColor = PulsrColors.screen
        ) {
            CoachConfigSheetContent(
                coachState = coachState,
                coachEngine = coachEngine,
                onDismiss = { showConfigSheet = false }
            )
        }
    }
}

@Composable
private fun CoachConfigSheetContent(
    coachState: CoachUiState,
    coachEngine: CoachEngine,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var draftConfig by remember(coachState.config) { mutableStateOf(coachState.config) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Coach Engine",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = PulsrColors.primaryText
        )

        GlassCard(padding = 14.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow(text = "On-Device Gemini Nano (AICore)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = coachState.nanoStatus.label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (coachState.nanoStatus == NanoStatus.AVAILABLE) PulsrColors.green else PulsrColors.secondaryText,
                        modifier = Modifier.weight(1f)
                    )
                    if (coachState.nanoStatus == NanoStatus.DOWNLOADABLE) {
                        OutlinedButton(
                            onClick = { scope.launch { coachEngine.downloadNanoModel() } }
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Download")
                        }
                    } else if (coachState.nanoStatus == NanoStatus.DOWNLOADING) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                }
                Text(
                    text = "Runs 100% locally via Google AICore on supported Android devices. When unavailable, Pulsr uses its built-in Local Analyst.",
                    fontSize = 12.sp,
                    color = PulsrColors.secondaryText
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Eyebrow(text = "Coaching Mode")
            CoachMode.entries.forEach { mode ->
                val selected = draftConfig.mode == mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) Color(0xFF6E7BFF).copy(alpha = 0.22f) else PulsrColors.glassSurface)
                        .border(
                            1.dp,
                            if (selected) Color(0xFF6E7BFF) else PulsrColors.glassBorder,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { draftConfig = draftConfig.copy(mode = mode) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = mode.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = PulsrColors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF6E7BFF), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (draftConfig.mode == CoachMode.CLOUD_BYOK) {
            GlassCard(padding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Eyebrow(text = "Bring Your Own Key / Custom Endpoint")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CloudProvider.entries.forEach { p ->
                            val active = draftConfig.provider == p
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) PulsrColors.green else PulsrColors.primaryText.copy(alpha = 0.08f))
                                    .clickable {
                                        draftConfig = draftConfig.copy(
                                            provider = p,
                                            baseUrl = p.defaultBaseUrl,
                                            model = p.defaultModel
                                        )
                                    }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (p == CloudProvider.GEMINI) "Gemini" else "OpenAI / Ollama",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) Color(0xFF020306) else PulsrColors.primaryText
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draftConfig.apiKey,
                        onValueChange = { draftConfig = draftConfig.copy(apiKey = it) },
                        label = { Text("API Key (optional for local Ollama)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = draftConfig.model,
                        onValueChange = { draftConfig = draftConfig.copy(model = it) },
                        label = { Text("Model") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = draftConfig.baseUrl,
                        onValueChange = { draftConfig = draftConfig.copy(baseUrl = it) },
                        label = { Text("Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Your health metrics are only sent to this endpoint when Cloud / Custom LLM mode is active.",
                        fontSize = 11.sp,
                        color = PulsrColors.secondaryText
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                isTesting = true
                                testResult = null
                                scope.launch {
                                    val res = coachEngine.testCloudConnection(draftConfig)
                                    testResult = res.fold(
                                        onSuccess = { "Connected: $it" },
                                        onFailure = { "Failed: ${it.localizedMessage ?: "error"}" }
                                    )
                                    isTesting = false
                                }
                            },
                            enabled = !isTesting,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isTesting) "Testing…" else "Test")
                        }
                    }

                    testResult?.let { msg ->
                        Text(
                            text = msg,
                            fontSize = 12.sp,
                            color = if (msg.startsWith("Connected")) PulsrColors.green else PulsrColors.red
                        )
                    }
                }
            }
        }

        Button(
            onClick = {
                coachEngine.updateConfig(draftConfig)
                onDismiss()
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = PulsrColors.green,
                contentColor = Color(0xFF020306)
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Save Coach Settings", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CoachBubble(
    message: CoachMessage,
    copied: Boolean,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (message.fromUser) {
            Box(
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF6E7BFF).copy(alpha = 0.28f))
                    .border(1.dp, Color(0xFF6E7BFF).copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = message.text,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    color = PulsrColors.primaryText
                )
            }
        } else {
            CoachAvatar()
            Spacer(Modifier.size(10.dp))
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = message.text,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = PulsrColors.primaryText
                )
                if (message.sourceLabel != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = message.sourceLabel,
                            fontSize = 10.sp,
                            color = PulsrColors.tertiaryText
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onCopy)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = "Copy",
                                tint = if (copied) PulsrColors.green else PulsrColors.tertiaryText,
                                modifier = Modifier.size(11.dp)
                            )
                            if (copied) {
                                Text("Copied", fontSize = 10.sp, color = PulsrColors.green)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoachAvatar() {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .border(
                width = 1.5.dp,
                brush = Brush.sweepGradient(
                    listOf(Color(0xFF6E7BFF), Color(0xFF2FD4FF), Color(0xFFB28CFF), Color(0xFF6E7BFF))
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = PulsrColors.primaryText,
            modifier = Modifier.size(14.dp)
        )
    }
}
