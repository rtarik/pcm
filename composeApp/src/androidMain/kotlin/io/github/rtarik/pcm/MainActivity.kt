package io.github.rtarik.pcm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.google.android.gms.ads.MobileAds
import io.github.rtarik.pcm.data.PaletteRepository
import io.github.rtarik.pcm.data.TubeRepository
import io.github.rtarik.pcm.platform.AndroidContext
import io.github.rtarik.pcm.ui.ads.RewardedAdManager

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        super.onCreate(savedInstanceState)
        AndroidContext.init(this)
        PaletteRepository.init()
        TubeRepository.init()
        TubeRepository.grantDailyTubesIfNeeded(System.currentTimeMillis() / 86_400_000L)
        if (!TubeRepository.isPro) {
            MobileAds.initialize(this)
            RewardedAdManager.load()
        }

        setContent {
            App()
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}