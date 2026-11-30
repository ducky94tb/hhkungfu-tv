package com.hhkungfu.tvapp.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import com.hhkungfu.tvapp.AppGraph

/** Overlay toggle for ad blocking in embed players; switching reloads the embed so it takes effect. */
@Composable
fun AdBlockButton(controller: EmbedController) {
    var on by remember { mutableStateOf(AppGraph.adBlocker.enabled) }
    Button(onClick = {
        on = !on
        AppGraph.adBlocker.enabled = on
        controller.reload()
    }) {
        val count = controller.blocked
        Text(if (on) "🛡  Chặn QC: Bật" + (if (count > 0) " ($count)" else "") else "🛡  Chặn QC: Tắt")
    }
}
