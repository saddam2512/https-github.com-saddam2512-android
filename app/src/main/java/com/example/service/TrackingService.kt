package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.Location
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.ForceRepository
import com.example.data.LocationRecord
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class TrackingService : Service() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var repository: ForceRepository
    private var locationCallback: LocationCallback? = null

    companion object {
        const val CHANNEL_ID = "ForceTrack_Location_Channel"
        const val NOTIFICATION_ID = 4096
        const val ACTION_START = "ACTION_START_TRACKING"
        const val ACTION_STOP = "ACTION_STOP_TRACKING"
        
        var isServiceRunning = false
            private set
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        repository = ForceRepository(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        Log.d("TrackingService", "onStartCommand action: $action")

        if (action == ACTION_START) {
            if (!isServiceRunning) {
                startForeground(NOTIFICATION_ID, buildNotification("Tracking Active", "Gathering background GPS data..."))
                isServiceRunning = true
                startLocationUpdates()
            }
        } else if (action == ACTION_STOP) {
            stopLocationUpdates()
            stopForeground(true)
            stopSelf()
            isServiceRunning = false
        }

        return START_STICKY
    }

    private fun startLocationUpdates() {
        // Fast interval for demonstration and simulation (10 seconds), 
        // to satisfy user verification and live dashboard testing.
        val intervalMillis = 10_000L 
        
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMillis)
            .setWaitForAccurateLocation(false)
            .setMinUpdateIntervalMillis(5_000L)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                for (location in locationResult.locations) {
                    processNewLocation(location)
                }
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
        } catch (unlikely: SecurityException) {
            Log.e("TrackingService", "Lost location permissions. Could not request updates: $unlikely")
        }
    }

    private fun processNewLocation(location: Location) {
        val batteryPct = getBatteryPercentage()
        val isMocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }

        val internetStatus = if (repository.isNetworkAvailable()) "Connected" else "Offline"
        
        // Log warning if fake location spoofing detected
        if (isMocked) {
            Log.w("TrackingService", "WARNING: Mock Location Spoofing Detected!")
        }

        val record = LocationRecord(
            employee_id = repository.getEmployeeId(),
            latitude = location.latitude,
            longitude = location.longitude,
            accuracy = location.accuracy,
            speed = location.speed,
            heading = location.bearing,
            altitude = location.altitude,
            battery = batteryPct,
            device_id = repository.getDeviceId(),
            device_model = repository.getDeviceModel(),
            app_version = "1.0.0",
            internet_status = internetStatus,
            is_synced = false
        )

        serviceScope.launch {
            repository.saveLocation(record)
            
            // Notify persistent notification bar of latest latitude/longitude
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val contentText = if (isMocked) {
                "⚠️ MOCK GPS SPOOF DETECTED! Lat: ${String.format("%.4f", location.latitude)}"
            } else {
                "Latest Lat: ${String.format("%.4f", location.latitude)}, Lng: ${String.format("%.4f", location.longitude)}"
            }
            notificationManager.notify(NOTIFICATION_ID, buildNotification("ForceTrack Active", contentText))
        }
    }

    private fun getBatteryPercentage(): Int {
        val intentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val batteryStatus = registerReceiver(null, intentFilter)
        val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) {
            (level * 100 / scale.toFloat()).toInt()
        } else {
            100
        }
    }

    private fun stopLocationUpdates() {
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Field Force Live GPS Tracking Channel",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live background tracking status for field officers."
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        isServiceRunning = false
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
