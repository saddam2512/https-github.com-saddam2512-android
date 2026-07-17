package com.example.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

interface LaravelApiService {

    @POST("api/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<LoginResponse>

    @POST("api/logout")
    suspend fun logout(
        @Header("Authorization") token: String
    ): Response<ApiResponse>

    @GET("api/profile")
    suspend fun getProfile(
        @Header("Authorization") token: String
    ): Response<EmployeeProfile>

    @POST("api/location/update")
    suspend fun updateLocation(
        @Header("Authorization") token: String,
        @Body request: LocationUpdateRequest
    ): Response<ApiResponse>

    @POST("api/checkin")
    suspend fun checkIn(
        @Header("Authorization") token: String,
        @Body request: AttendanceRequest
    ): Response<ApiResponse>

    @POST("api/checkout")
    suspend fun checkOut(
        @Header("Authorization") token: String,
        @Body request: AttendanceRequest
    ): Response<ApiResponse>

    @POST("api/visit/start")
    suspend fun startVisit(
        @Header("Authorization") token: String,
        @Body request: VisitRequest
    ): Response<ApiResponse>

    @POST("api/visit/end")
    suspend fun endVisit(
        @Header("Authorization") token: String,
        @Body request: VisitRequest
    ): Response<ApiResponse>

    @POST("api/sync")
    suspend fun syncBatch(
        @Header("Authorization") token: String,
        @Body payload: SyncPayload
    ): Response<ApiResponse>
}
