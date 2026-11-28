package com.hhkungfu.tvapp.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateState {
    data object Hidden : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val current: String) : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    data class NeedPermission(val release: ReleaseInfo, val apk: File, val settingsOpened: Boolean) : UpdateState
    data class Failed(val message: String, val release: ReleaseInfo?) : UpdateState
}

class UpdateViewModel(private val updater: UpdateSource, private val currentVersion: String) : ViewModel() {
    var state by mutableStateOf<UpdateState>(UpdateState.Hidden); private set
    private var autoChecked = false
    private var job: Job? = null

    /** Silent check once per app start: only an available update is shown. */
    fun checkOnStart() {
        if (autoChecked) return
        autoChecked = true
        job = viewModelScope.launch {
            val r = runCatching { updater.latest() }.getOrNull()
            if (r != null && r.isNewerThan(currentVersion) && state == UpdateState.Hidden) state = UpdateState.Available(r)
        }
    }

    /** "Kiểm tra cập nhật" button: always reports a result. */
    fun checkNow() {
        job?.cancel()
        state = UpdateState.Checking
        job = viewModelScope.launch {
            state = try {
                val r = updater.latest()
                if (r != null && r.isNewerThan(currentVersion)) UpdateState.Available(r) else UpdateState.UpToDate(currentVersion)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateState.Failed("Không kiểm tra được cập nhật. Kiểm tra kết nối mạng.", null)
            }
        }
    }

    fun startUpdate(release: ReleaseInfo) {
        job?.cancel()
        state = UpdateState.Downloading(release, 0f)
        job = viewModelScope.launch {
            try {
                val apk = updater.download(release) { p -> state = UpdateState.Downloading(release, p) }
                installOrAskPermission(release, apk)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = UpdateState.Failed("Tải bản cập nhật thất bại. Thử lại sau.", release)
            }
        }
    }

    /** "Mở cài đặt" in the permission step. */
    fun openPermissionSettings() {
        val s = state as? UpdateState.NeedPermission ?: return
        if (updater.openInstallPermissionSettings()) state = s.copy(settingsOpened = true)
        else state = UpdateState.Failed(
            "Hãy bật \"Cài ứng dụng không rõ nguồn\" cho HHKungfu TV trong Cài đặt → Bảo mật, rồi thử lại.",
            s.release,
        )
    }

    /** Called when the app comes back to the foreground (e.g. from the permission settings). */
    fun onResume() {
        val s = state as? UpdateState.NeedPermission ?: return
        if (updater.canInstall()) installOrAskPermission(s.release, s.apk)
    }

    fun dismiss() {
        job?.cancel()
        state = UpdateState.Hidden
    }

    private fun installOrAskPermission(release: ReleaseInfo, apk: File) {
        state = if (updater.canInstall()) {
            runCatching { updater.install(apk) }
                .fold({ UpdateState.Hidden }, { UpdateState.Failed("Không mở được trình cài đặt.", release) })
        } else {
            UpdateState.NeedPermission(release, apk, settingsOpened = false)
        }
    }
}
