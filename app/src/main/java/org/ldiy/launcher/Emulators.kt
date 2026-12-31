package org.ldiy.launcher

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract

enum class Console(val label: String, val ext: Set<String>, val packages: List<String>) {
    GBA("GB / GBC / GBA", setOf("gb", "gbc", "gba"), listOf("com.retroarch.aarch64", "com.retroarch")),
    NDS("Nintendo DS / DSi", setOf("nds", "dsi"), listOf("me.magnum.melonds")),
    N3DS("Nintendo 3DS", setOf("3ds", "cci", "cxi", "cia"), listOf("org.azahar_emu.azahar", "io.github.lime3ds.android")),
    WII("Wii", setOf("wbfs", "rvz", "iso"), listOf("org.dolphinemu.dolphinemu")),
    WIIU("Wii U", setOf("wud", "wux", "wua", "rpx"), listOf("info.cemu.cemu")),
    SWITCH("Switch", setOf("nsp", "xci"), listOf("dev.eden.eden_emulator"))
}

data class Rom(val name: String, val uri: Uri, val console: Console)

/** Devuelve null si se ha lanzado, o el mensaje de error. */
fun launch(context: Context, rom: Rom, custom: String): String? {
    val candidates = if (custom.isBlank()) rom.console.packages else listOf(custom.trim())
    val pkg = candidates.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }
        ?: return "Emulador no instalado: ${candidates.joinToString()}"
    val intent = Intent(Intent.ACTION_VIEW)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    intent.clipData = ClipData.newRawUri("rom", rom.uri)
    when (rom.console) {
        Console.GBA -> {
            val id = DocumentsContract.getDocumentId(rom.uri)
            if (!id.startsWith("primary:")) return "RetroArch necesita la ROM en el almacenamiento interno"
            intent.component = ComponentName(pkg, "com.retroarch.browser.retroactivity.RetroActivityFuture")
            intent.putExtra("ROM", "/storage/emulated/0/" + id.removePrefix("primary:"))
            intent.putExtra("LIBRETRO", "/data/data/$pkg/cores/mgba_libretro_android.so")
            intent.putExtra("CONFIGFILE", "/storage/emulated/0/Android/data/$pkg/files/retroarch.cfg")
        }
        Console.NDS -> {
            intent.action = "me.magnum.melonds.LAUNCH_ROM"
            intent.component = ComponentName(pkg, "me.magnum.melonds.ui.emulator.EmulatorActivity")
            intent.putExtra("uri", rom.uri.toString())
        }
        Console.N3DS -> {
            intent.component = ComponentName(pkg, "org.citra.citra_emu.activities.EmulationActivity")
            intent.data = rom.uri
        }
        Console.WII -> {
            intent.component = ComponentName(pkg, "org.dolphinemu.dolphinemu.ui.main.MainActivity")
            intent.putExtra("AutoStartFile", rom.uri.toString())
        }
        else -> {
            intent.setPackage(pkg)
            intent.setDataAndType(rom.uri, "application/octet-stream")
        }
    }
    return try {
        context.startActivity(intent); null
    } catch (e: Exception) {
        "No se pudo abrir: ${e.message}"
    }
}
