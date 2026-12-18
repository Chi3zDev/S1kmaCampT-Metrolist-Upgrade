package com.metrolist.shared.ui

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

val LocalIsTv: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

val LocalIsInPipMode: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/** True while the window is a split-screen, floating or freeform window, where the app must not hide bars or fix the orientation. */
val LocalIsInMultiWindowMode: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

val LocalPlayerImmersiveMode: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }
