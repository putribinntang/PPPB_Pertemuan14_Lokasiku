package com.example.lokasiku
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import android.location.Address
import android.location.Geocoder
import android.os.Build
import java.io.IOException
import java.util.Locale

@SuppressLint("MissingPermission")
@Composable
fun LocationScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
// 1. Client FusedLocationProvider (dibuat sekali dengan remember)
    val fusedLocationClient = remember {
        LocationServices.getFusedLocationProviderClient(context)
    }
// 2. State yang ditampilkan di UI
    var message by remember { mutableStateOf("Tekan tombol di bawah") }
    var currentLocation by remember { mutableStateOf<Location?>(null) }
// State Codelab 2 dan 3 ditambahkan di sini
    var address by remember { mutableStateOf("-") }
// 3. Launcher runtime permission, diminta sekali saat layar tampil
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        message = if (result.values.any { it }) "Izin lokasi diberikan"
        else "Izin lokasi ditolak"
    }
    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }
    // 4. Cek permission (COARSE selalu ikut diberikan)
    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    // 5. Menyimpan lokasi ke state, UI otomatis diperbarui
    fun showLocation(location: Location, msg: String) {
        currentLocation = location
        message = msg
    }
    // 6. Cadangan jika lastLocation bernilai null
    fun getCurrentLocation() {

        6
        fusedLocationClient.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            CancellationTokenSource().token
        ).addOnSuccessListener { location ->
            if (location != null) {
                showLocation(location, "Lokasi terkini berhasil diambil")
            } else {
                message = "Lokasi tidak tersedia"
            }
        }
    }
    // 7. Mengambil lokasi terakhir
    fun getLastLocation() {
        if (!hasPermission()) {
            message = "Izin lokasi belum diberikan"
            return
        }
        message = "Mengambil lokasi..."
        fusedLocationClient.lastLocation
            .addOnSuccessListener { location ->
                if (location != null) {
                    showLocation(location, "Lokasi terakhir berhasil diambil")
                } else {
                    getCurrentLocation() // cache kosong, minta lokasi baru
                }
            }
            .addOnFailureListener { e -> message = "Gagal: ${e.message}" }
    }
// Fungsi Codelab 2 dan 3 ditambahkan di sini
// Menampilkan hasil Geocoder (dijalankan di main thread)
fun showAddress(result: Address?) {
    address = result?.getAddressLine(0) ?: "-"
    message = if (result != null) "Alamat ditemukan"
    else "Alamat tidak ditemukan"
}
    // Mengubah koordinat menjadi alamat dengan Geocoder
    fun getAddress() {
        val location = currentLocation
        if (location == null) {
            message = "Ambil lokasi terlebih dahulu"
            return
        }
        if (!Geocoder.isPresent()) {
            message = "Geocoder tidak tersedia"
            return
        }
        message = "Mencari alamat..."
        val geocoder = Geocoder(context, Locale.forLanguageTag("id-ID"))
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val lat = location.latitude
        val lng = location.longitude
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
// Android 13+ : API asynchronous dengan listener
            val listener = object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    val first = addresses.firstOrNull()
                    mainExecutor.execute { showAddress(first) }

                }
                override fun onError(errorMessage: String?) {
                    mainExecutor.execute { showAddress(null) }
                }
            }
            geocoder.getFromLocation(lat, lng, 1, listener)
        } else {
// Android 12 ke bawah : API synchronous di Thread terpisah
            Thread {
                val result = try {
                    @Suppress("DEPRECATION")

                    geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()

                } catch (e: IOException) {
                    null
                }
                mainExecutor.execute { showAddress(result) }
            }.start()
        }
    }
// 8. Tampilan
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = "Lokasiku", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(text = message, fontSize = 14.sp, color = Color.Gray)
        val loc = currentLocation
        InfoCard(
            title = "Koordinat",
            content = "Latitude : ${loc?.latitude ?: "-"}\n" +
                    "Longitude : ${loc?.longitude ?: "-"}\n" +
                    "Akurasi : ${loc?.accuracy?.let { "$it m" } ?: "-"}"
        )
        Button(
            onClick = { getLastLocation() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Ambil Lokasi Terakhir")
        }
// Komponen Codelab 3 ditambahkan di sini
// Komponen Codelab 2 dan 3 ditambahkan di sini

        InfoCard(title = "Alamat", content = address)
        OutlinedButton(
            onClick = { getAddress() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Tampilkan Alamat")
        }
    }
}
@Composable
fun InfoCard(title: String, content: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = content, fontSize = 16.sp)
        }
    }
}