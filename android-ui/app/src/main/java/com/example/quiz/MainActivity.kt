package com.example.quiz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.quiz.presentation.QuizViewModel
import com.example.quiz.ui.QuizAppRoot
import com.example.quiz.ui.theme.QuizAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as QuizApplication).container
        setContent {
            QuizAppTheme {
                val viewModel: QuizViewModel = viewModel(
                    factory = QuizViewModel.factory(container.repository)
                )
                QuizAppRoot(viewModel)
            }
        }
    }
}
