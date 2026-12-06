package com.hazelwick.demo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hazelwick.demo.domain.Rules
import com.hazelwick.demo.ui.components.ActivityRow
import com.hazelwick.demo.ui.components.CodeSheetView
import com.hazelwick.demo.ui.components.Eyebrow
import com.hazelwick.demo.ui.components.NoticeBanner
import com.hazelwick.demo.ui.components.Pill
import com.hazelwick.demo.ui.components.PrimaryButton
import com.hazelwick.demo.ui.components.SecondaryButton
import com.hazelwick.demo.ui.components.SpecialTile
import com.hazelwick.demo.ui.components.StampCard
import com.hazelwick.demo.ui.components.StatTile
import com.hazelwick.demo.ui.theme.Brand
import com.hazelwick.demo.ui.theme.SmallCodeStyle
import com.hazelwick.demo.viewmodel.CardUiState
import com.hazelwick.demo.viewmodel.RewardsUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class CustomerTab { Card, Rewards }

@Composable
fun CustomerBottomBar(selected: CustomerTab, onSelect: (CustomerTab) -> Unit) {
    NavigationBar(containerColor = Brand.Surface, tonalElevation = 0.dp) {
        val colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Brand.Primary,
            selectedTextColor = Brand.Primary,
            indicatorColor = Brand.AccentSoft,
            unselectedIconColor = Brand.InkMuted,
            unselectedTextColor = Brand.InkMuted,
        )
        NavigationBarItem(selected == CustomerTab.Card, { onSelect(CustomerTab.Card) }, { Icon(Icons.Rounded.Home, null) }, label = { Text("Card") }, colors = colors)
        NavigationBarItem(selected == CustomerTab.Rewards, { onSelect(CustomerTab.Rewards) }, { Icon(Icons.Rounded.Star, null) }, label = { Text("Rewards") }, colors = colors)
    }
}

// ---------------------------------------------------------------- M3 Card

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardScreen(
    state: CardUiState,
    onRefresh: () -> Unit,
    onClaim: (com.hazelwick.demo.model.Special) -> Unit,
    onViewCode: (com.hazelwick.demo.model.Special) -> Unit,
    onOpenSpecial: (String) -> Unit,
    onDismissSheet: () -> Unit,
    onSignOut: () -> Unit,
    onTab: (CustomerTab) -> Unit,
) {
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Scaffold(
        containerColor = Brand.Cream,
        bottomBar = { CustomerBottomBar(CustomerTab.Card, onTab) },
    ) { pad ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { refreshing = true; onRefresh(); scope.launch { delay(600); refreshing = false } },
            modifier = Modifier.padding(pad).fillMaxSize(),
        ) {
            if (state.loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand.Primary) }
            } else LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow("Welcome back")
                            Spacer(Modifier.height(2.dp))
                            Text("Hi, ${state.firstName}", style = MaterialTheme.typography.displayLarge)
                        }
                        IconButton(onClick = onSignOut) { Icon(Icons.Rounded.ExitToApp, "Sign out", tint = Brand.InkMuted) }
                    }
                }
                item {
                    StampCard(
                        filled = state.filled,
                        total = state.settings.stampsPerCard,
                        rewardName = state.settings.rewardName,
                        ready = state.rewardReady,
                        modifier = Modifier.padding(horizontal = 20.dp).padding(top = 8.dp).fillMaxWidth(),
                    )
                }
                state.notice?.let { n -> item { NoticeBanner(n, Modifier.padding(horizontal = 20.dp)) } }
                item { SectionTitle("Specials", Modifier.padding(top = 16.dp)) }
                item {
                    if (state.specials.isEmpty()) {
                        Text("No specials right now. Check back soon.", style = MaterialTheme.typography.bodyLarge, color = Brand.InkMuted, modifier = Modifier.padding(horizontal = 20.dp))
                    } else LazyRow(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.specials, key = { it.id }) { s ->
                            val claimed = s.id in state.claimedCodes
                            SpecialTile(s, claimed, onOpen = { onOpenSpecial(s.id) }, onClaim = { if (claimed) onViewCode(s) else onClaim(s) })
                        }
                    }
                }
                item { SectionTitle("Recent activity", Modifier.padding(top = 16.dp)) }
                if (state.activity.isEmpty()) {
                    item { Text("Your stamps will show up here.", style = MaterialTheme.typography.bodyLarge, color = Brand.InkMuted, modifier = Modifier.padding(horizontal = 20.dp)) }
                } else items(state.activity, key = { it.id }) { a ->
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        ActivityRow(a, state.now)
                        HorizontalDivider(color = Brand.Line.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }
    state.sheet?.let { CodeSheetView(it, onDismissSheet) }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(horizontal = 20.dp))
}

// ---------------------------------------------------------------- M4 Rewards

/** LazyColumn keys must be unique across the whole list; codes and history can share ids (cod_146), so namespace them. */
fun codeKey(id: String): String = "code-$id"
fun historyKey(id: String): String = "hist-$id"

@Composable
fun RewardsScreen(
    state: RewardsUiState,
    onRedeem: () -> Unit,
    onBirthday: () -> Unit,
    onShowCode: (com.hazelwick.demo.model.Code) -> Unit,
    onDismissSheet: () -> Unit,
    onSettings: () -> Unit,
    onTab: (CustomerTab) -> Unit,
) {
    Scaffold(containerColor = Brand.Cream, bottomBar = { CustomerBottomBar(CustomerTab.Rewards, onTab) }) { pad ->
        if (state.loading) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand.Primary) }
        } else LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Eyebrow("Your stamps")
                    Text("Rewards", style = MaterialTheme.typography.displayLarge)
                }
            }
            item {
                Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Stamps now", "${state.balance.currentStamps}", Modifier.weight(1f))
                    StatTile("Total earned", "${state.balance.totalEarned}", Modifier.weight(1f))
                    StatTile("Rewards available", "${state.balance.rewardsAvailable}", Modifier.weight(1f), highlight = state.balance.rewardsAvailable > 0)
                }
            }
            state.notice?.let { n -> item { NoticeBanner(n, Modifier.padding(horizontal = 20.dp)) } }
            item {
                Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("Redeem reward", onRedeem, enabled = state.canRedeem)
                    if (!state.canRedeem) Text(state.lockedHint, style = MaterialTheme.typography.bodyMedium, color = Brand.InkMuted)
                    if (state.birthdayAvailable) SecondaryButton("Birthday treat", onBirthday)
                }
            }
            item { SectionTitle("Your codes", Modifier.padding(top = 16.dp)) }
            if (state.codes.isEmpty()) {
                item { Text("Codes you claim will live here.", style = MaterialTheme.typography.bodyLarge, color = Brand.InkMuted, modifier = Modifier.padding(horizontal = 20.dp)) }
            } else items(state.codes, key = { codeKey(it.id) }) { c ->
                Row(
                    Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.Surface)
                        .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(c.code, style = SmallCodeStyle, color = if (c.redeemedAt == null) Brand.Primary else Brand.InkMuted)
                        Text(
                            Rules.codeTypeLabel(c.kind) + " | " + Rules.relativeTime(c.createdAt, state.now),
                            style = MaterialTheme.typography.bodySmall, color = Brand.InkMuted,
                        )
                    }
                    if (c.redeemedAt != null) Pill("Used", Brand.SageSoft, Brand.Sage)
                    TextButton(onClick = { onShowCode(c) }) { Text("Show", color = Brand.Primary, fontWeight = FontWeight.Bold) }
                }
            }
            item { SectionTitle("History", Modifier.padding(top = 16.dp)) }
            if (state.history.isEmpty()) {
                item { Text("No activity yet.", style = MaterialTheme.typography.bodyLarge, color = Brand.InkMuted, modifier = Modifier.padding(horizontal = 20.dp)) }
            } else items(state.history, key = { historyKey(it.id) }) { a ->
                Column(Modifier.padding(horizontal = 20.dp)) {
                    ActivityRow(a, state.now)
                    HorizontalDivider(color = Brand.Line.copy(alpha = 0.7f))
                }
            }
            item {
                TextButton(onClick = onSettings, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Icon(Icons.Rounded.Settings, null, tint = Brand.InkMuted)
                    Text("  Demo settings", color = Brand.InkMuted)
                }
            }
        }
    }
    state.sheet?.let { CodeSheetView(it, onDismissSheet) }
}
