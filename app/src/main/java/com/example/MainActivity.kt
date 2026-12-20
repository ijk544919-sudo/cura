package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.CuraRepository
import com.example.data.ai.CuraAgentService
import com.example.data.ai.CuraAiExtractor
import com.example.data.local.CuraDatabase
import com.example.ui.CuraViewModel
import com.example.ui.screens.CuraApp
import com.example.ui.theme.CuraTheme

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: CuraViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val database = CuraDatabase.getInstance(applicationContext)
        val aiExtractor = CuraAiExtractor()
        val agentService = CuraAgentService()
        val repository = CuraRepository(database.curaDao(), aiExtractor)
        viewModel = ViewModelProvider(
            this,
            CuraViewModel.factory(repository, agentService)
        )[CuraViewModel::class.java]

        if (savedInstanceState == null) {
            handleShareIntent(intent)
        }

        setContent {
            CuraTheme {
                CuraApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                viewModel.handleIncomingWhatsAppShare(sharedText)
            }
        }
    }
}
