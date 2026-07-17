package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "employee_locations")
data class LocationRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val employee_id: String,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val speed: Float,
    val heading: Float,
    val altitude: Double,
    val battery: Int,
    val device_id: String,
    val device_model: String,
    val app_version: String,
    val internet_status: String,
    val is_synced: Boolean = false,
    val created_at: Long = System.currentTimeMillis()
)
