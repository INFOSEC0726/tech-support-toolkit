package com.techsupport.toolkit

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class UpdateUi(
    val status: UpdateStatus = UpdateStatus.Idle,
    val offer: Boolean = false,
    val downloaded: Long = 0,
    val total: Long = 0,
    val immediate: Boolean = false
)

internal enum class UpdateStatus {
    Idle, Checking, Current, Available, Downloading, Ready, Installing, Unavailable, Failed, Cancelled
}

internal fun preferredUpdate(priority: Int, staleDays: Int?, flexible: Boolean, immediate: Boolean): Int? =
    when {
        immediate && (priority >= 5 || priority >= 4 && (staleDays ?: 0) >= 7) -> AppUpdateType.IMMEDIATE
        flexible -> AppUpdateType.FLEXIBLE
        else -> null
    }

internal class PlayUpdates(private val activity: ComponentActivity) : DefaultLifecycleObserver {
    private val manager = AppUpdateManagerFactory.create(activity)
    private val mutable = MutableStateFlow(UpdateUi())
    val state = mutable.asStateFlow()
    private var lastCheck: Long? = null
    private var checking = false
    private var launchInProgress = false
    private companion object { var promptedVersion: Int? = null }
    private var candidate: AppUpdateInfo? = null

    private val launcher = activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        launchInProgress = false
        when (result.resultCode) {
            Activity.RESULT_OK -> check(manual = false, force = true)
            Activity.RESULT_CANCELED -> publish(UpdateStatus.Cancelled)
            else -> publish(UpdateStatus.Failed)
        }
    }
    private val listener = InstallStateUpdatedListener { progress ->
        when (progress.installStatus()) {
            InstallStatus.PENDING, InstallStatus.DOWNLOADING -> mutable.value =
                UpdateUi(UpdateStatus.Downloading, downloaded = progress.bytesDownloaded(), total = progress.totalBytesToDownload())
            InstallStatus.DOWNLOADED -> publish(UpdateStatus.Ready)
            InstallStatus.INSTALLING -> publish(UpdateStatus.Installing)
            InstallStatus.INSTALLED -> publish(UpdateStatus.Current)
            InstallStatus.CANCELED -> publish(UpdateStatus.Cancelled)
            InstallStatus.FAILED -> publish(UpdateStatus.Failed)
        }
    }

    init { activity.lifecycle.addObserver(this) }

    override fun onStart(owner: LifecycleOwner) { manager.registerListener(listener) }
    override fun onStop(owner: LifecycleOwner) { manager.unregisterListener(listener); if(checking) { checking=false; lastCheck=null } }
    override fun onResume(owner: LifecycleOwner) { check(manual = false) }

    fun check(manual: Boolean, force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (checking || launchInProgress) return
        if (!manual && !force && lastCheck?.let { now - it < 5 * 60_000L } == true) return
        lastCheck = now
        checking = true
        if (manual && state.value.status !in setOf(UpdateStatus.Downloading, UpdateStatus.Ready, UpdateStatus.Installing)) {
            publish(UpdateStatus.Checking)
        }
        manager.appUpdateInfo
            .addOnSuccessListener(activity) { info ->
                checking = false
                when {
                    info.installStatus() == InstallStatus.DOWNLOADED -> publish(UpdateStatus.Ready)
                    info.installStatus() == InstallStatus.INSTALLING -> publish(UpdateStatus.Installing)
                    info.installStatus() in setOf(InstallStatus.PENDING, InstallStatus.DOWNLOADING) -> {
                        mutable.value = UpdateUi(UpdateStatus.Downloading, downloaded = info.bytesDownloaded(), total = info.totalBytesToDownload())
                    }
                    info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
                        if (info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) start(info, AppUpdateType.IMMEDIATE)
                        else publish(UpdateStatus.Unavailable)
                    }
                    info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                        info.availableVersionCode().toLong() > installedCode -> {
                        candidate = info
                        val canOffer = type(info) != null && (manual || promptedVersion != info.availableVersionCode())
                        if (canOffer) promptedVersion = info.availableVersionCode()
                        mutable.value = UpdateUi(UpdateStatus.Available, offer = canOffer || state.value.offer, immediate = type(info) == AppUpdateType.IMMEDIATE)
                    }
                    info.updateAvailability() == UpdateAvailability.UPDATE_NOT_AVAILABLE -> publish(UpdateStatus.Current)
                    else -> publish(UpdateStatus.Unavailable)
                }
            }
            .addOnFailureListener(activity) {
                checking = false
                if (state.value.status !in setOf(UpdateStatus.Ready, UpdateStatus.Downloading, UpdateStatus.Installing)) {
                    publish(UpdateStatus.Unavailable)
                }
            }
    }

    // Application-owned metadata is also available for sideloads.
    private val packageInfo by lazy { activity.packageManager.getPackageInfo(activity.packageName, 0) }
    @Suppress("DEPRECATION")
    val installedCode: Long get() = if (android.os.Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode else packageInfo.versionCode.toLong()
    val installedName: String get() = packageInfo.versionName.orEmpty()

    fun dismiss() { mutable.value = state.value.copy(offer = false) }

    fun accept() {
        val info = candidate ?: return
        val type = type(info) ?: return
        candidate = null
        start(info, type)
    }

    fun install() {
        if (state.value.status != UpdateStatus.Ready) return
        publish(UpdateStatus.Installing)
        manager.completeUpdate().addOnFailureListener { publish(UpdateStatus.Ready) }
    }

    fun openStore(): Boolean {
        val listing = "https://play.google.com/store/apps/details?id=com.techsupport.toolkit"
        return try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(listing)).setPackage("com.android.vending"))
            true
        } catch (_: ActivityNotFoundException) {
            try {
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(listing)))
                true
            } catch (_: ActivityNotFoundException) { false }
        }
    }

    private fun publish(status: UpdateStatus) { mutable.value = UpdateUi(status) }

    private fun type(info: AppUpdateInfo) = preferredUpdate(
        info.updatePriority(), info.clientVersionStalenessDays(),
        info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE), info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
    )

    private fun start(info: AppUpdateInfo, type: Int) {
        dismiss()
        launchInProgress = try {
            manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.newBuilder(type).build())
        } catch (_: RuntimeException) { false }
        if (!launchInProgress) publish(UpdateStatus.Failed)
    }
}
