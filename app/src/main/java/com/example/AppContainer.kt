package com.example

import android.content.Context
import com.example.data.AppDatabase
import com.example.data.AppPreferences
import com.example.data.ProjectRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val projectRepository: ProjectRepository = ProjectRepository(database.projectDao())
    val preferences: AppPreferences = AppPreferences(appContext)
}
