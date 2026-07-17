package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "attendance")
data class AttendanceRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val employee_id: String,
    val action_type: String, // "CHECK_IN" or "CHECK_OUT"
    val latitude: Double,
    val longitude: Double,
    val is_synced: Boolean = false,
    val created_at: Long = System.currentTimeMillis()
)
