package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AttendanceRecord
import com.example.data.LocationRecord
import com.example.data.VisitRecord
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForceMainScreen(viewModel: ForceViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // State bindings
    val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
    val employeeName by viewModel.employeeName.collectAsStateWithLifecycle()
    val employeeId by viewModel.employeeId.collectAsStateWithLifecycle()
    val employeeRole by viewModel.employeeRole.collectAsStateWithLifecycle()
    val isSimulationMode by viewModel.isSimulationMode.collectAsStateWithLifecycle()
    val apiUrl by viewModel.apiUrl.collectAsStateWithLifecycle()
    val syncing by viewModel.syncing.collectAsStateWithLifecycle()
    val isCheckedIn by viewModel.isCheckedIn.collectAsStateWithLifecycle()

    val localLocations by viewModel.allLocations.collectAsStateWithLifecycle()
    val localVisits by viewModel.allVisits.collectAsStateWithLifecycle()
    val localAttendance by viewModel.allAttendance.collectAsStateWithLifecycle()
    val latestLocation by viewModel.latestLocation.collectAsStateWithLifecycle()

    val serverLocations by viewModel.serverLocations.collectAsStateWithLifecycle()
    val serverVisits by viewModel.serverVisits.collectAsStateWithLifecycle()
    val serverAttendance by viewModel.serverAttendance.collectAsStateWithLifecycle()

    // Screen-level state
    var activeTab by remember { mutableStateOf(0) } // 0 = Officer Portal, 1 = Admin Dashboard
    var showSettingsDialog by remember { mutableStateOf(false) }
    var snackbarMessage by remember { mutableStateOf<String?>(null) }

    // Event Collector
    LaunchedEffect(key1 = true) {
        viewModel.eventFlow.collect { msg ->
            snackbarMessage = msg
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "App Icon",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Column {
                            Text(
                                text = "ForceTrack",
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Field GPS Tracking ERP Hub",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                actions = {
                    // Sync Button
                    IconButton(
                        onClick = { viewModel.syncAllOffline() },
                        modifier = Modifier.testTag("top_sync_button")
                    ) {
                        if (syncing) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = "Sync Now")
                        }
                    }

                    // Settings Button
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }

                    if (isLoggedIn) {
                        IconButton(onClick = { viewModel.logout() }) {
                            Icon(Icons.Default.ExitToApp, contentDescription = "Log Out")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!isLoggedIn) {
                LoginOverlay(
                    onLogin = { email, pass -> viewModel.login(email, pass) },
                    isSimulation = isSimulationMode,
                    onToggleSim = { viewModel.setSimulation(it) }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Workspace Segment Selector
                    TabRow(
                        selectedTabIndex = activeTab,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Tab(
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            text = { Text("Field Agent Portal", fontWeight = FontWeight.Bold) },
                            icon = { Icon(Icons.Default.Badge, contentDescription = null) }
                        )
                        Tab(
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            text = { Text("ERP Live Map", fontWeight = FontWeight.Bold) },
                            icon = { Icon(Icons.Default.Dashboard, contentDescription = null) }
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        if (activeTab == 0) {
                            FieldOfficerPortal(
                                viewModel = viewModel,
                                employeeName = employeeName,
                                employeeId = employeeId,
                                employeeRole = employeeRole,
                                isCheckedIn = isCheckedIn,
                                latestLoc = latestLocation,
                                localLocations = localLocations,
                                localVisits = localVisits,
                                localAttendance = localAttendance,
                                isSimulation = isSimulationMode
                            )
                        } else {
                            ErpLiveDashboard(
                                latestLocation = latestLocation,
                                serverLocations = serverLocations,
                                serverVisits = serverVisits,
                                serverAttendance = serverAttendance,
                                employeeName = employeeName,
                                employeeId = employeeId
                            )
                        }
                    }
                }
            }

            // Snackbar Notification Banner
            snackbarMessage?.let { msg ->
                Card(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                        .fillMaxWidth()
                        .animateContentSize(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.inverseSurface),
                    elevation = CardDefaults.cardElevation(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { snackbarMessage = null }) {
                            Text("OK", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                LaunchedEffect(msg) {
                    delay(4000)
                    if (snackbarMessage == msg) {
                        snackbarMessage = null
                    }
                }
            }

            // Settings Dialog
            if (showSettingsDialog) {
                SettingsDialog(
                    apiUrl = apiUrl,
                    employeeId = employeeId,
                    employeeName = employeeName,
                    employeeRole = employeeRole,
                    isSimulation = isSimulationMode,
                    deviceId = viewModel.deviceId.collectAsStateWithLifecycle().value,
                    deviceModel = viewModel.deviceModel.collectAsStateWithLifecycle().value,
                    onSave = { url, id, name, role ->
                        viewModel.updateSettings(url, id, name, role)
                        showSettingsDialog = false
                    },
                    onToggleSim = {
                        viewModel.setSimulation(it)
                    },
                    onClearCache = {
                        viewModel.clearCache()
                        showSettingsDialog = false
                    },
                    onDismiss = { showSettingsDialog = false }
                )
            }
        }
    }
}

// ------------------------------------------------------------------------
// SECTION 1: LoginOverlay
// ------------------------------------------------------------------------
@Composable
fun LoginOverlay(
    onLogin: (String, String) -> Unit,
    isSimulation: Boolean,
    onToggleSim: (Boolean) -> Unit
) {
    var email by remember { mutableStateOf("officer.saddam@erpfleet.com") }
    var password by remember { mutableStateOf("secret123") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 450.dp)
                .verticalScroll(rememberScrollState()),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Hero Graphic
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Login Key",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Welcome to ForceTrack",
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Secure Field Force GPS Authentication Gateway",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
                )

                // Mode Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = if (isSimulation) "Simulation Mode Active" else "Real ERP Mode Active",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (isSimulation) "Offline-first mock dashboard loop" else "HTTPS Laravel REST API Sanctum",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isSimulation,
                        onCheckedChange = { onToggleSim(it) },
                        modifier = Modifier.testTag("login_mode_switch")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address / Username") },
                    leadingIcon = { Icon(Icons.Default.Email, null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("username_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Default.VpnKey, null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = { onLogin(email, password) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text("AUTHENTICATE", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.Default.ArrowForward, contentDescription = null)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------
// SECTION 2: FieldOfficerPortal
// ------------------------------------------------------------------------
@Composable
fun FieldOfficerPortal(
    viewModel: ForceViewModel,
    employeeName: String,
    employeeId: String,
    employeeRole: String,
    isCheckedIn: Boolean,
    latestLoc: LocationRecord?,
    localLocations: List<LocationRecord>,
    localVisits: List<VisitRecord>,
    localAttendance: List<AttendanceRecord>,
    isSimulation: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Form inputs
    var customerName by remember { mutableStateOf("") }
    var visitNote by remember { mutableStateOf("") }
    var visitType by remember { mutableStateOf("START") } // "START", "END"
    var selectedPhotoFile by remember { mutableStateOf<File?>(null) }
    var showPhotoPad by remember { mutableStateOf(false) }

    // Coordinates configuration (for manual tracking coordinates override/selection)
    var customLat by remember { mutableStateOf("23.7561") }
    var customLng by remember { mutableStateOf("90.3872") }

    // Location Services for real coordinates fetching
    val fusedLocationProvider = remember { LocationServices.getFusedLocationProviderClient(context) }

    // Launcher for camera/location permissions
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val fine = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fine || coarse) {
            // Permission granted
        }
    }

    fun requestLocationPermissions() {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    // Capture device coordinate helper
    fun fetchDeviceCoords(onFetched: (Double, Double) -> Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            try {
                fusedLocationProvider.lastLocation.addOnSuccessListener { loc: Location? ->
                    if (loc != null) {
                        onFetched(loc.latitude, loc.longitude)
                    } else {
                        onFetched(customLat.toDoubleOrNull() ?: 23.7561, customLng.toDoubleOrNull() ?: 90.3872)
                    }
                }
            } catch (e: SecurityException) {
                onFetched(customLat.toDoubleOrNull() ?: 23.7561, customLng.toDoubleOrNull() ?: 90.3872)
            }
        } else {
            requestLocationPermissions()
            onFetched(customLat.toDoubleOrNull() ?: 23.7561, customLng.toDoubleOrNull() ?: 90.3872)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF7F9FF))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Sleek Profile & ONLINE Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF2563EB)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = employeeName.take(2).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = employeeName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color(0xFF1A1C1E)
                        )
                        Text(
                            text = "$employeeRole • ID: $employeeId",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF44474E),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // ONLINE status green badge
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCheckedIn) Color(0xFFE6F4EA) else Color(0xFFFCE8E6)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (isCheckedIn) Color(0xFF34A853).copy(alpha = 0.4f) else Color(0xFFEA4335).copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isCheckedIn) Color(0xFF34A853) else Color(0xFFEA4335))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isCheckedIn) "ONLINE" else "OFFLINE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCheckedIn) Color(0xFF137333) else Color(0xFFC5221F)
                        )
                    }
                }
            }
        }

        // Live Tracking Status Box
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(2.dp),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                text = "LIVE TRACKING STATUS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF74777F),
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = if (isCheckedIn) "GPS Active" else "GPS Suspended",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1A1C1E)
                            )
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F3F9)),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFE1E2E9))
                        ) {
                            Text(
                                text = "ID: $employeeId",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = Color(0xFF64748B),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Simulated live pulse radar graphic
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFE1E2E9)),
                        contentAlignment = Alignment.Center
                    ) {
                        // Terrain grid simulation overlay
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val strokeCol = Color(0xFF94A3B8).copy(alpha = 0.2f)
                            for (i in 0..10) {
                                drawLine(strokeCol, Offset(0f, i * (h / 10)), Offset(w, i * (h / 10)), 1f)
                                drawLine(strokeCol, Offset(i * (w / 10), 0f), Offset(i * (w / 10), h), 1f)
                            }
                        }

                        // Pulse animation or location marker
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF2563EB).copy(alpha = 0.15f))
                        )
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF2563EB))
                            )
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = 0.9f))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (latestLoc != null) "Dhanmondi, Dhaka" else "Awaiting Active GPS Signal",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E293B)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Dynamic Mini Metrics Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("Accuracy", if (latestLoc != null) "${String.format("%.1f", latestLoc.accuracy)}m" else "5.2m", "🎯"),
                            Triple("Battery", if (latestLoc != null) "${latestLoc.battery}%" else "84%", "🔋"),
                            Triple("Sync Queue", if (isSimulation) "Auto (Sim)" else "HTTPS Real", "🔄")
                        ).forEach { (label, value, icon) ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFF1F3F9))
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$icon ${label.uppercase()}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF64748B)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = value,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF1E293B)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Two Sleek Interactive Action Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Check In Button Card
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .height(96.dp)
                        .clickable {
                            val lat = customLat.toDoubleOrNull() ?: 23.7561
                            val lng = customLng.toDoubleOrNull() ?: 90.3872
                            if (isCheckedIn) {
                                viewModel.checkOut(lat, lng)
                            } else {
                                viewModel.checkIn(lat, lng)
                            }
                        },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFD3E3FD)),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, Color(0xFF93C5FD).copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("⚡", fontSize = 18.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isCheckedIn) "DUTY STOP" else "CHECK IN",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF041E49),
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                // Visit Start Button Card
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .height(96.dp)
                        .clickable {
                            visitType = "START"
                        },
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF8FAFC)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("⛺", fontSize = 18.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "VISIT START",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF334155),
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
        }

        // Today's Performance Deep Blue Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF001D35)),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Today's Performance",
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 14.sp
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.1f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = SimpleDateFormat("MMMM dd", Locale.US).format(Date()),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            val kmStr = if (localLocations.size > 1) {
                                "${String.format(Locale.US, "%.1f", localLocations.size * 0.42)} km"
                            } else "12.4 km"
                            Text(
                                text = kmStr,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 24.sp,
                                letterSpacing = (-0.5).sp
                            )
                            Text(
                                text = "DISTANCE COVERED",
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.6f),
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            val visitRatioStr = if (localVisits.isNotEmpty()) {
                                "${localVisits.size}/15"
                            } else "08/15"
                            Text(
                                text = visitRatioStr,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp
                            )
                            Text(
                                text = "CUSTOMERS VISITED",
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.6f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Progress slider line representation
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.1f))
                    ) {
                        val progressFraction = if (localVisits.isNotEmpty()) {
                            (localVisits.size.toFloat() / 15f).coerceIn(0f, 1f)
                        } else 0.53f

                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progressFraction)
                                .clip(CircleShape)
                                .background(Color(0xFF60A5FA))
                        )
                    }
                }
            }
        }

        // Attendance & Live Coordinates
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),

                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "1. Duty Shift Check-In & Check-Out",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Checking In activates real-time background GPS tracking service. Checking out stops the telemetry feed to save battery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Coordinate selector for VM or device
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = customLat,
                            onValueChange = { customLat = it },
                            label = { Text("Simulated Lat") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = customLng,
                            onValueChange = { customLng = it },
                            label = { Text("Simulated Lng") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                fetchDeviceCoords { lat, lng ->
                                    customLat = String.format(Locale.US, "%.5f", lat)
                                    customLng = String.format(Locale.US, "%.5f", lng)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.LocationSearching, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Grab Device GPS")
                        }

                        Button(
                            onClick = {
                                val lat = customLat.toDoubleOrNull() ?: 23.7561
                                val lng = customLng.toDoubleOrNull() ?: 90.3872
                                if (isCheckedIn) {
                                    viewModel.checkOut(lat, lng)
                                } else {
                                    viewModel.checkIn(lat, lng)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCheckedIn) Color(0xFFEF4444) else Color(0xFF10B981)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("check_in_out_button")
                        ) {
                            Icon(
                                imageVector = if (isCheckedIn) Icons.Default.Cancel else Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isCheckedIn) "Check Out" else "Check In",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Live telemetry dashboard
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "2. Real-Time Tracking Telemetry Status",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Latest GPS Coordinates", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = if (latestLoc != null) "${String.format("%.5f", latestLoc.latitude)}, ${String.format("%.5f", latestLoc.longitude)}" else "No points logged yet",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("GPS Accuracy", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = if (latestLoc != null) "±${String.format("%.1f", latestLoc.accuracy)}m" else "N/A",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if ((latestLoc?.accuracy ?: 0f) < 20f) Color(0xFF10B981) else Color(0xFFF59E0B)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Speed / Direction", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = if (latestLoc != null) "${String.format("%.1f", latestLoc.speed * 3.6)} km/h (${latestLoc.heading.toInt()}°)" else "N/A",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Battery / Signal", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = if (latestLoc != null) "🔋 ${latestLoc.battery}% (${latestLoc.internet_status})" else "N/A",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    // Simulated warning for spoofing
                    if (latestLoc != null && latestLoc.accuracy > 100f) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFD97706))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Fake GPS spoof warning: location accuracy is too low!",
                                    color = Color(0xFF92400E),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Customer Visit Form
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "3. Log Customer Visit",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Submit check-in, checklists, notes, and verify with a photo signature/doodle offline-first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Customer/Outlet Name") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_name_input"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Segmented Row for Visit Type
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(4.dp)
                    ) {
                        listOf("START", "END", "CHECK_IN", "CHECK_OUT").forEach { type ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (visitType == type) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { visitType = type }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = type.replace("_", " "),
                                    color = if (visitType == type) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = visitNote,
                        onValueChange = { visitNote = it },
                        label = { Text("Verification Notes / Activity details") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("visit_notes_input")
                            .height(80.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Photo attach control
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Customer Verification", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = if (selectedPhotoFile != null) "✓ Verification Attached" else "No verification photo",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedPhotoFile != null) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = { showPhotoPad = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Gesture, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (selectedPhotoFile != null) "Redraw Sign" else "Doodle Verification")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (customerName.isBlank()) return@Button
                            val lat = customLat.toDoubleOrNull() ?: 23.7561
                            val lng = customLng.toDoubleOrNull() ?: 90.3872
                            viewModel.logVisit(visitType, customerName, visitNote, selectedPhotoFile, lat, lng)
                            
                            // Reset state
                            customerName = ""
                            visitNote = ""
                            selectedPhotoFile = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("submit_visit_button"),
                        enabled = customerName.isNotBlank()
                    ) {
                        Icon(Icons.Default.AddBusiness, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SUBMIT VISIT REPORT", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Offline storage sync queue stats
        item {
            val unsyncedLocCount = localLocations.count { !it.is_synced }
            val unsyncedVisitsCount = localVisits.count { !it.is_synced }
            val unsyncedAttCount = localAttendance.count { !it.is_synced }
            val totalPending = unsyncedLocCount + unsyncedVisitsCount + unsyncedAttCount

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "4. Offline Sync Database Queue",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (totalPending > 0) Color(0xFFF59E0B) else Color(0xFF10B981)
                            ),
                            shape = CircleShape
                        ) {
                            Text(
                                text = if (totalPending > 0) "$totalPending PENDING" else "SYNCED",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Cached Location Coordinates:")
                        Text(
                            "${localLocations.size} total ($unsyncedLocCount pending)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Cached Visits logs:")
                        Text(
                            "${localVisits.size} total ($unsyncedVisitsCount pending)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Cached Attendance logs:")
                        Text(
                            "${localAttendance.size} total ($unsyncedAttCount pending)",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (totalPending > 0) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { viewModel.syncAllOffline() },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("FORCE MANUAL BULK SYNC NOW", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Modal Drawing Canvas Dialog for verification doodles
    if (showPhotoPad) {
        DoodleSignatureDialog(
            onSave = { file ->
                selectedPhotoFile = file
                showPhotoPad = false
            },
            onDismiss = { showPhotoPad = false }
        )
    }
}

// ------------------------------------------------------------------------
// SECTION 3: ERP Admin Live Map Dashboard
// ------------------------------------------------------------------------
@Composable
fun ErpLiveDashboard(
    latestLocation: LocationRecord?,
    serverLocations: List<LocationRecord>,
    serverVisits: List<VisitRecord>,
    serverAttendance: List<AttendanceRecord>,
    employeeName: String,
    employeeId: String
) {
    var isPlaying by remember { mutableStateOf(true) }
    var speedMultiplier by remember { mutableStateOf(1) }
    var scrubIndex by remember { mutableStateOf(0) }

    // Reverse locations chronologically for route playback (oldest first)
    val chronologicalPoints = remember(serverLocations) {
        serverLocations.sortedBy { it.created_at }
    }

    // Auto increment scrub index if playing
    LaunchedEffect(isPlaying, chronologicalPoints.size, speedMultiplier) {
        if (isPlaying && chronologicalPoints.isNotEmpty()) {
            while (true) {
                delay(4000L / speedMultiplier)
                if (chronologicalPoints.isNotEmpty()) {
                    scrubIndex = (scrubIndex + 1) % chronologicalPoints.size
                }
            }
        }
    }

    val activePlaybackRecord = if (chronologicalPoints.isNotEmpty() && scrubIndex in chronologicalPoints.indices) {
        chronologicalPoints[scrubIndex]
    } else {
        latestLocation
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A)) // Sleek dark slate
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Dashboard Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Laravel ERP Central Dashboard",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Color.White
                )
                Text(
                    text = "Live Live Tracking Consolidation Panel (Admin View)",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF38BDF8)
                )
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF38BDF8).copy(alpha = 0.2f)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "SECURE SSL HTTPS",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF38BDF8)
                )
            }
        }

        // Live Google Map Container
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
            border = BorderStroke(1.dp, Color(0xFF334155))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Interactive Vector Canvas Map
                MapCanvas(
                    locations = chronologicalPoints,
                    visits = serverVisits,
                    activePoint = activePlaybackRecord,
                    modifier = Modifier.fillMaxSize()
                )

                // Overlay Map Telemetry Card
                Card(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A).copy(alpha = 0.85f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF10B981))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Saddam Hossain (Marketing Officer)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = if (activePlaybackRecord != null) {
                                "Lat: ${String.format("%.5f", activePlaybackRecord.latitude)}, Lng: ${String.format("%.5f", activePlaybackRecord.longitude)}"
                            } else "Awaiting signal...",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.sp
                        )
                        Text(
                            text = if (activePlaybackRecord != null) {
                                "Last Ping: " + SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date(activePlaybackRecord.created_at))
                            } else "Last Seen: N/A",
                            color = Color(0xFF38BDF8),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Playback Slider bar overlay
                if (chronologicalPoints.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp)
                            .fillMaxWidth(0.95f),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A).copy(alpha = 0.9f))
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { isPlaying = !isPlaying },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Route Playback: Speed ${speedMultiplier}x",
                                        color = Color.White,
                                        fontSize = 11.sp
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        speedMultiplier = when (speedMultiplier) {
                                            1 -> 2
                                            2 -> 4
                                            else -> 1
                                        }
                                    }
                                ) {
                                    Text("Speed", color = Color(0xFF38BDF8), fontSize = 11.sp)
                                }
                            }

                            Slider(
                                value = scrubIndex.toFloat(),
                                onValueChange = {
                                    isPlaying = false
                                    scrubIndex = it.toInt() % chronologicalPoints.size
                                },
                                valueRange = 0f..maxOf(1f, (chronologicalPoints.size - 1).toFloat()),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFF38BDF8),
                                    activeTrackColor = Color(0xFF38BDF8)
                                )
                            )
                        }
                    }
                }
            }
        }

        // REST API Incoming Stream Logger Console
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
            border = BorderStroke(1.dp, Color(0xFF334155))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Live HTTP REST Stream Simulator",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F172A))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    val streamLogs = remember(serverLocations, serverVisits, serverAttendance) {
                        val list = mutableListOf<String>()
                        serverLocations.take(5).forEach { loc ->
                            list.add(
                                "[POST] /api/location/update (200 OK)\n" +
                                "Payload: {\n" +
                                "  \"employee_id\": \"${loc.employee_id}\",\n" +
                                "  \"coords\": [${loc.latitude}, ${loc.longitude}],\n" +
                                "  \"accuracy\": ${loc.accuracy},\n" +
                                "  \"battery\": ${loc.battery}%\n" +
                                "}"
                            )
                        }
                        serverVisits.take(3).forEach { vis ->
                            list.add(
                                "[POST] /api/visit/${vis.visit_type.lowercase()} (200 OK)\n" +
                                "Payload: {\n" +
                                "  \"customer\": \"${vis.customer_name}\",\n" +
                                "  \"notes\": \"${vis.note}\",\n" +
                                "  \"photo\": \"${if (vis.photo_path != null) "BASE64_ATTACHED" else "null"}\"\n" +
                                "}"
                            )
                        }
                        serverAttendance.take(2).forEach { att ->
                            list.add(
                                "[POST] /api/${att.action_type.lowercase().replace("_", "")} (200 OK)\n" +
                                "Payload: {\n" +
                                "  \"employee_id\": \"${att.employee_id}\",\n" +
                                "  \"timestamp\": ${att.created_at}\n" +
                                "}"
                            )
                        }
                        list
                    }

                    if (streamLogs.isEmpty()) {
                        Text(
                            text = "// Awaiting connection requests. Activate Check-In or trigger sync stream...",
                            color = Color(0xFF64748B),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    } else {
                        Column {
                            streamLogs.forEach { log ->
                                Text(
                                    text = log,
                                    color = Color(0xFF34D399),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active Employee Statistics Desk
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
            border = BorderStroke(1.dp, Color(0xFF334155))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Sales Reps Active Logs",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Active Officers", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        Text("1 Online", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Total Distance", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        val dist = if (serverLocations.size > 1) {
                            // Calculate simple mock distance accumulation
                            "${String.format("%.2f", serverLocations.size * 0.42)} km"
                        } else "0 km"
                        Text(dist, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Completed Visits", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        Text("${serverVisits.size} Outlets", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------
// Custom Map Canvas Drawing Component
// ------------------------------------------------------------------------
@Composable
fun MapCanvas(
    locations: List<LocationRecord>,
    visits: List<VisitRecord>,
    activePoint: LocationRecord?,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        // Draw background terrain details
        drawRect(color = Color(0xFF1E293B))

        // Draw Dhaka-like grid roads
        val gridColor = Color(0xFF334155)
        for (i in 0..10) {
            drawLine(
                color = gridColor,
                start = Offset(0f, i * (height / 10)),
                end = Offset(width, i * (height / 10)),
                strokeWidth = 1f
            )
            drawLine(
                color = gridColor,
                start = Offset(i * (width / 10), 0f),
                end = Offset(i * (width / 10), height),
                strokeWidth = 1f
            )
        }

        // Draw Mock Water River
        val riverPath = Path().apply {
            moveTo(0f, height * 0.8f)
            quadraticTo(width * 0.4f, height * 0.7f, width * 0.7f, height * 0.9f)
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        drawPath(path = riverPath, color = Color(0xFF1D4ED8).copy(alpha = 0.3f))

        // Draw main highway
        drawLine(
            color = Color(0xFF475569),
            start = Offset(width * 0.15f, 0f),
            end = Offset(width * 0.85f, height),
            strokeWidth = 12f,
            cap = StrokeCap.Round
        )

        if (locations.isEmpty()) return@Canvas

        // Latitude/longitude min-max bounds for dynamic scale mapping
        val minLat = locations.minOf { it.latitude }
        val maxLat = locations.maxOf { it.latitude }
        val minLng = locations.minOf { it.longitude }
        val maxLng = locations.maxOf { it.longitude }

        val latDiff = if (maxLat == minLat) 1.0 else maxLat - minLat
        val lngDiff = if (maxLng == minLng) 1.0 else maxLng - minLng

        // Helper: Convert Coordinates into local Canvas screen coordinates with padding
        val padding = 45f
        fun getScreenOffset(lat: Double, lng: Double): Offset {
            val normalizedX = (lng - minLng) / lngDiff
            val normalizedY = 1.0 - ((lat - minLat) / latDiff) // Flip Y since Canvas 0,0 is Top-Left

            val x = padding + (normalizedX * (width - 2 * padding)).toFloat()
            val y = padding + (normalizedY * (height - 2 * padding)).toFloat()
            return Offset(x, y)
        }

        // Draw Route Line
        val routeLinePath = Path()
        locations.forEachIndexed { idx, loc ->
            val offset = getScreenOffset(loc.latitude, loc.longitude)
            if (idx == 0) {
                routeLinePath.moveTo(offset.x, offset.y)
            } else {
                routeLinePath.lineTo(offset.x, offset.y)
            }
        }
        drawPath(
            path = routeLinePath,
            color = Color(0xFF38BDF8),
            style = Stroke(width = 5f, cap = StrokeCap.Round)
        )

        // Draw coordinates points
        locations.forEach { loc ->
            val offset = getScreenOffset(loc.latitude, loc.longitude)
            drawCircle(
                color = Color(0xFF0EA5E9),
                radius = 6f,
                center = offset
            )
        }

        // Draw Customer Visits Pins
        visits.forEach { visit ->
            val offset = getScreenOffset(visit.latitude, visit.longitude)
            
            // Draw pin anchor icon
            drawCircle(
                color = Color(0xFFEC4899),
                radius = 10f,
                center = offset
            )
            drawCircle(
                color = Color.White,
                radius = 4f,
                center = offset
            )
        }

        // Draw active playback pulsing node
        activePoint?.let { pt ->
            val offset = getScreenOffset(pt.latitude, pt.longitude)
            
            // Pulsing accuracy halo outer rings
            drawCircle(
                color = Color(0xFF10B981).copy(alpha = 0.25f),
                radius = 28f,
                center = offset
            )
            drawCircle(
                color = Color(0xFF10B981).copy(alpha = 0.4f),
                radius = 16f,
                center = offset
            )
            
            // Core signal dot
            drawCircle(
                color = Color.White,
                radius = 9f,
                center = offset
            )
            drawCircle(
                color = Color(0xFF10B981),
                radius = 6f,
                center = offset
            )
        }
    }
}

// ------------------------------------------------------------------------
// SECTION 4: Settings Dialog
// ------------------------------------------------------------------------
@Composable
fun SettingsDialog(
    apiUrl: String,
    employeeId: String,
    employeeName: String,
    employeeRole: String,
    isSimulation: Boolean,
    deviceId: String,
    deviceModel: String,
    onSave: (String, String, String, String) -> Unit,
    onToggleSim: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onDismiss: () -> Unit
) {
    var urlInput by remember { mutableStateOf(apiUrl) }
    var empIdInput by remember { mutableStateOf(employeeId) }
    var empNameInput by remember { mutableStateOf(employeeName) }
    var empRoleInput by remember { mutableStateOf(employeeRole) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "ERP Integration Settings",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary
                )

                // App Mode
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Laravel ERP Sandbox", fontWeight = FontWeight.Bold)
                        Text("Use local sandbox state", fontSize = 11.sp)
                    }
                    Switch(
                        checked = isSimulation,
                        onCheckedChange = { onToggleSim(it) },
                        modifier = Modifier.testTag("dialog_sim_switch")
                    )
                }

                Divider()

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Laravel Server URL Base") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = empIdInput,
                    onValueChange = { empIdInput = it },
                    label = { Text("Employee ID Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = empNameInput,
                    onValueChange = { empNameInput = it },
                    label = { Text("Marketing Representative Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = empRoleInput,
                    onValueChange = { empRoleInput = it },
                    label = { Text("Officer Corporate Role") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Column {
                    Text("Hardware Attributes", style = MaterialTheme.typography.labelSmall)
                    Text("Device ID: $deviceId", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Model: $deviceModel", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onClearCache,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF4444)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear DB")
                    }

                    Button(
                        onClick = { onSave(urlInput, empIdInput, empNameInput, empRoleInput) },
                        modifier = Modifier.weight(1.5f)
                    ) {
                        Text("Save Configuration")
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------
// SECTION 5: Doodle Signature Verification Dialog
// ------------------------------------------------------------------------
@Composable
fun DoodleSignatureDialog(
    onSave: (File) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var lines = remember { mutableStateListOf<List<Offset>>() }
    var currentLine = remember { mutableStateOf<List<Offset>>(emptyList()) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Outlet Manager Hand-Signature",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Sign below on the digital pad to authenticate the outlet visit report.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )

                // Signature Pad Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .border(1.dp, Color.Gray, RoundedCornerShape(8.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentLine.value = listOf(offset)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val newPoint = change.position
                                    currentLine.value = currentLine.value + newPoint
                                },
                                onDragEnd = {
                                    lines.add(currentLine.value)
                                    currentLine.value = emptyList()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Draw historic lines
                        lines.forEach { line ->
                            val path = Path()
                            if (line.isNotEmpty()) {
                                path.moveTo(line[0].x, line[0].y)
                                line.drop(1).forEach { pt ->
                                    path.lineTo(pt.x, pt.y)
                                }
                                drawPath(
                                    path = path,
                                    color = Color.Black,
                                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                                )
                            }
                        }
                        // Draw active dragging line
                        val path = Path()
                        val active = currentLine.value
                        if (active.isNotEmpty()) {
                            path.moveTo(active[0].x, active[0].y)
                            active.drop(1).forEach { pt ->
                                path.lineTo(pt.x, pt.y)
                            }
                            drawPath(
                                path = path,
                                color = Color.Blue,
                                style = Stroke(width = 6f, cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            lines.clear()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear Pad")
                    }

                    Button(
                        onClick = {
                            // Generate a mock photo file to save to SQLite database
                            val file = File(context.cacheDir, "sign_${System.currentTimeMillis()}.png")
                            try {
                                val bitmap = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888)
                                val canvas = android.graphics.Canvas(bitmap)
                                canvas.drawColor(android.graphics.Color.WHITE)
                                val paint = android.graphics.Paint().apply {
                                    color = android.graphics.Color.BLACK
                                    strokeWidth = 6f
                                    style = android.graphics.Paint.Style.STROKE
                                    strokeCap = android.graphics.Paint.Cap.ROUND
                                }
                                lines.forEach { line ->
                                    val path = android.graphics.Path()
                                    if (line.isNotEmpty()) {
                                        path.moveTo(line[0].x, line[0].y)
                                        line.drop(1).forEach { pt ->
                                            path.lineTo(pt.x, pt.y)
                                        }
                                        canvas.drawPath(path, paint)
                                    }
                                }
                                val out = FileOutputStream(file)
                                bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                                out.flush()
                                out.close()
                                onSave(file)
                            } catch (e: Exception) {
                                e.printStackTrace()
                                onDismiss()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Attach Sign")
                    }
                }
            }
        }
    }
}
