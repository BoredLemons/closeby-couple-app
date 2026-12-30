package com.closeby.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.closeby.app.data.model.AppTab
import com.closeby.app.ui.MainScreen
import com.closeby.app.ui.MainViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntentTab(intent)
        setContent {
            MainScreen(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntentTab(intent)
    }

    private fun handleIntentTab(intent: Intent?) {
        val tabKey = intent?.getStringExtra(EXTRA_START_TAB)
        val modalKey = intent?.getStringExtra(EXTRA_OPEN_MODAL)
        if (tabKey != null || modalKey != null) {
            viewModel.handleLaunchIntent(tabKey, modalKey)
        }
    }

    companion object {
        const val EXTRA_START_TAB = "extra_start_tab"
        const val EXTRA_OPEN_MODAL = "extra_open_modal"
        const val MODAL_PIC_DROP = "pic_drop"
        const val MODAL_DRAW_GUESS = "draw_guess"
        const val MODAL_COUPLE_QUIZ = "couple_quiz"
        const val MODAL_CHAT = "chat"
    }
}
