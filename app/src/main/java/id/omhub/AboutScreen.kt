package id.omphub

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

object AppNav {
    val about = mutableStateOf(false)
}

private object AboutInfo {
    const val DEV_NAME = "Achmad Muhajir"
    const val DEV_HANDLE = "@Dayyrenn"
    const val REPO_URL = "https://github.com/Dayyrenn/OmpHub"
    const val DESCRIPTION =
        "Aplikasi untuk menjalankan server open.mp, SA-MP, dan LAC (Los Angeles Crime Online) beserta MariaDB " +
            "langsung dari HP Android tanpa root. Kelola server, console, file, database, dan performa dalam satu aplikasi."

    val contributors = listOf(
        "4trays (DonJuan)" to "Penambahan fitur dan perbaikan bug"
    )

    val credits = listOf(
        "PRoot, talloc, libandroid-shmem" to listOf("https://github.com/termux/termux-packages"),
        "QEMU user-mode" to listOf("https://packages.ubuntu.com"),
        "MariaDB dan Alpine rootfs" to listOf("https://pkgs.alpinelinux.org"),
        "Debian rootfs" to listOf("https://sources.debian.org"),
        "phpMyAdmin" to listOf("https://www.phpmyadmin.net"),
        "open.mp dan SA-MP" to listOf("https://github.com/openmultiplayer/open.mp", "https://sa-mp.com"),
        "Los Angeles Crime Online (LAC)" to listOf("https://lacrimesonline.com"),
        "Jetpack Compose dan AndroidX" to listOf("https://developer.android.com/jetpack/compose")
    )
}

@Composable
fun AboutEntryCard() {
    Card(Modifier.fillMaxWidth().clickable { AppNav.about.value = true }) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            AppLogo(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("About OmpHub", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Versi ${BuildConfig.VERSION_NAME} • Developers and Contributors",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun TwoLine(primary: String, secondary: String) {
    Column {
        Text(primary, style = MaterialTheme.typography.bodyMedium)
        Text(secondary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CreditLine(name: String, urls: List<String>, onOpen: (String) -> Unit) {
    Column {
        Text(name, style = MaterialTheme.typography.bodyMedium)
        urls.forEach { u ->
            Text(
                u,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { onOpen(u) }
            )
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val uri = LocalUriHandler.current
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { NotifCenter.load(); NotifCenter.checkUpdate() }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Kembali") }
            Text("About", style = MaterialTheme.typography.headlineSmall)
        }

        Card(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppLogo(Modifier.size(84.dp).clip(RoundedCornerShape(20.dp)))
                Text("OmpHub", style = MaterialTheme.typography.headlineSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Versi ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val latest = NotifCenter.latest.value
                    if (latest != null) {
                        val available = NotifCenter.isNewer(latest, BuildConfig.VERSION_NAME)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (available) "(update available)" else "(up to date)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (available) Color(0xFFF4B544) else Color(0xFF35D49A)
                        )
                    }
                }
                Text(
                    AboutInfo.DESCRIPTION,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Android ${Build.VERSION.RELEASE} • ${Build.SUPPORTED_ABIS.firstOrNull() ?: "-"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionCard("Developer") {
            TwoLine(AboutInfo.DEV_NAME, "GitHub ${AboutInfo.DEV_HANDLE}")
            Button(onClick = { uri.openUri(AboutInfo.REPO_URL) }) { Text("Open GitHub") }
        }

        SectionCard("Contributor") {
            AboutInfo.contributors.forEach { (n, d) -> TwoLine(n, d) }
        }

        SectionCard("Components and Credit") {
            AboutInfo.credits.forEach { (n, urls) -> CreditLine(n, urls) { uri.openUri(it) } }
            Text(
                "Setiap komponen memiliki lisensinya masing-masing (THIRD_PARTY_NOTICES.md).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            "Proyek ini tidak berafiliasi dengan open.mp, Rockstar Games, atau Take-Two Interactive.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
        )
    }
}
