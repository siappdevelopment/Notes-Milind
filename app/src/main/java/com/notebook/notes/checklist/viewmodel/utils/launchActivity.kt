package com.notebook.notes.checklist.viewmodel.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.fragment.app.Fragment
import com.notebook.notes.checklist.ads.AdsManager



inline fun <reified T> Context.launchActivity(
    noinline intentBuilder: Intent.() -> Unit = {}
) {
    val intent = Intent(this, T::class.java)
    intent.intentBuilder()
    startActivity(intent)
}

/** Click inter (switch `inter_open_enabled`, gap `inter_open_interval_by_day`). */
fun Activity.openWithHomeInterAd(navigate: () -> Unit) {
    AdsManager.showInterHome(this, navigate)
}

fun Fragment.openWithHomeInterAd(navigate: () -> Unit) {
    requireActivity().openWithHomeInterAd(navigate)
}

/** Screen-open inter (switch `inter_open_enabled`, gap `inter_open_interval_by_day`). */
private fun Activity.openWithOpenInterAd(navigate: () -> Unit) {
    AdsManager.showInterOpen(this, navigate)
}

/** Back inter (switch `inter_back_enabled`, gap `inter_back_interval_by_day`), then finish. */
private fun Activity.finishWithBackInterAd() {
    AdsManager.showInterBack(this) { if (!isFinishing) finish() }
}

fun Activity.openWithCreateNotesInterAd(navigate: () -> Unit) = openWithOpenInterAd(navigate)

fun Activity.finishWithCreateNotesBackInterAd() = finishWithBackInterAd()

fun Activity.openWithSetPasswordInterAd(navigate: () -> Unit) = openWithOpenInterAd(navigate)

fun Activity.finishWithSetPasswordBackInterAd() = finishWithBackInterAd()

fun Activity.openWithDrawingInterAd(navigate: () -> Unit) = openWithOpenInterAd(navigate)

fun Activity.finishWithDrawingBackInterAd() = finishWithBackInterAd()

fun Activity.openWithImageViewerInterAd(navigate: () -> Unit) = openWithOpenInterAd(navigate)

fun Activity.finishWithImageViewerBackInterAd() = finishWithBackInterAd()

fun Activity.openWithRecycleBinInterAd(navigate: () -> Unit) = openWithOpenInterAd(navigate)

fun Activity.finishWithRecycleBinBackInterAd() = finishWithBackInterAd()

fun Activity.openWithEditLabelInterAd(navigate: () -> Unit) = openWithOpenInterAd(navigate)

fun Activity.finishWithEditLabelBackInterAd() = finishWithBackInterAd()

fun Activity.openWithNoteBackgroundPickerInterAd(navigate: () -> Unit) = openWithOpenInterAd(navigate)

fun Activity.finishWithNoteBackgroundPickerBackInterAd() = finishWithBackInterAd()

fun Activity.openWithSettingInterAd(navigate: () -> Unit) = openWithOpenInterAd(navigate)

fun Activity.finishWithSettingBackInterAd() = finishWithBackInterAd()


fun Activity.finishWithVideoPlayerBackInterAd() = finishWithBackInterAd()

