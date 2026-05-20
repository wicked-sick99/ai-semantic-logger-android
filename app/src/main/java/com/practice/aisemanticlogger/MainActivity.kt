package com.practice.aisemanticlogger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.hilt.navigation.compose.hiltViewModel
import com.practice.aisemanticlogger.feature.logs.ui.LogsScreen
import com.practice.aisemanticlogger.feature.logs.ui.LogsViewModel
import com.practice.aisemanticlogger.feature.logs.ui.theme.AiSemanticLoggerTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AiSemanticLoggerTheme {
                val viewModel: LogsViewModel = hiltViewModel()
                LogsScreen(viewModel)
            }
        }
    }
}
