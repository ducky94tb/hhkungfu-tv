package com.hhkungfu.tvapp.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {
    private val release = ReleaseInfo("v1.0.1", AppVersion(1, 0, 1), "notes", "https://x/a.apk", 10)
    private val apk = File("a.apk")

    private class Fake(
        var latest: ReleaseInfo? = null,
        var latestError: Exception? = null,
        var downloadError: Exception? = null,
        var canInstall: Boolean = true,
        var settingsAvailable: Boolean = true,
    ) : UpdateSource {
        val installed = mutableListOf<File>()
        var latestCalls = 0
        override suspend fun latest(): ReleaseInfo? { latestCalls++; latestError?.let { throw it }; return latest }
        override suspend fun download(release: ReleaseInfo, onProgress: (Float) -> Unit): File {
            downloadError?.let { throw it }; onProgress(1f); return File("a.apk")
        }
        override fun canInstall() = canInstall
        override fun openInstallPermissionSettings() = settingsAvailable
        override fun install(apk: File) { installed += apk }
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun startCheckShowsNewerReleaseOnce() {
        val fake = Fake(latest = release)
        val vm = UpdateViewModel(fake, "1.0.0")
        vm.checkOnStart(); vm.dismiss(); vm.checkOnStart()
        assertEquals(1, fake.latestCalls)
        assertEquals(UpdateState.Hidden, vm.state)
    }

    @Test fun startCheckShowsAvailable() {
        val vm = UpdateViewModel(Fake(latest = release), "1.0.0")
        vm.checkOnStart()
        assertEquals(UpdateState.Available(release), vm.state)
    }

    @Test fun startCheckIsSilentWhenCurrentOrOffline() {
        val same = UpdateViewModel(Fake(latest = release), "1.0.1").apply { checkOnStart() }
        assertEquals(UpdateState.Hidden, same.state)
        val offline = UpdateViewModel(Fake(latestError = IOException()), "1.0.0").apply { checkOnStart() }
        assertEquals(UpdateState.Hidden, offline.state)
    }

    @Test fun manualCheckReportsUpToDateOrFailure() {
        assertEquals(UpdateState.UpToDate("1.0.1"), UpdateViewModel(Fake(latest = release), "1.0.1").apply { checkNow() }.state)
        assertEquals(UpdateState.UpToDate("1.0.0"), UpdateViewModel(Fake(latest = null), "1.0.0").apply { checkNow() }.state)
        assertTrue(UpdateViewModel(Fake(latestError = IOException()), "1.0.0").apply { checkNow() }.state is UpdateState.Failed)
    }

    @Test fun updateInstallsWhenAllowed() {
        val fake = Fake(latest = release)
        val vm = UpdateViewModel(fake, "1.0.0")
        vm.startUpdate(release)
        assertEquals(listOf(apk), fake.installed)
        assertEquals(UpdateState.Hidden, vm.state)
    }

    @Test fun updateWaitsForInstallPermissionThenContinues() {
        val fake = Fake(latest = release, canInstall = false)
        val vm = UpdateViewModel(fake, "1.0.0")
        vm.startUpdate(release)
        assertEquals(UpdateState.NeedPermission(release, apk, settingsOpened = false), vm.state)
        vm.openPermissionSettings()
        assertEquals(UpdateState.NeedPermission(release, apk, settingsOpened = true), vm.state)
        vm.onResume() // user came back without granting
        assertTrue(fake.installed.isEmpty())
        fake.canInstall = true
        vm.onResume()
        assertEquals(listOf(apk), fake.installed)
    }

    @Test fun noSettingsScreenExplainsWhereToGo() {
        val vm = UpdateViewModel(Fake(canInstall = false, settingsAvailable = false), "1.0.0")
        vm.startUpdate(release)
        vm.openPermissionSettings()
        val s = vm.state as UpdateState.Failed
        assertTrue(s.message.contains("Cài ứng dụng không rõ nguồn"))
        assertEquals(release, s.release)
    }

    @Test fun failedDownloadCanBeRetried() {
        val fake = Fake(downloadError = IOException())
        val vm = UpdateViewModel(fake, "1.0.0")
        vm.startUpdate(release)
        assertEquals(release, (vm.state as UpdateState.Failed).release)
        fake.downloadError = null
        vm.startUpdate(release)
        assertEquals(listOf(apk), fake.installed)
    }
}
