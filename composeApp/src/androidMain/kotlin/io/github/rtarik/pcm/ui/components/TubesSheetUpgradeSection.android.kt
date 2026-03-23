package io.github.rtarik.pcm.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import io.github.rtarik.pcm.data.TubeRepository

private val tubeBlue = Color(0xFF5B92BD)

/**
 * Android: shows a progress bar toward [TubeRepository.PRO_CLAIM_THRESHOLD] video watches,
 * and a Claim button that activates once the threshold is reached.
 * Claiming grants unlimited tubes and removes ads.
 */
@Composable
actual fun TubesSheetUpgradeSection(onUpgraded: () -> Unit) {
    val refills = TubeRepository.totalRefills
    val threshold = TubeRepository.PRO_CLAIM_THRESHOLD
    val claimed = TubeRepository.claimedPro

    val progress by animateFloatAsState(
        targetValue = (refills.coerceAtMost(threshold).toFloat() / threshold),
        animationSpec = tween(600),
        label = "refill_progress",
    )

    val canClaim = refills >= threshold && !claimed

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFFFF8E1))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (claimed) "Pro version claimed!" else "Upgrade to \u221E",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (claimed)
                    "Enjoy unlimited tubes \u2022 No ads"
                else
                    "Claim \u221E tubes and ad-free experience\nafter watching $threshold videos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (!claimed) {
            Spacer(Modifier.height(12.dp))

            // Progress bar
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = tubeBlue,
                trackColor = tubeBlue.copy(alpha = 0.15f),
                strokeCap = StrokeCap.Butt,
            )

            Spacer(Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "$refills / $threshold videos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (canClaim) "Ready to claim!" else "${threshold - refills} to go",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (canClaim) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (canClaim) tubeBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    if (canClaim) {
                        TubeRepository.claimPro()
                        onUpgraded()
                    }
                },
                enabled = canClaim,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = tubeBlue),
            ) {
                Text(
                    text = "Claim \u221E Version",
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
