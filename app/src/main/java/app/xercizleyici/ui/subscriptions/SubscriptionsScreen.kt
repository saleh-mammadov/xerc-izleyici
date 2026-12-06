package app.xercizleyici.ui.subscriptions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.xercizleyici.R
import app.xercizleyici.data.Subscription
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.ui.kit.MoneyText
import app.xercizleyici.ui.theme.XercColors

@Composable
fun SubscriptionsRoute(onAdd: () -> Unit, onOpen: (Long) -> Unit) {
    val vm: SubscriptionsViewModel = viewModel(factory = SubscriptionsViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    SubscriptionsScreen(state, onAdd, onOpen)
}

/** Stitch `05-subscriptions`. */
@Composable
fun SubscriptionsScreen(state: SubscriptionsUiState, onAdd: () -> Unit, onOpen: (Long) -> Unit) {
    Column(Modifier.fillMaxSize().background(XercColors.Background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.sub_title), style = T10.Screen, color = XercColors.TextPrimary)
                Text(
                    stringResource(R.string.sub_monthly_total, MoneyFormat.format(state.monthlyTotalMinor)),
                    style = T10.Body,
                    color = XercColors.TextSecondary,
                )
            }
            Button(
                onClick = onAdd,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = XercColors.PrimaryButton,
                    contentColor = XercColors.OnPrimaryButton,
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.sub_add), style = T10.Item, modifier = Modifier.padding(start = 8.dp))
            }
        }
        if (state.loaded && state.items.isEmpty()) {
            Text(
                stringResource(R.string.sub_empty),
                style = T10.Body,
                color = XercColors.TextSecondary,
                modifier = Modifier.padding(16.dp),
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(state.items, key = { it.id }) { sub -> SubscriptionCard(sub) { onOpen(sub.id) } }
        }
    }
}

@Composable
private fun SubscriptionCard(sub: Subscription, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(XercColors.Surface, T10.CardShape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(40.dp).background(T10.Container, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Autorenew, contentDescription = null, tint = XercColors.Subscriptions)
        }
        Column(Modifier.weight(1f)) {
            Text(sub.name, style = T10.Item, color = XercColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.sub_every_month, sub.dayOfMonth, DaySuffix.of(sub.dayOfMonth.coerceIn(1, 31))),
                style = T10.Meta,
                color = XercColors.TextSecondary,
            )
        }
        MoneyText(sub.amountMinor, XercColors.TextPrimary, T10.Item)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 600)
@Composable
private fun SubscriptionsPreview() {
    SubscriptionsScreen(
        SubscriptionsUiState(
            items = listOf(
                Subscription(1, "Spotify", 999, 5),
                Subscription(2, "YouTube Premium", 1199, 12),
                Subscription(3, "iCloud+ 200 GB", 599, 19),
            ),
            monthlyTotalMinor = 2797,
            loaded = true,
        ),
        onAdd = {},
        onOpen = {},
    )
}
