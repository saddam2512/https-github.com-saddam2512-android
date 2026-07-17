package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customer_visits")
data class VisitRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val employee_id: String,
    val visit_type: String, // "START" or "END" or "CHECK_IN" or "CHECK_OUT"
    val customer_name: String,
    val note: String,
    val photo_path: String?, // Location of the captured image
    val latitude: Double,
    val longitude: Double,
    val is_synced: Boolean = false,
    val created_at: Long = System.currentTimeMillis()
)
