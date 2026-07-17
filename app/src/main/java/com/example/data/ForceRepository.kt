package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Base64
import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.io.FileInputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

class ForceRepository(private val context: Context) {

    private val db = AppDatabase.getDatabase(context)
    val locationDao = db.locationDao()
    val visitDao = db.visitDao()
    val attendanceDao = db.attendanceDao()

    private val prefs: SharedPreferences = context.getSharedPreferences("force_track_prefs", Context.MODE_PRIVATE)

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    // Flow emitters
    val latestLocation: Flow<LocationRecord?> = locationDao.getLatestLocationFlow()
    val allLocations: Flow<List<LocationRecord>> = locationDao.getAllLocationsFlow()
    val allVisits: Flow<List<VisitRecord>> = visitDao.getAllVisitsFlow()
    val allAttendance: Flow<List<AttendanceRecord>> = attendanceDao.getAllAttendanceFlow()
    val latestAttendance: Flow<AttendanceRecord?> = attendanceDao.getLatestAttendanceFlow()

    // Simulation server data state (so the live admin map dashboard runs on the exact same data)
    companion object {
        private val _simulatedServerLocations = MutableStateFlow<List<LocationRecord>>(emptyList())
        val simulatedServerLocations: StateFlow<List<LocationRecord>> = _simulatedServerLocations.asStateFlow()

        private val _simulatedServerVisits = MutableStateFlow<List<VisitRecord>>(emptyList())
        val simulatedServerVisits: StateFlow<List<VisitRecord>> = _simulatedServerVisits.asStateFlow()

        private val _simulatedServerAttendance = MutableStateFlow<List<AttendanceRecord>>(emptyList())
        val simulatedServerAttendance: StateFlow<List<AttendanceRecord>> = _simulatedServerAttendance.asStateFlow()

        fun addSimulatedLocation(record: LocationRecord) {
            val list = _simulatedServerLocations.value.toMutableList()
            list.add(0, record)
            _simulatedServerLocations.value = list
        }

        fun addSimulatedVisit(record: VisitRecord) {
            val list = _simulatedServerVisits.value.toMutableList()
            list.add(0, record)
            _simulatedServerVisits.value = list
        }

        fun addSimulatedAttendance(record: AttendanceRecord) {
            val list = _simulatedServerAttendance.value.toMutableList()
            list.add(0, record)
            _simulatedServerAttendance.value = list
        }
    }

    // Helper: Network connection check
    fun isNetworkAvailable(): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val activeNetwork = connectivityManager.activeNetworkInfo
        return activeNetwork != null && activeNetwork.isConnected
    }

    // Getters and Setters for preferences
    fun getApiUrl(): String = prefs.getString("api_url", "https://your-laravel-erp.com/") ?: "https://your-laravel-erp.com/"
    fun setApiUrl(url: String) {
        var cleanUrl = url.trim()
        if (!cleanUrl.endsWith("/")) {
            cleanUrl += "/"
        }
        prefs.edit().putString("api_url", cleanUrl).apply()
        rebuildService()
    }

    fun getAuthToken(): String? = prefs.getString("auth_token", null)
    fun setAuthToken(token: String?) = prefs.edit().putString("auth_token", token).apply()

    fun getEmployeeId(): String = prefs.getString("employee_id", "EMP-1024") ?: "EMP-1024"
    fun setEmployeeId(id: String) = prefs.edit().putString("employee_id", id).apply()

    fun getEmployeeName(): String = prefs.getString("employee_name", "Saddam Hossain") ?: "Saddam Hossain"
    fun setEmployeeName(name: String) = prefs.edit().putString("employee_name", name).apply()

    fun getEmployeeRole(): String = prefs.getString("employee_role", "Senior Marketing Officer") ?: "Senior Marketing Officer"
    fun setEmployeeRole(role: String) = prefs.edit().putString("employee_role", role).apply()

    fun isSimulationMode(): Boolean = prefs.getBoolean("is_simulation", true)
    fun setSimulationMode(simulate: Boolean) = prefs.edit().putBoolean("is_simulation", simulate).apply()

    fun getDeviceId(): String {
        var id = prefs.getString("device_id", null)
        if (id == null) {
            id = UUID.randomUUID().toString().substring(0, 8).uppercase()
            prefs.edit().putString("device_id", id).apply()
        }
        return id
    }

    fun getDeviceModel(): String = "${Build.MANUFACTURER} ${Build.MODEL}"

    // Dynamic Retrofit service
    private var apiService: LaravelApiService? = null

    private fun rebuildService() {
        try {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(getApiUrl())
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()

            apiService = retrofit.create(LaravelApiService::class.java)
        } catch (e: Exception) {
            Log.e("ForceRepository", "Failed to build Retrofit: ${e.message}")
            apiService = null
        }
    }

    init {
        rebuildService()
        // Initialize simulated default values so dashboard looks alive immediately
        if (_simulatedServerLocations.value.isEmpty()) {
            val empId = getEmployeeId()
            // Plot mock route history (Dhaka central area as a reference)
            val baseLat = 23.7561
            val baseLng = 90.3872
            for (i in 10 downTo 1) {
                val record = LocationRecord(
                    id = i.toLong(),
                    employee_id = empId,
                    latitude = baseLat - (i * 0.0012),
                    longitude = baseLng + (i * 0.0008),
                    accuracy = 12.5f,
                    speed = 4.2f * i,
                    heading = 45f * i,
                    altitude = 8.0,
                    battery = 95 - i,
                    device_id = getDeviceId(),
                    device_model = getDeviceModel(),
                    app_version = "1.0.0",
                    internet_status = "Connected",
                    is_synced = true,
                    created_at = System.currentTimeMillis() - (i * 300_000) // 5 mins interval
                )
                addSimulatedLocation(record)
            }
        }
    }

    // User actions
    suspend fun login(email: String, password: String): Result<LoginResponse> {
        if (isSimulationMode()) {
            val mockProfile = EmployeeProfile(
                id = getEmployeeId(),
                name = getEmployeeName(),
                email = email,
                role = getEmployeeRole(),
                department = "Sales & Retail"
            )
            setAuthToken("simulated_jwt_token_for_${email}")
            return Result.success(LoginResponse(true, "simulated_jwt_token_for_${email}", mockProfile))
        }

        val service = apiService ?: return Result.failure(Exception("Network API Client not configured"))
        return try {
            val response = service.login(LoginRequest(email, password))
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                if (body.success && body.token != null) {
                    setAuthToken(body.token)
                    body.employee?.let {
                        setEmployeeId(it.id)
                        setEmployeeName(it.name)
                        setEmployeeRole(it.role)
                    }
                    Result.success(body)
                } else {
                    Result.failure(Exception(body.error ?: "Invalid credentials"))
                }
            } else {
                Result.failure(Exception("Server returned error: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logout(): Boolean {
        val token = getAuthToken()
        setAuthToken(null)
        if (isSimulationMode() || token == null) {
            return true
        }
        val service = apiService ?: return true
        return try {
            service.logout("Bearer $token")
            true
        } catch (e: Exception) {
            Log.e("ForceRepository", "Network logout failed: ${e.message}")
            true // Allow logging out locally regardless
        }
    }

    // Check In Action
    suspend fun performCheckIn(lat: Double, lng: Double): AttendanceRecord {
        val record = AttendanceRecord(
            employee_id = getEmployeeId(),
            action_type = "CHECK_IN",
            latitude = lat,
            longitude = lng,
            is_synced = false
        )
        val id = attendanceDao.insertAttendance(record)
        val inserted = record.copy(id = id)

        // Try syncing
        val success = uploadAttendance(inserted)
        if (success) {
            attendanceDao.markAttendanceSynced(listOf(id))
        }
        return inserted.copy(is_synced = success)
    }

    // Check Out Action
    suspend fun performCheckOut(lat: Double, lng: Double): AttendanceRecord {
        val record = AttendanceRecord(
            employee_id = getEmployeeId(),
            action_type = "CHECK_OUT",
            latitude = lat,
            longitude = lng,
            is_synced = false
        )
        val id = attendanceDao.insertAttendance(record)
        val inserted = record.copy(id = id)

        // Try syncing
        val success = uploadAttendance(inserted)
        if (success) {
            attendanceDao.markAttendanceSynced(listOf(id))
        }
        return inserted.copy(is_synced = success)
    }

    // Visit Record Action
    suspend fun performVisit(type: String, customer: String, note: String, photoFile: File?, lat: Double, lng: Double): VisitRecord {
        val photoPath = photoFile?.absolutePath
        val record = VisitRecord(
            employee_id = getEmployeeId(),
            visit_type = type,
            customer_name = customer,
            note = note,
            photo_path = photoPath,
            latitude = lat,
            longitude = lng,
            is_synced = false
        )
        val id = visitDao.insertVisit(record)
        val inserted = record.copy(id = id)

        // Try syncing
        val success = uploadVisit(inserted)
        if (success) {
            visitDao.markVisitsSynced(listOf(id))
        }
        return inserted.copy(is_synced = success)
    }

    // Direct Sync for singular locations
    suspend fun saveLocation(record: LocationRecord): LocationRecord {
        val id = locationDao.insertLocation(record)
        val inserted = record.copy(id = id)

        // Try to upload immediately
        val success = uploadLocation(inserted)
        if (success) {
            locationDao.markLocationsSynced(listOf(id))
        }
        return inserted.copy(is_synced = success)
    }

    // Individual uploaders with Simulation intercept
    private suspend fun uploadLocation(record: LocationRecord): Boolean {
        if (isSimulationMode()) {
            addSimulatedLocation(record)
            return true
        }

        if (!isNetworkAvailable()) return false
        val token = getAuthToken() ?: return false
        val service = apiService ?: return false

        val req = LocationUpdateRequest(
            employee_id = record.employee_id,
            latitude = record.latitude,
            longitude = record.longitude,
            accuracy = record.accuracy,
            speed = record.speed,
            heading = record.heading,
            altitude = record.altitude,
            battery = record.battery,
            device_id = record.device_id,
            device_model = record.device_model,
            app_version = record.app_version,
            internet_status = record.internet_status,
            timestamp = record.created_at
        )

        return try {
            val res = service.updateLocation("Bearer $token", req)
            res.isSuccessful && res.body()?.success == true
        } catch (e: Exception) {
            Log.e("ForceRepository", "Failed uploading location: ${e.message}")
            false
        }
    }

    private suspend fun uploadAttendance(record: AttendanceRecord): Boolean {
        if (isSimulationMode()) {
            addSimulatedAttendance(record)
            return true
        }

        if (!isNetworkAvailable()) return false
        val token = getAuthToken() ?: return false
        val service = apiService ?: return false

        val req = AttendanceRequest(
            employee_id = record.employee_id,
            action_type = record.action_type,
            latitude = record.latitude,
            longitude = record.longitude,
            timestamp = record.created_at
        )

        return try {
            val res = if (record.action_type == "CHECK_IN") {
                service.checkIn("Bearer $token", req)
            } else {
                service.checkOut("Bearer $token", req)
            }
            res.isSuccessful && res.body()?.success == true
        } catch (e: Exception) {
            Log.e("ForceRepository", "Failed uploading attendance: ${e.message}")
            false
        }
    }

    private suspend fun uploadVisit(record: VisitRecord): Boolean {
        if (isSimulationMode()) {
            addSimulatedVisit(record)
            return true
        }

        if (!isNetworkAvailable()) return false
        val token = getAuthToken() ?: return false
        val service = apiService ?: return false

        // Load photo file base64 if exists
        var photoBase64: String? = null
        record.photo_path?.let { path ->
            try {
                val file = File(path)
                if (file.exists()) {
                    val bytes = file.readBytes()
                    photoBase64 = Base64.encodeToString(bytes, Base64.DEFAULT)
                }
            } catch (e: Exception) {
                Log.e("ForceRepository", "Error converting photo: ${e.message}")
            }
        }

        val req = VisitRequest(
            employee_id = record.employee_id,
            visit_type = record.visit_type,
            customer_name = record.customer_name,
            note = record.note,
            photo_base64 = photoBase64,
            latitude = record.latitude,
            longitude = record.longitude,
            timestamp = record.created_at
        )

        return try {
            val res = if (record.visit_type == "START") {
                service.startVisit("Bearer $token", req)
            } else {
                service.endVisit("Bearer $token", req)
            }
            res.isSuccessful && res.body()?.success == true
        } catch (e: Exception) {
            Log.e("ForceRepository", "Failed uploading visit: ${e.message}")
            false
        }
    }

    // Sync all pending unsynced records
    suspend fun syncAllPending(): Result<String> {
        val unsyncedLocs = locationDao.getUnsyncedLocations()
        val unsyncedVisits = visitDao.getUnsyncedVisits()
        val unsyncedAttendance = attendanceDao.getUnsyncedAttendance()

        val totalToSync = unsyncedLocs.size + unsyncedVisits.size + unsyncedAttendance.size
        if (totalToSync == 0) {
            return Result.success("Database is up to date. No pending sync items.")
        }

        if (isSimulationMode()) {
            // Transfer to simulated server
            unsyncedLocs.forEach { addSimulatedLocation(it) }
            unsyncedVisits.forEach { addSimulatedVisit(it) }
            unsyncedAttendance.forEach { addSimulatedAttendance(it) }

            // Mark as synced locally
            locationDao.markLocationsSynced(unsyncedLocs.map { it.id })
            visitDao.markVisitsSynced(unsyncedVisits.map { it.id })
            attendanceDao.markAttendanceSynced(unsyncedAttendance.map { it.id })

            return Result.success("Simulated batch sync success! Synchronized $totalToSync items.")
        }

        if (!isNetworkAvailable()) {
            return Result.failure(Exception("Internet connection unavailable for sync. Caching offline."))
        }

        val token = getAuthToken() ?: return Result.failure(Exception("Authentication token missing. Please login again."))
        val service = apiService ?: return Result.failure(Exception("API endpoint configuration invalid."))

        val payload = SyncPayload(
            locations = unsyncedLocs.map { loc ->
                LocationUpdateRequest(
                    employee_id = loc.employee_id,
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    accuracy = loc.accuracy,
                    speed = loc.speed,
                    heading = loc.heading,
                    altitude = loc.altitude,
                    battery = loc.battery,
                    device_id = loc.device_id,
                    device_model = loc.device_model,
                    app_version = loc.app_version,
                    internet_status = loc.internet_status,
                    timestamp = loc.created_at
                )
            },
            visits = unsyncedVisits.map { v ->
                var photoBase64: String? = null
                v.photo_path?.let { path ->
                    try {
                        val file = File(path)
                        if (file.exists()) {
                            val bytes = file.readBytes()
                            photoBase64 = Base64.encodeToString(bytes, Base64.DEFAULT)
                        }
                    } catch (e: Exception) {
                        Log.e("ForceRepository", "Failed encoding sync photo: ${e.message}")
                    }
                }
                VisitRequest(
                    employee_id = v.employee_id,
                    visit_type = v.visit_type,
                    customer_name = v.customer_name,
                    note = v.note,
                    photo_base64 = photoBase64,
                    latitude = v.latitude,
                    longitude = v.longitude,
                    timestamp = v.created_at
                )
            },
            attendance = unsyncedAttendance.map { a ->
                AttendanceRequest(
                    employee_id = a.employee_id,
                    action_type = a.action_type,
                    latitude = a.latitude,
                    longitude = a.longitude,
                    timestamp = a.created_at
                )
            }
        )

        return try {
            val response = service.syncBatch("Bearer $token", payload)
            if (response.isSuccessful && response.body()?.success == true) {
                // Bulk sync success!
                locationDao.markLocationsSynced(unsyncedLocs.map { it.id })
                visitDao.markVisitsSynced(unsyncedVisits.map { it.id })
                attendanceDao.markAttendanceSynced(unsyncedAttendance.map { it.id })
                Result.success("Fully synchronized $totalToSync records to Laravel ERP!")
            } else {
                Result.failure(Exception("Sync failed on server. Status code: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Clear local database
    suspend fun clearLocalCache() {
        locationDao.clearAll()
    }
}
