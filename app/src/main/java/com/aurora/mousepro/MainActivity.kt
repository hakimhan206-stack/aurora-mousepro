package com.aurora.mousepro

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private const val TAG = "AuroraMapping"
private const val OVERLAY_PERMISSION_REQUEST = 1001

private val Context.dataStore by preferencesDataStore(
    name = "aurora_settings"
)

private object AuroraKeys {
    val GAME_NAME = stringPreferencesKey("game_name")
    val GAME_PACKAGE = stringPreferencesKey("game_package")
    val COORDINATES = booleanPreferencesKey("coordinates")
    val TOUCHES = booleanPreferencesKey("touches")
    val HYBRID = booleanPreferencesKey("hybrid")
    val INPUT_MODE = stringPreferencesKey("input_mode")
}

private val Background = Color(0xFF080D0B)
private val Panel = Color(0xFF142019)
private val Green = Color(0xFF42E98B)
private val Muted = Color(0xFF9AA99F)

data class InstalledApp(
    val name: String,
    val packageName: String
)

data class InputStatus(
    val mouseConnected: Boolean,
    val keyboardConnected: Boolean
)

private fun detectInputDevices(): InputStatus {
    val devices = mutableListOf<InputDevice>()

    for (deviceId in InputDevice.getDeviceIds()) {
        val device = InputDevice.getDevice(deviceId) ?: continue
        if (device.isVirtual || !device.isExternal) continue
        devices.add(device)
    }

    return InputStatus(
        mouseConnected = devices.any {
            (it.sources and InputDevice.SOURCE_MOUSE) ==
                InputDevice.SOURCE_MOUSE
        },
        keyboardConnected = devices.any {
            (it.sources and InputDevice.SOURCE_KEYBOARD) ==
                InputDevice.SOURCE_KEYBOARD
        }
    )
}

class MainActivity : ComponentActivity() {

    private val mappingEngine = MappingEngine()

    private fun openMappingOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            !Settings.canDrawOverlays(this)
        ) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivityForResult(
                intent,
                OVERLAY_PERMISSION_REQUEST
            )
            return
        }

        startOverlayService()
    }

    private fun startOverlayService() {
        try {
            startService(
                Intent(this, MappingOverlayService::class.java)
            )
            Log.d(TAG, "MAPPING OVERLAY STARTED")
        } catch (error: Exception) {
            Log.e(TAG, "FAILED TO START OVERLAY", error)
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == OVERLAY_PERMISSION_REQUEST) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                Settings.canDrawOverlays(this)
            ) {
                startOverlayService()
            } else {
                Log.w(TAG, "OVERLAY PERMISSION NOT GRANTED")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        setContent {
            AuroraApp(
                mappingEngine = mappingEngine,
                onOpenOverlay = { openMappingOverlay() }
            )
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                when (
                    val result = mappingEngine.onKeyDown(
                        event.keyCode,
                        event.repeatCount
                    )
                ) {
                    is MappingEvent.Press -> {
                        Log.d(
                            TAG,
                            "KEY DOWN: ${result.mapping.label} - ${result.mapping.action}"
                        )
                        return true
                    }

                    is MappingEvent.Release -> Unit

                    MappingEvent.Ignored -> {
                        if (event.repeatCount > 0) return true
                    }
                }
            }

            KeyEvent.ACTION_UP -> {
                when (
                    val result = mappingEngine.onKeyUp(event.keyCode)
                ) {
                    is MappingEvent.Release -> {
                        Log.d(
                            TAG,
                            "KEY UP: ${result.mapping.label} - ${result.mapping.action}"
                        )
                        return true
                    }

                    is MappingEvent.Press -> Unit
                    MappingEvent.Ignored -> Unit
                }
            }
        }

        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        mappingEngine.releaseAll().forEach {
            Log.d(TAG, "KEY RELEASE: ${it.mapping.label}")
        }
        super.onPause()
    }
}

@Composable
fun AuroraApp(
    mappingEngine: MappingEngine,
    onOpenOverlay: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val preferences by context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .collectAsState(initial = null)

    var page by remember { mutableStateOf("home") }

    val selectedApp = remember(
        preferences?.get(AuroraKeys.GAME_NAME),
        preferences?.get(AuroraKeys.GAME_PACKAGE)
    ) {
        val name = preferences?.get(AuroraKeys.GAME_NAME)
        val packageName = preferences?.get(AuroraKeys.GAME_PACKAGE)

        if (name != null && packageName != null) {
            InstalledApp(name, packageName)
        } else {
            null
        }
    }

    LaunchedEffect(selectedApp) {
        if (selectedApp == null) {
            mappingEngine.clear()
        } else {
            val profile = GameProfile(
                gameName = selectedApp.name,
                packageName = selectedApp.packageName,
                mappings = MappingEngine.createBasicMappings()
            )

            if (mappingEngine.saveProfile(profile)) {
                mappingEngine.loadProfile(selectedApp.packageName)
                Log.d(TAG, "PROFILE ACTIVE: ${selectedApp.name}")
            } else {
                Log.e(TAG, "PROFILE COULD NOT BE LOADED")
            }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Green,
            background = Background,
            surface = Panel
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(horizontal = 22.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        "AURORA",
                        color = Green,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "MOUSEPRO",
                        color = Color.White,
                        fontSize = 11.sp,
                        letterSpacing = 4.sp
                    )
                }

                Text(
                    "MENU",
                    color = Green,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (page) {
                    "home" -> HomeScreen(
                        selectedApp = selectedApp,
                        onAdd = { page = "add" },
                        onStart = {
                            selectedApp?.let { app ->
                                context.packageManager
                                    .getLaunchIntentForPackage(app.packageName)
                                    ?.let(context::startActivity)
                            }
                        },
                        onOpenOverlay = onOpenOverlay
                    )

                    "add" -> AddGameScreen(
                        onBack = { page = "home" },
                        onChoose = { app ->
                            scope.launch {
                                context.dataStore.edit {
                                    it[AuroraKeys.GAME_NAME] = app.name
                                    it[AuroraKeys.GAME_PACKAGE] = app.packageName
                                }
                            }
                            page = "home"
                        }
                    )

                    "account" -> AccountScreen()

                    "settings" -> SettingsScreen(
                        coordinates = preferences?.get(AuroraKeys.COORDINATES) ?: false,
                        touches = preferences?.get(AuroraKeys.TOUCHES) ?: false,
                        hybrid = preferences?.get(AuroraKeys.HYBRID) ?: false,
                        inputMode = preferences?.get(AuroraKeys.INPUT_MODE)
                            ?: "Kompatibilitas",
                        onCoordinatesChange = { value ->
                            scope.launch {
                                context.dataStore.edit {
                                    it[AuroraKeys.COORDINATES] = value
                                }
                            }
                        },
                        onTouchesChange = { value ->
                            scope.launch {
                                context.dataStore.edit {
                                    it[AuroraKeys.TOUCHES] = value
                                }
                            }
                        },
                        onHybridChange = { value ->
                            scope.launch {
                                context.dataStore.edit {
                                    it[AuroraKeys.HYBRID] = value
                                }
                            }
                        },
                        onInputModeChange = { value ->
                            scope.launch {
                                context.dataStore.edit {
                                    it[AuroraKeys.INPUT_MODE] = value
                                }
                            }
                        }
                    )
                }
            }

            if (page != "add") {
                HorizontalDivider(color = Panel)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 5.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    BottomItem("Mulai Game", page == "home") {
                        page = "home"
                    }
                    BottomItem("Akun Saya", page == "account") {
                        page = "account"
                    }
                    BottomItem("Pengaturan", page == "settings") {
                        page = "settings"
                    }
                }
            }
        }
    }
}

@Composable
fun AppIcon(
    packageName: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val drawable = remember(packageName) {
        runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull()
    }

    Box(
        modifier = modifier
            .size(52.dp)
            .background(Color(0xFF263B30), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (drawable != null) {
            AndroidView(
                factory = { imageContext ->
                    ImageView(imageContext).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageDrawable(drawable)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp)
            )
        } else {
            Text("🎮", fontSize = 25.sp)
        }
    }
}

@Composable
fun HomeScreen(
    selectedApp: InstalledApp?,
    onAdd: () -> Unit,
    onStart: () -> Unit,
    onOpenOverlay: () -> Unit
) {
    var inputStatus by remember {
        mutableStateOf(detectInputDevices())
    }

    val context = LocalContext.current

    DisposableEffect(context) {
        val listener =
            object : android.hardware.input.InputManager.InputDeviceListener {

                override fun onInputDeviceAdded(deviceId: Int) {
                    inputStatus = detectInputDevices()
                }

                override fun onInputDeviceRemoved(deviceId: Int) {
                    inputStatus = detectInputDevices()
                }

                override fun onInputDeviceChanged(deviceId: Int) {
                    inputStatus = detectInputDevices()
                }
            }

        val inputManager = context.getSystemService(
            Context.INPUT_SERVICE
        ) as android.hardware.input.InputManager

        inputManager.registerInputDeviceListener(
            listener,
            android.os.Handler(context.mainLooper)
        )

        onDispose {
            inputManager.unregisterInputDeviceListener(listener)
        }
    }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PanelCard(
            modifier = Modifier
                .weight(1.3f)
                .fillMaxHeight()
        ) {
            Text(
                "DAFTAR GAME",
                color = Green,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )

            Spacer(Modifier.height(14.dp))

            if (selectedApp != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(selectedApp.packageName)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            selectedApp.name,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            selectedApp.packageName,
                            color = Muted,
                            fontSize = 10.sp
                        )
                    }
                }
            } else {
                Text("Belum ada game dipilih", color = Muted)
            }

            Spacer(Modifier.weight(1f))

            Button(
                onClick = onAdd,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Green)
            ) {
                Text("Tambah Game", color = Background)
            }

            OutlinedButton(
                onClick = onStart,
                enabled = selectedApp != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Mulai Game")
            }

            OutlinedButton(
                onClick = onOpenOverlay,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("MAPPING EDITOR", color = Green)
            }
        }

        PanelCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            Text(
                "STATUS PERANGKAT",
                color = Green,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )

            Spacer(Modifier.height(18.dp))

            Text("Mouse", color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(
                if (inputStatus.mouseConnected) "Terhubung" else "Belum terdeteksi",
                color = if (inputStatus.mouseConnected) Green else Muted
            )

            Spacer(Modifier.height(14.dp))

            Text("Keyboard", color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(
                if (inputStatus.keyboardConnected) "Terhubung" else "Belum terdeteksi",
                color = if (inputStatus.keyboardConnected) Green else Muted
            )
        }
    }
}

@Composable
fun AddGameScreen(
    onBack: () -> Unit,
    onChoose: (InstalledApp) -> Unit
) {
    val context = LocalContext.current
    val packageManager = context.packageManager

    var search by remember { mutableStateOf("") }

    val installedApps = remember {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        packageManager.queryIntentActivities(intent, 0)
            .mapNotNull { info ->
                val app = info.activityInfo.applicationInfo

                if (app.packageName == context.packageName) {
                    null
                } else {
                    InstalledApp(
                        name = app.loadLabel(packageManager).toString(),
                        packageName = app.packageName
                    )
                }
            }
            .distinctBy { it.packageName }
            .sortedBy { it.name.lowercase() }
    }

    val filteredApps = installedApps.filter {
        it.name.contains(search, ignoreCase = true)
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            "‹ Kembali",
            color = Green,
            modifier = Modifier.clickable { onBack() }
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Tambah Game",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Cari aplikasi...") },
            singleLine = true
        )

        Text(
            "Aplikasi ditemukan: ${filteredApps.size}",
            color = Green,
            fontSize = 12.sp
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(filteredApps) { app ->
                PanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(app.packageName)
                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                app.name,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                app.packageName,
                                color = Muted,
                                fontSize = 10.sp
                            )
                        }

                        TextButton(onClick = { onChoose(app) }) {
                            Text("Tambah", color = Green)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountScreen() {
    Column {
        Text(
            "Akun Saya",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(15.dp))

        PanelCard {
            Text("AURORA FREE", color = Green, fontWeight = FontWeight.Bold)
            Text("Status: Gratis", color = Color.White)

            Spacer(Modifier.height(12.dp))

            Text("Informasi Perangkat", color = Green)
            Text("Model: ${Build.MODEL}", color = Muted)
            Text("Android: ${Build.VERSION.RELEASE}", color = Muted)
            Text(
                "ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "-"}",
                color = Muted
            )
        }
    }
}

@Composable
fun SettingsScreen(
    coordinates: Boolean,
    touches: Boolean,
    hybrid: Boolean,
    inputMode: String,
    onCoordinatesChange: (Boolean) -> Unit,
    onTouchesChange: (Boolean) -> Unit,
    onHybridChange: (Boolean) -> Unit,
    onInputModeChange: (String) -> Unit
) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text(
                "Pengaturan",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            PanelCard {
                Text("Aktivasi", color = Green, fontWeight = FontWeight.Bold)
                Text("Shizuku", color = Color.White)
                Text("Wireless Debugging", color = Color.White)
                Text("Status aktivasi belum terhubung.", color = Muted)
            }

            PanelCard {
                Text("Pengaturan Tambahan", color = Green)

                SettingRow(
                    "Tampilkan Koordinat Sentuhan",
                    coordinates,
                    onCoordinatesChange
                )

                SettingRow(
                    "Tampilkan Sentuhan",
                    touches,
                    onTouchesChange
                )
            }

            PanelCard {
                Text("Pengaturan Input", color = Green)

                listOf("Kompatibilitas", "Virtual").forEach { mode ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = inputMode == mode,
                            onClick = { onInputModeChange(mode) }
                        )
                        Text(mode, color = Color.White)
                    }
                }

                SettingRow("Input Hybrid", hybrid, onHybridChange)
            }

            PanelCard {
                Text("Bahasa", color = Color.White)
                Text("Indonesia", color = Muted)
                Spacer(Modifier.height(8.dp))
                Text("Dukung Kami", color = Color.White)
            }
        }
    }
}

@Composable
fun PanelCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            content = content
        )
    }
}

@Composable
fun SettingRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = Color.White,
            modifier = Modifier.weight(1f),
            fontSize = 12.sp
        )

        Switch(
            checked = checked,
            onCheckedChange = onChange
        )
    }
}

@Composable
fun BottomItem(
    title: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Text(
        title,
        color = if (active) Green else Muted,
        fontSize = 12.sp,
        modifier = Modifier
            .clickable { onClick() }
            .padding(8.dp)
    )
}
