package com.notebook.notes.checklist.ui.activity

import android.os.Bundle
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.notebook.notes.checklist.ads.AdRemoteConfig
import com.notebook.notes.checklist.ads.AdsManager
import com.notebook.notes.checklist.ads.loadScreenAd
import com.notebook.notes.checklist.ads.other_screen
import com.notebook.notes.checklist.R
import com.notebook.notes.checklist.databinding.ActivityWelcomeBinding
import com.notebook.notes.checklist.flow.FlowManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class WelcomeActivity : BaseActivity() {
    lateinit var binding: ActivityWelcomeBinding

    @Inject
    lateinit var flowManager: FlowManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(ActivityWelcomeBinding.inflate(layoutInflater).also { binding = it }.root)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        initClick()
        loadOtherScreenAds()
    }

    private fun loadOtherScreenAds() {
        AdsManager.loadScreenAd(this, AdRemoteConfig.other_screen)
    }

    private fun initClick() {
        binding.btnGetstart.setOnClickListener {
            flowManager.next(this)
        }
    }
}
