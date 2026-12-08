package com.notebook.notes.checklist.ui.note

import android.view.LayoutInflater
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.notebook.notes.checklist.databinding.BottomSheetCreateOptionsBinding
import com.notebook.notes.checklist.util.BottomSheetHelper

enum class CreateOption {
    TEXT, CANVAS, AUDIO, FILE_DOC, TAKE_PHOTO, SCAN, PHOTOS, LINK, FOLDER
}

/** "Let's get started" sheet shown when the user taps Create Note. */
object CreateOptionsBottomSheet {

    private var sheet: BottomSheetDialog? = null

    fun show(activity: AppCompatActivity, onOptionSelected: (CreateOption) -> Unit) {
        if (sheet?.isShowing == true) return

        val dialog = BottomSheetHelper.create(activity)
        sheet = dialog
        val b = BottomSheetCreateOptionsBinding.inflate(LayoutInflater.from(activity))
        dialog.setContentView(b.root)

        fun pick(option: CreateOption) {
            dialog.dismiss()
            onOptionSelected(option)
        }

        b.btnClose.setOnClickListener { dialog.dismiss() }
        b.btnCreateText.setOnClickListener { pick(CreateOption.TEXT) }
        b.btnCreateCanvas.setOnClickListener { pick(CreateOption.CANVAS) }
        b.btnCreateAudio.setOnClickListener { pick(CreateOption.AUDIO) }
        b.btnCreateFile.setOnClickListener { pick(CreateOption.FILE_DOC) }
        b.btnTakePhoto.setOnClickListener { pick(CreateOption.TAKE_PHOTO) }
        b.btnScan.setOnClickListener { pick(CreateOption.SCAN) }
        b.btnPhotos.setOnClickListener { pick(CreateOption.PHOTOS) }
        b.btnLink.setOnClickListener { pick(CreateOption.LINK) }
        b.btnFolder.setOnClickListener { pick(CreateOption.FOLDER) }

        dialog.setOnShowListener { BottomSheetHelper.prepare(dialog) }
        dialog.setOnDismissListener { if (sheet === dialog) sheet = null }
        dialog.show()
    }
}
