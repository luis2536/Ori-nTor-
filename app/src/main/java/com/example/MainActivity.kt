package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.example.model.Session
import com.example.navigation.OrionNavGraph
import com.example.security.SecurityManager
import com.example.ui.theme.MyApplicationTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Hydrate encrypted session configuration into reactive in-memory state
        val security = SecurityManager(this)
        Session.update { current ->
            current.copy(
                termsAccepted = security.hasAcceptedTerms(),
                tailscaleEndpoint = security.getTailscaleEndpoint(),
                workerId = security.getWorkerId().ifBlank { current.workerId },
                walletAddress = security.getWalletAddress()
            )
        }

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                OrionNavGraph()
            }
        }
    }
}
