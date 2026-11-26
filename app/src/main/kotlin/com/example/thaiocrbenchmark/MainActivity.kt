package com.example.thaiocrbenchmark

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.thaiocrbenchmark.presentation.theme.ThaiOcrBenchmarkTheme
import com.example.thaiocrbenchmark.presentation.ui.MainScreen
import com.example.thaiocrbenchmark.presentation.viewmodel.BenchmarkViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: BenchmarkViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ThaiOcrBenchmarkTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MainScreen(viewModel = viewModel)
                }
            }
        }
    }
}
