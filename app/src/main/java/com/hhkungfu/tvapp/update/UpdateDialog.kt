package com.hhkungfu.tvapp.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import com.hhkungfu.tvapp.ui.components.requestFocusWhenReady
import com.hhkungfu.tvapp.ui.theme.Accent
import com.hhkungfu.tvapp.ui.theme.SurfaceColor
import com.hhkungfu.tvapp.ui.theme.TextDim

@Composable
fun UpdateDialog(vm: UpdateViewModel, currentVersion: String) {
    val s = vm.state
    if (s == UpdateState.Hidden) return
    Dialog(onDismissRequest = vm::dismiss) {
        Column(
            Modifier
                .width(640.dp)
                .background(SurfaceColor, RoundedCornerShape(16.dp))
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (s) {
                UpdateState.Hidden -> {}
                UpdateState.Checking -> Title("Đang kiểm tra cập nhật…")
                is UpdateState.UpToDate -> {
                    Title("Bạn đang dùng bản mới nhất")
                    Body("Phiên bản hiện tại: v${s.current}")
                    Actions(primary = "OK" to vm::dismiss)
                }
                is UpdateState.Available -> {
                    Title("Có bản mới ${s.release.tag}")
                    Body("Bạn đang dùng v$currentVersion.")
                    if (s.release.notes.isNotEmpty()) Body(s.release.notes, maxLines = 8)
                    Actions(primary = "Cập nhật" to { vm.startUpdate(s.release) }, secondary = "Để sau" to vm::dismiss)
                }
                is UpdateState.Downloading -> {
                    Title("Đang tải ${s.release.tag}… ${(s.progress * 100).toInt()}%")
                    Box(Modifier.fillMaxWidth().height(8.dp).background(Color(0xFF333338), RoundedCornerShape(4.dp))) {
                        Box(
                            Modifier.fillMaxWidth(s.progress.coerceIn(0.02f, 1f)).height(8.dp)
                                .background(Accent, RoundedCornerShape(4.dp))
                        )
                    }
                    Actions(primary = "Huỷ" to vm::dismiss)
                }
                is UpdateState.NeedPermission -> {
                    Title("Cần cấp quyền cài đặt")
                    Body(
                        if (s.settingsOpened) "Bật \"Cho phép từ nguồn này\" cho HHKungfu TV rồi bấm Back để quay lại — việc cài đặt sẽ tự tiếp tục."
                        else "Android cần bạn cho phép HHKungfu TV cài ứng dụng. Bấm \"Mở cài đặt\", bật quyền, rồi quay lại."
                    )
                    Actions(primary = "Mở cài đặt" to vm::openPermissionSettings, secondary = "Để sau" to vm::dismiss)
                }
                is UpdateState.Failed -> {
                    Title("Chưa cập nhật được")
                    Body(s.message)
                    val retry = s.release
                    if (retry != null) Actions(primary = "Thử lại" to { vm.startUpdate(retry) }, secondary = "Đóng" to vm::dismiss)
                    else Actions(primary = "Đóng" to vm::dismiss)
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Body(text: String, maxLines: Int = 6) =
    Text(text, color = TextDim, fontSize = 16.sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

@Composable
private fun Actions(primary: Pair<String, () -> Unit>, secondary: Pair<String, () -> Unit>? = null) {
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = primary.second, modifier = Modifier.focusRequester(focus).onFocusChanged { focused = it.isFocused }) {
            Text(primary.first)
        }
        secondary?.let { (label, action) -> Button(onClick = action) { Text(label) } }
    }
    LaunchedEffect(primary.first) { focus.requestFocusWhenReady({ focused }) }
}
