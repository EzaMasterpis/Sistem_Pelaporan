package com.example.laporkampus

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.io.ByteArrayOutputStream

val Utama = Color(0xFF0F766E)
val Aksen = Color(0xFFFDE68A)
val Latar = Color(0xFFF6FAF9)

// Ganti dengan kontak admin (nomor diawali 62, tanpa + atau spasi)
const val WA_ADMIN = "6281234567890"
const val EMAIL_ADMIN = "admin@example.com"

// Semua field punya nilai awal agar bisa dibaca otomatis dari Firestore
data class Laporan(
    val id: String = "", val kode: String = "", val judul: String = "",
    val lokasi: String = "", val kategori: String = "", val deskripsi: String = "",
    val status: String = "Baru", val catatan: String = "",
    val foto: String? = null, val pelaporUid: String = "", val waktu: Long = 0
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
    val ctx = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance() }
    // Sesi admin dipisah agar login anonim pelapor (dan riwayat laporannya) tidak hilang
    val appAdmin = remember {
        FirebaseApp.getApps(ctx).firstOrNull { it.name == "admin" }
            ?: FirebaseApp.initializeApp(ctx, FirebaseApp.getInstance().options, "admin")
    }
    val authAdmin = remember { FirebaseAuth.getInstance(appAdmin) }
    val dbAdmin = remember { FirebaseFirestore.getInstance(appAdmin) }
    var layar by remember { mutableStateOf(Layar.BERANDA) }
    var dipilih by remember { mutableIntStateOf(0) }
    var uid by remember { mutableStateOf<String?>(null) }
    var milik by remember { mutableStateOf(listOf<Laporan>()) }
    var semua by remember { mutableStateOf(listOf<Laporan>()) }
    var kodeBaru by remember { mutableStateOf("") }
    val admin = layar == Layar.ADMIN || layar == Layar.DETAIL

    // Login anonim otomatis: pelapor tidak melihat layar login apa pun
    LaunchedEffect(Unit) {
        val auth = FirebaseAuth.getInstance()
        auth.currentUser?.let { uid = it.uid } ?: auth.signInAnonymously()
            .addOnSuccessListener { uid = it.user?.uid }
            .addOnFailureListener {
                Toast.makeText(ctx, "Gagal terhubung ke Firebase", Toast.LENGTH_LONG).show()
            }
    }
    // Laporan milik perangkat ini
    DisposableEffect(uid) {
        val id = uid ?: return@DisposableEffect onDispose {}
        val r = db.collection("laporan").whereEqualTo("pelaporUid", id)
            .addSnapshotListener { s, _ ->
                s?.let { milik = it.documents.mapNotNull { d ->
                    d.toObject(Laporan::class.java)?.copy(id = d.id)
                }.sortedByDescending { l -> l.waktu } }
            }
        onDispose { r.remove() }
    }
    // Semua laporan, hanya dipantau saat di halaman admin
    DisposableEffect(admin) {
        if (!admin) return@DisposableEffect onDispose {}
        val r = dbAdmin.collection("laporan").orderBy("waktu", Query.Direction.DESCENDING)
            .addSnapshotListener { s, _ ->
                s?.let { semua = it.documents.mapNotNull { d ->
                    d.toObject(Laporan::class.java)?.copy(id = d.id)
                } }
            }
        onDispose { r.remove() }
    }

    // Keluar dari akun admin setiap kembali ke beranda
    LaunchedEffect(layar) {
        if (layar == Layar.BERANDA) {
            authAdmin.signOut()
            semua = emptyList()
        }
    }

    fun masuk(email: String, sandi: String, selesai: () -> Unit) {
        fun gagal(pesan: String) {
            authAdmin.signOut()
            selesai()
            Toast.makeText(ctx, pesan, Toast.LENGTH_LONG).show()
        }
        authAdmin.signInWithEmailAndPassword(email.trim(), sandi)
            .addOnSuccessListener { hasil ->
                dbAdmin.collection("admins").document(hasil.user!!.uid).get()
                    .addOnSuccessListener {
                        if (!it.exists()) gagal("Akun ini bukan admin")
                        else if (layar == Layar.LOGIN) { selesai(); layar = Layar.ADMIN }
                    }
                    .addOnFailureListener { gagal("Gagal memeriksa akun admin") }
            }
            .addOnFailureListener { gagal("Email atau kata sandi salah, atau koneksi bermasalah") }
    }

    fun kirim(judul: String, lokasi: String, kategori: String, desk: String, uri: Uri?) {
        val abjad = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val kode = "LPR-" + (1..4).map { abjad.random() }.joinToString("")
        val data = hashMapOf(
            "kode" to kode, "judul" to judul, "lokasi" to lokasi, "kategori" to kategori,
            "deskripsi" to desk, "status" to "Baru", "catatan" to "",
            "foto" to uri?.let { kompres(ctx, it) }, "pelaporUid" to uid,
            "waktu" to System.currentTimeMillis()
        )
        db.collection("laporan").add(data)
            .addOnSuccessListener { kodeBaru = kode; layar = Layar.TERKIRIM }
            .addOnFailureListener {
                Toast.makeText(ctx, "Gagal mengirim laporan", Toast.LENGTH_LONG).show()
            }
    }
    fun ubah(l: Laporan, status: String, catatan: String) {
        dbAdmin.collection("laporan").document(l.id)
            .update(mapOf("status" to status, "catatan" to catatan))
    }

    val kembali = { layar = if (layar == Layar.DETAIL) Layar.ADMIN else Layar.BERANDA }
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
                        if (milik.isEmpty()) Text("Belum ada laporan dari perangkat ini.")
                        milik.forEach { KartuLaporan(it) }
                    }
                    Layar.KONTAK -> {
                        val uri = LocalUriHandler.current
                        Text("Hubungi admin", style = MaterialTheme.typography.headlineSmall)
                        Text("Bagian sarana dan prasarana, Senin–Jumat.")
                        Tombol("Chat WhatsApp") {
                            runCatching { uri.openUri("https://wa.me/$WA_ADMIN") }
                        }
                        OutlinedButton(onClick = {
                            runCatching { uri.openUri("mailto:$EMAIL_ADMIN") }
                        }, Modifier.fillMaxWidth()) { Text("Kirim email") }
                    }
                    Layar.PANDUAN -> {
                        Text("Cara melapor", style = MaterialTheme.typography.headlineSmall)
                        Text("1. Pilih Lapor kerusakan.\n2. Tambahkan foto.\n" +
                                "3. Isi tempat dan rincian.\n4. Kirim, lalu pantau di Status laporan.")
                    }
                    Layar.FORM -> FormLaporan(uid != null, ::kirim)
                    Layar.TERKIRIM -> {
                        Text("Laporan terkirim", style = MaterialTheme.typography.headlineMedium)
                        Text("Kode laporanmu: $kodeBaru", fontWeight = FontWeight.Bold)
                        Text("Sebutkan kode ini jika menghubungi admin.")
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
                        var proses by remember { mutableStateOf(false) }
                        Tombol(if (proses) "Memeriksa…" else "Masuk",
                            !proses && email.isNotBlank() && sandi.isNotBlank()) {
                            proses = true
                            masuk(email, sandi) { proses = false }
                        }
                    }
                    Layar.ADMIN -> {
                        val baru = semua.count { it.status == "Baru" }
                        Surface(color = Aksen, shape = RoundedCornerShape(12.dp)) {
                            Text("🔔 $baru laporan baru", Modifier.fillMaxWidth().padding(16.dp),
                                fontWeight = FontWeight.Bold)
                        }
                        semua.forEachIndexed { i, l ->
                            KartuLaporan(l) { dipilih = i; layar = Layar.DETAIL }
                        }
                    }
                    Layar.DETAIL -> {
                        val l = semua.getOrNull(dipilih)
                        if (l == null) Text("Memuat…") else {
                            var catatan by remember(l.id) { mutableStateOf(l.catatan) }
                            KotakFoto("Tidak ada foto", remember(l.foto) { dariBase64(l.foto) })
                            Text("${l.kode} · ${l.judul}", style = MaterialTheme.typography.headlineSmall)
                            Text("Lokasi: ${l.lokasi}\nKategori: ${l.kategori}\nStatus: ${l.status}")
                            Text(l.deskripsi)
                            OutlinedTextField(catatan, { catatan = it }, Modifier.fillMaxWidth(),
                                label = { Text("Catatan untuk pelapor") }, minLines = 2)
                            Tombol("Tandai diproses") { ubah(l, "Diproses", catatan) }
                            OutlinedButton(onClick = { ubah(l, "Selesai", catatan) },
                                Modifier.fillMaxWidth()) { Text("Tandai selesai / sudah diperbaiki") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FormLaporan(siap: Boolean, onKirim: (String, String, String, String, Uri?) -> Unit) {
    val ctx = LocalContext.current
    var judul by remember { mutableStateOf("") }
    var lokasi by remember { mutableStateOf("") }
    var deskripsi by remember { mutableStateOf("") }
    var kategori by remember { mutableStateOf("Elektronik") }
    var foto by remember { mutableStateOf<Uri?>(null) }
    var proses by remember { mutableStateOf(false) }
    val pilih = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { foto = it }
    val pratinjau = remember(foto) { foto?.let { muatBitmap(ctx, it, 400)?.asImageBitmap() } }

    KotakFoto("📷 Tambah foto kerusakan", pratinjau) {
        pilih.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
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
    Tombol(if (proses) "Mengirim…" else "Kirim laporan",
        siap && !proses && judul.isNotBlank() && lokasi.isNotBlank()) {
        proses = true
        onKirim(judul, lokasi, kategori, deskripsi, foto)
    }
}

// Baca gambar dengan ukuran diperkecil agar hemat memori
fun muatBitmap(ctx: Context, uri: Uri, sisi: Int): Bitmap? = runCatching {
    val batas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, batas) }
    var n = 1
    while (batas.outWidth / n > sisi * 2 || batas.outHeight / n > sisi * 2) n *= 2
    ctx.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = n })
    }
}.getOrNull()

// Foto dikecilkan (maks 800 px, JPEG) lalu jadi teks agar muat di dokumen Firestore (maks 1 MB)
fun kompres(ctx: Context, uri: Uri): String? {
    val b = muatBitmap(ctx, uri, 800) ?: return null
    val maks = maxOf(b.width, b.height)
    val k = if (maks > 800) {
        val r = 800f / maks
        Bitmap.createScaledBitmap(b, (b.width * r).toInt(), (b.height * r).toInt(), true)
    } else b
    val out = ByteArrayOutputStream()
    k.compress(Bitmap.CompressFormat.JPEG, 60, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

fun dariBase64(s: String?): ImageBitmap? = s?.let {
    runCatching {
        val b = Base64.decode(it, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(b, 0, b.size).asImageBitmap()
    }.getOrNull()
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
fun KotakFoto(teks: String, gambar: ImageBitmap? = null, klik: () -> Unit = {}) {
    val bentuk = RoundedCornerShape(12.dp)
    Box(
        Modifier.fillMaxWidth().height(160.dp).clip(bentuk)
            .background(Color.White).border(2.dp, Utama.copy(alpha = 0.4f), bentuk)
            .clickable(onClick = klik),
        contentAlignment = Alignment.Center
    ) {
        if (gambar != null) Image(gambar, null, Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop)
        else Text(teks)
    }
}

@Composable
fun MenuProfil(onAdmin: () -> Unit) {
    var buka by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { buka = true }) {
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
            Text(l.kode, color = Utama, style = MaterialTheme.typography.labelLarge)
            Text(l.judul, fontWeight = FontWeight.Bold)
            Text(l.lokasi)
            Text(l.status, color = Utama, style = MaterialTheme.typography.labelLarge)
            if (l.catatan.isNotBlank()) Text("Admin: ${l.catatan}")
        }
    }