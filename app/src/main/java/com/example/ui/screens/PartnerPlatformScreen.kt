package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.billing.PlayBillingStatus
import com.example.data.model.FlipProject
import com.example.data.model.ManagedFeeModel
import com.example.data.model.ManagedProjectRequest
import com.example.data.model.MonetizationConfig
import com.example.data.model.PartnerMembership
import com.example.data.model.PartnerTier
import com.example.data.repository.AiTutorialLesson
import com.example.data.repository.AiTutorialState
import com.example.domain.FinancialCalculator
import com.example.domain.FinancialSummary
import com.example.domain.PartnerJourneyStage
import com.example.domain.ProjectEstimatorEngine
import com.example.ui.FlipViewModel
import com.example.ui.UiState
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SlateTealDeep
import com.example.ui.theme.TerracottaPrimary
import kotlinx.coroutines.delay
import java.util.Locale

private enum class PartnerHubTab(val label: String) {
    ROADMAP_TUTORIALS("Guided Roadmap"),
    TIERS_MANAGED("Partner & Managed Fees")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnerPlatformScreen(
    viewModel: FlipViewModel,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val financialSummary by viewModel.financialSummary.collectAsStateWithLifecycle()
    val membership by viewModel.partnerMembership.collectAsStateWithLifecycle()
    val monetizationConfig by viewModel.monetizationConfig.collectAsStateWithLifecycle()
    val managedRequestsState by viewModel.managedRequestsState.collectAsStateWithLifecycle()
    val billingStatus by viewModel.playBillingStatus.collectAsStateWithLifecycle()
    val tutorialState by viewModel.aiTutorialState.collectAsStateWithLifecycle()
    val activeRefCode by viewModel.activePartnerRefCode.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(PartnerHubTab.ROADMAP_TUTORIALS) }
    var activeLessonStage by remember { mutableStateOf<PartnerJourneyStage?>(null) }
    var showManagedIntakeDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Partner Hub & Academy") },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("partner_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = selectedTab.ordinal) {
                PartnerHubTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = { Text(tab.label, maxLines = 1) },
                        modifier = Modifier.testTag("partner_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (selectedTab) {
                PartnerHubTab.ROADMAP_TUTORIALS -> PartnerRoadmapAndTutorialsView(
                    activeProject = activeProject,
                    membership = membership,
                    activeRefCode = activeRefCode,
                    tutorialState = tutorialState,
                    activeLessonStage = activeLessonStage,
                    viewModel = viewModel,
                    onWatchStageLesson = { stage ->
                        activeLessonStage = stage
                        viewModel.generateAiVideoTutorial(
                            stageTitle = stage.title,
                            topicPrompt = stage.videoLessonPromptTopic,
                            lessonId = stage.lessonId
                        )
                    }
                )

                PartnerHubTab.TIERS_MANAGED -> PartnerTiersAndManagedContent(
                    activeProject = activeProject,
                    financialSummary = financialSummary,
                    membership = membership,
                    config = monetizationConfig,
                    managedRequestsState = managedRequestsState,
                    billingStatus = billingStatus,
                    viewModel = viewModel,
                    onOpenManagedIntake = { showManagedIntakeDialog = true }
                )
            }
        }
    }

    if (showManagedIntakeDialog && activeProject != null) {
        ManagedPartnershipIntakeDialog(
            project = activeProject!!,
            summary = financialSummary,
            config = monetizationConfig,
            onDismiss = { showManagedIntakeDialog = false },
            onSubmit = { model, location, phone, email, notes ->
                viewModel.submitManagedProjectRequest(model, location, phone, email, notes)
                showManagedIntakeDialog = false
            }
        )
    }
}

@Composable
private fun PartnerRoadmapAndTutorialsView(
    activeProject: FlipProject?,
    membership: PartnerMembership?,
    activeRefCode: String?,
    tutorialState: AiTutorialState,
    activeLessonStage: PartnerJourneyStage?,
    viewModel: FlipViewModel,
    onWatchStageLesson: (PartnerJourneyStage) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val shareLink = viewModel.buildShareablePartnershipLink()
    var pasteLinkInput by remember { mutableStateOf("") }
    var customTopicInput by remember { mutableStateOf("") }

    val completedSteps = membership?.completedJourneySteps.orEmpty().toSet()
    val completedLessons = membership?.completedLessonIds.orEmpty().toSet()
    val stages = ProjectEstimatorEngine.purchaseToFinanceStages
    val progressFraction = if (stages.isEmpty()) 0f else completedSteps.size / stages.size.toFloat()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Partnership Link Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateTealDeep),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Link, contentDescription = null, tint = Color(0xFFFFB49E))
                        Text(
                            "PARTNERSHIP LINK & BEGINNER PIPELINE",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFB49E)
                        )
                    }
                    Text(
                        text = "Tier: ${(membership?.tierEnum() ?: PartnerTier.FREE_PREVIEW).label}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    if (!activeRefCode.isNullOrBlank() || !membership?.referredByCode.isNullOrBlank()) {
                        Surface(color = ProfitGreen.copy(alpha = 0.25f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                "Connected via Partner Code: ${activeRefCode ?: membership?.referredByCode}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF9AF5C9),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = shareLink,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { clipboard.setText(AnnotatedString(shareLink)) },
                            modifier = Modifier.weight(1f).testTag("copy_partner_link_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Link")
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Launch & manage your next project with me on Project Buddy! Open this Partnership Link: $shareLink"
                                    )
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Partnership Link"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share Link", color = Color.White)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = pasteLinkInput,
                            onValueChange = { pasteLinkInput = it },
                            label = { Text("Paste Partner Link or Code", color = Color.White.copy(alpha = 0.8f)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            enabled = pasteLinkInput.isNotBlank(),
                            onClick = {
                                viewModel.redeemPartnershipLinkInput(pasteLinkInput)
                                pasteLinkInput = ""
                            }
                        ) { Text("Apply") }
                    }
                }
            }
        }

        // 2. AI Video Tutorial Player (renders whenever active/loading/error)
        if (tutorialState !is AiTutorialState.Idle) {
            item {
                when (tutorialState) {
                    is AiTutorialState.Idle -> Unit
                    is AiTutorialState.Loading -> Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                "Generating AI Video Tutorial (${activeLessonStage?.title ?: "Lesson"})...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    is AiTutorialState.Error -> ErrorBanner(tutorialState.message)
                    is AiTutorialState.Success -> AiVideoStoryboardPlayerCard(
                        lesson = tutorialState.lesson,
                        onClose = { viewModel.resetAiTutorialState() }
                    )
                }
            }
        }

        // 3. Ask Custom AI Video Tutorial Box
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("On-Demand AI Video Coach", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Ask any beginner investing, hard-money loan, rehab scope, or hotel remodel question and watch an instant narrated storyboard lesson.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customTopicInput,
                        onValueChange = { customTopicInput = it },
                        label = { Text("e.g. How do hard-money rehab draws work?") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = customTopicInput.isNotBlank() && tutorialState !is AiTutorialState.Loading,
                        onClick = {
                            viewModel.generateAiVideoTutorial(
                                stageTitle = "Custom Partner Lesson",
                                topicPrompt = customTopicInput.trim()
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("generate_custom_tutorial_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Generate AI Video Tutorial")
                    }
                }
            }
        }

        // 4. 6-Stage Purchase-to-Finance Guided Pipeline
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Purchase-to-Finance Roadmap", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${completedSteps.size}/${stages.size} Done",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        if (activeProject != null) "Tailored for active project: ${activeProject.title}"
                        else "Complete each milestone from sourcing through financing & exit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(stages, key = { it.id }) { stage ->
            val isDone = stage.id in completedSteps
            val watchedLesson = stage.lessonId in completedLessons
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isDone) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isDone,
                            onCheckedChange = { viewModel.togglePartnerJourneyStep(stage.id) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stage.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                stage.phaseTag + if (watchedLesson) " • Lesson Watched" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(stage.summary, style = MaterialTheme.typography.bodySmall)
                    stage.deliverables.forEach { deliv ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isDone) ProfitGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(deliv, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    OutlinedButton(
                        enabled = tutorialState !is AiTutorialState.Loading,
                        onClick = { onWatchStageLesson(stage) },
                        modifier = Modifier.fillMaxWidth().testTag("watch_lesson_${stage.stepNumber}")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Watch AI Video Tutorial (Stage ${stage.stepNumber})")
                    }
                }
            }
        }
    }
}

@Composable
private fun AiVideoStoryboardPlayerCard(
    lesson: AiTutorialLesson,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var sceneIdx by remember(lesson) { mutableIntStateOf(0) }
    var isPlaying by remember(lesson) { mutableStateOf(true) }
    var ttsReady by remember { mutableStateOf(false) }

    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.US
                ttsReady = true
            }
        }
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val safeScene = lesson.scenes.getOrNull(sceneIdx) ?: return

    LaunchedEffect(isPlaying, sceneIdx, ttsReady, lesson) {
        if (isPlaying) {
            if (ttsReady && safeScene.narrationScript.isNotBlank()) {
                tts.speak(safeScene.narrationScript, TextToSpeech.QUEUE_FLUSH, null, "scene_$sceneIdx")
            }
            val ms = (safeScene.durationSec.coerceIn(8, 25) * 1000L)
            delay(ms)
            if (isPlaying && sceneIdx < lesson.scenes.lastIndex) {
                sceneIdx += 1
            } else if (isPlaying) {
                isPlaying = false
            }
        } else {
            tts.stop()
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(lesson.lessonTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Scene ${sceneIdx + 1} of ${lesson.scenes.size} • ${safeScene.sceneTitle}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(onClick = {
                    isPlaying = false
                    tts.stop()
                    onClose()
                }) { Text("Close") }
            }

            // Animated Blueprint Storyboard Video Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(BlueprintNavy)
                    .padding(14.dp)
            ) {
                TutorialSceneDiagramCanvas(
                    diagramHint = safeScene.visualDiagramHint,
                    sceneIndex = sceneIdx,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    modifier = Modifier.align(Alignment.BottomStart),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    safeScene.actionChecklist.forEach { bullet ->
                        Surface(color = Color.Black.copy(alpha = 0.55f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                "• $bullet",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (sceneIdx + 1) / lesson.scenes.size.toFloat() },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
            )

            Text(safeScene.narrationScript, style = MaterialTheme.typography.bodyMedium)

            if (lesson.keyTakeaway.isNotBlank()) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
                    Text(
                        "Key Takeaway: ${lesson.keyTakeaway}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    enabled = sceneIdx > 0,
                    onClick = { sceneIdx -= 1 }
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous scene", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Prev")
                }

                Button(
                    onClick = { isPlaying = !isPlaying },
                    modifier = Modifier.testTag("tutorial_play_pause_button")
                ) {
                    Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isPlaying) "Pause Audio" else "Play Narrated")
                }

                OutlinedButton(
                    enabled = sceneIdx < lesson.scenes.lastIndex,
                    onClick = { sceneIdx += 1 }
                ) {
                    Text("Next")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next scene", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TutorialSceneDiagramCanvas(
    diagramHint: String,
    sceneIndex: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val gridStep = 24.dp.toPx()
        var gx = 0f
        while (gx < size.width) {
            drawLine(Color.White.copy(alpha = 0.08f), Offset(gx, 0f), Offset(gx, size.height), 1f)
            gx += gridStep
        }
        var gy = 0f
        while (gy < size.height) {
            drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, gy), Offset(size.width, gy), 1f)
            gy += gridStep
        }

        when {
            "CURVE" in diagramHint -> {
                val p = Path().apply {
                    moveTo(size.width * 0.08f, size.height * 0.65f)
                    lineTo(size.width * 0.35f, size.height * 0.55f)
                    lineTo(size.width * 0.62f, size.height * 0.32f)
                    lineTo(size.width * 0.90f, size.height * 0.14f)
                }
                drawPath(p, color = Color(0xFF5CD6A3), style = Stroke(width = 4.dp.toPx()))
                drawCircle(TerracottaPrimary, radius = 6.dp.toPx(), center = Offset(size.width * 0.90f, size.height * 0.14f))
            }
            "BUDGET" in diagramHint -> {
                val barW = size.width * 0.16f
                listOf(0.4f, 0.72f, 0.55f, 0.85f).forEachIndexed { idx, frac ->
                    val bx = size.width * (0.14f + idx * 0.21f)
                    val bh = size.height * 0.52f * frac
                    drawRoundRect(
                        color = if (idx % 2 == 0) TerracottaPrimary else Color(0xFF5CD6A3),
                        topLeft = Offset(bx, size.height * 0.6f - bh),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(6.dp.toPx())
                    )
                }
            }
            else -> {
                // Step nodes connected cleanly across top half
                val count = 4
                val y = size.height * 0.26f
                for (i in 0 until count) {
                    val cx = size.width * (0.15f + i * 0.23f)
                    if (i < count - 1) {
                        val nx = size.width * (0.15f + (i + 1) * 0.23f)
                        drawLine(Color(0xFF8AB4F8), Offset(cx, y), Offset(nx, y), 3.dp.toPx())
                    }
                    drawCircle(
                        color = if (i <= sceneIndex) TerracottaPrimary else Color(0xFF44658A),
                        radius = 12.dp.toPx(),
                        center = Offset(cx, y)
                    )
                }
            }
        }
    }
}

@Composable
fun PartnerTiersAndManagedContent(
    activeProject: FlipProject?,
    financialSummary: FinancialSummary?,
    membership: PartnerMembership?,
    config: MonetizationConfig?,
    managedRequestsState: UiState<List<ManagedProjectRequest>>,
    billingStatus: PlayBillingStatus,
    viewModel: FlipViewModel,
    onOpenManagedIntake: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val currentTier = membership?.tierEnum() ?: PartnerTier.FREE_PREVIEW

    val starterEnabled = config?.investorStarterEnabled ?: true
    val starterUsd = config?.investorStarterMonthlyUsd ?: 49.0
    val starterSku = config?.investorStarterProductId ?: "fliptrack_investor_starter_monthly"

    val copilotEnabled = config?.partnerCopilotEnabled ?: true
    val copilotUsd = config?.partnerCopilotMonthlyUsd ?: 149.0
    val copilotSku = config?.partnerCopilotProductId ?: "fliptrack_partner_copilot_monthly"

    val managedEnabled = config?.managedPartnershipEnabled ?: true
    val retainerUsd = config?.managedSetupRetainerUsd ?: 950.0
    val retainerSku = config?.managedRetainerProductId ?: "fliptrack_managed_retainer"
    val rehabFeePct = config?.managedFeePercentOfRehab ?: 10.0
    val oversightUsd = config?.managedMonthlyOversightUsd ?: 495.0
    val jvSplitPct = config?.managedProfitSplitPct ?: 20.0

    val requests = (managedRequestsState as? UiState.Success)?.data.orEmpty()
    val rehabBudget = activeProject?.rehabBudget ?: 50_000.0
    val estPctFee = maxOf(2500.0, rehabBudget * (rehabFeePct / 100.0))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Platform Subscriptions & Managed Partnership", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when (billingStatus) {
                            is PlayBillingStatus.Ready -> billingStatus.infoMessage
                            is PlayBillingStatus.Error -> billingStatus.message
                            else -> "Connecting to Google Play Billing..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Starter Tier
        if (starterEnabled) {
            item {
                TierPlanCard(
                    title = PartnerTier.STARTER_ACADEMY.label,
                    priceLabel = "${FinancialCalculator.formatCurrency(starterUsd)}/mo",
                    isCurrent = currentTier == PartnerTier.STARTER_ACADEMY,
                    bullets = listOf(
                        "6-Stage Beginner Purchase-to-Finance Workflow",
                        "Unlimited On-Demand AI Video Tutorials & Voice Coach",
                        "Visual Measurement & 2D Floor Plan Scanner"
                    ),
                    ctaLabel = if (currentTier == PartnerTier.STARTER_ACADEMY) "Active Plan" else "Subscribe Starter (${FinancialCalculator.formatCurrency(starterUsd)}/mo)",
                    enabled = activity != null && currentTier != PartnerTier.STARTER_ACADEMY,
                    onClick = { activity?.let { viewModel.launchPlayBillingCheckout(it, starterSku) } },
                    testTag = "subscribe_starter_tier_button"
                )
            }
        }

        // Co-Pilot Pro Tier
        if (copilotEnabled) {
            item {
                TierPlanCard(
                    title = PartnerTier.COPILOT_PARTNER.label,
                    priceLabel = "${FinancialCalculator.formatCurrency(copilotUsd)}/mo",
                    isCurrent = currentTier == PartnerTier.COPILOT_PARTNER,
                    highlight = true,
                    bullets = listOf(
                        "Everything in Starter Academy + Multi-Project Areas",
                        "AI Photo + Location Estimator (DIY vs Pro Labor)",
                        "Before -> After Visualizer, Virtual Staging & ROI Graph",
                        "Shareable Partnership Link & Accounting Ledger Export"
                    ),
                    ctaLabel = if (currentTier == PartnerTier.COPILOT_PARTNER) "Active Plan" else "Subscribe Co-Pilot (${FinancialCalculator.formatCurrency(copilotUsd)}/mo)",
                    enabled = activity != null && currentTier != PartnerTier.COPILOT_PARTNER,
                    onClick = { activity?.let { viewModel.launchPlayBillingCheckout(it, copilotSku) } },
                    testTag = "subscribe_copilot_tier_button"
                )
            }
        }

        // "We Take the Wheel" Turnkey Managed Fee Structure
        if (managedEnabled) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateTealDeep),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = Color(0xFFFFB49E))
                            Text(
                                "WE TAKE THE WHEEL — TURNKEY MANAGED FLIP",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFFB49E)
                            )
                        }
                        Text(
                            "Full-Service Project Management Fee Structure",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Our team manages acquisition underwriting, contractor bidding, draw inspections, procurement, and exit staging for you.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )

                        Surface(color = Color.White.copy(alpha = 0.12f), shape = MaterialTheme.shapes.small) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "1. Onboarding Setup Retainer: ${FinancialCalculator.formatCurrency(retainerUsd)} one-time",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Text(
                                    "2. Choose Your Execution Fee Model:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFFB49E)
                                )
                                Text(
                                    "• Option A — ${rehabFeePct.toInt()}% of Rehab Budget ($2,500 min)" +
                                        if (activeProject != null) " -> Est. ${FinancialCalculator.formatCurrency(estPctFee)} for ${activeProject.title}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                                Text(
                                    "• Option B — ${FinancialCalculator.formatCurrency(oversightUsd)}/mo Active Project Oversight",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                                Text(
                                    "• Option C — ${jvSplitPct.toInt()}% Net Profit Joint-Venture Split" +
                                        if (financialSummary != null) " -> Est. ${FinancialCalculator.formatCurrency(financialSummary.baseScenario.netProfit.coerceAtLeast(0.0) * (jvSplitPct / 100.0))}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = activeProject != null,
                                onClick = onOpenManagedIntake,
                                modifier = Modifier.weight(1f).testTag("request_managed_flip_button")
                            ) {
                                Icon(Icons.Default.Handshake, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Hand Us the Keys", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                enabled = activity != null,
                                onClick = { activity?.let { viewModel.launchPlayBillingCheckout(it, retainerSku) } },
                                modifier = Modifier.weight(1f).testTag("pay_managed_retainer_button")
                            ) {
                                Text(
                                    "Pay ${FinancialCalculator.formatCurrency(retainerUsd)} Retainer",
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Submitted Managed Requests
        if (requests.isNotEmpty()) {
            item {
                Text("Your Managed Partnership Requests (${requests.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(requests, key = { it.id }) { req ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(req.projectTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) {
                                Text(req.status, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        Text(
                            "${req.feeModelEnum().label} • Est. Fee ${FinancialCalculator.formatCurrency(req.estimatedMgmtFeeUsd)} • Retainer ${if (req.retainerPaid) "Paid" else "${FinancialCalculator.formatCurrency(req.setupRetainerUsd)} Due"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!req.retainerPaid && activity != null) {
                            OutlinedButton(
                                onClick = { viewModel.launchPlayBillingCheckout(activity, retainerSku, req.id) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Pay ${FinancialCalculator.formatCurrency(req.setupRetainerUsd)} Retainer via Google Play")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TierPlanCard(
    title: String,
    priceLabel: String,
    isCurrent: Boolean,
    highlight: Boolean = false,
    bullets: List<String>,
    ctaLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(priceLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            bullets.forEach { b ->
                Text("• $b", style = MaterialTheme.typography.bodySmall)
            }
            Button(
                enabled = enabled && !isCurrent,
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().testTag(testTag)
            ) { Text(ctaLabel) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManagedPartnershipIntakeDialog(
    project: FlipProject,
    summary: FinancialSummary?,
    config: MonetizationConfig?,
    onDismiss: () -> Unit,
    onSubmit: (ManagedFeeModel, String, String, String, String) -> Unit
) {
    var selectedModel by remember { mutableStateOf(ManagedFeeModel.PERCENT_REHAB_10) }
    var location by remember { mutableStateOf(project.cityStateZip.ifBlank { project.address }) }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(project.investorEmail) }
    var notes by remember { mutableStateOf("") }

    val rehab = project.rehabBudget
    val pctRate = config?.managedFeePercentOfRehab ?: 10.0
    val monthlyUsd = config?.managedMonthlyOversightUsd ?: 495.0
    val jvPct = config?.managedProfitSplitPct ?: 20.0
    val estFee = when (selectedModel) {
        ManagedFeeModel.PERCENT_REHAB_10 -> maxOf(2500.0, rehab * (pctRate / 100.0))
        ManagedFeeModel.MONTHLY_495 -> monthlyUsd * project.holdingMonths.coerceAtLeast(1L)
        ManagedFeeModel.JV_SPLIT_20 -> ((summary?.baseScenario?.netProfit ?: 0.0) * (jvPct / 100.0)).coerceAtLeast(0.0)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Turnkey Managed Flip Request") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Project: ${project.title} (Rehab ${FinancialCalculator.formatCurrency(rehab)})",
                    style = MaterialTheme.typography.labelLarge
                )
                Text("Select Fee Structure", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ManagedFeeModel.entries.forEach { m ->
                        FilterChip(
                            selected = selectedModel == m,
                            onClick = { selectedModel = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                Text(
                    "Estimated Mgmt Fee: ${FinancialCalculator.formatCurrency(estFee)} + ${FinancialCalculator.formatCurrency(config?.managedSetupRetainerUsd ?: 950.0)} setup retainer",
                    style = MaterialTheme.typography.labelMedium,
                    color = ProfitGreen,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Property City / Market") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Goals / Timeline / Financing Status") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedModel, location, phone, email, notes) },
                modifier = Modifier.testTag("confirm_managed_request_button")
            ) { Text("Submit Request") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
