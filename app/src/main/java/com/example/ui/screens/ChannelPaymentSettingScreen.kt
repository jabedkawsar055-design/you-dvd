package com.example.ui.screens

import androidx.compose.runtime.Composable
import com.example.localization.TuboxUiStrings
import com.example.ui.viewmodel.TuboxViewModel

/**
 * Unified entry point for the Channel Owner's TUBOX Creator Payment system
 * (replacing legacy standalone Bangladesh Payment Settings).
 */
@Composable
fun ChannelPaymentSettingsScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onCreateChannel: () -> Unit,
    onOpenSignIn: () -> Unit
) {
    CreatorPaymentHubScreen(
        vm = vm,
        strings = strings,
        onCreateChannel = onCreateChannel,
        onOpenSignIn = onOpenSignIn
    )
}
