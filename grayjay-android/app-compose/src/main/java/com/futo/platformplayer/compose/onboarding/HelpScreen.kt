package com.futo.platformplayer.compose.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.futo.platformplayer.compose.R
import com.futo.platformplayer.compose.ui.screens.compactUi
import com.futo.platformplayer.compose.ui.sourceStringResource as stringResource

@Composable
internal fun HelpScreen(
    guide: HelpGuideState,
    sourceProfilesEnabled: Boolean = false,
    canUseYoutube: Boolean = true,
    musicMode: Boolean = false,
) {
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val setup = LocalGuidedSetup.current
    val topics = remember(musicMode, sourceProfilesEnabled, canUseYoutube) {
        applicableHelpTopics(musicMode, sourceProfilesEnabled, canUseYoutube)
    }
    Dialog(onDismissRequest = { guide.visible = false }, properties =
        DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val compact = compactUi()
        val margin = if (compact) 14.dp else 20.dp
        val colors = MaterialTheme.colorScheme
        val light = colors.surface.luminance() > .5f
        val view = LocalView.current
        DisposableEffect(view, light) {
            val window = (view.parent as? DialogWindowProvider)?.window
            val setIcons = Runnable {
                window?.let {
                    WindowCompat.getInsetsController(it, view).apply {
                        isAppearanceLightStatusBars = light
                        isAppearanceLightNavigationBars = light
                    }
                }
            }
            view.post(setIcons)
            onDispose { view.removeCallbacks(setIcons) }
        }
        Surface(Modifier.fillMaxSize(), color = if (light) colors.surfaceContainerLow else colors.surface) {
            Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(start = margin + 4.dp, end = margin - 8.dp)
                        .heightIn(min = if (compact) 60.dp else 72.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.help_title), Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = { guide.visible = false }, modifier = Modifier.testTag("help-close")) {
                            Icon(Icons.Outlined.Close, stringResource(R.string.close))
                        }
                    }
                    LazyColumn(Modifier.fillMaxWidth().testTag("help-topics"),
                        contentPadding = PaddingValues(start = margin, end = margin, top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        item("setup") {
                            HelpSetupCard(compact) { guide.visible = false; guide.stop(); setup.open() }
                        }
                        item("section") {
                            Text(stringResource(R.string.help_guides_heading),
                                Modifier.padding(start = 6.dp, top = if (compact) 16.dp else 22.dp, bottom = 8.dp)
                                    .semantics { heading() },
                                style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant)
                        }
                        itemsIndexed(topics, key = { _, topic -> topic.name }) { index, topic ->
                            val open = expanded == topic.name
                            HelpTopicRow(topic, open, compact, index == 0, index == topics.lastIndex,
                                toggle = { expanded = if (open) null else topic.name },
                                start = { guide.start(topic) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpSetupCard(compact: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(540, easing = FastOutSlowInEasing)) }
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag("help-guided-setup"),
        shape = RoundedCornerShape(24.dp), color = lerp(colors.surface, colors.primaryContainer, .76f),
        contentColor = colors.onSurface) {
        Row(Modifier.padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(if (compact) 56.dp else 68.dp).drawBehind {
                val r = size.minDimension / 2f
                drawCircle(accent.copy(alpha = .10f), radius = r * .87f)
                fun sparkle(x: Float, y: Float, radius: Float) {
                    val point = Offset(x * size.width, y * size.height)
                    val half = radius * r * reveal.value
                    val thickness = half * .46f
                    drawLine(accent, point - Offset(half, 0f), point + Offset(half, 0f), thickness)
                    drawLine(accent, point - Offset(0f, half), point + Offset(0f, half), thickness)
                }
                sparkle(.12f, .29f, .14f)
                sparkle(.92f, .6f, .12f)
                drawCircle(accent, r * .065f * reveal.value, Offset(.77f * size.width, .13f * size.height))
            }, contentAlignment = Alignment.Center) {
                WizardMark(Modifier.fillMaxSize(.67f).graphicsLayer {
                    rotationZ = -12f * (1f - reveal.value)
                    scaleX = .84f + .16f * reveal.value
                    scaleY = scaleX
                })
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.guided_setup_action), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.help_setup_hint), style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(22.dp), tint = accent)
        }
    }
}

private val HelpTopic.icon get() = when (this) {
    HelpTopic.Playlist -> Icons.AutoMirrored.Outlined.PlaylistAdd
    HelpTopic.Music -> Icons.Outlined.MusicNote
    HelpTopic.Random -> Icons.Outlined.Shuffle
    HelpTopic.Album -> Icons.Outlined.Album
    HelpTopic.Download, HelpTopic.SpotifyOffline -> Icons.Outlined.Download
    HelpTopic.Follow -> Icons.Outlined.Subscriptions
    HelpTopic.Profiles -> Icons.Outlined.ManageAccounts
    HelpTopic.SpotifyFavorites -> Icons.Outlined.Star
    HelpTopic.SpotifyOrder -> Icons.Outlined.Reorder
}

@Composable
private fun HelpTopicRow(
    topic: HelpTopic, open: Boolean, compact: Boolean, first: Boolean, last: Boolean,
    toggle: () -> Unit, start: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val normal = if (colors.surface.luminance() > .5f) colors.surfaceContainerLowest else colors.surfaceContainer
    val background by animateColorAsState(if (open) lerp(normal, colors.primaryContainer, .38f) else normal,
        tween(180), label = "help-row-fill")
    val rotation = animateFloatAsState(if (open) 180f else 0f, tween(200), label = "help-disclosure")
    val top = if (first) 22.dp else 5.dp
    val bottom = if (last) 22.dp else 5.dp
    val visibility = remember { MutableTransitionState(open) }.also { it.targetState = open }
    val requester = remember { BringIntoViewRequester() }
    // Only reveal as much as necessary, after both accordion rows have finished resizing.
    LaunchedEffect(open, visibility.isIdle) {
        if (open && visibility.isIdle) {
            withFrameNanos { }
            requester.bringIntoView()
        }
    }
    Surface(Modifier.fillMaxWidth().bringIntoViewRequester(requester),
        shape = RoundedCornerShape(top, top, bottom, bottom), color = background, contentColor = colors.onSurface) {
        Column {
            Row(Modifier.fillMaxWidth().testTag("help-topic-${topic.name}")
                .clickable(onClickLabel = stringResource(if (open) R.string.help_collapse else R.string.help_expand),
                    role = Role.Button, onClick = toggle)
                .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 11.dp else 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(if (compact) 36.dp else 40.dp)
                    .background(if (open) colors.primary else colors.primary.copy(alpha = .10f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(topic.icon, null, Modifier.size(if (compact) 20.dp else 22.dp),
                        tint = if (open) colors.onPrimary else colors.primary)
                }
                Text(stringResource(topic.title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Icon(Icons.Outlined.ExpandMore, null, Modifier.size(22.dp).graphicsLayer { rotationZ = rotation.value },
                    tint = if (open) colors.primary else colors.onSurfaceVariant)
            }
            AnimatedVisibility(visibleState = visibility, enter = expandVertically(tween(190), Alignment.Top) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(155), Alignment.Top) + fadeOut(tween(100))) {
                Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, bottom = 12.dp)) {
                    Text(stringResource(topic.description), style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val count = topic.steps.size
                        Text(pluralStringResource(R.plurals.help_step_count, count, count),
                            Modifier.align(Alignment.CenterVertically).padding(end = 12.dp),
                            color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                        Button(onClick = start, enabled = open, modifier = Modifier.testTag("help-start-${topic.name}"),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) {
                            Text(stringResource(R.string.help_show))
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
