package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.RoutineRepository
import com.example.data.local.RoutineDatabase
import com.example.data.local.SettingsDataStore
import com.example.ui.RoutineFlowApp
import com.example.ui.RoutineViewModel
import com.example.util.FeedbackManager

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContext = applicationContext
        val database = RoutineDatabase.getInstance(appContext)
        val settingsStore = SettingsDataStore(appContext)
        val repository = RoutineRepository(database.routineDao(), settingsStore)
        val feedbackManager = FeedbackManager(appContext)

        val viewModel = ViewModelProvider(
            this,
            RoutineViewModel.Factory(repository, feedbackManager)
        )[RoutineViewModel::class.java]

        setContent {
            RoutineFlowApp(viewModel = viewModel)
        }
    }
}
