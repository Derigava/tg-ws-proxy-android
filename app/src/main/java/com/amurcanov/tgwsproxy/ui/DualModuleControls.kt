package com.amurcanov.tgwsproxy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.amurcanov.tgwsproxy.R
import com.amurcanov.tgwsproxy.ServiceSelection

@Composable
internal fun DualModuleControls(
    selection: ServiceSelection,
    onSelectionChange: (ServiceSelection) -> Unit,
    visualState: CursorVisualState,
    status: String,
    powerDescription: String,
    onPower: () -> Unit,
    showVpnWarning: Boolean,
    socksMode: Boolean,
    applyInTelegramEnabled: Boolean,
    onApplyInTelegram: () -> Unit,
    modifier: Modifier = Modifier,
    telegramRunning: Boolean = false,
    dpiRunning: Boolean = false,
    onApplyChanges: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            CursorSwitch(visualState, powerDescription, status, onPower)
            Column(Modifier.weight(1f)) {
                Text(status, color = if (visualState == CursorVisualState.On) Brand.accent else Brand.ink, style = MaterialTheme.typography.titleSmall)
                Text(powerDescription, color = Brand.muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        SectionLabel(stringResource(R.string.services_title))
        val tag = if (socksMode) "SOCKS5" else stringResource(R.string.home_vpn)
        val subtitle = stringResource(if (socksMode) R.string.socks_subtitle else R.string.home_vpn_subtitle)
        val running = stringResource(R.string.module_running)
        ServiceRow(stringResource(R.string.home_telegram), if (telegramRunning) running else stringResource(R.string.home_tg_subtitle), stringResource(R.string.home_proxy), selection.telegram) { onSelectionChange(selection.copy(telegram = it)) }
        ServiceRow(stringResource(R.string.home_youtube), if (dpiRunning && selection.youtube) running else subtitle, tag, selection.youtube) { onSelectionChange(selection.copy(youtube = it)) }
        ServiceRow(stringResource(R.string.home_discord), if (dpiRunning && selection.discord) running else subtitle, tag, selection.discord) { onSelectionChange(selection.copy(discord = it)) }
        if (selection.needsDpi && !socksMode) {
            Text(stringResource(R.string.home_vpn_selection_warning), Modifier.padding(vertical = 8.dp), color = Brand.alert, style = MaterialTheme.typography.bodyMedium)
        }
        if (showVpnWarning) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).border(1.dp, Brand.line)) {
                Spacer(Modifier.width(4.dp).heightIn(min = 64.dp).background(Brand.alert))
                Text(stringResource(R.string.home_vpn_warning), Modifier.padding(12.dp), color = Brand.alert, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (socksMode && selection.needsDpi) Text(stringResource(R.string.home_socks_warning), Modifier.padding(vertical = 8.dp), color = Brand.alert, style = MaterialTheme.typography.bodyMedium)
        if (onApplyChanges != null) BrandButton(stringResource(R.string.apply_changes), onClick = onApplyChanges)
        if (selection.telegram && applyInTelegramEnabled) {
            BrandOutlineButton(text = stringResource(R.string.apply_in_telegram), onClick = onApplyInTelegram)
        }
    }
}

@Composable
private fun ServiceRow(name: String, subtitle: String, tag: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox, onValueChange = onChecked).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(24.dp).border(2.dp, Brand.accent).background(if (checked) Brand.accent else Brand.bg), contentAlignment = Alignment.Center) {
            if (checked) Text("✓", color = Brand.bg, style = MaterialTheme.typography.labelMedium)
        }
        Column(Modifier.weight(1f)) {
            Text(name, color = Brand.ink, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, color = Brand.muted, style = MaterialTheme.typography.bodyMedium)
        }
        MonoLabel(tag)
    }
}
