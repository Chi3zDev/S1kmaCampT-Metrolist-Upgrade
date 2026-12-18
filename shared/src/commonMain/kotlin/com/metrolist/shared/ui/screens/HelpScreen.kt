/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package com.metrolist.shared.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_background_title
import com.metrolist.shared.generated.resources.appearance_player
import com.metrolist.shared.generated.resources.appearance_player_style
import com.metrolist.shared.generated.resources.appearance_theme
import com.metrolist.shared.generated.resources.appearance_title
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.backup_restore_title
import com.metrolist.shared.generated.resources.fonts
import com.metrolist.shared.generated.resources.glass_settings_title
import com.metrolist.shared.generated.resources.help_backup_body
import com.metrolist.shared.generated.resources.help_backup_title
import com.metrolist.shared.generated.resources.help_fonts_body
import com.metrolist.shared.generated.resources.help_fonts_title
import com.metrolist.shared.generated.resources.help_glass_body
import com.metrolist.shared.generated.resources.help_glass_title
import com.metrolist.shared.generated.resources.help_intro
import com.metrolist.shared.generated.resources.help_library_body
import com.metrolist.shared.generated.resources.help_library_title
import com.metrolist.shared.generated.resources.help_lyrics_settings_body
import com.metrolist.shared.generated.resources.help_lyrics_settings_title
import com.metrolist.shared.generated.resources.help_lyrics_video_body
import com.metrolist.shared.generated.resources.help_lyrics_video_title
import com.metrolist.shared.generated.resources.help_play_body
import com.metrolist.shared.generated.resources.help_play_title
import com.metrolist.shared.generated.resources.help_player_body
import com.metrolist.shared.generated.resources.help_player_title
import com.metrolist.shared.generated.resources.help_quick_body
import com.metrolist.shared.generated.resources.help_quick_title
import com.metrolist.shared.generated.resources.help_share_lyrics_body
import com.metrolist.shared.generated.resources.help_share_lyrics_title
import com.metrolist.shared.generated.resources.help_share_player_body
import com.metrolist.shared.generated.resources.help_share_player_title
import com.metrolist.shared.generated.resources.help_start_body
import com.metrolist.shared.generated.resources.help_start_title
import com.metrolist.shared.generated.resources.help_theme_body
import com.metrolist.shared.generated.resources.help_theme_title
import com.metrolist.shared.generated.resources.help_tips_body
import com.metrolist.shared.generated.resources.help_tips_title
import com.metrolist.shared.generated.resources.help_title
import com.metrolist.shared.generated.resources.help_wallpaper_body
import com.metrolist.shared.generated.resources.help_wallpaper_title
import com.metrolist.shared.generated.resources.help_where
import com.metrolist.shared.generated.resources.home
import com.metrolist.shared.generated.resources.library
import com.metrolist.shared.generated.resources.lyrics_mode_video
import com.metrolist.shared.generated.resources.lyrics_settings_title
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.player_share_view
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.share_lyrics
import com.metrolist.shared.ui.components.appPageBackground
import com.metrolist.shared.ui.components.glassCardBorder
import com.metrolist.shared.ui.components.glassCardColor
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** One help entry: what it is, the steps, and the menu path that leads to it. */
private class HelpTopic(
    val icon: ImageVector,
    val title: StringResource,
    val body: StringResource,
    val where: List<StringResource>,
)

private val HelpTopics =
    listOf(
        HelpTopic(MetrolistIcons.Outlined.Search, Res.string.help_play_title, Res.string.help_play_body, listOf(Res.string.search)),
        HelpTopic(
            MetrolistIcons.Outlined.LibraryMusic,
            Res.string.help_library_title,
            Res.string.help_library_body,
            listOf(Res.string.library),
        ),
        HelpTopic(MetrolistIcons.Outlined.AudioCapture, Res.string.help_quick_title, Res.string.help_quick_body, listOf(Res.string.home)),
        HelpTopic(
            MetrolistIcons.Outlined.Backup,
            Res.string.help_backup_title,
            Res.string.help_backup_body,
            listOf(Res.string.settings, Res.string.backup_restore_title),
        ),
        HelpTopic(MetrolistIcons.Outlined.Info, Res.string.help_start_title, Res.string.help_start_body, listOf(Res.string.settings)),
        HelpTopic(
            MetrolistIcons.Outlined.Tune,
            Res.string.help_fonts_title,
            Res.string.help_fonts_body,
            listOf(Res.string.settings, Res.string.appearance_title, Res.string.fonts),
        ),
        HelpTopic(
            MetrolistIcons.Outlined.Palette,
            Res.string.help_theme_title,
            Res.string.help_theme_body,
            listOf(Res.string.settings, Res.string.appearance_title, Res.string.appearance_theme),
        ),
        HelpTopic(
            MetrolistIcons.Outlined.Image,
            Res.string.help_wallpaper_title,
            Res.string.help_wallpaper_body,
            listOf(Res.string.settings, Res.string.appearance_title, Res.string.app_background_title),
        ),
        HelpTopic(
            MetrolistIcons.Outlined.AutoAwesome,
            Res.string.help_glass_title,
            Res.string.help_glass_body,
            listOf(Res.string.settings, Res.string.appearance_title, Res.string.glass_settings_title),
        ),
        HelpTopic(
            MetrolistIcons.Outlined.Album,
            Res.string.help_player_title,
            Res.string.help_player_body,
            listOf(Res.string.settings, Res.string.appearance_title, Res.string.appearance_player, Res.string.appearance_player_style),
        ),
        HelpTopic(
            MetrolistIcons.Outlined.Share,
            Res.string.help_share_player_title,
            Res.string.help_share_player_body,
            listOf(Res.string.more_options, Res.string.player_share_view),
        ),
        HelpTopic(
            MetrolistIcons.Outlined.Lyrics,
            Res.string.help_share_lyrics_title,
            Res.string.help_share_lyrics_body,
            listOf(Res.string.share_lyrics),
        ),
        HelpTopic(
            MetrolistIcons.Filled.Movie,
            Res.string.help_lyrics_video_title,
            Res.string.help_lyrics_video_body,
            listOf(Res.string.share_lyrics, Res.string.lyrics_mode_video),
        ),
        HelpTopic(
            MetrolistIcons.Outlined.Translate,
            Res.string.help_lyrics_settings_title,
            Res.string.help_lyrics_settings_body,
            listOf(Res.string.settings, Res.string.lyrics_settings_title),
        ),
        HelpTopic(MetrolistIcons.Outlined.Settings, Res.string.help_tips_title, Res.string.help_tips_body, emptyList()),
    )

/**
 * A guide for new users to the customization features and where each one lives. Topics open and close on tap.
 * [onNavigateBack] is null when the host already shows a top bar.
 */
@Composable
fun HelpScreen(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    bottomInset: Dp = 0.dp,
    onNavigateBack: (() -> Unit)? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(setOf(0)) }
    Scaffold(
        modifier = modifier,
        containerColor = if (onNavigateBack == null) Color.Transparent else appPageBackground(MaterialTheme.colorScheme.surface),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (onNavigateBack != null) {
                TopAppBar(
                    title = { Text(stringResource(Res.string.help_title)) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                        }
                    },
                )
            }
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScrollWithDrag(rememberScrollState())
                    .padding(contentPadding)
                    .padding(bottom = bottomInset),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(Res.string.help_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HelpTopics.forEachIndexed { index, topic ->
                HelpTopicCard(
                    topic = topic,
                    expanded = index in expanded,
                    onToggle = { expanded = if (index in expanded) expanded - index else expanded + index },
                )
            }
        }
    }
}

@Composable
private fun HelpTopicCard(
    topic: HelpTopic,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Surface(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = glassCardColor(MaterialTheme.colorScheme.surfaceContainer),
        border = glassCardBorder(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(topic.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
                }
                Text(
                    stringResource(topic.title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    MetrolistIcons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.rotate(if (expanded) 180f else 0f),
                )
            }
            AnimatedVisibility(expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (topic.where.isNotEmpty()) {
                        val path = topic.where.map { stringResource(it) }.joinToString(" › ")
                        Text(
                            stringResource(Res.string.help_where, path),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(stringResource(topic.body), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
