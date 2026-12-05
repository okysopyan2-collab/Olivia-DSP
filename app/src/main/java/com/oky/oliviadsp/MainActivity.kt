package com.oky.oliviadsp

import android.annotation.SuppressLint
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var globalEqualizer: Equalizer? = null
    private var globalBassBoost: BassBoost? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            globalEqualizer = Equalizer(0, 0).apply { enabled = true }
            globalBassBoost = BassBoost(0, 0).apply { enabled = true }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val webView = WebView(this)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
        }
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(DspBridge(), "AndroidDSP")

        setContentView(webView)
        webView.loadUrl("file:///android_asset/index.html")
    }

    inner class DspBridge {
        @JavascriptInterface
        fun updateEqualizer(
            enabled: Boolean,
            bassDb: Float,
            lowDb: Float,
            midDb: Float,
            highDb: Float,
            masterVol: Float
        ) {
            try {
                globalEqualizer?.let { eq ->
                    eq.enabled = enabled
                    val numBands = eq.numberOfBands
                    val minLevel = eq.bandLevelRange[0]
                    val maxLevel = eq.bandLevelRange[1]

                    for (i in 0 until numBands) {
                        val bandShort = i.toShort()
                        val freq = eq.getCenterFreq(bandShort) / 1000
                        val targetDb = when {
                            freq < 120 -> bassDb
                            freq < 500 -> lowDb
                            freq < 3500 -> midDb
                            else -> highDb
                        }
                        val millibel = (targetDb * 100 * masterVol).toInt()
                            .coerceIn(minLevel.toInt(), maxLevel.toInt()).toShort()
                        eq.setBandLevel(bandShort, millibel)
                    }
                }

                globalBassBoost?.let { bb ->
                    bb.enabled = enabled && bassDb > 0
                    if (bb.strengthSupported) {
                        val strength = ((bassDb / 12f) * 1000 * masterVol).toInt()
                            .coerceIn(0, 1000).toShort()
                        bb.setStrength(strength)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        globalEqualizer?.release()
        globalBassBoost?.release()
    }
}
