package com.example.prmp.data

import com.example.prmp.domain.model.HistoryEntry
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class HistoryRepository {
    private val db = FirebaseFirestore.getInstance()
    private val collection = db.collection("history")

    suspend fun addEntry(entry: HistoryEntry) {
        try {
            collection.add(entry).await()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun getAllEntries(): List<HistoryEntry> {
        return try {
            collection.orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get().await()
                .toObjects(HistoryEntry::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}