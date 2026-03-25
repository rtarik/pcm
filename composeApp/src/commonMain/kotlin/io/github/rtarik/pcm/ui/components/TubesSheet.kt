package io.github.rtarik.pcm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.rtarik.pcm.data.TubeRepository
import io.github.rtarik.pcm.ui.ads.REWARD_TUBES
import io.github.rtarik.pcm.ui.ads.RewardedAdManager
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.ic_tube
import pcm.composeapp.generated.resources.tubes_earn_free
import pcm.composeapp.generated.resources.tubes_explanation
import pcm.composeapp.generated.resources.tubes_how_tubes_work
import pcm.composeapp.generated.resources.tubes_limit_reached
import pcm.composeapp.generated.resources.tubes_out_of_tubes
import pcm.composeapp.generated.resources.tubes_plus_amount
import pcm.composeapp.generated.resources.tubes_remaining
import pcm.composeapp.generated.resources.tubes_rewards_cumulative
import pcm.composeapp.generated.resources.tubes_rule_every_day
import pcm.composeapp.generated.resources.tubes_rule_first_day
import pcm.composeapp.generated.resources.tubes_rule_max_videos
import pcm.composeapp.generated.resources.tubes_rule_n_tubes
import pcm.composeapp.generated.resources.tubes_rule_plus_n_tubes
import pcm.composeapp.generated.resources.tubes_rule_rate_limit
import pcm.composeapp.generated.resources.tubes_rule_watch_video
import pcm.composeapp.generated.resources.tubes_watch_short_video

/**
 * Bottom sheet explaining the tubes credit system and offering refill options.
 *
 * Layout:
 * 1. Header — tube count
 * 2. Rules — how tubes work
 * 3. Watch ad — earn tubes (rate-limited to [TubeRepository.MAX_REWARDS_PER_HOUR]/hour)
 * 4. Upgrade section — platform-specific ([TubesSheetUpgradeSection])
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TubesSheet(
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tubeBlue = Color(0xFF5B92BD)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header icon + count.
            Icon(
                painter = painterResource(Res.drawable.ic_tube),
                contentDescription = null,
                modifier = Modifier.size(width = 28.dp, height = 48.dp),
                tint = tubeBlue,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (TubeRepository.tubes > 0) stringResource(Res.string.tubes_remaining, TubeRepository.tubes) else stringResource(Res.string.tubes_out_of_tubes),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            Spacer(Modifier.height(8.dp))

            // Explanation.
            Text(
                text = stringResource(Res.string.tubes_explanation),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(16.dp))

            // ── Rules section ────────────────────────────────────────────────
            TubeRulesSection(tubeBlue)

            Spacer(Modifier.height(16.dp))

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Spacer(Modifier.height(16.dp))

            // ── Watch ad option ──────────────────────────────────────────────
            val canWatch = TubeRepository.canWatchReward()
            RefillOption(
                title = stringResource(Res.string.tubes_watch_short_video),
                subtitle = if (canWatch) stringResource(Res.string.tubes_earn_free, REWARD_TUBES) else stringResource(Res.string.tubes_limit_reached),
                trailingText = stringResource(Res.string.tubes_plus_amount, REWARD_TUBES),
                backgroundColor = tubeBlue.copy(alpha = 0.10f),
                enabled = canWatch,
                onClick = {
                    RewardedAdManager.show(
                        onRewarded = {
                            TubeRepository.add(REWARD_TUBES)
                        },
                        onError = {
                            // Ad not available — will retry on next load.
                        },
                    )
                },
            )

            Spacer(Modifier.height(12.dp))

            // ── Platform-specific upgrade section ────────────────────────────
            TubesSheetUpgradeSection(onUpgraded = onDismiss)
        }
    }
}

@Composable
private fun TubeRulesSection(tubeBlue: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(Res.string.tubes_how_tubes_work),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        RuleBullet(stringResource(Res.string.tubes_rule_first_day), stringResource(Res.string.tubes_rule_n_tubes, TubeRepository.INITIAL_TUBES), tubeBlue)
        RuleBullet(stringResource(Res.string.tubes_rule_every_day), stringResource(Res.string.tubes_rule_plus_n_tubes, TubeRepository.DAILY_GRANT_TUBES), tubeBlue)
        RuleBullet(stringResource(Res.string.tubes_rule_watch_video), stringResource(Res.string.tubes_rule_plus_n_tubes, REWARD_TUBES), tubeBlue)
        RuleBullet(stringResource(Res.string.tubes_rule_rate_limit), stringResource(Res.string.tubes_rule_max_videos, TubeRepository.MAX_REWARDS_PER_HOUR), tubeBlue)
        Text(
            text = stringResource(Res.string.tubes_rewards_cumulative),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RuleBullet(label: String, value: String, accentColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
        )
    }
}

@Composable
private fun RefillOption(
    title: String,
    subtitle: String,
    trailingText: String,
    backgroundColor: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else 0.45f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(backgroundColor.copy(alpha = backgroundColor.alpha * alpha))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
            )
        }
        Text(
            text = trailingText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
        )
    }
}
