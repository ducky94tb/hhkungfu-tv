package com.hhkungfu.tvapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.hhkungfu.tvapp.ui.AppNav
import com.hhkungfu.tvapp.ui.player.NativePlayerScreen
import com.hhkungfu.tvapp.ui.player.PlayerScreen
import com.hhkungfu.tvapp.ui.theme.HhkTheme
import com.hhkungfu.tvapp.update.UpdateDialog
import com.hhkungfu.tvapp.update.UpdateViewModel
import com.hhkungfu.tvapp.update.Updater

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
                val updates: UpdateViewModel = viewModel {
                    UpdateViewModel(Updater(applicationContext, BuildConfig.GITHUB_REPO, BuildConfig.VERSION_NAME), BuildConfig.VERSION_NAME)
                }
                LaunchedEffect(Unit) { updates.checkOnStart() }
                LifecycleResumeEffect(updates) {
                    updates.onResume()
                    onPauseOrDispose { }
                }
                AppNav(
                    versionName = BuildConfig.VERSION_NAME,
                    onCheckUpdate = updates::checkNow,
                    playerScreen = { slug, postId, sv, ep, onExit -> PlayerScreen(slug, postId, sv, ep, onExit) },
                    watchScreen = { source, slug, sv, ep, onExit -> NativePlayerScreen(source, slug, sv, ep, onExit) },
                )
                UpdateDialog(updates, BuildConfig.VERSION_NAME)
            }
        }
    }
}
