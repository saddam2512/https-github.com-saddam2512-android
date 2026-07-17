package com.example.data

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val email: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class LoginResponse(
    val success: Boolean,
    val token: String?,
    val employee: EmployeeProfile?,
    val error: String? = null
)

@JsonClass(generateAdapter = true)
data class EmployeeProfile(
    val id: String,
    val name: String,
    val email: String,
    val role: String,
    val department: String
)

@JsonClass(generateAdapter = true)
data class LocationUpdateRequest(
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
    val timestamp: Long
)

@JsonClass(generateAdapter = true)
data class VisitRequest(
    val employee_id: String,
    val visit_type: String,
    val customer_name: String,
    val note: String,
    val photo_base64: String?,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long
)

@JsonClass(generateAdapter = true)
data class AttendanceRequest(
    val employee_id: String,
    val action_type: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long
)

@JsonClass(generateAdapter = true)
data class SyncPayload(
    val locations: List<LocationUpdateRequest>,
    val visits: List<VisitRequest>,
    val attendance: List<AttendanceRequest>
)

@JsonClass(generateAdapter = true)
data class ApiResponse(
    val success: Boolean,
    val message: String
)
