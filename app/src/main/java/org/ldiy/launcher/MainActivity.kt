package org.ldiy.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFFB794F6), background = Color(0xFF151321),
                surface = Color(0xFF211E33)
            )) { Surface(Modifier.fillMaxSize()) { Library() } }
        }
    }
}

private fun scan(dir: DocumentFile, out: MutableList<Rom>) {
    for (file in dir.listFiles()) {
        if (file.isDirectory) scan(file, out) else {
            val name = file.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase()
            Console.entries.firstOrNull { ext in it.ext }?.let { out.add(Rom(name, file.uri, it)) }
        }
    }
}

@Composable
fun Library() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ldiy", Context.MODE_PRIVATE) }
    var folder by remember { mutableStateOf(prefs.getString("folder", null)) }
    var roms by remember { mutableStateOf(emptyList<Rom>()) }
    var status by remember { mutableStateOf("Elige tu carpeta de ROMs") }
    var editing by remember { mutableStateOf<Console?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            prefs.edit().putString("folder", uri.toString()).apply()
            folder = uri.toString()
        }
    }
    LaunchedEffect(folder) {
        val path = folder ?: return@LaunchedEffect
        status = "Escaneando…"
        status = try {
            roms = withContext(Dispatchers.IO) {
                val found = mutableListOf<Rom>()
                DocumentFile.fromTreeUri(context, Uri.parse(path))?.let { scan(it, found) }
                found.sortedWith(compareBy({ it.console }, { it.name.lowercase() }))
            }
            "${roms.size} juegos. Toca el nombre de una consola para cambiar su emulador."
        } catch (e: Exception) {
            "No se pudo leer la carpeta. Vuelve a elegirla."
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        Text("Launcher DIY", style = MaterialTheme.typography.headlineMedium)
        Button(onClick = { picker.launch(null) }) { Text("Elegir carpeta") }
        Text(status)
        LazyColumn {
            Console.entries.forEach { console ->
                val games = roms.filter { it.console == console }
                if (games.isNotEmpty()) {
                    item {
                        TextButton(onClick = { editing = console }) { Text(console.label) }
                    }
                    items(games) { rom ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable {
                            launch(context, rom, prefs.getString(rom.console.name, "").orEmpty())
                                ?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                        }) { Text(rom.name, Modifier.padding(16.dp)) }
                    }
                }
            }
        }
    }
    editing?.let { console ->
        var value by remember(console) { mutableStateOf(prefs.getString(console.name, "").orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Emulador para ${console.label}") },
            text = { OutlinedTextField(value, { value = it }, label = { Text("Paquete (vacío = automático)") }) },
            confirmButton = {
                TextButton(onClick = {
                    prefs.edit().putString(console.name, value).apply()
                    editing = null
                }) { Text("Guardar") }
            }
        )
    }
}
