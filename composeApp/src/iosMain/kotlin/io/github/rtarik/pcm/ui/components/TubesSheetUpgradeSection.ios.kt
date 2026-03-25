package io.github.rtarik.pcm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.rtarik.pcm.data.TubeRepository
import io.github.rtarik.pcm.ui.billing.StoreKitHelper
import org.jetbrains.compose.resources.stringResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.upgrade_enjoy_pro
import pcm.composeapp.generated.resources.upgrade_no_ads_unlimited
import pcm.composeapp.generated.resources.upgrade_pro_unlocked
import pcm.composeapp.generated.resources.upgrade_restore_purchases
import pcm.composeapp.generated.resources.upgrade_to_infinity

/**
 * iOS: "Upgrade to ∞" card with $3 in-app purchase + restore link.
 */
@Composable
actual fun TubesSheetUpgradeSection(onUpgraded: () -> Unit) {
    if (TubeRepository.isPro) {
        // Already upgraded — show confirmation.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFFFF3E0))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.upgrade_pro_unlocked),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(Res.string.upgrade_enjoy_pro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFFFF3E0))
            .clickable {
                StoreKitHelper.purchase(
                    onSuccess = {
                        TubeRepository.claimPro()
                        onUpgraded()
                    },
                    onError = { /* purchase failed or cancelled */ },
                )
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.upgrade_to_infinity),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.upgrade_no_ads_unlimited),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = StoreKitHelper.displayPrice ?: "$3",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }

    Spacer(Modifier.height(10.dp))

    Text(
        text = stringResource(Res.string.upgrade_restore_purchases),
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                StoreKitHelper.restore(
                    onSuccess = {
                        TubeRepository.claimPro()
                        onUpgraded()
                    },
                    onError = { /* nothing to restore */ },
                )
            }
            .padding(vertical = 4.dp),
    )
}
