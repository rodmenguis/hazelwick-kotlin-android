package com.hazelwick.demo.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hazelwick.demo.domain.Rules
import com.hazelwick.demo.model.Role as AppRole
import com.hazelwick.demo.model.Session
import com.hazelwick.demo.model.SpecialStatus
import com.hazelwick.demo.ui.components.BunGlyph
import com.hazelwick.demo.ui.components.CodeSheetView
import com.hazelwick.demo.ui.components.CookieGlyph
import com.hazelwick.demo.ui.components.Eyebrow
import com.hazelwick.demo.ui.components.NoticeBanner
import com.hazelwick.demo.ui.components.Pill
import com.hazelwick.demo.ui.components.PrimaryButton
import com.hazelwick.demo.ui.components.SecondaryButton
import com.hazelwick.demo.ui.components.SoftCard
import com.hazelwick.demo.ui.components.SpecialArt
import com.hazelwick.demo.ui.components.WheatGlyph
import com.hazelwick.demo.ui.components.Wordmark
import com.hazelwick.demo.ui.theme.Brand
import com.hazelwick.demo.ui.theme.SmallCodeStyle
import com.hazelwick.demo.viewmodel.SignInUiState
import com.hazelwick.demo.viewmodel.SpecialUiState

// ---------------------------------------------------------------- M1 Welcome

@Composable
fun WelcomeScreen(headline: String, onJoin: () -> Unit, onHaveAccount: () -> Unit, onSettings: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brand.Cream)) {
        // soft decorative shapes, purely visual
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Brand.AccentSoft, radius = size.width * 0.55f, center = Offset(size.width * 1.0f, size.height * 0.02f))
            drawCircle(Brand.SurfaceAlt, radius = size.width * 0.45f, center = Offset(-size.width * 0.05f, size.height * 0.98f))
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(104.dp).clip(RoundedCornerShape(28.dp)).background(Brand.Primary),
                contentAlignment = Alignment.Center,
            ) { BunGlyph(64.dp, Brand.Cream) }
            Spacer(Modifier.height(24.dp))
            Wordmark()
            Spacer(Modifier.height(28.dp))
            Text(headline, style = MaterialTheme.typography.displayLarge, textAlign = TextAlign.Center, color = Brand.Ink)
            Spacer(Modifier.height(12.dp))
            Text(
                "Collect a stamp with every visit. Fill your card and the next bun is on us.",
                style = MaterialTheme.typography.bodyLarge,
                color = Brand.InkMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1.2f))
            PrimaryButton("Join the club", onJoin)
            Spacer(Modifier.height(12.dp))
            SecondaryButton("I already have an account", onHaveAccount)
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onSettings) {
                Icon(Icons.Rounded.Settings, null, tint = Brand.InkMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Demo settings", color = Brand.InkMuted)
            }
        }
    }
}

// ---------------------------------------------------------------- M2 Sign in

@Composable
fun SignInScreen(
    state: SignInUiState,
    onBack: () -> Unit,
    onToggleCustomer: () -> Unit,
    onContinue: (AppRole, String?) -> Unit,
    onRetry: () -> Unit,
    onSettings: () -> Unit,
) {
    Scaffold(containerColor = Brand.Cream) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Back", tint = Brand.Ink) }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Demo settings", tint = Brand.InkMuted) }
            }
            Text("Welcome in", style = MaterialTheme.typography.displayLarge)
            Spacer(Modifier.height(4.dp))
            Text("Pick a demo role. No passwords, nothing to remember.", style = MaterialTheme.typography.bodyLarge, color = Brand.InkMuted)
            Spacer(Modifier.height(20.dp))
            state.error?.let {
                NoticeBanner(com.hazelwick.demo.viewmodel.Notice(it))
                TextButton(onClick = onRetry) { Text("Try again", color = Brand.Primary) }
            }

            RoleCard(
                icon = Icons.Rounded.AccountCircle,
                title = "Continue as customer",
                subtitle = "Your stamp card, rewards and specials",
                trailing = if (state.customerExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                onClick = onToggleCustomer,
            ) {
                AnimatedVisibility(state.customerExpanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column {
                        HorizontalDivider(color = Brand.Line)
                        state.members.sortedBy { if (it.fullName == "Ava Demo") 0 else 1 }.forEach { m ->
                            Row(
                                Modifier.fillMaxWidth().clickable(role = Role.Button) { onContinue(AppRole.Customer, m.id) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(m.fullName, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                                    if (m.fullName == "Ava Demo") Text("Default demo member", style = MaterialTheme.typography.bodySmall, color = Brand.InkMuted)
                                }
                                Text(Rules.formatMemberCode(m.memberCode), style = SmallCodeStyle, color = Brand.Primary)
                            }
                            HorizontalDivider(color = Brand.Line.copy(alpha = 0.6f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            RoleCard(
                icon = Icons.Rounded.Person,
                title = "Continue as staff",
                subtitle = "Credit stamps and redeem codes at the till",
                onClick = { onContinue(AppRole.Staff, null) },
            )
            Spacer(Modifier.height(12.dp))
            RoleCard(
                icon = Icons.Rounded.Star,
                title = "Continue as owner",
                subtitle = "See how the shop is doing",
                onClick = { onContinue(AppRole.Owner, null) },
            )
            if (state.loading) {
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand.Primary) }
            }
            Spacer(Modifier.height(48.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun RoleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailing: ImageVector? = null,
    content: @Composable () -> Unit = {},
) {
    SoftCard(Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(16.dp).heightIn(min = 64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(Brand.AccentSoft), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = Brand.Primary)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.InkMuted)
                }
                if (trailing != null) Icon(trailing, null, tint = Brand.InkMuted)
            }
            content()
        }
    }
}


// ---------------------------------------------------------------- M5 Special detail

@Composable
fun SpecialDetailScreen(
    state: SpecialUiState,
    onBack: () -> Unit,
    onClaim: () -> Unit,
    onViewCode: () -> Unit,
    onJoin: () -> Unit,
    onDismissSheet: () -> Unit,
) {
    Scaffold(containerColor = Brand.Cream) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            IconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) { Icon(Icons.Rounded.ArrowBack, "Back", tint = Brand.Ink) }
            val detail = state.detail
            if (state.loading) {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand.Primary) }
            } else if (detail == null) {
                Column(Modifier.padding(20.dp)) { state.notice?.let { NoticeBanner(it) } }
            } else {
                val s = detail.special
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SpecialArt(s.imagePath, Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp)), glyphSize = 88.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Special", Brand.AccentSoft, Brand.Primary)
                        when (detail.status) {
                            SpecialStatus.Active -> Pill(detail.status.label, Brand.SageSoft, Brand.Sage)
                            else -> Pill(detail.status.label, Brand.SurfaceAlt, Brand.InkMuted)
                        }
                    }
                    Text(s.title, style = MaterialTheme.typography.displayLarge)
                    Text(s.description, style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
                    Column {
                        Eyebrow("When")
                        Spacer(Modifier.height(4.dp))
                        Text(Rules.availabilityText(s, withZone = true).replace(" PM", " PM").replace(" AM", " AM"), style = MaterialTheme.typography.bodyLarge, color = Brand.InkMuted)
                    }
                    state.notice?.let { NoticeBanner(it) }
                    when {
                        !state.signedIn -> {
                            if (detail.status == SpecialStatus.Active) PrimaryButton("Join to claim", onJoin)
                            else PrimaryButton(reason(detail.status), {}, enabled = false)
                        }
                        state.claimedCode != null -> PrimaryButton("View my code", onViewCode)
                        detail.status == SpecialStatus.Active -> PrimaryButton("Claim", onClaim)
                        else -> PrimaryButton(reason(detail.status), {}, enabled = false)
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
    state.sheet?.let { CodeSheetView(it, onDismissSheet) }
}

private fun reason(status: SpecialStatus) = when (status) {
    SpecialStatus.Upcoming -> "Not started yet"
    SpecialStatus.Ended -> "This special has ended"
    SpecialStatus.Withdrawn -> "Not running right now"
    SpecialStatus.Active -> "Claim"
}

