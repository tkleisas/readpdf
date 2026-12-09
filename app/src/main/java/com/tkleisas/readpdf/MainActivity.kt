package com.tkleisas.readpdf

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.tkleisas.readpdf.ui.theme.ReadPdfTheme

class MainActivity : ComponentActivity() {

    private val graph: AppGraph
        get() = (application as ReadPdfApplication).graph

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        handleIncomingIntent(intent)

        setContent {
            ReadPdfTheme {
                ReadPdfApp(
                    graph = graph,
                    mainViewModel = mainViewModel,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val uri = DocumentIntentParser.extractUri(intent) ?: return
        graph.permissions.takePersistableReadPermission(uri)
        mainViewModel.openDocument(uri)
    }
}
