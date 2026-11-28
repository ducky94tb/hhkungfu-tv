package com.hhkungfu.tvapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.hhkungfu.tvapp.ui.AppNav
import com.hhkungfu.tvapp.ui.player.PlayerScreen
import com.hhkungfu.tvapp.ui.theme.HhkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppGraph.init(this)
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components { add(OkHttpNetworkFetcherFactory(callFactory = { AppGraph.client })) }
                .crossfade(true)
                .build()
        }
        setContent {
            HhkTheme {
                AppNav(playerScreen = { slug, postId, sv, ep, onExit -> PlayerScreen(slug, postId, sv, ep, onExit) })
            }
        }
    }
}
