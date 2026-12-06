package com.hazelwick.demo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hazelwick.demo.domain.Errors
import com.hazelwick.demo.domain.Rules
import com.hazelwick.demo.model.OwnerNumbers
import com.hazelwick.demo.ui.components.Eyebrow
import com.hazelwick.demo.ui.components.NoticeBanner
import com.hazelwick.demo.ui.components.Pill
import com.hazelwick.demo.ui.components.PrimaryButton
import com.hazelwick.demo.ui.components.SecondaryButton
import com.hazelwick.demo.ui.components.SoftCard
import com.hazelwick.demo.ui.components.StatTile
import com.hazelwick.demo.ui.theme.Brand
import com.hazelwick.demo.ui.theme.CodeStyle
import com.hazelwick.demo.ui.theme.SmallCodeStyle
import com.hazelwick.demo.viewmodel.OwnerUiState
import com.hazelwick.demo.viewmodel.PendingConfirm
import com.hazelwick.demo.viewmodel.TillUiState

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Brand.Primary,
    unfocusedBorderColor = Brand.Line,
    focusedContainerColor = Brand.SurfaceAlt,
    unfocusedContainerColor = Brand.SurfaceAlt,
    cursorColor = Brand.Primary,
)

// ---------------------------------------------------------------- M6 Till

@Composable
fun TillScreen(
    state: TillUiState,
    staffName: String,
    onQuery: (String) -> Unit,
    onLookup: () -> Unit,
    onQty: (Int) -> Unit,
    onCredit: () -> Unit,
    onUndo: () -> Unit,
    onCancel: () -> Unit,
    onMarkRedeemed: () -> Unit,
    onConfirm: (String) -> Unit,
    onDismissConfirm: () -> Unit,
    onSignOut: () -> Unit,
    onSettings: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    Scaffold(containerColor = Brand.Cream) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Eyebrow(staffName)
                    Text("Till", style = MaterialTheme.typography.displayLarge)
                }
                if (onBack != null) TextButton(onClick = onBack) { Text("Numbers", color = Brand.Primary) }
                TextButton(onClick = onSignOut) {
                    Icon(Icons.Rounded.ExitToApp, null, tint = Brand.Primary, modifier = Modifier.size(18.dp))
                    Text("  Sign out", color = Brand.Primary)
                }
            }

            val atHome = state.member == null && state.codeHit == null && state.redeemed == null
            if (atHome) {
                Text("Next customer, please", style = MaterialTheme.typography.titleLarge)
                Text("Type the member code, or a reward code, then look it up.", style = MaterialTheme.typography.bodyLarge, color = Brand.InkMuted)
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQuery,
                    label = { Text("Code") },
                    placeholder = { Text("482 193 or RDM-XXXX", color = Brand.InkMuted) },
                    singleLine = true,
                    textStyle = SmallCodeStyle,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onLookup() }),
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton("Look up", onLookup, enabled = !state.loading)
            }

            state.notice?.let { NoticeBanner(it) }
            if (state.loading) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand.Primary) }

            state.member?.let { m ->
                SoftCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(m.member.fullName, style = MaterialTheme.typography.titleLarge)
                        Text(Rules.formatMemberCode(m.member.memberCode), style = CodeStyle, color = Brand.Primary)
                        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile("Stamps", "${m.balance.currentStamps} of ${m.stampsPerCard}", Modifier.weight(1f))
                            StatTile("Rewards available", "${m.balance.rewardsAvailable}", Modifier.weight(1f), highlight = m.balance.rewardsAvailable > 0)
                            StatTile("To next treat", "${m.toNextTreat}", Modifier.weight(1f))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("How many stamps", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Stepper(state.qty, 1, m.maxStampsPerOrder, onQty)
                        }
                        PrimaryButton(state.creditLabel, onCredit, enabled = !state.loading)
                        SecondaryButton("Undo last stamp", onUndo, enabled = !state.loading)
                        TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Cancel", color = Brand.InkMuted) }
                    }
                }
            }

            state.codeHit?.let { h ->
                SoftCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Pill(Rules.codeTypeLabel(h.code.kind), Brand.AccentSoft, Brand.Primary)
                        Text(h.label, style = MaterialTheme.typography.titleLarge)
                        Text(h.code.code, style = SmallCodeStyle, color = Brand.Primary)
                        Text(h.memberName, style = MaterialTheme.typography.bodyLarge, color = Brand.InkMuted)
                        if (h.redeemed) {
                            NoticeBanner(com.hazelwick.demo.viewmodel.Notice(Errors.messageFor("ALREADY_REDEEMED")))
                        } else {
                            PrimaryButton("Mark as redeemed", onMarkRedeemed, enabled = !state.loading)
                        }
                        TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Cancel", color = Brand.InkMuted) }
                    }
                }
            }

            state.redeemed?.let { r ->
                SoftCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(64.dp).clip(CircleShape).background(Brand.SageSoft), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, null, tint = Brand.Sage, modifier = Modifier.size(36.dp))
                        }
                        Text("Redeemed", style = MaterialTheme.typography.titleLarge, color = Brand.Sage)
                        Text(r.label, style = MaterialTheme.typography.titleMedium)
                        Text(r.memberName, style = MaterialTheme.typography.bodyLarge, color = Brand.InkMuted)
                        Spacer(Modifier.height(4.dp))
                        PrimaryButton("Next customer", onCancel)
                    }
                }
            }

            TextButton(onClick = onSettings) {
                Icon(Icons.Rounded.Settings, null, tint = Brand.InkMuted, modifier = Modifier.size(18.dp))
                Text("  Demo settings", color = Brand.InkMuted)
            }
        }
    }

    state.confirm?.let { which -> ConfirmDialog(which, onConfirm, onDismissConfirm) }
}

@Composable
private fun Stepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepperButton(Icons.Rounded.Clear, "Fewer stamps", value > min) { onChange(value - 1) }
        Text("$value", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.width(44.dp))
        StepperButton(Icons.Rounded.Add, "More stamps", value < max) { onChange(value + 1) }
    }
}

@Composable
private fun StepperButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(Brand.SurfaceAlt).border(1.dp, Brand.Line, CircleShape)
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        // the Clear glyph stands in for "minus" in a stepper, so draw a bar instead
        if (icon == Icons.Rounded.Clear) Box(Modifier.width(16.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Brand.Primary))
        else Icon(icon, null, tint = Brand.Primary)
    }
}

@Composable
private fun ConfirmDialog(which: PendingConfirm, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Brand.Surface,
        shape = RoundedCornerShape(16.dp),
        title = { Text(if (which == PendingConfirm.Undo) "Confirm undo" else "Confirm stamp", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(Errors.messageFor("CONFIRM_REQUIRED"), style = MaterialTheme.typography.bodyLarge, color = Brand.InkMuted)
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, label = { Text("Your code") }, singleLine = true,
                    shape = RoundedCornerShape(12.dp), colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onConfirm(text) }),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text("Confirm", color = Brand.Primary) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Brand.InkMuted) } },
    )
}

// ---------------------------------------------------------------- M7 Owner

private data class OwnerTab(val label: String, val icon: ImageVector, val enabled: Boolean)

@Composable
fun OwnerScreen(
    state: OwnerUiState,
    onOpenTill: () -> Unit,
    onSignOut: () -> Unit,
    onSettings: () -> Unit,
) {
    Scaffold(containerColor = Brand.Cream, bottomBar = { OwnerTabBar() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Eyebrow("Owner")
                    Text("Numbers", style = MaterialTheme.typography.displayLarge)
                }
                IconButton(onClick = onSignOut) { Icon(Icons.Rounded.ExitToApp, "Sign out", tint = Brand.InkMuted) }
            }
            SecondaryButton("Open till", onOpenTill)
            state.notice?.let { NoticeBanner(it) }
            if (state.loading) Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand.Primary) }
            state.numbers?.let { n -> NumbersGrid(n) }
            TextButton(onClick = onSettings) {
                Icon(Icons.Rounded.Settings, null, tint = Brand.InkMuted, modifier = Modifier.size(18.dp))
                Text("  Demo settings", color = Brand.InkMuted)
            }
        }
    }
}

@Composable
private fun NumbersGrid(n: OwnerNumbers) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile("Members", "${n.members}", Modifier.fillMaxWidth(), hero = true, highlight = true)
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("New this week", "${n.newThisWeek}", Modifier.weight(1f))
            StatTile("Active in 30 days", "${n.active30d}", Modifier.weight(1f))
        }
        Eyebrow("Stamps", Modifier.padding(top = 8.dp))
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Today", "${n.stampsToday}", Modifier.weight(1f))
            StatTile("Last 7 days", "${n.stamps7d}", Modifier.weight(1f))
            StatTile("Last 30 days", "${n.stamps30d}", Modifier.weight(1f))
        }
        Eyebrow("Redeemed", Modifier.padding(top = 8.dp))
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Rewards", "${n.rewardsRedeemed}", Modifier.weight(1f))
            StatTile("Birthday treats", "${n.birthdaysRedeemed}", Modifier.weight(1f))
            StatTile("Specials", "${n.specialsRedeemed}", Modifier.weight(1f))
        }
    }
}

@Composable
private fun OwnerTabBar() {
    val tabs = listOf(
        OwnerTab("Numbers", Icons.Rounded.Home, true),
        OwnerTab("Staff", Icons.Rounded.Person, false),
        OwnerTab("Specials", Icons.Rounded.Star, false),
        OwnerTab("Rewards", Icons.Rounded.Favorite, false),
        OwnerTab("Activity", Icons.Rounded.List, false),
        OwnerTab("Customers", Icons.Rounded.Face, false),
    )
    Column(Modifier.fillMaxWidth().background(Brand.Surface).navigationBarsPadding()) {
        Text(
            "Skipped in demo: Staff, Specials, Rewards, Activity, Customers",
            style = MaterialTheme.typography.bodySmall, color = Brand.InkMuted,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            tabs.forEach { t ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (t.enabled) Brand.AccentSoft else Brand.Surface)
                        .alpha(if (t.enabled) 1f else 0.45f)
                        .padding(horizontal = 2.dp, vertical = 8.dp)
                        .semantics { contentDescription = if (t.enabled) t.label else "${t.label}, skipped in demo" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(if (t.enabled) t.icon else Icons.Rounded.Lock, null, tint = if (t.enabled) Brand.Primary else Brand.InkMuted, modifier = Modifier.size(22.dp))
                    Text(
                        t.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = if (t.enabled) Brand.Primary else Brand.InkMuted,
                        maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
