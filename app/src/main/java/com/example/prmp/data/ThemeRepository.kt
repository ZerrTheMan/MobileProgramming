package com.example.prmp.data

import com.example.prmp.domain.model.ThemeSettings
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class ThemeRepository {
    private val db = FirebaseFirestore.getInstance()
    private val collection = db.collection("theme")
    private val documentRef = collection.document("settings")

    suspend fun getTheme(): ThemeSettings? {
        return try {
            val snapshot = documentRef.get().await()
            val colorInt = snapshot.getLong("statusBarColor")?.toInt()
            val buttonInt = snapshot.getLong("buttonColor")?.toInt()
            if (colorInt != null && buttonInt != null) {
                ThemeSettings(colorInt, buttonInt)
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun saveTheme(theme: ThemeSettings) {
        try {
            val map = mapOf(
                "statusBarColor" to theme.statusBarColor,
                "buttonColor" to theme.buttonColor
            )
            documentRef.set(map).await()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}