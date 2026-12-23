package com.aurora.mousepro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Background = Color(0xFF080D0B)
private val Panel = Color(0xFF142019)
private val Green = Color(0xFF42E98B)
private val Muted = Color(0xFF9AA99F)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AuroraApp()
        }
    }
}

@Composable
fun AuroraApp() {
    var page by remember { mutableStateOf("home") }
    var selectedApp by remember { mutableStateOf("Belum ada game") }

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
                .padding(18.dp)
        ) {
            Text(
                "AURORA",
                color = Green,
                fontSize = 27.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                "MOUSEPRO",
                color = Color.White,
                fontSize = 13.sp,
                letterSpacing = 4.sp
            )

            Spacer(Modifier.height(25.dp))

            when (page) {
                "home" -> HomeScreen(
                    selectedApp,
                    { page = "add" },
                    { page = "keymap" }
                )

                "add" -> AddGameScreen(
                    { page = "home" },
                    { selectedApp = it; page = "home" }
                )

                "account" -> AccountScreen()

                "settings" -> SettingsScreen()

                "keymap" -> KeymapScreen {
                    page = "home"
                }
            }

            Spacer(Modifier.weight(1f))

            if (page != "add" && page != "keymap") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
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
fun HomeScreen(
    selected: String,
    add: () -> Unit,
    start: () -> Unit
) {
    Text("Mulai Game", color = Color.White, fontSize = 22.sp,
        fontWeight = FontWeight.Bold)

    Spacer(Modifier.height(18.dp))

    PanelCard {
        Text("DAFTAR GAME", color = Green, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(selected, color = Color.White)

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = add,
            colors = ButtonDefaults.buttonColors(
                containerColor = Green
            )
        ) {
            Text("Tambah Game", color = Background)
        }

        OutlinedButton(onClick = start) {
            Text("Mulai Game")
        }
    }

    Spacer(Modifier.height(18.dp))

    Text("Status Perangkat", color = Green)
    Text("Mouse: Belum terdeteksi", color = Muted)
    Text("Keyboard: Belum terdeteksi", color = Muted)
}

@Composable
fun AddGameScreen(
    back: () -> Unit,
    choose: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }

    Text("‹ Kembali", color = Green,
        modifier = Modifier.clickable { back() })

    Spacer(Modifier.height(12.dp))

    Text("Tambah Game", color = Color.White, fontSize = 22.sp)

    OutlinedTextField(
        value = search,
        onValueChange = { search = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Cari aplikasi...") },
        singleLine = true
    )

    Spacer(Modifier.height(12.dp))

    Text(
        "Pemilih aplikasi terpasang akan diintegrasikan pada tahap berikutnya.",
        color = Muted,
        fontSize = 12.sp
    )

    listOf("Aplikasi 1", "Aplikasi 2", "Aplikasi 3")
        .filter { it.contains(search, ignoreCase = true) }
        .forEach {
            PanelCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(it, Modifier.weight(1f), color = Color.White)
                    TextButton(onClick = { choose(it) }) {
                        Text("Tambah", color = Green)
                    }
                }
            }
        }
}

@Composable
fun AccountScreen() {
    Text("Akun Saya", color = Color.White, fontSize = 22.sp)

    Spacer(Modifier.height(15.dp))

    PanelCard {
        Text("AURORA FREE", color = Green, fontWeight = FontWeight.Bold)
        Text("Status: Gratis", color = Color.White)

        Spacer(Modifier.height(15.dp))

        Text("Informasi Perangkat", color = Green)
        Text("Model perangkat", color = Muted)
        Text("Versi Android", color = Muted)
        Text("ABI", color = Muted)
    }
}

@Composable
fun SettingsScreen() {
    var coordinates by remember { mutableStateOf(false) }
    var touches by remember { mutableStateOf(false) }
    var hybrid by remember { mutableStateOf(false) }
    var inputMode by remember { mutableStateOf("Kompatibilitas") }

    Text("Pengaturan", color = Color.White, fontSize = 22.sp)

    Spacer(Modifier.height(12.dp))

    PanelCard {
        Text("Aktivasi", color = Green, fontWeight = FontWeight.Bold)
        Text("Shizuku", color = Color.White)
        Text("Wireless Debugging", color = Color.White)
    }

    PanelCard {
        Text("Pengaturan Tambahan", color = Green)
        SettingRow("Tampilkan Koordinat Sentuhan", coordinates) {
            coordinates = it
        }
        SettingRow("Tampilkan Sentuhan", touches) {
            touches = it
        }
    }

    PanelCard {
        Text("Pengaturan Input", color = Green)

        listOf("Kompatibilitas", "Virtual").forEach {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = inputMode == it,
                    onClick = { inputMode = it }
                )
                Text(it, color = Color.White)
            }
        }

        SettingRow("Input Hybrid", hybrid) {
            hybrid = it
        }
    }

    PanelCard {
        Text("Bahasa", color = Color.White)
        Text("Dukung Kami", color = Color.White)
    }
}

@Composable
fun KeymapScreen(back: () -> Unit) {
    Text(
        "‹ Kembali",
        color = Green,
        modifier = Modifier.clickable { back() }
    )

    Spacer(Modifier.height(12.dp))

    Text("Edit Keymap", color = Color.White, fontSize = 22.sp)

    Spacer(Modifier.height(12.dp))

    listOf(
        "Joystick",
        "FPS Look",
        "Lihat Bebas",
        "Mengetik",
        "Sentuh",
        "Macro"
    ).forEach {
        PanelCard {
            Text(it, color = Color.White)
        }
    }
}

@Composable
fun PanelCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(
            containerColor = Panel
        )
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
        Text(title, color = Color.White,
            modifier = Modifier.weight(1f), fontSize = 12.sp)
        Switch(checked = checked, onCheckedChange = onChange)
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
        fontSize = 11.sp,
        modifier = Modifier.clickable { onClick() }.padding(8.dp)
    )
}
