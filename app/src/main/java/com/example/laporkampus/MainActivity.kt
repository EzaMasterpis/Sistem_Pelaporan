package com.example.laporkampus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

val Utama = Color(0xFF0F766E)
val Aksen = Color(0xFFFDE68A)
val Latar = Color(0xFFF6FAF9)

data class Laporan(
    val judul: String, val lokasi: String, val kategori: String,
    val deskripsi: String, val status: String = "Baru"
)

enum class Layar { BERANDA, FORM, TERKIRIM, LOGIN, ADMIN, DETAIL, STATUS, KONTAK, PANDUAN }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Utama, background = Latar, surface = Color.White,
                    secondaryContainer = Color(0xFFCCFBF1),
                    surfaceContainer = Color.White, surfaceContainerHigh = Color.White
                )
            ) { Aplikasi() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Aplikasi() {
    var layar by remember { mutableStateOf(Layar.BERANDA) }
    var dipilih by remember { mutableIntStateOf(0) }
    // Data contoh, nanti diganti data dari Firebase
    val data = remember {
        mutableStateListOf(
            Laporan("AC tidak dingin", "Gedung A, R.203", "Elektronik", "AC menyala tapi tidak dingin."),
            Laporan("Kursi patah", "Perpustakaan lt.2", "Furnitur", "Sandaran kursi lepas.", "Diproses")
        )
    }
    val kembali = {
        layar = if (layar == Layar.DETAIL) Layar.ADMIN else Layar.BERANDA
    }
    BackHandler(enabled = layar != Layar.BERANDA) { kembali() }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Lapor Kampus", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                if (layar != Layar.BERANDA) TextButton(onClick = kembali) {
                    Text("‹ Kembali", color = Aksen)
                }
            },
            actions = {
                if (layar !in listOf(Layar.LOGIN, Layar.ADMIN, Layar.DETAIL))
                    MenuProfil { layar = Layar.LOGIN }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Utama, titleContentColor = Color.White
            )
        )
    }) { pad ->
        key(layar) {
            Column(
                Modifier.padding(pad).fillMaxSize().imePadding()
                    .verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (layar) {
                    Layar.BERANDA -> {
                        Column(Modifier.fillMaxWidth()
                            .background(Utama, RoundedCornerShape(20.dp)).padding(20.dp)) {
                            Text("Halo, warga kampus 👋", color = Aksen)
                            Text("Ada fasilitas rusak? Laporkan, tanpa perlu akun.",
                                color = Color.White, style = MaterialTheme.typography.titleLarge)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            KartuMenu("🛠️", "Lapor kerusakan", Modifier.weight(1f)) { layar = Layar.FORM }
                            KartuMenu("📋", "Status laporan", Modifier.weight(1f)) { layar = Layar.STATUS }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            KartuMenu("💬", "Hubungi admin", Modifier.weight(1f)) { layar = Layar.KONTAK }
                            KartuMenu("📖", "Panduan", Modifier.weight(1f)) { layar = Layar.PANDUAN }
                        }
                    }
                    Layar.STATUS -> {
                        Text("Status laporan", style = MaterialTheme.typography.headlineSmall)
                        data.forEach { KartuLaporan(it) }
                    }
                    Layar.KONTAK -> {
                        Text("Hubungi admin", style = MaterialTheme.typography.headlineSmall)
                        Text("Bagian sarana dan prasarana, Senin–Jumat.")
                        // Tombol belum berfungsi, kontak diisi nanti
                        Tombol("Chat WhatsApp") {}
                        OutlinedButton(onClick = {}, Modifier.fillMaxWidth()) { Text("Kirim email") }
                    }
                    Layar.PANDUAN -> {
                        Text("Cara melapor", style = MaterialTheme.typography.headlineSmall)
                        Text("1. Pilih Lapor kerusakan.\n2. Tambahkan foto.\n" +
                                "3. Isi tempat dan rincian.\n4. Kirim, lalu pantau di Status laporan.")
                    }
                    Layar.FORM -> FormLaporan { data.add(0, it); layar = Layar.TERKIRIM }
                    Layar.TERKIRIM -> {
                        Text("Laporan terkirim", style = MaterialTheme.typography.headlineMedium)
                        Text("Admin akan memeriksa kerusakan yang kamu laporkan.")
                        Tombol("Ke beranda") { layar = Layar.BERANDA }
                    }
                    Layar.LOGIN -> {
                        var email by remember { mutableStateOf("") }
                        var sandi by remember { mutableStateOf("") }
                        Text("Masuk admin", style = MaterialTheme.typography.headlineSmall)
                        Isian("Email", email) { email = it }
                        OutlinedTextField(sandi, { sandi = it }, Modifier.fillMaxWidth(),
                            label = { Text("Kata sandi") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation())
                        // Belum ada pengecekan akun (menyusul dengan Firebase Auth)
                        Tombol("Masuk") { layar = Layar.ADMIN }
                    }
                    Layar.ADMIN -> {
                        val baru = data.count { it.status == "Baru" }
                        Surface(color = Aksen, shape = RoundedCornerShape(12.dp)) {
                            Text("🔔 $baru laporan baru", Modifier.fillMaxWidth().padding(16.dp),
                                fontWeight = FontWeight.Bold)
                        }
                        data.forEachIndexed { i, l ->
                            KartuLaporan(l) { dipilih = i; layar = Layar.DETAIL }
                        }
                    }
                    Layar.DETAIL -> {
                        val l = data[dipilih]
                        KotakFoto("Foto dari pelapor")
                        Text(l.judul, style = MaterialTheme.typography.headlineSmall)
                        Text("Lokasi: ${l.lokasi}\nKategori: ${l.kategori}\nStatus: ${l.status}")
                        Text(l.deskripsi)
                        Tombol("Tandai diproses") { data[dipilih] = l.copy(status = "Diproses") }
                        OutlinedButton(onClick = { data[dipilih] = l.copy(status = "Selesai") },
                            Modifier.fillMaxWidth()) { Text("Tandai selesai") }
                    }
                }
            }
        }
    }
}

@Composable
fun FormLaporan(onKirim: (Laporan) -> Unit) {
    var judul by remember { mutableStateOf("") }
    var lokasi by remember { mutableStateOf("") }
    var deskripsi by remember { mutableStateOf("") }
    var kategori by remember { mutableStateOf("Elektronik") }

    KotakFoto("📷 Tambah foto kerusakan")
    Isian("Judul kerusakan", judul) { judul = it }
    Isian("Tempat (gedung, lantai, ruang)", lokasi) { lokasi = it }
    Text("Kategori")
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Elektronik", "Furnitur", "Toilet/Air", "Bangunan", "Lainnya").forEach {
            FilterChip(selected = kategori == it, onClick = { kategori = it }, label = { Text(it) })
        }
    }
    OutlinedTextField(deskripsi, { deskripsi = it }, Modifier.fillMaxWidth(),
        label = { Text("Rincian kerusakan") }, minLines = 4)
    Tombol("Kirim laporan", judul.isNotBlank() && lokasi.isNotBlank()) {
        onKirim(Laporan(judul, lokasi, kategori, deskripsi))
    }
}

@Composable
fun Isian(label: String, nilai: String, ubah: (String) -> Unit) =
    OutlinedTextField(nilai, ubah, Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true)

@Composable
fun Tombol(teks: String, aktif: Boolean = true, klik: () -> Unit) =
    Button(onClick = klik, Modifier.fillMaxWidth().height(52.dp), enabled = aktif,
        shape = RoundedCornerShape(12.dp)) { Text(teks) }

@Composable
fun KotakFoto(teks: String) =
    Box(
        Modifier.fillMaxWidth().height(160.dp)
            .background(Color.White, RoundedCornerShape(12.dp))
            .border(2.dp, Utama.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) { Text(teks) }

@Composable
fun MenuProfil(onAdmin: () -> Unit) {
    var buka by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { buka = true }) {
            // Ikon profil digambar sendiri, tanpa library tambahan
            Canvas(Modifier.size(32.dp).background(Aksen, CircleShape)) {
                val w = size.width
                drawCircle(Utama, w * 0.17f, Offset(w / 2, w * 0.38f))
                drawArc(Utama, 180f, 180f, true,
                    Offset(w * 0.2f, w * 0.60f), Size(w * 0.6f, w * 0.46f))
            }
        }
        DropdownMenu(expanded = buka, onDismissRequest = { buka = false }) {
            DropdownMenuItem(text = { Text("Info aplikasi") },
                onClick = { buka = false; info = true })
            DropdownMenuItem(text = { Text("Masuk sebagai admin") },
                onClick = { buka = false; onAdmin() })
        }
    }
    if (info) AlertDialog(
        onDismissRequest = { info = false },
        title = { Text("Lapor Kampus") },
        text = { Text("Aplikasi pelaporan fasilitas kampus yang rusak. Project tugas akhir.") },
        confirmButton = { TextButton(onClick = { info = false }) { Text("Tutup") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KartuMenu(ikon: String, judul: String, modifier: Modifier, klik: () -> Unit) =
    Card(onClick = klik, modifier = modifier.height(130.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(ikon, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(8.dp))
            Text(judul, fontWeight = FontWeight.Bold)
        }
    }

@Composable
fun KartuLaporan(l: Laporan, klik: () -> Unit = {}) =
    Card(Modifier.fillMaxWidth().clickable(onClick = klik),
        colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(16.dp)) {
            Text(l.judul, fontWeight = FontWeight.Bold)
            Text(l.lokasi)
            Text(l.status, color = Utama, style = MaterialTheme.typography.labelLarge)
        }
    }