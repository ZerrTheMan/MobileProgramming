package com.example.prmp.domain.model

data class HistoryEntry(
    val expression: String = "",
    val result: String = "",
    val timestamp: Long = System.currentTimeMillis()
)