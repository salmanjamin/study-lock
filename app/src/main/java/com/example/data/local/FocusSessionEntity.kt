package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modeKey: String,
    val plannedMinutes: Int,
    val completedSeconds: Int,
    val isStrictMode: Boolean,
    val completed: Boolean,
    val dateKey: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long
)
