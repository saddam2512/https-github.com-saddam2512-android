package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceRecord
import com.example.data.ForceRepository
import com.example.data.LocationRecord
import com.example.data.VisitRecord
import com.example.service.TrackingService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class ForceViewModel(private val context: Context) : ViewModel() {

    private val repository = ForceRepository(context)

    // Reactive streams from database
    val allLocations: StateFlow<List<LocationRecord>> = repository.allLocations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVisits: StateFlow<List<VisitRecord>> = repository.allVisits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAttendance: StateFlow<List<AttendanceRecord>> = repository.allAttendance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latestLocation: StateFlow<LocationRecord?> = repository.latestLocation
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val latestAttendance: StateFlow<AttendanceRecord?> = repository.latestAttendance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Simulated Server States for the ERP Admin Dashboard
    val serverLocations: StateFlow<List<LocationRecord>> = ForceRepository.simulatedServerLocations
    val serverVisits: StateFlow<List<VisitRecord>> = ForceRepository.simulatedServerVisits
    val serverAttendance: StateFlow<List<AttendanceRecord>> = ForceRepository.simulatedServerAttendance

    // Local UI states
    private val _isLoggedIn = MutableStateFlow(repository.getAuthToken() != null)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _employeeName = MutableStateFlow(repository.getEmployeeName())
    val employeeName: StateFlow<String> = _employeeName.asStateFlow()

    private val _employeeId = MutableStateFlow(repository.getEmployeeId())
    val employeeId: StateFlow<String> = _employeeId.asStateFlow()

    private val _employeeRole = MutableStateFlow(repository.getEmployeeRole())
    val employeeRole: StateFlow<String> = _employeeRole.asStateFlow()

    private val _apiUrl = MutableStateFlow(repository.getApiUrl())
    val apiUrl: StateFlow<String> = _apiUrl.asStateFlow()

    private val _isSimulationMode = MutableStateFlow(repository.isSimulationMode())
    val isSimulationMode: StateFlow<Boolean> = _isSimulationMode.asStateFlow()

    private val _deviceId = MutableStateFlow(repository.getDeviceId())
    val deviceId: StateFlow<String> = _deviceId.asStateFlow()

    private val _deviceModel = MutableStateFlow(repository.getDeviceModel())
    val deviceModel: StateFlow<String> = _deviceModel.asStateFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _isCheckedIn = MutableStateFlow(false)
    val isCheckedIn: StateFlow<Boolean> = _isCheckedIn.asStateFlow()

    // Events flow for snackbars/alerts
    private val _eventFlow = MutableSharedFlow<String>()
    val eventFlow: SharedFlow<String> = _eventFlow.asSharedFlow()

    init {
        // Evaluate initial checked-in status from the latest attendance log
        viewModelScope.launch {
            allAttendance.collect { list ->
                val latest = list.firstOrNull()
                _isCheckedIn.value = latest?.action_type == "CHECK_IN"
            }
        }
    }

    fun login(email: String, pword: String) {
        viewModelScope.launch {
            val res = repository.login(email, pword)
            res.onSuccess {
                _isLoggedIn.value = true
                _employeeId.value = repository.getEmployeeId()
                _employeeName.value = repository.getEmployeeName()
                _employeeRole.value = repository.getEmployeeRole()
                _eventFlow.emit("Login successful!")
            }.onFailure {
                _eventFlow.emit("Login failed: ${it.message}")
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            val success = repository.logout()
            if (success) {
                // Ensure tracking service is stopped upon logging out
                stopTrackingService()
                _isLoggedIn.value = false
                _eventFlow.emit("Logged out.")
            }
        }
    }

    fun checkIn(lat: Double, lng: Double) {
        viewModelScope.launch {
            val record = repository.performCheckIn(lat, lng)
            _isCheckedIn.value = true
            _eventFlow.emit("Checked in successfully! Sync: ${if (record.is_synced) "Uploaded" else "Cached Offline"}")
            startTrackingService()
        }
    }

    fun checkOut(lat: Double, lng: Double) {
        viewModelScope.launch {
            val record = repository.performCheckOut(lat, lng)
            _isCheckedIn.value = false
            _eventFlow.emit("Checked out successfully! Sync: ${if (record.is_synced) "Uploaded" else "Cached Offline"}")
            stopTrackingService()
        }
    }

    fun logVisit(type: String, customer: String, note: String, photoFile: File?, lat: Double, lng: Double) {
        viewModelScope.launch {
            val record = repository.performVisit(type, customer, note, photoFile, lat, lng)
            _eventFlow.emit("Visit log added! Sync: ${if (record.is_synced) "Uploaded" else "Cached Offline"}")
        }
    }

    fun syncAllOffline() {
        viewModelScope.launch {
            _syncing.value = true
            val res = repository.syncAllPending()
            _syncing.value = false
            res.onSuccess {
                _eventFlow.emit(it)
            }.onFailure {
                _eventFlow.emit(it.message ?: "Sync error")
            }
        }
    }

    fun updateSettings(url: String, empId: String, empName: String, empRole: String) {
        viewModelScope.launch {
            repository.setApiUrl(url)
            repository.setEmployeeId(empId)
            repository.setEmployeeName(empName)
            repository.setEmployeeRole(empRole)
            _apiUrl.value = repository.getApiUrl()
            _employeeId.value = repository.getEmployeeId()
            _employeeName.value = repository.getEmployeeName()
            _employeeRole.value = repository.getEmployeeRole()
            _eventFlow.emit("Settings updated successfully.")
        }
    }

    fun setSimulation(simulate: Boolean) {
        repository.setSimulationMode(simulate)
        _isSimulationMode.value = simulate
        viewModelScope.launch {
            _eventFlow.emit("Switched to ${if (simulate) "Simulation Mode" else "Real Server Mode"}")
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            repository.clearLocalCache()
            _eventFlow.emit("Local cache cleared.")
        }
    }

    private fun startTrackingService() {
        try {
            val intent = Intent(context, TrackingService::class.java).apply {
                action = TrackingService.ACTION_START
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopTrackingService() {
        try {
            val intent = Intent(context, TrackingService::class.java).apply {
                action = TrackingService.ACTION_STOP
            }
            context.startService(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ForceViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return ForceViewModel(context) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
