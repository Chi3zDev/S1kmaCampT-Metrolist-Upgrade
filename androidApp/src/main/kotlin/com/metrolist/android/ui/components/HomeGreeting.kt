/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.home_greeting_afternoon
import com.metrolist.shared.generated.resources.home_greeting_day
import com.metrolist.shared.generated.resources.home_greeting_evening
import com.metrolist.shared.generated.resources.home_greeting_morning
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Today's date over a greeting that follows the time of day. */
@Composable
fun HomeGreeting(modifier: Modifier = Modifier) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LifecycleResumeEffect(Unit) {
        now = LocalDateTime.now()
        onPauseOrDispose {}
    }
    val locale = LocalConfiguration.current.locales[0]
    val date = now.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale))
    val greeting =
        when (now.hour) {
            in 4..10 -> Res.string.home_greeting_morning
            in 11..14 -> Res.string.home_greeting_day
            in 15..17 -> Res.string.home_greeting_afternoon
            else -> Res.string.home_greeting_evening
        }
    Column(modifier.fillMaxWidth()) {
        Text(date, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(greeting),
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
