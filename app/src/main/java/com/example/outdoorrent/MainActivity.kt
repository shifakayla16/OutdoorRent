package com.example.outdoorrent

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.EditText
import android.widget.TextView
import android.widget.Button
import android.widget.Toast
import android.util.Patterns
import androidx.appcompat.app.AppCompatActivity
import android.text.method.PasswordTransformationMethod
import android.text.method.HideReturnsTransformationMethod
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// IMPORT TAMBAHAN UNTUK KATALOG
import android.view.View
import android.graphics.Color
import android.content.res.ColorStateList
import android.text.Editable
import android.text.TextWatcher


class MainActivity : AppCompatActivity() {

    private val BASE_URL =
        "http://192.168.17.254/outdoorrent_api/"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // SPLASH SCREEN
        setContentView(R.layout.activity_main)

        Handler(Looper.getMainLooper()).postDelayed({
            showLogin()
        }, 2000)
    }

    // TAMBAHAN: DATA DETAIL ALAT
    private data class Produk(
        val nama: String,
        val kategori: String,
        val harga: Int,
        val kapasitas: String,
        val kondisi: String,
        val stok: Int,
        val gambar: Int,
        val deskripsi: String,
        val id: String = "",
        val gambarUrl: String = ""
    )

    private val daftarProduk = listOf(
        Produk(
            "Tenda Dome 4 Orang", "Tenda", 45000,
            "4 orang", "Baik", 8, R.drawable.tenda_dome,
            "Tenda camping berkapasitas empat orang yang cocok digunakan untuk kegiatan berkemah dan petualangan outdoor."
        ),
        Produk(
            "Carrier 60L", "Carrier", 35000,
            "60 liter", "Baik", 12, R.drawable.carrier_60l,
            "Tas carrier berkapasitas 60 liter untuk membawa perlengkapan pendakian dan kegiatan outdoor."
        ),
        Produk(
            "Sleeping Bag", "Sleeping Bag", 25000,
            "1 orang", "Baik", 7, R.drawable.sleeping_bag,
            "Kantong tidur yang nyaman untuk beristirahat selama kegiatan berkemah."
        ),
        Produk(
            "Matras Camping", "Lainnya", 15000,
            "1 orang", "Baik", 10, R.drawable.matras_camping,
            "Matras camping yang ringan dan praktis sebagai alas beristirahat di dalam tenda."
        ),
        Produk(
            "Kompor Portable", "Lainnya", 20000,
            "1 tungku", "Baik", 6, R.drawable.kompor_portable,
            "Kompor portable yang ringkas untuk kebutuhan memasak saat berkemah."
        ),
        Produk(
            "Lampu Camping", "Lainnya", 10000,
            "1 unit", "Baik", 8, R.drawable.lampu_camping,
            "Lampu camping LED portable untuk membantu penerangan selama kegiatan berkemah."
        ),
        Produk(
            "Kursi Lipat Camping", "Lainnya", 15000,
            "1 orang", "Baik", 10, R.drawable.kursi_camping,
            "Kursi lipat yang praktis untuk bersantai selama kegiatan berkemah dan rekreasi outdoor."
        )
    )

    // TAMBAHAN: MENGAMBIL PRODUK PELANGGAN DARI MYSQL
    // PENAMPUNG DATA PRODUK DARI MYSQL
    private val daftarProdukServer = mutableListOf<Produk>()
    private fun muatProdukPelanggan(
        selesai: (List<Produk>?, String) -> Unit
    ) {

        Thread {

            var connection: HttpURLConnection? = null

            try {

                val c = URL(
                    BASE_URL + "alat/tampil.php"
                ).openConnection() as HttpURLConnection

                connection = c

                c.requestMethod = "GET"
                c.connectTimeout = 10000
                c.readTimeout = 10000
                c.instanceFollowRedirects = false

                val kode = c.responseCode

                val hasil = (
                        if (kode in 200..299)
                            c.inputStream
                        else
                            c.errorStream
                        )?.bufferedReader()?.use {
                        it.readText()
                    } ?: "{}"

                val json = JSONObject(hasil)

                if (kode !in 200..299 ||
                    !json.optBoolean("status")
                ) {
                    throw Exception("Gagal mengambil produk")
                }

                val data = json.getJSONArray("data")

                val produkServer = mutableListOf<Produk>()

                for (i in 0 until data.length()) {

                    val item = data.getJSONObject(i)

                    val kategori = item.optString("nama_kategori")

                    val kapasitas = item.optInt("kapasitas")

                    val kapasitasTeks = when (kategori.lowercase()) {

                        "tenda" -> "$kapasitas orang"

                        "carrier" -> "$kapasitas liter"

                        "sleeping bag" -> "$kapasitas orang"

                        else -> kapasitas.toString()
                    }

                    produkServer.add(
                        Produk(
                            nama = item.optString("nama_alat"),
                            kategori = kategori,
                            harga = item.optInt("harga_perhari"),
                            kapasitas = kapasitasTeks,
                            kondisi = item.optString("kondisi"),
                            stok = item.optInt("stok"),
                            gambar = R.drawable.ic_lainnya,
                            deskripsi = item.optString("deskripsi"),
                            id = item.optString("id_alat"),
                            gambarUrl = item.optString("gambar_url")
                        )
                    )
                }

                runOnUiThread {

                    if (!isFinishing && !isDestroyed) {

                        daftarProdukServer.clear()
                        daftarProdukServer.addAll(produkServer)
                        selesai(produkServer, "")
                    }
                }

            } catch (e: Exception) {

                runOnUiThread {

                    if (!isFinishing && !isDestroyed) {

                        selesai(
                            null,
                            "Gagal memuat produk dari server"
                        )
                    }
                }

            } finally {

                connection?.disconnect()
            }

        }.start()
    }


    // TAMBAHAN: MENAMPILKAN FOTO PRODUK DARI SERVER
    private fun tampilkanFotoProduk(
        foto: android.widget.ImageView,
        produk: Produk
    ) {

        // GAMBAR SEMENTARA
        foto.setImageResource(produk.gambar)

        foto.contentDescription = produk.nama

        // VALIDASI LOKASI FOTO
        if (!produk.gambarUrl.matches(
                Regex("uploads/alat/[a-f0-9]{32}\\.(jpg|png)")
            )
        ) {
            return
        }

        Thread {

            var connection: HttpURLConnection? = null

            try {

                val c = URL(
                    BASE_URL + produk.gambarUrl
                ).openConnection() as HttpURLConnection

                connection = c

                c.connectTimeout = 10000
                c.readTimeout = 10000
                c.instanceFollowRedirects = false

                if (c.responseCode == 200) {

                    val bitmap = c.inputStream.use {

                        val options =
                            android.graphics.BitmapFactory.Options()

                        options.inSampleSize = 2

                        android.graphics.BitmapFactory
                            .decodeStream(it, null, options)
                    }

                    runOnUiThread {

                        if (!isFinishing &&
                            !isDestroyed &&
                            foto.isAttachedToWindow &&
                            bitmap != null
                        ) {

                            foto.setImageBitmap(bitmap)
                        }
                    }
                }

            } catch (e: Exception) {

                // Gambar sementara tetap ditampilkan
                // apabila foto server gagal dimuat.

            } finally {

                connection?.disconnect()
            }

        }.start()
    }


    // TAMBAHAN: CARD PRODUK BERANDA DARI MYSQL
    private fun buatCardProdukHome(produk: Produk): View {

        fun dp(nilai: Int): Int {
            return (nilai * resources.displayMetrics.density).toInt()
        }

        val card = android.widget.LinearLayout(this).apply {

            orientation = android.widget.LinearLayout.VERTICAL

            setBackgroundResource(R.drawable.bg_product)

            setPadding(dp(10), dp(10), dp(10), dp(10))
        }

        // FOTO PRODUK
        val gambar = android.widget.ImageView(this).apply {

            scaleType =
                android.widget.ImageView.ScaleType.FIT_CENTER
        }

        card.addView(
            gambar,
            android.widget.LinearLayout.LayoutParams(
                -1,
                dp(115)
            )
        )

        tampilkanFotoProduk(gambar, produk)

        // NAMA PRODUK
        val nama = TextView(this).apply {

            text = produk.nama

            textSize = 13f

            setTextColor(Color.parseColor("#222222"))

            setTypeface(
                null,
                android.graphics.Typeface.BOLD
            )

            setPadding(0, dp(8), 0, 0)
        }

        card.addView(nama)

        // KAPASITAS PRODUK
        val kapasitas = TextView(this).apply {

            text = "Kapasitas ${produk.kapasitas}"

            textSize = 11f

            setTextColor(Color.parseColor("#69756D"))
        }

        card.addView(kapasitas)

        // HARGA PRODUK
        val formatHarga =
            java.text.NumberFormat.getNumberInstance(
                java.util.Locale("id", "ID")
            )

        val harga = TextView(this).apply {

            text = "Rp${formatHarga.format(produk.harga)} / hari"

            textSize = 13f

            setTextColor(Color.parseColor("#245C36"))

            setTypeface(
                null,
                android.graphics.Typeface.BOLD
            )

            setPadding(0, dp(8), 0, 0)
        }

        card.addView(harga)

        // STATUS STOK
        val stok = TextView(this).apply {

            val perluPerbaikan =
                produk.kondisi.equals(
                    "Perlu Perbaikan",
                    ignoreCase = true
                )

            text = when {
                perluPerbaikan -> "Perlu Perbaikan"
                produk.stok > 0 -> "✓ Stok: ${produk.stok} unit"
                else -> "Stok Habis"
            }

            textSize = 11f

            setTextColor(
                Color.parseColor(
                    if (produk.stok > 0 && !perluPerbaikan)
                        "#388E3C"
                    else
                        "#B91C1C"
                )
            )

            setPadding(0, dp(5), 0, 0)
        }

        card.addView(stok)

        // NAVIGASI DETAIL ALAT
        card.setOnClickListener {

            showDetail(produk) {

                showHome()
            }
        }

        return card
    }


    // TAMBAHAN: MENYUSUN PRODUK BERANDA
    private fun isiBarisProdukHome(
        baris: android.widget.LinearLayout,
        daftar: List<Produk>
    ) {

        fun dp(nilai: Int): Int {
            return (nilai * resources.displayMetrics.density).toInt()
        }

        // MENGOSONGKAN CARD LAMA
        baris.removeAllViews()

        // MENYEMBUNYIKAN BARIS JIKA TIDAK ADA PRODUK
        baris.visibility =
            if (daftar.isEmpty())
                View.GONE
            else
                View.VISIBLE

        // MENAMPILKAN MAKSIMAL DUA PRODUK
        daftar.take(2).forEachIndexed { index, produk ->

            val card = buatCardProdukHome(produk)

            val params =
                android.widget.LinearLayout.LayoutParams(
                    0,
                    -1,
                    1f
                )

            if (index == 0) {

                params.marginEnd = dp(6)

            } else {

                params.marginStart = dp(6)
            }

            baris.addView(card, params)
        }

        // RUANG KOSONG JIKA HANYA ADA SATU PRODUK
        if (daftar.size == 1) {

            val ruang = android.widget.Space(this)

            val params =
                android.widget.LinearLayout.LayoutParams(
                    0,
                    -2,
                    1f
                )

            params.marginStart = dp(6)

            baris.addView(ruang, params)
        }
    }



    // HALAMAN BERANDA
    private fun showHome() {
        setContentView(R.layout.activity_home)

        // PENAMPUNG PRODUK BERANDA
        val rootHome = findViewById<View>(R.id.homeRoot)

        val barisProduk1 =
            findViewById<android.widget.LinearLayout>(
                R.id.barisProdukHome1
            )

        val barisProduk2 =
            findViewById<android.widget.LinearLayout>(
                R.id.barisProdukHome2
            )

        // TAMBAHAN: NAVIGASI PROFIL
        findViewById<View>(R.id.navProfil).setOnClickListener { showProfil() }

        // TAMBAHAN: NAVIGASI RIWAYAT
        findViewById<View>(R.id.navSewa).setOnClickListener { showRiwayat() }

        // TAMBAHAN: PENCARIAN BERANDA
        val pencarianBeranda = findViewById<EditText>(R.id.etSearch)
        pencarianBeranda.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        pencarianBeranda.setOnEditorActionListener { _, actionId, event ->
            val tekanEnter = event != null &&
                    event.keyCode == android.view.KeyEvent.KEYCODE_ENTER &&
                    event.action == android.view.KeyEvent.ACTION_DOWN

            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH || tekanEnter) {
                val kataKunci = pencarianBeranda.text.toString().trim()
                val keyboard = getSystemService(
                    android.content.Context.INPUT_METHOD_SERVICE
                ) as android.view.inputmethod.InputMethodManager
                keyboard.hideSoftInputFromWindow(pencarianBeranda.windowToken, 0)

                showKatalog()
                findViewById<EditText>(R.id.etSearchKatalog).setText(kataKunci)
                findViewById<View>(R.id.katalogRoot).requestFocus()
                true
            } else {
                false
            }
        }

        // TAMBAHAN: NAVIGASI MENUJU KATALOG
        findViewById<View>(R.id.navKatalog).setOnClickListener {
            showKatalog()
        }

        findViewById<View>(R.id.btnJelajahi).setOnClickListener {
            showKatalog()
        }

        findViewById<View>(R.id.tvLihatSemua).setOnClickListener {
            showKatalog()
        }

        // KATEGORI TENDA
        findViewById<View>(R.id.catTenda).setOnClickListener {
            showKatalog("Tenda")
        }

        // KATEGORI CARRIER
        findViewById<View>(R.id.catCarrier).setOnClickListener {
            showKatalog("Carrier")
        }

        // KATEGORI SLEEPING BAG
        findViewById<View>(R.id.catSleeping).setOnClickListener {
            showKatalog("Sleeping Bag")
        }

        // KATEGORI LAINNYA
        findViewById<View>(R.id.catLainnya).setOnClickListener {
            showKatalog("Lainnya")
        }


        // TAMBAHAN: PRODUK BERANDA DARI MYSQL

        barisProduk1.removeAllViews()
        barisProduk2.removeAllViews()

        barisProduk2.visibility = View.GONE

        val pesanProduk = TextView(this).apply {

            text = "Memuat produk..."

            textSize = 14f

            setTextColor(Color.parseColor("#69756D"))

            gravity = android.view.Gravity.CENTER

            setPadding(0, 30, 0, 30)
        }

        barisProduk1.addView(
            pesanProduk,
            android.widget.LinearLayout.LayoutParams(
                -1,
                -2
            )
        )

        muatProdukPelanggan { hasil, pesan ->

            if (findViewById<View>(R.id.homeRoot) === rootHome) {

                if (hasil != null && hasil.isNotEmpty()) {

                    val pilihanProduk = hasil.take(4)

                    isiBarisProdukHome(
                        barisProduk1,
                        pilihanProduk.take(2)
                    )

                    isiBarisProdukHome(
                        barisProduk2,
                        pilihanProduk.drop(2)
                    )

                } else {

                    pesanProduk.text =
                        if (hasil == null)
                            pesan
                        else
                            "Belum ada alat tersedia"
                }
            }
        }
    }

    // TAMBAHAN: HALAMAN KATALOG DARI MYSQL
    private fun showKatalog(kategoriAwal: String = "Semua") {

        setContentView(R.layout.activity_katalog)

        // TAMBAHAN: NAVIGASI PROFIL
        findViewById<View>(R.id.navProfil).setOnClickListener { showProfil() }

        // TAMBAHAN: NAVIGASI RIWAYAT
        findViewById<View>(R.id.navSewa).setOnClickListener { showRiwayat() }

        val etSearch =
            findViewById<EditText>(R.id.etSearchKatalog)

        val tvJumlah =
            findViewById<TextView>(R.id.tvJumlahProduk)

        val tvJudul =
            findViewById<TextView>(R.id.tvJudulKatalog)

        var kategoriAktif = kategoriAwal

        val root = findViewById<View>(R.id.katalogRoot)
        val produk = mutableListOf<Produk>()
        var dataDimuat = false
        var pesanError = ""

        // DAFTAR FILTER KATEGORI
        val filter = mapOf(
            "Semua" to R.id.filterSemua,
            "Tenda" to R.id.filterTenda,
            "Carrier" to R.id.filterCarrier,
            "Sleeping Bag" to R.id.filterSleeping,
            "Lainnya" to R.id.filterLainnya
        )

        val container =
            findViewById<android.widget.LinearLayout>(
                R.id.containerProduk
            )

        fun dp(nilai: Int): Int = (nilai * resources.displayMetrics.density).toInt()
        val formatHarga = java.text.NumberFormat.getNumberInstance(java.util.Locale("id", "ID"))

        // MEMBUAT CARD PRODUK DINAMIS
        fun buatKartuProduk(item: Produk): View {
            val kartu = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_product)
                clipToOutline = true
            }
            val gambar = android.widget.ImageView(this).apply {
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            }
            kartu.addView(gambar, android.widget.LinearLayout.LayoutParams(-1, dp(120)))
            tampilkanFotoProduk(gambar, item)

            val informasi = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
            }
            kartu.addView(informasi, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))

            fun teks(isi: String, ukuran: Float, warna: String, tebal: Boolean = false): TextView {
                return TextView(this).apply {
                    text = isi
                    textSize = ukuran
                    setTextColor(Color.parseColor(warna))
                    if (tebal) setTypeface(null, android.graphics.Typeface.BOLD)
                }
            }
            informasi.addView(teks(item.nama, 14f, "#24352A", true).apply {
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            informasi.addView(teks(item.kategori, 11f, "#69756D").apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            informasi.addView(teks("Rp${formatHarga.format(item.harga)}/hari", 13f, "#245C36", true).apply {
                setPadding(0, dp(5), 0, 0)
            })
            val tersedia = item.stok > 0 && !item.kondisi.equals("Perlu Perbaikan", ignoreCase = true)
            val status = when {
                item.kondisi.equals("Perlu Perbaikan", ignoreCase = true) -> "Perlu Perbaikan"
                item.stok > 0 -> "Stok: ${item.stok}"
                else -> "Stok Habis"
            }
            informasi.addView(teks(status, 11f, if (tersedia) "#245C36" else "#B91C1C").apply {
                setPadding(0, dp(4), 0, 0)
            })
            kartu.setOnClickListener {
                val pencarian = etSearch.text.toString()
                val kategoriSebelumnya = kategoriAktif
                showDetail(item) {
                    showKatalog(kategoriSebelumnya)
                    findViewById<EditText>(R.id.etSearchKatalog).setText(pencarian)
                }
            }
            return kartu
        }

        // FUNGSI FILTER DAN PENCARIAN
        fun tampilkanProduk() {

            val kataKunci =
                etSearch.text.toString().trim()

            val hasil = produk.filter { item ->

                val cocokKategori =
                    kategoriAktif == "Semua" ||
                            item.kategori.equals(kategoriAktif, ignoreCase = true)

                val cocokPencarian =
                    item.nama.contains(
                        kataKunci,
                        ignoreCase = true
                    )

                cocokKategori && cocokPencarian
            }

            container.removeAllViews()

            // PESAN LOADING, ERROR, DAN DATA KOSONG
            if (!dataDimuat || hasil.isEmpty()) {
                val pesanKosong = TextView(this)
                pesanKosong.text = when {
                    !dataDimuat -> "Memuat produk..."
                    pesanError.isNotEmpty() -> pesanError
                    else -> "Produk tidak ditemukan"
                }

                pesanKosong.textSize = 14f

                pesanKosong.setTextColor(
                    Color.parseColor("#69756D")
                )

                pesanKosong.gravity =
                    android.view.Gravity.CENTER

                pesanKosong.setPadding(
                    dp(16),
                    dp(40),
                    dp(16),
                    dp(40)
                )

                container.addView(
                    pesanKosong,
                    android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }

            // MENYUSUN PRODUK MENJADI DUA KOLOM
            hasil.chunked(2).forEach { kelompok ->

                val baris =
                    android.widget.LinearLayout(this)

                baris.orientation =
                    android.widget.LinearLayout.HORIZONTAL

                val paramsBaris =
                    android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                    )

                paramsBaris.bottomMargin = dp(16)

                baris.layoutParams = paramsBaris

                kelompok.forEachIndexed { index, item ->

                    val kartu =
                        buatKartuProduk(item)

                    val paramsKartu =
                        android.widget.LinearLayout.LayoutParams(
                            0,
                            dp(235),
                            1f
                        )

                    if (index == 0) {
                        paramsKartu.marginEnd = dp(6)
                    } else {
                        paramsKartu.marginStart = dp(6)
                    }

                    kartu.layoutParams = paramsKartu

                    baris.addView(kartu)
                }

                // RUANG KOSONG JIKA JUMLAH PRODUK GANJIL
                if (kelompok.size == 1) {

                    val ruang =
                        android.widget.Space(this)

                    val paramsRuang =
                        android.widget.LinearLayout.LayoutParams(
                            0,
                            dp(235),
                            1f
                        )

                    paramsRuang.marginStart = dp(6)

                    ruang.layoutParams = paramsRuang

                    baris.addView(ruang)
                }

                container.addView(baris)
            }

            // MEMPERBARUI JUMLAH PRODUK
            tvJumlah.text = if (!dataDimuat) "Memuat..." else "${hasil.size} produk"

            // MEMPERBARUI JUDUL KATEGORI
            tvJudul.text =
                if (kategoriAktif == "Semua") {
                    "Semua Alat"
                } else {
                    kategoriAktif
                }

            // MENGUBAH WARNA FILTER AKTIF
            filter.forEach { (nama, id) ->

                val tombol =
                    findViewById<TextView>(id)

                val aktif =
                    nama == kategoriAktif

                tombol.backgroundTintList =
                    ColorStateList.valueOf(
                        Color.parseColor(
                            if (aktif)
                                "#245C36"
                            else
                                "#F0F3EF"
                        )
                    )

                tombol.setTextColor(
                    Color.parseColor(
                        if (aktif)
                            "#FFFFFF"
                        else
                            "#69756D"
                    )
                )

                tombol.setTypeface(
                    null,
                    if (aktif)
                        android.graphics.Typeface.BOLD
                    else
                        android.graphics.Typeface.NORMAL
                )
            }
        }

        // KLIK FILTER KATEGORI
        filter.forEach { (nama, id) ->

            findViewById<TextView>(id).setOnClickListener {

                kategoriAktif = nama

                tampilkanProduk()
            }
        }

        // FUNGSI PENCARIAN OTOMATIS
        etSearch.addTextChangedListener(
            object : TextWatcher {

                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int
                ) {}

                override fun onTextChanged(
                    s: CharSequence?,
                    start: Int,
                    before: Int,
                    count: Int
                ) {
                    tampilkanProduk()
                }

                override fun afterTextChanged(
                    s: Editable?
                ) {}
            }
        )

        // NAVIGASI KEMBALI KE BERANDA
        findViewById<View>(R.id.navBeranda).setOnClickListener {
            showHome()
        }

        // MENAMPILKAN PRODUK SAAT KATALOG DIBUKA
        tampilkanProduk()

        // MENGAMBIL DATA PRODUK DARI MYSQL
        muatProdukPelanggan { hasil, pesan ->
            if (findViewById<View>(R.id.katalogRoot) === root) {
                dataDimuat = true
                produk.clear()
                if (hasil != null) {
                    produk.addAll(hasil)
                    pesanError = ""
                } else {
                    pesanError = pesan
                }
                tampilkanProduk()
            }
        }
    }

    // TAMBAHAN: HALAMAN DETAIL ALAT
    private fun showDetail(
        produk: Produk,
        kembali: () -> Unit
    ) {
        setContentView(R.layout.activity_detail)

        val gambar = findViewById<android.widget.ImageView>(
            R.id.imgDetailAlat
        )
        val status = findViewById<TextView>(R.id.tvStatusDetail)
        val btnSewa = findViewById<TextView>(R.id.btnSewaSekarang)

        tampilkanFotoProduk(gambar, produk)

        findViewById<TextView>(R.id.tvNamaDetail).text = produk.nama
        findViewById<TextView>(R.id.tvKategoriDetail).text =
            "Kategori: ${produk.kategori}"

        val formatHarga = java.text.NumberFormat.getNumberInstance(
            java.util.Locale("id", "ID")
        )

        findViewById<TextView>(R.id.tvHargaDetail).text =
            "Rp${formatHarga.format(produk.harga)}"
        findViewById<TextView>(R.id.tvKapasitasDetail).text =
            produk.kapasitas
        findViewById<TextView>(R.id.tvKondisiDetail).text =
            produk.kondisi
        findViewById<TextView>(R.id.tvStokDetail).text =
            "${produk.stok} unit"
        findViewById<TextView>(R.id.tvDeskripsiDetail).text =
            produk.deskripsi

        // STATUS KETERSEDIAAN
        if (produk.stok > 0) {
            status.text = "✓ Tersedia"
            btnSewa.isEnabled = true
            btnSewa.alpha = 1f
        } else {
            status.text = "Stok Habis"
            status.setTextColor(Color.parseColor("#B91C1C"))
            status.backgroundTintList = ColorStateList.valueOf(
                Color.parseColor("#FEE2E2")
            )
            btnSewa.text = "STOK HABIS"
            btnSewa.isEnabled = false
            btnSewa.alpha = 0.5f
        }

        // TOMBOL KEMBALI
        findViewById<View>(R.id.btnKembaliDetail).setOnClickListener {
            kembali()
        }

        // TOMBOL SEWA SEKARANG (SEMENTARA)
        btnSewa.setOnClickListener {
            Toast.makeText(
                this,
                "Alat dipilih: ${produk.nama}",
                Toast.LENGTH_SHORT
            ).show()

            // Form penyewaan akan ditambahkan pada tahap berikutnya.
            showPenyewaan(produk) { showDetail(produk, kembali) }
        }
    }

    // TAMBAHAN: HALAMAN FORM PENYEWAAN
    private fun showPenyewaan(produk: Produk, kembali: () -> Unit) {
        setContentView(R.layout.activity_penyewaan)

        val gambar = findViewById<android.widget.ImageView>(R.id.imgAlatSewa)
        tampilkanFotoProduk(gambar, produk)

        val locale = java.util.Locale("id", "ID")
        val formatHarga = java.text.NumberFormat.getIntegerInstance(locale)
        fun rupiah(nilai: Long): String = "Rp${formatHarga.format(nilai)}"

        findViewById<TextView>(R.id.tvNamaAlatSewa).text = produk.nama
        findViewById<TextView>(R.id.tvHargaAlatSewa).text =
            "${rupiah(produk.harga.toLong())} / hari"
        findViewById<TextView>(R.id.tvStokAlatSewa).text = "Stok: ${produk.stok} unit"
        findViewById<TextView>(R.id.tvRingkasanHarga).text = rupiah(produk.harga.toLong())

        val btnMulai = findViewById<TextView>(R.id.btnTanggalMulai)
        val btnSelesai = findViewById<TextView>(R.id.btnTanggalSelesai)
        val btnKurang = findViewById<TextView>(R.id.btnKurangJumlah)
        val btnTambah = findViewById<TextView>(R.id.btnTambahJumlah)
        val tvJumlah = findViewById<TextView>(R.id.tvJumlahAlatSewa)
        val tvDurasi = findViewById<TextView>(R.id.tvDurasiSewa)
        val tvRingkasanJumlah = findViewById<TextView>(R.id.tvRingkasanJumlah)
        val tvTotal = findViewById<TextView>(R.id.tvTotalBiaya)
        val btnAjukan = findViewById<TextView>(R.id.btnAjukanPenyewaan)

        var tanggalMulai: java.util.Calendar? = null
        var tanggalSelesai: java.util.Calendar? = null
        var jumlah = if (produk.stok > 0) 1 else 0
        val formatTanggal = java.text.SimpleDateFormat("dd MMMM yyyy", locale)

        // Menggunakan tanggal UTC untuk menghitung selisih hari kalender,
        // agar perubahan zona waktu atau jam tidak mengubah durasi sewa.
        fun hariKalender(tanggal: java.util.Calendar): Long {
            val utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            utc.clear()
            utc.set(tanggal.get(java.util.Calendar.YEAR),
                tanggal.get(java.util.Calendar.MONTH),
                tanggal.get(java.util.Calendar.DAY_OF_MONTH))
            return utc.timeInMillis / 86400000L
        }

        fun hariIni(): java.util.Calendar = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }

        fun durasiSewa(): Long {
            val mulai = tanggalMulai ?: return 0L
            val selesai = tanggalSelesai ?: return 0L
            return (hariKalender(selesai) - hariKalender(mulai)).coerceAtLeast(0L)
        }

        fun perbaruiRingkasan() {
            val durasi = durasiSewa()
            val total = produk.harga.toLong() * durasi * jumlah
            tvJumlah.text = jumlah.toString()
            tvDurasi.text = "$durasi hari"
            tvRingkasanJumlah.text = "$jumlah unit"
            tvTotal.text = rupiah(total)
            btnKurang.isEnabled = jumlah > 1
            btnTambah.isEnabled = jumlah < produk.stok
            btnKurang.alpha = if (btnKurang.isEnabled) 1f else 0.5f
            btnTambah.alpha = if (btnTambah.isEnabled) 1f else 0.5f
            btnAjukan.isEnabled = produk.stok > 0
            btnAjukan.alpha = if (btnAjukan.isEnabled) 1f else 0.5f
        }

        fun pilihTanggal(minimum: java.util.Calendar,
                         awal: java.util.Calendar?,
                         hasil: (java.util.Calendar) -> Unit) {
            val pilihan = if (awal != null && hariKalender(awal) >= hariKalender(minimum)) awal else minimum
            val dialog = android.app.DatePickerDialog(
                this,
                { _, tahun, bulan, hari ->
                    val tanggal = hariIni().apply { set(tahun, bulan, hari) }
                    hasil(tanggal)
                },
                pilihan.get(java.util.Calendar.YEAR),
                pilihan.get(java.util.Calendar.MONTH),
                pilihan.get(java.util.Calendar.DAY_OF_MONTH)
            )
            dialog.datePicker.minDate = minimum.timeInMillis
            dialog.show()
        }

        btnMulai.setOnClickListener {
            pilihTanggal(hariIni(), tanggalMulai) { tanggal ->
                tanggalMulai = tanggal
                btnMulai.text = formatTanggal.format(tanggal.time)
                val selesai = tanggalSelesai
                if (selesai != null && hariKalender(selesai) <= hariKalender(tanggal)) {
                    tanggalSelesai = null
                    btnSelesai.text = "Pilih tanggal pengembalian"
                }
                perbaruiRingkasan()
            }
        }

        btnSelesai.setOnClickListener {
            val mulai = tanggalMulai
            if (mulai == null) {
                Toast.makeText(this, "Pilih tanggal mulai terlebih dahulu", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val minimum = (mulai.clone() as java.util.Calendar).apply {
                add(java.util.Calendar.DAY_OF_MONTH, 1)
            }
            pilihTanggal(minimum, tanggalSelesai) { tanggal ->
                tanggalSelesai = tanggal
                btnSelesai.text = formatTanggal.format(tanggal.time)
                perbaruiRingkasan()
            }
        }

        btnKurang.setOnClickListener {
            if (jumlah > 1) jumlah--
            perbaruiRingkasan()
        }

        btnTambah.setOnClickListener {
            if (jumlah < produk.stok) jumlah++
            perbaruiRingkasan()
        }

        findViewById<View>(R.id.btnKembaliPenyewaan).setOnClickListener { kembali() }

        // Validasi pengajuan lokal; belum mengirim data ke server.
        btnAjukan.setOnClickListener {
            val mulai = tanggalMulai
            val selesai = tanggalSelesai
            val durasi = durasiSewa()
            when {
                mulai == null || selesai == null ->
                    Toast.makeText(this, "Lengkapi tanggal penyewaan", Toast.LENGTH_SHORT).show()
                hariKalender(mulai) < hariKalender(hariIni()) || durasi < 1L ->
                    Toast.makeText(this, "Tanggal penyewaan tidak valid", Toast.LENGTH_SHORT).show()
                jumlah < 1 || jumlah > produk.stok ->
                    Toast.makeText(this, "Jumlah alat melebihi stok atau tidak valid", Toast.LENGTH_SHORT).show()
                else -> {
                    val total = produk.harga.toLong() * durasi * jumlah
                    // Langsung ke pembayaran, tanpa dialog tambahan.
                    val form = findViewById<View>(R.id.penyewaanRoot)
                    showPembayaran(produk, formatTanggal.format(mulai.time),
                        formatTanggal.format(selesai.time), durasi, jumlah, total) {
                        (form.parent as? android.view.ViewGroup)?.removeView(form)
                        setContentView(form)
                    }

                    /* Dialog lama dipertahankan sebagai komentar.
                    android.app.AlertDialog.Builder(this)
                        .setTitle("Ringkasan Pengajuan")
                        .setMessage("${produk.nama}\n${formatTanggal.format(mulai.time)} - ${formatTanggal.format(selesai.time)}\nDurasi: $durasi hari\nJumlah: $jumlah unit\nTotal: ${rupiah(total)}\n\nData valid untuk pengujian. Pengajuan belum dikirim ke admin atau database.")
                        .setPositiveButton("OK", null)
                        // TAMBAHAN: LANJUT KE PEMBAYARAN
                        .setNegativeButton("BATAL", null)
                        .setPositiveButton("LANJUT KE PEMBAYARAN") { _, _ ->
                            val form = findViewById<View>(R.id.penyewaanRoot)
                            showPembayaran(
                                produk,
                                formatTanggal.format(mulai.time),
                                formatTanggal.format(selesai.time),
                                durasi,
                                jumlah,
                                total
                            ) {
                                // Pasang kembali form lama agar tanggal, jumlah,
                                // dan listener yang sudah dibuat tetap tersedia.
                                (form.parent as? android.view.ViewGroup)?.removeView(form)
                                setContentView(form)
                            }
                        }
                        .show()
                    */
                }
            }
        }

        perbaruiRingkasan()
    }


    // TAMBAHAN: KONVERSI TANGGAL UNTUK API
    private fun formatTanggalApi(tanggal: String): String {

        val formatAwal = java.text.SimpleDateFormat(
            "dd MMMM yyyy",
            java.util.Locale("id", "ID")
        )

        formatAwal.isLenient = false

        val formatAkhir = java.text.SimpleDateFormat(
            "yyyy-MM-dd",
            java.util.Locale.US
        )

        val hasil = formatAwal.parse(tanggal)
            ?: throw IllegalArgumentException("Tanggal tidak valid")

        return formatAkhir.format(hasil)
    }


    // TAMBAHAN: MENGIRIM PENGAJUAN PENYEWAAN KE MYSQL
    private fun kirimPenyewaan(
        data: JSONObject,
        selesai: (Boolean, String) -> Unit
    ) {

        val tokenAktif = data.optString("token")
        Thread {

            var connection: HttpURLConnection? = null

            try {

                val c = URL(
                    BASE_URL + "penyewaan/tambah.php"
                ).openConnection() as HttpURLConnection

                connection = c

                c.requestMethod = "POST"

                c.connectTimeout = 15000

                c.readTimeout = 15000

                c.instanceFollowRedirects = false

                c.doOutput = true

                c.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=UTF-8"
                )

                c.outputStream.use {

                    it.write(
                        data.toString().toByteArray(Charsets.UTF_8)
                    )
                }

                val kode = c.responseCode

                val hasil = (
                        if (kode in 200..299)
                            c.inputStream
                        else
                            c.errorStream
                        )?.bufferedReader()?.use {
                        it.readText()
                    } ?: "{}"

                val json = JSONObject(hasil)

                val sukses =
                    kode in 200..299 &&
                            json.optBoolean("status")

                val pesan = json.optString(
                    "message",
                    "Pengajuan penyewaan gagal"
                )

                runOnUiThread {

                    if (!isFinishing && !isDestroyed && sessionToken == tokenAktif) {

                        if (sesiBerakhir(tokenAktif, kode)) return@runOnUiThread
                        selesai(sukses, pesan)
                    }
                }

            } catch (e: Exception) {

                runOnUiThread {

                    if (!isFinishing && !isDestroyed && sessionToken == tokenAktif) {

                        selesai(
                            false,
                            "Hasil pengajuan belum dapat dipastikan. Jangan langsung mengirim ulang."
                        )
                    }
                }

            } finally {

                data.remove("token")

                connection?.disconnect()
            }

        }.start()
    }


    // TAMBAHAN: KONFIRMASI PASSWORD PENYEWAAN
    private fun konfirmasiPasswordPenyewaan(
        lanjut: (String) -> Unit
    ) {

        val inputPassword = EditText(this).apply {

            hint = "Masukkan kata sandi"

            inputType = 129

            setSingleLine(true)
        }

        val dialog = android.app.AlertDialog.Builder(this)

            .setTitle("Konfirmasi Penyewaan")

            .setMessage(
                "Masukkan kata sandi akun untuk mengirim pengajuan penyewaan."
            )

            .setView(inputPassword)

            .setNegativeButton("BATAL", null)

            .setPositiveButton("KONFIRMASI", null)

            .create()

        dialog.setOnShowListener {

            dialog.getButton(
                android.app.AlertDialog.BUTTON_POSITIVE
            ).setOnClickListener {

                val password =
                    inputPassword.text.toString()

                if (password.isEmpty()) {

                    inputPassword.error =
                        "Kata sandi wajib diisi"

                    return@setOnClickListener
                }

                inputPassword.text.clear()

                dialog.dismiss()

                lanjut(password)
            }
        }

        dialog.show()
    }


    // TAMBAHAN: MENYIAPKAN DATA JSON PENYEWAAN
    private fun buatDataPenyewaan(
        produk: Produk,
        tanggalMulai: String,
        tanggalSelesai: String,
        jumlah: Int,
        metode: String,
        token: String
    ): JSONObject {

        return JSONObject().apply {

            put("token", token)

            put("id_alat", produk.id)

            put(
                "tgl_mulai",
                formatTanggalApi(tanggalMulai)
            )

            put(
                "tgl_selesai",
                formatTanggalApi(tanggalSelesai)
            )

            put("jumlah", jumlah)

            put("metode_pembayaran", metode)
        }
    }



    // TAMBAHAN: HALAMAN PEMBAYARAN
    private fun showPembayaran(
        produk: Produk,
        tanggalMulai: String,
        tanggalSelesai: String,
        durasi: Long,
        jumlah: Int,
        total: Long,
        kembali: () -> Unit
    ) {
        setContentView(R.layout.activity_pembayaran)

        val formatHarga = java.text.NumberFormat.getIntegerInstance(
            java.util.Locale("id", "ID")
        )
        val totalRupiah = "Rp${formatHarga.format(total)}"

        val gambar = findViewById<android.widget.ImageView>(R.id.imgAlatBayar)
        tampilkanFotoProduk(gambar, produk)

        findViewById<TextView>(R.id.tvNamaAlatBayar).text = produk.nama
        findViewById<TextView>(R.id.tvJumlahAlatBayar).text = "$jumlah unit"
        findViewById<TextView>(R.id.tvDurasiBayar).text = "$durasi hari"
        findViewById<TextView>(R.id.tvTanggalBayar).text =
            "$tanggalMulai – $tanggalSelesai"
        findViewById<TextView>(R.id.tvTotalPembayaran).text = totalRupiah
        findViewById<TextView>(R.id.tvStatusPembayaran).text =
            "Menunggu Pembayaran"

        val cardCOD = findViewById<View>(R.id.cardCOD)
        val cardTempat = findViewById<View>(R.id.cardBayarTempat)
        val rbCOD = findViewById<android.widget.RadioButton>(R.id.rbCOD)
        val rbTempat = findViewById<android.widget.RadioButton>(R.id.rbBayarTempat)

        // Warna radio button sesuai tema OutdoorRent.
        val warnaRadio = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf()
            ),
            intArrayOf(
                Color.parseColor("#245C36"),
                Color.parseColor("#A8B5A8")
            )
        )
        rbCOD.buttonTintList = warnaRadio
        rbTempat.buttonTintList = warnaRadio

        var metode = "COD"

        fun perbaruiMetode() {
            val codAktif = metode == "COD"

            rbCOD.isChecked = codAktif
            rbTempat.isChecked = !codAktif

            cardCOD.setBackgroundResource(
                if (codAktif) R.drawable.bg_metode_aktif
                else R.drawable.bg_product
            )
            cardTempat.setBackgroundResource(
                if (codAktif) R.drawable.bg_product
                else R.drawable.bg_metode_aktif
            )
        }

        cardCOD.setOnClickListener {
            metode = "COD"
            perbaruiMetode()
        }

        cardTempat.setOnClickListener {
            metode = "Bayar di Tempat"
            perbaruiMetode()
        }

        findViewById<View>(R.id.btnKembaliPembayaran).setOnClickListener {
            kembali()
        }

        // KONFIRMASI PENGAJUAN PENYEWAAN
        val btnKonfirmasi =
            findViewById<View>(R.id.btnKonfirmasiPembayaran)

        var sedangMengirim = false

        btnKonfirmasi.setOnClickListener {

            // MENCEGAH PENGIRIMAN BERULANG
            if (sedangMengirim) {
                return@setOnClickListener
            }

            // VALIDASI ID PRODUK
            if (produk.id.isBlank()) {

                Toast.makeText(
                    this,
                    "Data alat belum terhubung ke server",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            // VALIDASI AKUN PELANGGAN
            if (sessionToken.isBlank() || emailProfil.isBlank() || roleAdminAktif) {

                Toast.makeText(
                    this,
                    "Silakan login sebagai pelanggan",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }


            // AUTENTIKASI SESSION TOKEN PELANGGAN
            run {

                try {

                    val data = buatDataPenyewaan(
                        produk,
                        tanggalMulai,
                        tanggalSelesai,
                        jumlah,
                        metode,
                        sessionToken
                    )

                    sedangMengirim = true

                    btnKonfirmasi.isEnabled = false

                    btnKonfirmasi.alpha = 0.5f

                    findViewById<View>(
                        R.id.btnKembaliPembayaran
                    ).isEnabled = false

                    cardCOD.isEnabled = false
                    cardTempat.isEnabled = false

                    // MENGIRIM DATA KE SERVER
                    kirimPenyewaan(data) { sukses, pesan ->

                        sedangMengirim = false

                        if (sukses) {

                            Toast.makeText(
                                this,
                                pesan,
                                Toast.LENGTH_LONG
                            ).show()

                            showRiwayat()

                        } else {

                            btnKonfirmasi.isEnabled =
                                !pesan.startsWith("Hasil pengajuan belum")

                            btnKonfirmasi.alpha =
                                if (btnKonfirmasi.isEnabled) 1f else 0.5f

                            findViewById<View>(
                                R.id.btnKembaliPembayaran
                            ).isEnabled = true

                            cardCOD.isEnabled = true
                            cardTempat.isEnabled = true

                            Toast.makeText(
                                this,
                                pesan,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }

                } catch (e: Exception) {

                    Toast.makeText(
                        this,
                        "Data penyewaan tidak valid",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            /* Dialog lama dipertahankan sebagai komentar.
            android.app.AlertDialog.Builder(this)
                .setTitle("Konfirmasi Metode Pembayaran")
                .setMessage(
                    "${produk.nama}\n" +
                            "$tanggalMulai – $tanggalSelesai\n" +
                            "Durasi: $durasi hari\n" +
                            "Jumlah: $jumlah unit\n" +
                            "Total: $totalRupiah\n" +
                            "Metode: $metode\n\n" +
                            "Status: Menunggu Pembayaran\n" +
                            "Ini hanya pengujian lokal. Pengajuan belum dikirim ke admin atau database."
                )
                .setPositiveButton("OK", null)
                .show()
            */
        }

        perbaruiMetode()
    }


    // TAMBAHAN: RIWAYAT PENYEWAAN LOKAL PER PELANGGAN
    private var idPelangganRiwayat = ""

    private fun simpanRiwayat(
        produk: Produk, mulai: String, selesai: String,
        durasi: Long, jumlah: Int, total: Long, metode: String
    ) {
        val prefs = getSharedPreferences("riwayat_uji", MODE_PRIVATE)
        val data = org.json.JSONArray(prefs.getString(idPelangganRiwayat, "[]") ?: "[]")
        val item = JSONObject()
        item.put("nama", produk.nama)
        item.put("mulai", mulai)
        item.put("selesai", selesai)
        item.put("durasi", durasi)
        item.put("jumlah", jumlah)
        item.put("total", total)
        item.put("metode", metode)
        item.put("status", "Menunggu")
        item.put("status_bayar", "Menunggu Pembayaran")
        data.put(item)
        prefs.edit().putString(idPelangganRiwayat, data.toString()).apply()
    }


    // TAMBAHAN: MENGAMBIL RIWAYAT DARI MYSQL
    private fun muatRiwayatPenyewaan(
        token: String,
        selesai: (org.json.JSONArray?, String) -> Unit
    ) {

        val data = JSONObject().apply {

            put("token", token)
        }

        Thread {

            var connection: HttpURLConnection? = null

            try {

                val c = URL(
                    BASE_URL + "penyewaan/riwayat.php"
                ).openConnection() as HttpURLConnection

                connection = c

                c.requestMethod = "POST"

                c.connectTimeout = 15000

                c.readTimeout = 15000

                c.instanceFollowRedirects = false

                c.doOutput = true

                c.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=UTF-8"
                )

                c.outputStream.use {

                    it.write(
                        data.toString().toByteArray(Charsets.UTF_8)
                    )
                }

                val kode = c.responseCode

                val hasil = (
                        if (kode in 200..299)
                            c.inputStream
                        else
                            c.errorStream
                        )?.bufferedReader()?.use {
                        it.readText()
                    } ?: "{}"

                val json = JSONObject(hasil)

                val sukses =
                    kode in 200..299 &&
                            json.optBoolean("status")

                val riwayat =
                    if (sukses)
                        json.getJSONArray("data")
                    else
                        null

                val pesan = json.optString(
                    "message",
                    "Gagal memuat riwayat"
                )

                runOnUiThread {

                    if (!isFinishing && !isDestroyed && sessionToken == token) {

                        if (sesiBerakhir(token, kode)) return@runOnUiThread
                        selesai(riwayat, pesan)
                    }
                }

            } catch (e: Exception) {

                runOnUiThread {

                    if (!isFinishing && !isDestroyed && sessionToken == token) {

                        selesai(
                            null,
                            "Gagal memuat riwayat dari server"
                        )
                    }
                }

            } finally {

                data.remove("token")

                connection?.disconnect()
            }

        }.start()
    }


    // KONFIRMASI KATA SANDI RIWAYAT
    private fun konfirmasiPasswordRiwayat(
        lanjut: (String) -> Unit,
        batal: () -> Unit
    ) {

        val input = android.widget.EditText(this).apply {

            hint = "Masukkan kata sandi"

            inputType =
                android.text.InputType.TYPE_CLASS_TEXT or
                        android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD

            setSingleLine(true)
        }

        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Konfirmasi Akun")
            .setMessage("Masukkan kata sandi untuk melihat riwayat penyewaan.")
            .setView(input)
            .setPositiveButton("Lanjutkan", null)
            .setNegativeButton("Batal") { _, _ ->
                input.text.clear()
                batal()
            }
            .setOnCancelListener {
                input.text.clear()
                batal()
            }
            .create()

        dialog.show()

        dialog.getButton(
            android.app.AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener {

            val password = input.text.toString()

            if (password.isBlank()) {

                input.error = "Kata sandi wajib diisi"

            } else {

                input.text.clear()

                dialog.dismiss()

                lanjut(password)
            }
        }
    }


    // TAMBAHAN: HALAMAN RIWAYAT PENYEWAAN
    private fun showRiwayat() {
        setContentView(R.layout.activity_riwayat)

        // TAMBAHAN: NAVIGASI PROFIL
        findViewById<View>(R.id.navProfil).setOnClickListener { showProfil() }

        val container = findViewById<android.widget.LinearLayout>(R.id.containerRiwayat)
        val kosong = findViewById<View>(R.id.layoutRiwayatKosong)
        val pesanKosong = findViewById<TextView>(R.id.tvPesanRiwayatKosong)
        val filter = linkedMapOf(
            "Semua" to R.id.filterRiwayatSemua,
            "Menunggu" to R.id.filterRiwayatMenunggu,
            "Disetujui" to R.id.filterRiwayatDisetujui,
            "Ditolak" to R.id.filterRiwayatDitolak,
            "Sedang Disewa" to R.id.filterRiwayatDisewa,
            "Selesai" to R.id.filterRiwayatSelesai,
            "Dibatalkan" to R.id.filterRiwayatDibatalkan
        )
        // PENAMPUNG RIWAYAT DARI MYSQL
        var data = org.json.JSONArray()

        var riwayatDimuat = false

        var pesanErrorRiwayat = ""
        var filterRiwayatAktif = "Semua"


        val formatHarga = java.text.NumberFormat.getIntegerInstance(java.util.Locale("id", "ID"))
        fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
        fun rupiah(n: Long) = "Rp${formatHarga.format(n)}"
        fun teks(isi: String, ukuran: Float, warna: String, tebal: Boolean = false): TextView {
            return TextView(this).apply {
                text = isi
                textSize = ukuran
                setTextColor(Color.parseColor(warna))
                if (tebal) setTypeface(null, android.graphics.Typeface.BOLD)
            }
        }

        fun tampilkanRiwayat(aktif: String) {

            filterRiwayatAktif = aktif

            container.removeAllViews()
            filter.forEach { (nama, id) ->
                val tombol = findViewById<TextView>(id)
                tombol.setBackgroundResource(if (nama == aktif) R.drawable.bg_category else R.drawable.bg_product)
                tombol.backgroundTintList = if (nama == aktif)
                    ColorStateList.valueOf(Color.parseColor("#245C36")) else null
                tombol.setTextColor(Color.parseColor(if (nama == aktif) "#FFFFFF" else "#69756D"))
                tombol.setTypeface(null, if (nama == aktif) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            }

// PENANGANAN LOADING DAN ERROR RIWAYAT
            if (!riwayatDimuat) {

                kosong.visibility = View.VISIBLE

                pesanKosong.text =
                    if (pesanErrorRiwayat.isNotEmpty()) {
                        pesanErrorRiwayat
                    } else {
                        "Memuat riwayat penyewaan..."
                    }

                return
            }

            var ditemukan = 0

            for (i in 0 until data.length()) {

                val item = data.getJSONObject(i)
                val status = item.optString("status", "Menunggu")
                if (aktif != "Semua" && aktif != status) continue
                ditemukan++
                val nama = item.optString("nama_alat")
                val tanggal = "${item.optString("tgl_mulai")} – ${item.optString("tgl_selesai")}"
                val jumlah = item.optInt("jumlah")
                val total = rupiah(item.optLong("total_biaya"))
                val card = android.widget.LinearLayout(this).apply {
                    orientation = android.widget.LinearLayout.VERTICAL
                    setBackgroundResource(R.drawable.bg_product)
                    setPadding(dp(13), dp(13), dp(13), dp(13))
                }
                val cardParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(14)
                }
                val (bg, fg) = when (status) {
                    "Menunggu" -> "#FFF1D6" to "#94651B"
                    "Ditolak" -> "#FCE8E6" to "#B5473E"
                    "Sedang Disewa" -> "#E4EFF9" to "#34658C"
                    "Dibatalkan" -> "#F0F3EF" to "#69756D"
                    else -> "#E8F2E5" to "#245C36"
                }
                val label =
                    teks(status.uppercase(java.util.Locale("id", "ID")), 10f, fg, true).apply {
                        setBackgroundResource(R.drawable.bg_category)
                        backgroundTintList = ColorStateList.valueOf(Color.parseColor(bg))
                        gravity = android.view.Gravity.CENTER
                        setPadding(dp(11), 0, dp(11), 0)
                    }
                card.addView(label, android.widget.LinearLayout.LayoutParams(-2, dp(25)))
                val baris = android.widget.LinearLayout(this).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                }
                val barisParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(12)
                }

                val foto = android.widget.ImageView(this).apply {

                    setBackgroundResource(R.drawable.bg_category)

                    scaleType =
                        android.widget.ImageView.ScaleType.FIT_CENTER

                    contentDescription = nama
                }

                val produkRiwayat = Produk(
                    nama = nama,
                    kategori = "",
                    harga = item.optInt("harga_perhari"),
                    kapasitas = "",
                    kondisi = "",
                    stok = 0,
                    gambar = R.drawable.ic_lainnya,
                    deskripsi = "",
                    id = item.optString("id_alat"),
                    gambarUrl = item.optString("gambar_url")
                )

                tampilkanFotoProduk(foto, produkRiwayat)

                baris.addView(foto, android.widget.LinearLayout.LayoutParams(dp(76), dp(76)))
                val info = android.widget.LinearLayout(this).apply {
                    orientation = android.widget.LinearLayout.VERTICAL
                }
                val infoParams = android.widget.LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginStart = dp(14)
                }
                info.addView(teks(nama, 15f, "#202C24", true))
                info.addView(teks(tanggal, 12f, "#69756D").apply { setPadding(0, dp(6), 0, 0) })
                info.addView(teks("Jumlah: $jumlah unit", 12f, "#69756D").apply { setPadding(0, dp(6), 0, 0) })
                baris.addView(info, infoParams)
                card.addView(baris, barisParams)

                val garis = View(this).apply { setBackgroundColor(Color.parseColor("#E1E6E1")) }
                card.addView(garis, android.widget.LinearLayout.LayoutParams(-1, dp(1)).apply {
                    topMargin = dp(13)
                    bottomMargin = dp(10)
                })
                val bawah = android.widget.LinearLayout(this).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                }
                bawah.addView(teks(total, 17f, "#245C36", true),
                    android.widget.LinearLayout.LayoutParams(0, -2, 1f))
                val detail = teks("Lihat Detail  ›", 12f, "#245C36", true).apply {
                    setBackgroundResource(R.drawable.bg_category)
                    gravity = android.view.Gravity.CENTER
                    setOnClickListener {
                        android.app.AlertDialog.Builder(this@MainActivity)
                            .setTitle("Detail Penyewaan")

                            .setMessage(
                                "$nama\n" +
                                        "$tanggal\n" +
                                        "Durasi: ${item.optLong("durasi")} hari\n" +
                                        "Jumlah: $jumlah unit\n" +
                                        "Total: $total\n" +
                                        "Metode: ${item.optString("metode_pembayaran")}\n" +
                                        "Status sewa: $status\n" +
                                        "Status pembayaran: ${item.optString("status_pembayaran")}"
                            )

                            .setPositiveButton("Tutup", null)
                            .show()
                    }
                }
                bawah.addView(detail, android.widget.LinearLayout.LayoutParams(dp(112), dp(40)))
                card.addView(bawah)
                container.addView(card, cardParams)
            }
            kosong.visibility = if (ditemukan == 0) View.VISIBLE else View.GONE
            pesanKosong.text = if (aktif == "Semua")
                "Riwayat penyewaan alat akan muncul di sini."
            else "Belum ada penyewaan dengan status $aktif."
        }

        filter.forEach { (nama, id) ->
            findViewById<View>(id).setOnClickListener { tampilkanRiwayat(nama) }
        }
        findViewById<View>(R.id.btnKembaliRiwayat).setOnClickListener { showHome() }
        findViewById<View>(R.id.navBeranda).setOnClickListener { showHome() }
        findViewById<View>(R.id.navKatalog).setOnClickListener { showKatalog() }
        findViewById<View>(R.id.btnJelajahiRiwayat).setOnClickListener { showKatalog() }

// MENGAMBIL RIWAYAT DARI SERVER
        val rootRiwayat = findViewById<View>(R.id.riwayatRoot)
        val emailAktif = emailProfil

        tampilkanRiwayat("Semua")

        if (sessionToken.isBlank() || roleAdminAktif) {
            showLogin()
            return
        }
        muatRiwayatPenyewaan(sessionToken) { hasil, pesan ->

            if (
                findViewById<View>(R.id.riwayatRoot) === rootRiwayat &&
                emailProfil == emailAktif &&
                !roleAdminAktif
            ) {

                if (hasil != null) {

                    data = hasil

                    riwayatDimuat = true

                    pesanErrorRiwayat = ""

                } else {

                    riwayatDimuat = false

                    pesanErrorRiwayat = pesan
                }

                tampilkanRiwayat(filterRiwayatAktif)
            }
        }

    }

    // TAMBAHAN: DATA PROFIL PELANGGAN (HANYA DALAM SESI LOGIN)
    private var namaProfil = ""
    private var emailProfil = ""
    private var noHpProfil = ""
    private var alamatProfil = ""

    private fun showProfil() {
        setContentView(R.layout.activity_profil)
        findViewById<TextView>(R.id.tvNamaProfil).text = namaProfil
        findViewById<TextView>(R.id.tvNamaLengkapProfil).text = namaProfil
        findViewById<TextView>(R.id.tvEmailProfil).text = emailProfil
        findViewById<TextView>(R.id.tvNoHpProfil).text = noHpProfil.ifBlank { "Belum tersedia" }
        findViewById<TextView>(R.id.tvAlamatProfil).text = alamatProfil.ifBlank { "Alamat belum dilengkapi" }
        findViewById<View>(R.id.navBeranda).setOnClickListener { showHome() }
        findViewById<View>(R.id.navKatalog).setOnClickListener { showKatalog() }
        findViewById<View>(R.id.navSewa).setOnClickListener { showRiwayat() }
        findViewById<View>(R.id.btnEditProfil).setOnClickListener { formProfil(false) }
        findViewById<View>(R.id.btnUbahPassword).setOnClickListener { formProfil(true) }
        findViewById<View>(R.id.btnLogout).setOnClickListener {
            android.app.AlertDialog.Builder(this)
                .setTitle("Keluar akun")
                .setMessage("Apakah kamu yakin ingin keluar?")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Keluar") { _, _ ->
                    idPelangganRiwayat = ""
                    namaProfil = ""
                    emailProfil = ""
                    noHpProfil = ""
                    alamatProfil = ""
                    showLogin()
                }.show()
        }
    }

    // Form profil menggunakan dialog; perubahan hanya setelah server berhasil.
    private fun formProfil(ubahPassword: Boolean) {
        val isi = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            val p = (20 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }
        fun input(hintText: String, awal: String = "", tipe: Int = 1): EditText {
            return EditText(this).apply {
                hint = hintText
                inputType = tipe
                setText(awal)
                isi.addView(this)
            }
        }
        val nama = if (!ubahPassword) input("Nama lengkap", namaProfil) else null
        val hp = if (!ubahPassword) input("Nomor HP", noHpProfil, 3) else null
        val alamat = if (!ubahPassword) input("Alamat", alamatProfil, 131073) else null
        val lama = if (ubahPassword) input("Kata sandi saat ini", tipe = 129) else null
        val baru = if (ubahPassword) input("Kata sandi baru", tipe = 129) else null
        val ulang = if (ubahPassword) input("Ulangi kata sandi baru", tipe = 129) else null
        val scroll = android.widget.ScrollView(this).apply { addView(isi) }
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle(if (ubahPassword) "Ubah Kata Sandi" else "Edit Profil")
            .setView(scroll).setNegativeButton("Batal", null)
            .setPositiveButton("Simpan", null).create()
        dialog.setOnShowListener {
            val simpan = dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
            simpan.setOnClickListener {
                if (sessionToken.isBlank()) { dialog.dismiss(); showLogin(); return@setOnClickListener }
                if (ubahPassword && lama!!.text.isEmpty()) { lama.error = "Wajib diisi"; return@setOnClickListener }
                val json = JSONObject().put("token", sessionToken)
                    .put("aksi", if (ubahPassword) "password" else "profil")
                if (ubahPassword) {
                    val sandi = baru!!.text.toString()
                    if (sandi.length < 8) { baru.error = "Minimal 8 karakter"; return@setOnClickListener }
                    if (sandi != ulang!!.text.toString()) { ulang.error = "Kata sandi tidak sama"; return@setOnClickListener }
                    json.put("password", lama!!.text.toString())
                    json.put("password_baru", sandi)
                } else {
                    val n = nama!!.text.toString().trim()
                    val h = hp!!.text.toString().trim()
                    if (n.isBlank() || n.length > 100) { nama.error = "Nama wajib diisi, maksimal 100 karakter"; return@setOnClickListener }
                    if (h.isBlank() || h.length > 20) { hp.error = "Nomor HP wajib diisi, maksimal 20 karakter"; return@setOnClickListener }
                    json.put("nama", n).put("no_hp", h).put("alamat", alamat!!.text.toString().trim())
                }
                simpan.isEnabled = false
                dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).isEnabled = false
                dialog.setCancelable(false)
                dialog.setCanceledOnTouchOutside(false)
                val idSesi = idPelangganRiwayat
                val tokenAktif = sessionToken
                Thread {
                    var koneksi: HttpURLConnection? = null
                    try {
                        val c = URL(BASE_URL + "auth/profil.php").openConnection() as HttpURLConnection
                        koneksi = c
                        c.requestMethod = "POST"
                        c.connectTimeout = 10000
                        c.readTimeout = 10000
                        c.doOutput = true
                        c.instanceFollowRedirects = false
                        c.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                        c.outputStream.use { it.write(json.toString().toByteArray(Charsets.UTF_8)) }
                        val kode = c.responseCode
                        val respons = JSONObject((if (kode in 200..299) c.inputStream else c.errorStream)
                            ?.bufferedReader()?.use { it.readText() } ?: "{}")
                        val sukses = kode in 200..299 && respons.optBoolean("status")
                        runOnUiThread {
                            if (isFinishing || isDestroyed || idPelangganRiwayat != idSesi || sessionToken != tokenAktif) return@runOnUiThread
                            if (kode == 401 && respons.optString("message").startsWith("Sesi tidak valid")) {
                                dialog.dismiss()
                                sesiBerakhir(tokenAktif, kode)
                                return@runOnUiThread
                            }
                            if (sukses) {
                                if (!ubahPassword) {
                                    namaProfil = json.getString("nama")
                                    noHpProfil = json.getString("no_hp")
                                    alamatProfil = json.getString("alamat")
                                }
                                dialog.dismiss()
                                if (ubahPassword) {
                                    lama?.text?.clear()
                                    baru?.text?.clear()
                                    ulang?.text?.clear()
                                    showLogin()
                                } else {
                                    showProfil()
                                }
                            } else {
                                simpan.isEnabled = true
                                dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).isEnabled = true
                                dialog.setCancelable(true)
                            }
                            Toast.makeText(this, respons.optString("message", "Perubahan gagal"), Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            if (isFinishing || isDestroyed || sessionToken != tokenAktif) return@runOnUiThread
                            simpan.isEnabled = true
                            dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).isEnabled = true
                            dialog.setCancelable(true)
                            Toast.makeText(this, "API profil belum tersedia atau koneksi gagal", Toast.LENGTH_LONG).show()
                        }
                    } finally {
                        json.remove("password")
                        json.remove("password_baru")
                        json.remove("token")
                        koneksi?.disconnect()
                    }
                }.start()
            }
        }
        dialog.show()
    }

    // TAMBAHAN: DASHBOARD ADMIN
    private var roleAdminAktif = false
    private var namaAdmin = ""

    private fun showAdmin() {
        if (!roleAdminAktif) {
            showLogin()
            return
        }

        setContentView(R.layout.activity_admin)
        findViewById<TextView>(R.id.tvGreetingAdmin).text =
            "Halo, ${namaAdmin.ifBlank { "Admin" }}!"

        // Statistik server belum tersedia: jangan tampilkan angka contoh.
        listOf(
            R.id.tvTotalAlat,
            R.id.tvPengajuanMenunggu,
            R.id.tvPenyewaanDisetujui,
            R.id.tvPembayaranMenunggu
        ).forEach { id ->
            findViewById<TextView>(id).text = "—"
        }

        val container = findViewById<android.widget.LinearLayout>(
            R.id.containerPengajuanTerbaru
        )
        container.removeAllViews()
        val info = TextView(this).apply {
            text = "Data pengajuan belum terhubung ke server."
            textSize = 13f
            setTextColor(Color.parseColor("#69756D"))
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }
        container.addView(info)

        // Navigasi sementara sampai layout pengelolaan admin dibuat.
        fun menuSementara(id: Int, nama: String) {
            findViewById<View>(id).setOnClickListener {
                Toast.makeText(
                    this, "$nama belum diimplementasikan", Toast.LENGTH_SHORT
                ).show()
            }
        }

        menuSementara(R.id.btnKelolaAlat, "Kelola Alat")
        findViewById<View>(R.id.btnKelolaKategori).setOnClickListener {
            showKelolaKategori()
        }
        menuSementara(R.id.btnKelolaPenyewaan, "Kelola Penyewaan")
        menuSementara(R.id.btnKelolaPembayaran, "Kelola Pembayaran")
        menuSementara(R.id.cardTotalAlat, "Kelola Alat")
        menuSementara(R.id.cardPengajuanMenunggu, "Kelola Penyewaan")
        menuSementara(R.id.cardPenyewaanDisetujui, "Kelola Penyewaan")
        menuSementara(R.id.cardPembayaranMenunggu, "Kelola Pembayaran")
        menuSementara(R.id.btnLihatSemuaPengajuan, "Kelola Penyewaan")
        menuSementara(R.id.navAdminAlat, "Kelola Alat")
        menuSementara(R.id.navAdminTransaksi, "Transaksi")
        // LANGKAH 182: navigasi transaksi menggantikan listener sementara di atas.
        listOf(R.id.btnKelolaPenyewaan, R.id.btnLihatSemuaPengajuan, R.id.navAdminTransaksi).forEach { id ->
            findViewById<View>(id).setOnClickListener { showKelolaTransaksi() }
        }
        findViewById<View>(R.id.cardPengajuanMenunggu).setOnClickListener { showKelolaTransaksi("Menunggu") }
        findViewById<View>(R.id.cardPenyewaanDisetujui).setOnClickListener { showKelolaTransaksi("Disetujui") }
        listOf(R.id.btnKelolaPembayaran, R.id.cardPembayaranMenunggu).forEach { id ->
            findViewById<View>(id).setOnClickListener { showKelolaTransaksi(pembayaranAwal = true) }
        }
        // TAMBAHAN: NAVIGASI KELOLA ALAT
        listOf(
            R.id.btnKelolaAlat,
            R.id.cardTotalAlat,
            R.id.navAdminAlat
        ).forEach { id ->
            findViewById<View>(id).setOnClickListener {
                showKelolaAlat()
            }
        }
        findViewById<View>(R.id.navAdminDashboard).setOnClickListener {
            showAdmin()
        }

        // Profil admin sementara menyediakan pilihan keluar akun.
        findViewById<View>(R.id.navAdminProfil).setOnClickListener {
            android.app.AlertDialog.Builder(this)
                .setTitle("Profil Admin")
                .setMessage(namaAdmin)
                .setNegativeButton("Tutup", null)
                .setPositiveButton("Keluar") { _, _ ->
                    roleAdminAktif = false
                    namaAdmin = ""
                    idPelangganRiwayat = ""
                    namaProfil = ""
                    emailProfil = ""
                    noHpProfil = ""
                    alamatProfil = ""
                    showLogin()
                }
                .show()
        }
        // LANGKAH 190: navigasi ke halaman Profil Admin.
        findViewById<View>(R.id.navAdminProfil).setOnClickListener { showProfilAdmin190() }

        // LANGKAH 184: memuat statistik setiap dashboard dibuka.
        muatDashboardAdmin()
    }
    // TAMBAHAN: MODEL DATA ALAT DARI DATABASE
    private data class AlatDatabase(
        val id: String,
        val idKategori: String,
        val nama: String,
        val kategori: String,
        val deskripsi: String,
        val kapasitas: Int,
        val harga: Int,
        val kondisi: String,
        val stok: Int,
        val gambarUrl: String
    )

    // TAMBAHAN: HALAMAN KELOLA ALAT
    private fun showKelolaAlat() {

        if (!roleAdminAktif) {
            showLogin()
            return
        }

        setContentView(R.layout.activity_kelola_alat)

        // PENAMPUNG DATA ALAT DARI DATABASE
        val daftarAlatDatabase = mutableListOf<AlatDatabase>()

        val containerAlat =
            findViewById<android.widget.LinearLayout>(
                R.id.containerKelolaAlat
            )

        val etSearch =
            findViewById<EditText>(R.id.etSearchKelolaAlat)

        val pesanKosong =
            findViewById<TextView>(R.id.tvKelolaAlatKosong)

        var kategoriAktif = "Semua"



        // DAFTAR FILTER KATEGORI
        val filter = linkedMapOf(
            "Semua" to R.id.filterAdminSemua,
            "Tenda" to R.id.filterAdminTenda,
            "Carrier" to R.id.filterAdminCarrier,
            "Sleeping Bag" to R.id.filterAdminSleeping,
            "Lainnya" to R.id.filterAdminLainnya
        )
        // KONVERSI UKURAN DP
        fun dp(nilai: Int): Int {
            return (nilai * resources.displayMetrics.density).toInt()
        }

        // STATUS PEMUATAN DATA ALAT
        var dataAlatDimuat = false
        var pesanErrorAlat = ""


        // MEMBUAT CARD ALAT DARI DATABASE
        fun buatCardAlat(alat: AlatDatabase): View {

            val card = android.widget.LinearLayout(this).apply {

                orientation = android.widget.LinearLayout.HORIZONTAL

                gravity = android.view.Gravity.CENTER_VERTICAL

                setBackgroundResource(R.drawable.bg_product)

                setPadding(dp(12), dp(12), dp(12), dp(12))

                elevation = dp(1).toFloat()
            }

            // FOTO ALAT
            val foto = android.widget.ImageView(this).apply {

                setBackgroundResource(R.drawable.bg_category)

                setImageResource(R.drawable.ic_lainnya)

                scaleType =
                    android.widget.ImageView.ScaleType.CENTER_CROP

                contentDescription = alat.nama
            }

            card.addView(
                foto,
                android.widget.LinearLayout.LayoutParams(
                    dp(80), dp(90)
                )
            )


            // MENGAMBIL FOTO ALAT DARI SERVER
            if (alat.gambarUrl.isNotBlank() &&
                alat.gambarUrl.matches(
                    Regex("uploads/alat/[a-f0-9]{32}\\.(jpg|png)")
                )
            ) {

                Thread {

                    var koneksiFoto: HttpURLConnection? = null

                    try {

                        val urlFoto =
                            BASE_URL + alat.gambarUrl

                        val c = URL(urlFoto).openConnection()
                                as HttpURLConnection

                        koneksiFoto = c

                        c.connectTimeout = 10000
                        c.readTimeout = 10000
                        c.instanceFollowRedirects = false

                        if (c.responseCode == 200) {

                            val bitmap = c.inputStream.use {
                                android.graphics.BitmapFactory
                                    .decodeStream(it)
                            }

                            runOnUiThread {

                                if (!isFinishing && !isDestroyed &&
                                    bitmap != null
                                ) {
                                    foto.setImageBitmap(bitmap)
                                }
                            }
                        }

                    } catch (e: Exception) {

                        // Jika gagal, ikon sementara tetap ditampilkan.

                    } finally {

                        koneksiFoto?.disconnect()
                    }

                }.start()
            }



            // INFORMASI ALAT
            val informasi =
                android.widget.LinearLayout(this).apply {

                    orientation =
                        android.widget.LinearLayout.VERTICAL
                }

            val infoParams =
                android.widget.LinearLayout.LayoutParams(
                    0, -2, 1f
                ).apply {
                    marginStart = dp(12)
                }

            fun teks(
                isi: String,
                ukuran: Float,
                warna: String,
                tebal: Boolean = false
            ): TextView {

                return TextView(this).apply {

                    text = isi
                    textSize = ukuran

                    setTextColor(Color.parseColor(warna))

                    if (tebal) {
                        setTypeface(
                            null,
                            android.graphics.Typeface.BOLD
                        )
                    }

                    setPadding(0, dp(2), 0, dp(2))
                }
            }

            val formatHarga =
                java.text.NumberFormat.getIntegerInstance(
                    java.util.Locale("id", "ID")
                )

            informasi.addView(
                teks(alat.nama, 15f, "#203128", true)
            )

            informasi.addView(
                teks(alat.kategori, 12f, "#718077")
            )

            informasi.addView(
                teks(
                    "Rp${formatHarga.format(alat.harga)}/hari",
                    14f, "#245C36", true
                )
            )

            informasi.addView(
                teks("Stok: ${alat.stok} unit", 12f, "#718077")
            )

            informasi.addView(
                teks("Kondisi: ${alat.kondisi}", 11f, "#718077")
            )

            card.addView(informasi, infoParams)

            // TOMBOL AKSI
            val aksi =
                android.widget.LinearLayout(this).apply {

                    orientation =
                        android.widget.LinearLayout.VERTICAL

                    gravity = android.view.Gravity.CENTER
                }

            // TOMBOL EDIT
            val btnEdit = TextView(this).apply {

                text = "✎"
                textSize = 20f

                gravity = android.view.Gravity.CENTER

                setTextColor(Color.parseColor("#245C36"))

                setBackgroundResource(R.drawable.bg_category)

                contentDescription = "Edit ${alat.nama}"

                setOnClickListener {
                    showTambahAlat(alat)
                }
            }
            aksi.addView(
                btnEdit,
                android.widget.LinearLayout.LayoutParams(
                    dp(40), dp(40)
                )
            )

            // TOMBOL HAPUS
            val btnHapus = TextView(this).apply {

                text = "×"
                textSize = 24f

                gravity = android.view.Gravity.CENTER

                setTextColor(Color.parseColor("#C43D3D"))

                setBackgroundResource(R.drawable.bg_category)

                backgroundTintList = ColorStateList.valueOf(
                    Color.parseColor("#FFF0F0")
                )

                contentDescription = "Hapus ${alat.nama}"

                setOnClickListener {
                    hapusAlat(alat)
                }
            }

            aksi.addView(
                btnHapus,
                android.widget.LinearLayout.LayoutParams(
                    dp(40), dp(40)
                ).apply {
                    topMargin = dp(6)
                }
            )

            card.addView(aksi)

            return card
        }



        // FUNGSI PENCARIAN DAN FILTER
        fun tampilkanAlat() {

            val kataKunci =
                etSearch.text.toString().trim()


            // MEMBERSIHKAN CARD ALAT LAMA
            containerAlat.removeAllViews()

            // FILTER DATA DARI DATABASE
            val hasil = daftarAlatDatabase.filter { alat ->

                val cocokKategori =
                    kategoriAktif == "Semua" ||
                            alat.kategori.equals(kategoriAktif, ignoreCase = true)

                val cocokPencarian =
                    alat.nama.contains(
                        kataKunci,
                        ignoreCase = true
                    )

                cocokKategori && cocokPencarian
            }

            // MENAMPILKAN STATUS DATA
            when {

                !dataAlatDimuat -> {
                    pesanKosong.text = "Memuat data alat..."
                }

                pesanErrorAlat.isNotEmpty() -> {
                    pesanKosong.text = pesanErrorAlat
                }

                daftarAlatDatabase.isEmpty() -> {
                    pesanKosong.text = "Belum ada alat"
                }

                hasil.isEmpty() -> {
                    pesanKosong.text = "Alat tidak ditemukan"
                }
            }

            if (!dataAlatDimuat ||
                pesanErrorAlat.isNotEmpty() ||
                hasil.isEmpty()
            ) {

                pesanKosong.visibility = View.VISIBLE

                containerAlat.addView(pesanKosong)

            } else {

                hasil.forEach { alat ->

                    val card = buatCardAlat(alat)

                    val params =
                        android.widget.LinearLayout.LayoutParams(
                            -1, -2
                        ).apply {
                            bottomMargin = dp(12)
                        }

                    containerAlat.addView(card, params)
                }
            }


            // WARNA FILTER AKTIF
            filter.forEach { (nama, id) ->

                val tombol =
                    findViewById<TextView>(id)

                val aktif = nama == kategoriAktif

                tombol.setBackgroundResource(
                    if (aktif)
                        R.drawable.bg_category
                    else
                        R.drawable.bg_product
                )

                tombol.backgroundTintList =
                    if (aktif)
                        ColorStateList.valueOf(
                            Color.parseColor("#245C36")
                        )
                    else
                        null

                tombol.setTextColor(
                    Color.parseColor(
                        if (aktif)
                            "#FFFFFF"
                        else
                            "#69756D"
                    )
                )

                tombol.setTypeface(
                    null,
                    if (aktif)
                        android.graphics.Typeface.BOLD
                    else
                        android.graphics.Typeface.NORMAL
                )
            }
        }

        // KLIK FILTER
        filter.forEach { (nama, id) ->

            findViewById<View>(id).setOnClickListener {
                kategoriAktif = nama
                tampilkanAlat()
            }
        }

        // PENCARIAN OTOMATIS
        etSearch.addTextChangedListener(
            object : TextWatcher {

                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int
                ) {}

                override fun onTextChanged(
                    s: CharSequence?,
                    start: Int,
                    before: Int,
                    count: Int
                ) {
                    tampilkanAlat()
                }

                override fun afterTextChanged(
                    s: Editable?
                ) {}
            }
        )

        // TOMBOL TAMBAH ALAT
        findViewById<View>(
            R.id.btnTambahAlatHeader
        ).setOnClickListener {
            showTambahAlat()
        }

        findViewById<View>(
            R.id.btnTambahAlat
        ).setOnClickListener {
            showTambahAlat()
        }



        // TOMBOL KEMBALI
        findViewById<View>(
            R.id.btnKembaliKelolaAlat
        ).setOnClickListener {
            showAdmin()
        }

        // NAVIGASI DASHBOARD
        findViewById<View>(
            R.id.navAdminDashboard
        ).setOnClickListener {
            showAdmin()
        }

        // NAVIGASI TRANSAKSI
        findViewById<View>(
            R.id.navAdminTransaksi
        ).setOnClickListener {
            Toast.makeText(
                this,
                "Halaman transaksi belum dibuat",
                Toast.LENGTH_SHORT
            ).show()
        }
        // LANGKAH 182: aktifkan navigasi transaksi, listener lama tetap disimpan.
        findViewById<View>(R.id.navAdminTransaksi).setOnClickListener { showKelolaTransaksi() }

        // NAVIGASI PROFIL ADMIN
        findViewById<View>(
            R.id.navAdminProfil
        ).setOnClickListener {

            android.app.AlertDialog.Builder(this)
                .setTitle("Profil Admin")
                .setMessage(namaAdmin)
                .setNegativeButton("Tutup", null)
                .setPositiveButton("Keluar") { _, _ ->

                    roleAdminAktif = false
                    namaAdmin = ""
                    idPelangganRiwayat = ""
                    namaProfil = ""
                    emailProfil = ""
                    noHpProfil = ""
                    alamatProfil = ""

                    showLogin()
                }
                .show()
        }

        // LANGKAH 190: navigasi ke halaman Profil Admin.
        findViewById<View>(R.id.navAdminProfil).setOnClickListener { showProfilAdmin190() }

        tampilkanAlat()

        // MENGAMBIL DATA ALAT DARI API
        val rootAlat = findViewById<View>(R.id.kelolaAlatRoot)

        Thread {

            var connection: HttpURLConnection? = null

            try {

                val url = URL(BASE_URL + "alat/tampil.php")

                val c = url.openConnection()
                        as HttpURLConnection

                connection = c

                c.requestMethod = "GET"
                c.connectTimeout = 10000
                c.readTimeout = 10000

                val kode = c.responseCode

                val hasil = (
                        if (kode in 200..299)
                            c.inputStream
                        else
                            c.errorStream
                        )?.bufferedReader()?.use {
                        it.readText()
                    } ?: "{}"

                val json = JSONObject(hasil)

                val dataAlat = mutableListOf<AlatDatabase>()

                val sukses = kode in 200..299 &&
                        json.optBoolean("status")

                if (sukses) {

                    val data = json.getJSONArray("data")

                    for (i in 0 until data.length()) {

                        val item = data.getJSONObject(i)

                        dataAlat.add(
                            AlatDatabase(
                                id = item.optString("id_alat"),
                                idKategori = item.optString("id_kategori"),
                                nama = item.optString("nama_alat"),
                                kategori = item.optString("nama_kategori"),
                                deskripsi = item.optString("deskripsi"),
                                kapasitas = item.optInt("kapasitas"),
                                harga = item.optInt("harga_perhari"),
                                kondisi = item.optString("kondisi"),
                                stok = item.optInt("stok"),
                                gambarUrl = item.optString("gambar_url")
                            )
                        )
                    }
                }

                runOnUiThread {

                    if (isFinishing || isDestroyed ||
                        !roleAdminAktif ||
                        findViewById<View>(
                            R.id.kelolaAlatRoot
                        ) !== rootAlat
                    ) {
                        return@runOnUiThread
                    }

                    if (sukses) {

                        daftarAlatDatabase.clear()
                        daftarAlatDatabase.addAll(dataAlat)

                        dataAlatDimuat = true
                        pesanErrorAlat = ""

                        tampilkanAlat()

                    } else {

                        dataAlatDimuat = true

                        pesanErrorAlat = json.optString(
                            "message",
                            "Gagal mengambil data alat"
                        )

                        tampilkanAlat()
                    }
                }

            } catch (e: Exception) {

                runOnUiThread {

                    if (!isFinishing && !isDestroyed &&
                        roleAdminAktif &&
                        findViewById<View>(
                            R.id.kelolaAlatRoot
                        ) === rootAlat
                    ) {

                        dataAlatDimuat = true
                        pesanErrorAlat = "Gagal menghubungi server"

                        tampilkanAlat()
                    }
                }

            } finally {
                connection?.disconnect()
            }

        }.start()

    }


    // TAMBAHAN: API PENYIMPANAN DAN UPLOAD FOTO ALAT
    private fun kirimDataAlat(
        endpoint: String,
        data: Map<String, String>,
        fotoUri: android.net.Uri?,
        selesai: (Boolean, String) -> Unit
    ) {

        val tokenAktif = data["token"].orEmpty()
        Thread {

            var connection: HttpURLConnection? = null

            try {

                val boundary = java.util.UUID.randomUUID().toString()

                val c = URL(
                    BASE_URL + endpoint
                ).openConnection() as HttpURLConnection

                connection = c

                c.requestMethod = "POST"
                c.connectTimeout = 15000
                c.readTimeout = 30000
                c.doOutput = true
                c.instanceFollowRedirects = false

                c.setRequestProperty(
                    "Content-Type",
                    "multipart/form-data; boundary=$boundary"
                )

                c.outputStream.use { output ->

                    fun tulis(teks: String) {
                        output.write(
                            teks.toByteArray(Charsets.UTF_8)
                        )
                    }

                    // MENGIRIM DATA FORM
                    data.forEach { (key, value) ->

                        tulis("--$boundary\r\n")

                        tulis(
                            "Content-Disposition: form-data; " +
                                    "name=\"$key\"\r\n\r\n"
                        )

                        tulis("$value\r\n")
                    }

                    // MENGIRIM FILE FOTO
                    if (fotoUri != null) {

                        val mime = contentResolver.getType(fotoUri)

                        val namaFile = when (mime) {

                            "image/jpeg" -> "foto.jpg"

                            "image/png" -> "foto.png"

                            else -> throw Exception(
                                "Format foto tidak didukung"
                            )
                        }

                        tulis("--$boundary\r\n")

                        tulis(
                            "Content-Disposition: form-data; " +
                                    "name=\"foto\"; " +
                                    "filename=\"$namaFile\"\r\n"
                        )

                        tulis("Content-Type: $mime\r\n\r\n")

                        val input =
                            contentResolver.openInputStream(fotoUri)
                                ?: throw Exception("Foto tidak dapat dibuka")

                        input.use {

                            val buffer = ByteArray(8192)

                            var total = 0L

                            while (true) {

                                val jumlah = it.read(buffer)

                                if (jumlah == -1) break

                                total += jumlah

                                if (total > 5L * 1024 * 1024) {
                                    throw Exception("Foto melebihi 5 MB")
                                }

                                output.write(buffer, 0, jumlah)
                            }
                        }

                        tulis("\r\n")
                    }

                    tulis("--$boundary--\r\n")

                    output.flush()
                }

                // MEMBACA RESPONS JSON
                val kode = c.responseCode

                val hasil = (
                        if (kode in 200..299)
                            c.inputStream
                        else
                            c.errorStream
                        )?.bufferedReader()?.use {
                        it.readText()
                    } ?: "{}"

                val respons = JSONObject(hasil)

                val sukses =
                    kode in 200..299 &&
                            respons.optBoolean("status")

                val pesan = respons.optString(
                    "message",
                    "Gagal menyimpan data alat"
                )

                runOnUiThread {

                    if (!isFinishing && !isDestroyed &&
                        roleAdminAktif && sessionToken == tokenAktif
                    ) {
                        selesai(sukses, pesan)
                        if (kode == 401) sesiBerakhir(tokenAktif, kode)
                    }
                }

            } catch (e: Exception) {

                runOnUiThread {

                    if (!isFinishing && !isDestroyed &&
                        roleAdminAktif && sessionToken == tokenAktif
                    ) {

                        selesai(
                            false,
                            "Gagal mengirim data atau foto ke server"
                        )
                    }
                }

            } finally {

                connection?.disconnect()
            }

        }.start()
    }


    // TAMBAHAN: FUNGSI HAPUS ALAT
    private fun hapusAlat(alat: AlatDatabase) {

        if (!roleAdminAktif) {
            showLogin()
            return
        }

        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Hapus Alat")
            .setMessage(
                "Apakah kamu yakin ingin menghapus ${alat.nama}?"
            )
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus", null)
            .create()

        dialog.setOnShowListener {

            val btnHapus = dialog.getButton(
                android.app.AlertDialog.BUTTON_POSITIVE
            )

            btnHapus.setTextColor(
                Color.parseColor("#C43D3D")
            )

            btnHapus.setOnClickListener {

                val tokenAktif = sessionToken
                if (tokenAktif.isBlank()) {
                    dialog.dismiss()
                    showLogin()
                    return@setOnClickListener
                }

                val json = JSONObject()

                json.put("token", tokenAktif)
                json.put("id_alat", alat.id)

                btnHapus.isEnabled = false

                dialog.getButton(
                    android.app.AlertDialog.BUTTON_NEGATIVE
                ).isEnabled = false

                dialog.setCancelable(false)
                dialog.setCanceledOnTouchOutside(false)


                Thread {

                    var connection: HttpURLConnection? = null

                    try {

                        val c = URL(
                            BASE_URL + "alat/hapus.php"
                        ).openConnection() as HttpURLConnection

                        connection = c

                        c.requestMethod = "POST"
                        c.connectTimeout = 10000
                        c.readTimeout = 10000
                        c.doOutput = true
                        c.instanceFollowRedirects = false
                        c.instanceFollowRedirects = false

                        c.setRequestProperty(
                            "Content-Type",
                            "application/json; charset=UTF-8"
                        )

                        c.outputStream.use {
                            it.write(
                                json.toString()
                                    .toByteArray(Charsets.UTF_8)
                            )
                        }

                        val kode = c.responseCode

                        val hasil = (
                                if (kode in 200..299)
                                    c.inputStream
                                else
                                    c.errorStream
                                )?.bufferedReader()?.use {
                                it.readText()
                            } ?: "{}"

                        val respons = JSONObject(hasil)

                        runOnUiThread {

                            if (isFinishing || isDestroyed ||
                                !roleAdminAktif || sessionToken != tokenAktif
                            ) {
                                return@runOnUiThread
                            }

                            dialog.dismiss()
                            if (sesiBerakhir(tokenAktif, kode)) return@runOnUiThread

                            Toast.makeText(
                                this,
                                respons.optString(
                                    "message",
                                    "Gagal menghapus alat"
                                ),
                                Toast.LENGTH_LONG
                            ).show()

                            if (kode in 200..299 &&
                                respons.optBoolean("status")
                            ) {

                                showKelolaAlat()
                            }
                        }

                    } catch (e: Exception) {

                        runOnUiThread {

                            if (!isFinishing && !isDestroyed && sessionToken == tokenAktif) {

                                dialog.dismiss()

                                Toast.makeText(
                                    this,
                                    "Gagal menghubungi server",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }

                    } finally {

                        json.remove("token")
                        connection?.disconnect()
                    }

                }.start()
            }
        }

        dialog.show()
    }



    // TAMBAHAN: HALAMAN TAMBAH DAN EDIT ALAT
    private fun showTambahAlat(produk: AlatDatabase? = null) {

        if (!roleAdminAktif) {
            showLogin()
            return
        }

        setContentView(R.layout.activity_tambah_alat)
        fotoAlatUri = null

        // PENAMPUNG KATEGORI DARI DATABASE
        val daftarKategoriAlat = mutableListOf<Kategori>()

        var kategoriAlatDimuat = false


        // MENGAMBIL KATEGORI DARI API
        fun muatKategoriAlat(
            spinner: android.widget.Spinner,
            selesai: () -> Unit
        ) {

            Thread {

                var connection: HttpURLConnection? = null

                try {

                    val c = URL(
                        BASE_URL + "kategori/tampil.php"
                    ).openConnection() as HttpURLConnection

                    connection = c

                    c.requestMethod = "GET"
                    c.connectTimeout = 10000
                    c.readTimeout = 10000

                    val kode = c.responseCode

                    val hasil = (
                            if (kode in 200..299)
                                c.inputStream
                            else
                                c.errorStream
                            )?.bufferedReader()?.use {
                            it.readText()
                        } ?: "{}"

                    val json = JSONObject(hasil)

                    if (kode !in 200..299 ||
                        !json.optBoolean("status")
                    ) {
                        throw Exception("Gagal mengambil kategori")
                    }

                    val data = json.getJSONArray("data")

                    val kategoriServer = mutableListOf<Kategori>()

                    for (i in 0 until data.length()) {

                        val item = data.getJSONObject(i)

                        kategoriServer.add(
                            Kategori(
                                id = item.optString("id_kategori"),
                                nama = item.optString("nama_kategori"),
                                deskripsi = item.optString("deskripsi")
                            )
                        )
                    }

                    runOnUiThread {

                        if (isFinishing || isDestroyed ||
                            !roleAdminAktif ||
                            findViewById<View>(
                                R.id.spKategoriAlat
                            ) !== spinner
                        ) {
                            return@runOnUiThread
                        }

                        daftarKategoriAlat.clear()

                        daftarKategoriAlat.addAll(kategoriServer)

                        kategoriAlatDimuat = true

                        selesai()
                    }

                } catch (e: Exception) {

                    runOnUiThread {

                        if (!isFinishing && !isDestroyed &&
                            roleAdminAktif &&
                            findViewById<View>(
                                R.id.spKategoriAlat
                            ) === spinner
                        ) {

                            kategoriAlatDimuat = false

                            Toast.makeText(
                                this,
                                "Gagal memuat kategori dari server",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }

                } finally {

                    connection?.disconnect()
                }

            }.start()
        }



        val judul =
            findViewById<TextView>(R.id.tvJudulTambahAlat)

        val nama =
            findViewById<EditText>(R.id.etNamaAlatAdmin)

        val deskripsi =
            findViewById<EditText>(R.id.etDeskripsiAlat)

        val kapasitas =
            findViewById<EditText>(R.id.etKapasitasAlat)

        val harga =
            findViewById<EditText>(R.id.etHargaAlat)

        val stok =
            findViewById<EditText>(R.id.etStokAlat)

        val kategori =
            findViewById<android.widget.Spinner>(
                R.id.spKategoriAlat
            )

        val kondisi =
            findViewById<android.widget.Spinner>(
                R.id.spKondisiAlat
            )

        val foto =
            findViewById<android.widget.ImageView>(
                R.id.imgPreviewAlat
            )

        val btnSimpan =
            findViewById<TextView>(R.id.btnSimpanAlat)


        // DAFTAR KATEGORI DARI DATABASE
        val daftarKategori = mutableListOf(
            "Memuat kategori..."
        )

        val adapterKategori =
            android.widget.ArrayAdapter(
                this,
                android.R.layout.simple_spinner_item,
                daftarKategori
            )

        adapterKategori.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        kategori.adapter = adapterKategori
        kategori.isEnabled = false

        // MEMUAT KATEGORI DARI MYSQL
        muatKategoriAlat(kategori) {

            daftarKategori.clear()

            daftarKategori.add("Pilih kategori")

            daftarKategori.addAll(
                daftarKategoriAlat.map { it.nama }
            )

            adapterKategori.notifyDataSetChanged()

            kategori.isEnabled = daftarKategoriAlat.isNotEmpty()

            // MEMILIH KATEGORI SAAT EDIT ALAT
            val posisi = if (produk != null) {
                daftarKategori.indexOf(produk.kategori)
            } else {
                0
            }

            kategori.setSelection(
                posisi.coerceAtLeast(0)
            )
        }


        // DAFTAR KONDISI
        val daftarKondisi = listOf(
            "Pilih kondisi",
            "Baik",
            "Cukup Baik",
            "Perlu Perbaikan"
        )

        val adapterKondisi =
            android.widget.ArrayAdapter(
                this,
                android.R.layout.simple_spinner_item,
                daftarKondisi
            )

        adapterKondisi.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        kondisi.adapter = adapterKondisi

        // MODE EDIT ALAT
        if (produk != null) {

            judul.text = "Edit Alat"

            nama.setText(produk.nama)

            deskripsi.setText(produk.deskripsi)

            kapasitas.setText(produk.kapasitas.toString())

            harga.setText(produk.harga.toString())

            stok.setText(produk.stok.toString())

            kategori.setSelection(
                daftarKategori.indexOf(
                    produk.kategori
                ).coerceAtLeast(0)
            )

            kondisi.setSelection(
                daftarKondisi.indexOf(
                    produk.kondisi
                ).coerceAtLeast(0)
            )

            foto.setImageResource(R.drawable.ic_lainnya)


            // MENAMPILKAN FOTO ALAT DARI SERVER
            if (produk.gambarUrl.matches(
                    Regex("uploads/alat/[a-f0-9]{32}\\.(jpg|png)")
                )
            ) {

                Thread {

                    var koneksiFoto: HttpURLConnection? = null

                    try {

                        val c = URL(
                            BASE_URL + produk.gambarUrl
                        ).openConnection() as HttpURLConnection

                        koneksiFoto = c

                        c.connectTimeout = 10000
                        c.readTimeout = 10000
                        c.instanceFollowRedirects = false

                        if (c.responseCode == 200) {

                            val bitmap = c.inputStream.use {
                                android.graphics.BitmapFactory
                                    .decodeStream(it)
                            }

                            runOnUiThread {

                                if (!isFinishing &&
                                    !isDestroyed &&
                                    roleAdminAktif &&
                                    fotoAlatUri == null &&
                                    findViewById<View>(
                                        R.id.imgPreviewAlat
                                    ) === foto &&
                                    bitmap != null
                                ) {

                                    foto.setImageBitmap(bitmap)
                                    foto.setPadding(0, 0, 0, 0)
                                }
                            }
                        }

                    } catch (e: Exception) {

                        // Ikon sementara tetap ditampilkan
                        // jika foto gagal dimuat.

                    } finally {

                        koneksiFoto?.disconnect()
                    }

                }.start()
            }

            foto.setPadding(0, 0, 0, 0)

            findViewById<TextView>(
                R.id.tvUploadFotoAlat
            ).text = "Ketuk untuk mengganti foto"

            btnSimpan.text = "SIMPAN PERUBAHAN"
        }

        // TOMBOL UPLOAD FOTO
        findViewById<View>(
            R.id.btnUploadFotoAlat
        ).setOnClickListener {

            pilihFotoAlat()
        }

        // VALIDASI FORM
        btnSimpan.setOnClickListener {

            // VALIDASI KATEGORI DATABASE
            if (!kategoriAlatDimuat) {

                Toast.makeText(
                    this,
                    "Kategori belum berhasil dimuat",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            val kategoriTerpilih =
                daftarKategoriAlat.getOrNull(
                    kategori.selectedItemPosition - 1
                )

            if (kategoriTerpilih == null) {

                Toast.makeText(
                    this,
                    "Silakan pilih kategori alat",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            val idKategoriDipilih = kategoriTerpilih.id

            val namaAlat =
                nama.text.toString().trim()

            val deskripsiAlat =
                deskripsi.text.toString().trim()

            val kapasitasAlat =
                kapasitas.text.toString().toIntOrNull()

            val hargaAlat =
                harga.text.toString().toIntOrNull()

            val stokAlat =
                stok.text.toString().toIntOrNull()

            if (namaAlat.isEmpty()) {
                nama.error = "Nama alat wajib diisi"
                nama.requestFocus()
                return@setOnClickListener
            }

            if (kategori.selectedItemPosition == 0) {

                Toast.makeText(
                    this,
                    "Pilih kategori alat",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            if (deskripsiAlat.isEmpty()) {
                deskripsi.error = "Deskripsi wajib diisi"
                deskripsi.requestFocus()
                return@setOnClickListener
            }

            if (kapasitasAlat == null ||
                kapasitasAlat <= 0
            ) {
                kapasitas.error = "Kapasitas tidak valid"
                kapasitas.requestFocus()
                return@setOnClickListener
            }

            if (hargaAlat == null || hargaAlat <= 0) {
                harga.error = "Harga tidak valid"
                harga.requestFocus()
                return@setOnClickListener
            }

            if (kondisi.selectedItemPosition == 0) {

                Toast.makeText(
                    this,
                    "Pilih kondisi alat",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            if (stokAlat == null || stokAlat < 0) {
                stok.error = "Stok tidak valid"
                stok.requestFocus()
                return@setOnClickListener
            }

            // PENYIMPANAN MENUNGGU API DATABASE
            // VALIDASI FOTO ALAT
            val fotoDipilih = fotoAlatUri

            if (produk == null && fotoDipilih == null) {

                Toast.makeText(
                    this,
                    "Silakan upload foto alat terlebih dahulu",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            // KONFIRMASI PENYIMPANAN ADMIN

            val dialog = android.app.AlertDialog.Builder(this)
                .setTitle("Konfirmasi Penyimpanan")
                .setMessage("Simpan data alat ini?")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Simpan", null)
                .create()

            dialog.setOnShowListener {

                val btnKonfirmasi = dialog.getButton(
                    android.app.AlertDialog.BUTTON_POSITIVE
                )

                btnKonfirmasi.setOnClickListener {

                    val tokenAktif = sessionToken
                    if (tokenAktif.isBlank()) {
                        dialog.dismiss()
                        showLogin()
                        return@setOnClickListener
                    }

                    // DATA YANG DIKIRIM KE PHP
                    val data = mutableMapOf(
                        "token" to tokenAktif,
                        "nama_alat" to namaAlat,
                        "id_kategori" to idKategoriDipilih,
                        "deskripsi" to deskripsiAlat,
                        "kapasitas" to kapasitasAlat.toString(),
                        "harga_perhari" to hargaAlat.toString(),
                        "kondisi" to kondisi.selectedItem.toString(),
                        "stok" to stok.text.toString().trim()
                    )

                    btnKonfirmasi.isEnabled = false
                    btnSimpan.isEnabled = false

                    dialog.getButton(
                        android.app.AlertDialog.BUTTON_NEGATIVE
                    ).isEnabled = false

                    dialog.setCancelable(false)
                    dialog.setCanceledOnTouchOutside(false)


                    // MENENTUKAN API TAMBAH ATAU EDIT
                    val endpoint = if (produk == null) {

                        "alat/tambah.php"

                    } else {

                        data["id_alat"] = produk.id

                        "alat/edit.php"
                    }

                    // MENGIRIM DATA DAN FOTO KE SERVER
                    kirimDataAlat(
                        endpoint,
                        data,
                        fotoDipilih
                    ) { sukses, pesan ->

                        data.remove("token")

                        dialog.dismiss()

                        btnSimpan.isEnabled = true

                        Toast.makeText(
                            this,
                            pesan,
                            Toast.LENGTH_LONG
                        ).show()

                        if (sukses) {

                            fotoAlatUri = null

                            showKelolaAlat()
                        }
                    }
                }
            }

            dialog.show()

        }

        // TOMBOL KEMBALI
        findViewById<View>(
            R.id.btnKembaliTambahAlat
        ).setOnClickListener {

            showKelolaAlat()
        }

        // TOMBOL BATAL
        findViewById<View>(
            R.id.btnBatalTambahAlat
        ).setOnClickListener {

            showKelolaAlat()
        }
    }

    // TAMBAHAN: UPLOAD FOTO ALAT
    private var fotoAlatUri: android.net.Uri? = null

    private val pilihFotoLauncher =
        registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.GetContent()
        ) { uri ->

            if (uri != null &&
                roleAdminAktif &&
                findViewById<View>(R.id.tambahAlatRoot) != null
            ) {

                try {

                    // MEMERIKSA FORMAT FOTO
                    val tipeFile =
                        contentResolver.getType(uri)

                    if (tipeFile != "image/jpeg" &&
                        tipeFile != "image/png"
                    ) {

                        Toast.makeText(
                            this,
                            "Foto harus berformat JPG atau PNG",
                            Toast.LENGTH_SHORT
                        ).show()

                        return@registerForActivityResult
                    }

                    // MEMERIKSA UKURAN FOTO
                    val maksimal = 5L * 1024 * 1024

                    val ukuranFile =
                        contentResolver.openInputStream(uri)?.use { input ->

                            val buffer = ByteArray(8192)
                            var total = 0L

                            while (true) {
                                val jumlah = input.read(buffer)
                                if (jumlah == -1) break
                                total += jumlah

                                if (total > maksimal) break
                            }

                            total
                        } ?: throw Exception("Foto tidak dapat dibaca")

                    if (ukuranFile > maksimal) {

                        Toast.makeText(
                            this,
                            "Ukuran foto maksimal 5 MB",
                            Toast.LENGTH_SHORT
                        ).show()

                        return@registerForActivityResult
                    }

                    // MENAMPILKAN PREVIEW FOTO
                    val foto =
                        findViewById<android.widget.ImageView>(
                            R.id.imgPreviewAlat
                        )

                    foto.setImageURI(uri)
                    foto.setPadding(0, 0, 0, 0)

                    foto.layoutParams =
                        foto.layoutParams.apply {
                            width = (
                                    130 * resources.displayMetrics.density
                                    ).toInt()

                            height = (
                                    80 * resources.displayMetrics.density
                                    ).toInt()
                        }

                    fotoAlatUri = uri

                    findViewById<TextView>(
                        R.id.tvUploadFotoAlat
                    ).text = "Ketuk untuk mengganti foto"

                    findViewById<TextView>(
                        R.id.tvInfoFotoAlat
                    ).text = "Foto berhasil dipilih"

                    Toast.makeText(
                        this,
                        "Foto berhasil dipilih",
                        Toast.LENGTH_SHORT
                    ).show()

                } catch (e: Exception) {

                    Toast.makeText(
                        this,
                        "Gagal membaca foto",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

    // MEMBUKA GALERI HP
    private fun pilihFotoAlat() {
        pilihFotoLauncher.launch("image/*")
    }

    // TAMBAHAN: MODEL DATA KATEGORI
    private data class Kategori(
        val id: String,
        val nama: String,
        val deskripsi: String
    )

    // TAMBAHAN: FORM TAMBAH DAN EDIT KATEGORI
    private fun formKategori(kategori: Kategori? = null) {

        if (!roleAdminAktif) {
            showLogin()
            return
        }

        val isi = android.widget.LinearLayout(this).apply {

            orientation = android.widget.LinearLayout.VERTICAL

            val p = (24 * resources.displayMetrics.density).toInt()

            setPadding(p, p, p, p)
        }

        // INPUT NAMA KATEGORI
        val etNama = EditText(this).apply {

            hint = "Nama kategori"

            inputType = android.text.InputType.TYPE_CLASS_TEXT

            setSingleLine(true)

            setText(kategori?.nama ?: "")
        }

        isi.addView(etNama)

        // INPUT DESKRIPSI
        val etDeskripsi = EditText(this).apply {

            hint = "Deskripsi kategori"

            inputType =
                android.text.InputType.TYPE_CLASS_TEXT or
                        android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE

            minLines = 3

            setText(kategori?.deskripsi ?: "")
        }

        isi.addView(etDeskripsi)

        // DIALOG FORM
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle(
                if (kategori == null)
                    "Tambah Kategori"
                else
                    "Edit Kategori"
            )
            .setView(isi)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan", null)
            .create()

        dialog.setOnShowListener {

            val btnSimpan = dialog.getButton(
                android.app.AlertDialog.BUTTON_POSITIVE
            )

            btnSimpan.setTextColor(
                Color.parseColor("#245C36")
            )

            btnSimpan.setOnClickListener {

                val nama = etNama.text.toString().trim()

                val deskripsi =
                    etDeskripsi.text.toString().trim()

                if (nama.isEmpty() || nama.length > 100) {

                    etNama.error =
                        "Isi nama kategori, maksimal 100 karakter"

                    return@setOnClickListener
                }


                // KONFIRMASI PENYIMPANAN ADMIN

                val konfirmasi = android.app.AlertDialog.Builder(this)
                    .setTitle("Konfirmasi Penyimpanan")
                    .setMessage("Simpan data kategori ini?")
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Simpan", null)
                    .create()

                konfirmasi.setOnShowListener {

                    val btnKonfirmasi = konfirmasi.getButton(
                        android.app.AlertDialog.BUTTON_POSITIVE
                    )

                    btnKonfirmasi.setOnClickListener {

                        val tokenAktif = sessionToken
                        if (tokenAktif.isBlank()) {
                            konfirmasi.dismiss()
                            dialog.dismiss()
                            showLogin()
                            return@setOnClickListener
                        }

                        val json = JSONObject()

                        json.put("token", tokenAktif)
                        json.put("nama_kategori", nama)
                        json.put("deskripsi", deskripsi)

                        // MENENTUKAN API TAMBAH ATAU EDIT
                        val endpoint =
                            if (kategori == null) {
                                "kategori/tambah.php"
                            } else {
                                json.put("id_kategori", kategori.id)
                                "kategori/edit.php"
                            }

                        btnKonfirmasi.isEnabled = false

                        konfirmasi.getButton(
                            android.app.AlertDialog.BUTTON_NEGATIVE
                        ).isEnabled = false

                        konfirmasi.setCancelable(false)
                        konfirmasi.setCanceledOnTouchOutside(false)


                        Thread {

                            var connection: HttpURLConnection? = null

                            try {

                                val c = URL(
                                    BASE_URL + endpoint
                                ).openConnection() as HttpURLConnection

                                connection = c

                                c.requestMethod = "POST"
                                c.connectTimeout = 10000
                                c.readTimeout = 10000
                                c.doOutput = true
                                c.instanceFollowRedirects = false

                                c.setRequestProperty(
                                    "Content-Type",
                                    "application/json; charset=UTF-8"
                                )

                                c.outputStream.use {
                                    it.write(
                                        json.toString()
                                            .toByteArray(Charsets.UTF_8)
                                    )
                                }

                                val kode = c.responseCode

                                val hasil = (
                                        if (kode in 200..299)
                                            c.inputStream
                                        else
                                            c.errorStream
                                        )?.bufferedReader()?.use {
                                        it.readText()
                                    } ?: "{}"

                                val respons = JSONObject(hasil)

                                runOnUiThread {

                                    if (isFinishing || isDestroyed ||
                                        !roleAdminAktif || sessionToken != tokenAktif
                                    ) {
                                        return@runOnUiThread
                                    }

                                    if (kode == 401) {
                                        konfirmasi.dismiss()
                                        dialog.dismiss()
                                        sesiBerakhir(tokenAktif, kode)
                                        return@runOnUiThread
                                    }

                                    if (kode in 200..299 &&
                                        respons.optBoolean("status")
                                    ) {

                                        konfirmasi.dismiss()
                                        dialog.dismiss()

                                        Toast.makeText(
                                            this,
                                            respons.optString("message"),
                                            Toast.LENGTH_SHORT
                                        ).show()

                                        showKelolaKategori()

                                    } else {

                                        konfirmasi.dismiss()

                                        Toast.makeText(
                                            this,
                                            respons.optString(
                                                "message",
                                                "Gagal menyimpan kategori"
                                            ),
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }

                            } catch (e: Exception) {

                                runOnUiThread {

                                    if (!isFinishing && !isDestroyed && sessionToken == tokenAktif) {

                                        konfirmasi.dismiss()

                                        Toast.makeText(
                                            this,
                                            "Gagal menghubungi server",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }

                            } finally {

                                json.remove("token")
                                connection?.disconnect()
                            }

                        }.start()
                    }
                }

                konfirmasi.show()

            }
        }

        dialog.show()
    }


    // TAMBAHAN: FUNGSI HAPUS KATEGORI
    private fun hapusKategori(kategori: Kategori) {

        if (!roleAdminAktif) {
            showLogin()
            return
        }

        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Hapus Kategori")
            .setMessage(
                "Apakah kamu yakin ingin menghapus " +
                        "kategori ${kategori.nama}?"
            )
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus", null)
            .create()

        dialog.setOnShowListener {

            val btnHapus = dialog.getButton(
                android.app.AlertDialog.BUTTON_POSITIVE
            )

            btnHapus.setTextColor(
                Color.parseColor("#C43D3D")
            )

            btnHapus.setOnClickListener {

                val tokenAktif = sessionToken
                if (tokenAktif.isBlank()) {
                    dialog.dismiss()
                    showLogin()
                    return@setOnClickListener
                }

                val json = JSONObject()

                json.put("token", tokenAktif)
                json.put("id_kategori", kategori.id)

                btnHapus.isEnabled = false

                dialog.getButton(
                    android.app.AlertDialog.BUTTON_NEGATIVE
                ).isEnabled = false

                dialog.setCancelable(false)
                dialog.setCanceledOnTouchOutside(false)


                Thread {

                    var connection: HttpURLConnection? = null

                    try {

                        val c = URL(
                            BASE_URL + "kategori/hapus.php"
                        ).openConnection() as HttpURLConnection

                        connection = c

                        c.requestMethod = "POST"
                        c.connectTimeout = 10000
                        c.readTimeout = 10000
                        c.doOutput = true
                        c.instanceFollowRedirects = false

                        c.setRequestProperty(
                            "Content-Type",
                            "application/json; charset=UTF-8"
                        )

                        c.outputStream.use {
                            it.write(
                                json.toString()
                                    .toByteArray(Charsets.UTF_8)
                            )
                        }

                        val kode = c.responseCode

                        val hasil = (
                                if (kode in 200..299)
                                    c.inputStream
                                else
                                    c.errorStream
                                )?.bufferedReader()?.use {
                                it.readText()
                            } ?: "{}"

                        val respons = JSONObject(hasil)

                        runOnUiThread {

                            if (isFinishing || isDestroyed ||
                                !roleAdminAktif || sessionToken != tokenAktif
                            ) {
                                return@runOnUiThread
                            }

                            dialog.dismiss()
                            if (sesiBerakhir(tokenAktif, kode)) return@runOnUiThread

                            Toast.makeText(
                                this,
                                respons.optString(
                                    "message",
                                    "Gagal menghapus kategori"
                                ),
                                Toast.LENGTH_LONG
                            ).show()

                            if (kode in 200..299 &&
                                respons.optBoolean("status")
                            ) {
                                showKelolaKategori()
                            }
                        }

                    } catch (e: Exception) {

                        runOnUiThread {

                            if (!isFinishing && !isDestroyed && sessionToken == tokenAktif) {

                                dialog.dismiss()

                                Toast.makeText(
                                    this,
                                    "Gagal menghubungi server",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }

                    } finally {

                        json.remove("token")
                        connection?.disconnect()
                    }

                }.start()
            }
        }

        dialog.show()
    }



    // TAMBAHAN: HALAMAN KELOLA KATEGORI
    private fun showKelolaKategori() {

        if (!roleAdminAktif) {
            showLogin()
            return
        }

        setContentView(R.layout.activity_kelola_kategori)

        val root = findViewById<View>(
            R.id.kelolaKategoriRoot
        )

        val container =
            findViewById<android.widget.LinearLayout>(
                R.id.containerKelolaKategori
            )

        // HAPUS CARD CONTOH DARI XML
        container.removeAllViews()

// PENAMPUNG DATA KATEGORI DARI DATABASE
        val daftarKategori = mutableListOf<Kategori>()

        val etSearch = findViewById<EditText>(
            R.id.etSearchKelolaKategori
        )
        val info = TextView(this).apply {
            text = "Memuat data kategori..."
            textSize = 14f
            gravity = android.view.Gravity.CENTER
            setTextColor(Color.parseColor("#718077"))
            setPadding(16, 32, 16, 32)
        }

        container.addView(info)


        // KONVERSI UKURAN DP
        fun dp(nilai: Int): Int {
            return (nilai * resources.displayMetrics.density).toInt()
        }

        // MENAMPILKAN CARD KATEGORI
        fun tampilkanKategori() {

            container.removeAllViews()

            val kataKunci =
                etSearch.text.toString().trim()

            val hasil = daftarKategori.filter {
                it.nama.contains(kataKunci, ignoreCase = true) ||
                        it.deskripsi.contains(kataKunci, ignoreCase = true)
            }

            // JIKA KATEGORI KOSONG
            if (hasil.isEmpty()) {

                info.text =
                    if (daftarKategori.isEmpty())
                        "Belum ada kategori"
                    else
                        "Kategori tidak ditemukan"

                container.addView(info)
                return
            }

            hasil.forEach { kategori ->

                // CARD UTAMA
                val card = android.widget.LinearLayout(this).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    setBackgroundResource(R.drawable.bg_product)
                    setPadding(dp(14), dp(14), dp(14), dp(14))
                    elevation = dp(1).toFloat()
                }

                val cardParams =
                    android.widget.LinearLayout.LayoutParams(
                        -1, -2
                    ).apply {
                        bottomMargin = dp(12)
                    }

                card.minimumHeight = dp(96)

                // IKON KATEGORI
                val ikon = android.widget.ImageView(this).apply {

                    setBackgroundResource(R.drawable.bg_category)

                    setPadding(
                        dp(12), dp(12), dp(12), dp(12)
                    )

                    setImageResource(
                        when (kategori.nama.lowercase()) {
                            "tenda" -> R.drawable.ic_tenda
                            "carrier" -> R.drawable.ic_carrier
                            "sleeping bag" -> R.drawable.ic_sleeping
                            else -> R.drawable.ic_lainnya
                        }
                    )

                    setColorFilter(Color.parseColor("#245C36"))
                    contentDescription = kategori.nama
                }

                card.addView(
                    ikon,
                    android.widget.LinearLayout.LayoutParams(
                        dp(48), dp(52)
                    )
                )

                // INFORMASI KATEGORI
                val informasi =
                    android.widget.LinearLayout(this).apply {
                        orientation =
                            android.widget.LinearLayout.VERTICAL
                    }

                val informasiParams =
                    android.widget.LinearLayout.LayoutParams(
                        0, -2, 1f
                    ).apply {
                        marginStart = dp(14)
                    }

                val nama = TextView(this).apply {
                    text = kategori.nama
                    textSize = 15f
                    setTextColor(Color.parseColor("#203128"))
                    setTypeface(null, android.graphics.Typeface.BOLD)
                }

                val deskripsi = TextView(this).apply {
                    text = kategori.deskripsi
                    textSize = 11f
                    setTextColor(Color.parseColor("#718077"))
                    setPadding(0, dp(7), 0, 0)
                }

                informasi.addView(nama)
                informasi.addView(deskripsi)

                card.addView(informasi, informasiParams)

                // TOMBOL EDIT
                val btnEdit = TextView(this).apply {

                    text = "✎"
                    textSize = 20f
                    gravity = android.view.Gravity.CENTER
                    setTextColor(Color.parseColor("#245C36"))
                    setBackgroundResource(R.drawable.bg_category)

                    contentDescription = "Edit ${kategori.nama}"

                    setOnClickListener {
                        formKategori(kategori)
                    }
                }

                card.addView(
                    btnEdit,
                    android.widget.LinearLayout.LayoutParams(
                        dp(40), dp(44)
                    )
                )

                // TOMBOL HAPUS
                val btnHapus = TextView(this).apply {

                    text = "×"
                    textSize = 24f
                    gravity = android.view.Gravity.CENTER
                    setTextColor(Color.parseColor("#C43D3D"))

                    setBackgroundResource(R.drawable.bg_category)

                    backgroundTintList = ColorStateList.valueOf(
                        Color.parseColor("#FFF0F0")
                    )

                    contentDescription = "Hapus ${kategori.nama}"

                    setOnClickListener {
                        hapusKategori(kategori)
                    }
                }

                val hapusParams =
                    android.widget.LinearLayout.LayoutParams(
                        dp(40), dp(44)
                    ).apply {
                        marginStart = dp(5)
                    }

                card.addView(btnHapus, hapusParams)

                // MEMASUKKAN CARD KE DAFTAR
                container.addView(card, cardParams)
            }
        }


        // PENCARIAN KATEGORI OTOMATIS
        etSearch.addTextChangedListener(
            object : TextWatcher {

                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int
                ) {}

                override fun onTextChanged(
                    s: CharSequence?,
                    start: Int,
                    before: Int,
                    count: Int
                ) {
                    tampilkanKategori()
                }

                override fun afterTextChanged(
                    s: Editable?
                ) {}
            }
        )

        // TOMBOL KEMBALI
        findViewById<View>(
            R.id.btnKembaliKelolaKategori
        ).setOnClickListener {
            showAdmin()
        }

        // NAVIGASI DASHBOARD
        findViewById<View>(
            R.id.navAdminDashboard
        ).setOnClickListener {
            showAdmin()
        }

        // NAVIGASI KELOLA ALAT
        findViewById<View>(
            R.id.navAdminAlat
        ).setOnClickListener {
            showKelolaAlat()
        }

        // NAVIGASI TRANSAKSI
        findViewById<View>(
            R.id.navAdminTransaksi
        ).setOnClickListener {
            Toast.makeText(
                this,
                "Halaman transaksi belum dibuat",
                Toast.LENGTH_SHORT
            ).show()
        }
        // LANGKAH 182: aktifkan navigasi transaksi, listener lama tetap disimpan.
        findViewById<View>(R.id.navAdminTransaksi).setOnClickListener { showKelolaTransaksi() }

        // NAVIGASI PROFIL
        findViewById<View>(
            R.id.navAdminProfil
        ).setOnClickListener {

            android.app.AlertDialog.Builder(this)
                .setTitle("Profil Admin")
                .setMessage(namaAdmin)
                .setNegativeButton("Tutup", null)
                .setPositiveButton("Keluar") { _, _ ->

                    roleAdminAktif = false
                    namaAdmin = ""
                    idPelangganRiwayat = ""
                    namaProfil = ""
                    emailProfil = ""
                    noHpProfil = ""
                    alamatProfil = ""

                    showLogin()
                }
                .show()
        }

        // LANGKAH 190: navigasi ke halaman Profil Admin.
        findViewById<View>(R.id.navAdminProfil).setOnClickListener { showProfilAdmin190() }

        // TOMBOL TAMBAH KATEGORI
        listOf(
            R.id.btnTambahKategoriHeader,
            R.id.btnTambahKategori
        ).forEach { id ->

            findViewById<View>(id).setOnClickListener {
                formKategori()
            }
        }

        // MENGAMBIL DATA KATEGORI DARI API
        Thread {

            var connection: HttpURLConnection? = null

            try {

                val url = URL(
                    BASE_URL + "kategori/tampil.php"
                )

                val c = url.openConnection()
                        as HttpURLConnection

                connection = c

                c.requestMethod = "GET"
                c.connectTimeout = 10000
                c.readTimeout = 10000

                val kode = c.responseCode

                val hasil = (
                        if (kode in 200..299)
                            c.inputStream
                        else
                            c.errorStream
                        )?.bufferedReader()?.use {
                        it.readText()
                    } ?: "{}"

                val json = JSONObject(hasil)

                runOnUiThread {

                    if (isFinishing || isDestroyed ||
                        !roleAdminAktif ||
                        findViewById<View>(
                            R.id.kelolaKategoriRoot
                        ) !== root
                    ) {
                        return@runOnUiThread
                    }

                    if (kode in 200..299 &&
                        json.optBoolean("status")
                    ) {


                        val data = json.optJSONArray("data")

// MEMBERSIHKAN DATA SEBELUMNYA
                        daftarKategori.clear()

// MEMBACA DATA JSON DARI DATABASE
                        if (data != null) {

                            for (i in 0 until data.length()) {

                                val item = data.getJSONObject(i)

                                daftarKategori.add(
                                    Kategori(
                                        id = item.optString("id_kategori"),
                                        nama = item.optString("nama_kategori"),
                                        deskripsi = item.optString("deskripsi")
                                    )
                                )
                            }
                        }

                        // MENAMPILKAN CARD KATEGORI
                        tampilkanKategori()


                    } else {

                        info.text = json.optString(
                            "message",
                            "Gagal mengambil kategori"
                        )
                    }
                }

            } catch (e: Exception) {

                runOnUiThread {

                    if (!isFinishing && !isDestroyed &&
                        roleAdminAktif &&
                        findViewById<View>(
                            R.id.kelolaKategoriRoot
                        ) === root
                    ) {
                        info.text = "Gagal menghubungi server"
                    }
                }

            } finally {
                connection?.disconnect()
            }

        }.start()
    }



    // TAMBAHAN: SESSION TOKEN (HANYA DI MEMORI)
    private var sessionToken = ""

    private fun sesiBerakhir(token: String, kode: Int): Boolean {
        // Jangan mengubah halaman jika respons berasal dari sesi lama.
        if (token.isEmpty() || token != sessionToken) return true
        if (kode != 401) return false
        Toast.makeText(this, "Sesi berakhir. Silakan login kembali.", Toast.LENGTH_LONG).show()
        showLogin()
        return true
    }

    private fun hapusSesiAktif() {
        val token = sessionToken
        sessionToken = ""
        roleAdminAktif = false
        namaAdmin = ""
        idPelangganRiwayat = ""
        namaProfil = ""
        emailProfil = ""
        noHpProfil = ""
        alamatProfil = ""
        if (token.isEmpty()) return
        Thread {
            var c: HttpURLConnection? = null
            try {
                val request = URL(BASE_URL + "auth/logout.php").openConnection() as HttpURLConnection
                c = request
                request.requestMethod = "POST"
                request.connectTimeout = 10000
                request.readTimeout = 10000
                request.instanceFollowRedirects = false
                request.doOutput = true
                request.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                request.outputStream.use {
                    it.write(JSONObject().put("token", token).toString().toByteArray(Charsets.UTF_8))
                }
                val kode = request.responseCode
                val stream = if (kode in 200..299) request.inputStream else request.errorStream
                val hasil = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
                if (kode !in 200..299 || !JSONObject(hasil).optBoolean("status")) {
                    throw IllegalStateException("Logout server gagal")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && sessionToken.isEmpty()) {
                        Toast.makeText(this, "Keluar dari aplikasi. Pencabutan sesi server belum terkonfirmasi.", Toast.LENGTH_LONG).show()
                    }
                }
            } finally {
                c?.disconnect()
            }
        }.start()
    }

    // HALAMAN LOGIN
    private fun showLogin() {
        hapusSesiAktif()
        setContentView(R.layout.activity_login)

        // Tombol menuju Register
        findViewById<TextView>(R.id.tvRegister).setOnClickListener {
            showRegister()
        }

        // Ikon mata password Login
        val password = findViewById<EditText>(R.id.etPassword)
        val toggle = findViewById<TextView>(R.id.btnTogglePassword)

        var visible = false

        toggle.setOnClickListener {
            visible = !visible

            password.transformationMethod =
                if (visible)
                    HideReturnsTransformationMethod.getInstance()
                else
                    PasswordTransformationMethod.getInstance()

            toggle.text = if (visible) "◎" else "◉"
            password.setSelection(password.text.length)
        }

        // TAMBAHAN: TOMBOL MASUK
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val etEmail = findViewById<EditText>(R.id.etEmail)

        btnLogin.setOnClickListener {

            val email = etEmail.text.toString().trim()
            val pass = password.text.toString()

            if (email.isEmpty()) {
                etEmail.error = "Email wajib diisi"
                etEmail.requestFocus()
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                etEmail.error = "Format email tidak valid"
                etEmail.requestFocus()
                return@setOnClickListener
            }

            if (pass.isEmpty()) {
                password.error = "Password wajib diisi"
                password.requestFocus()
                return@setOnClickListener
            }

            btnLogin.isEnabled = false
            btnLogin.text = "MEMERIKSA..."

            loginUser(email, pass, btnLogin)
        }
    }

    // HALAMAN REGISTER
    private fun showRegister() {
        setContentView(R.layout.activity_register)

        // Tombol kembali ke Login
        findViewById<TextView>(R.id.tvGoLogin).setOnClickListener {
            showLogin()
        }

        // Ikon mata password Register
        val password =
            findViewById<EditText>(R.id.etPasswordRegister)

        val toggle =
            findViewById<TextView>(R.id.btnToggleRegisterPassword)

        var visible = false

        toggle.setOnClickListener {
            visible = !visible

            password.transformationMethod =
                if (visible)
                    HideReturnsTransformationMethod.getInstance()
                else
                    PasswordTransformationMethod.getInstance()

            toggle.text = if (visible) "◎" else "◉"
            password.setSelection(password.text.length)
        }

        // TOMBOL DAFTAR
        val etNama = findViewById<EditText>(R.id.etNama)
        val etEmail = findViewById<EditText>(R.id.etEmailRegister)
        val etNoHp = findViewById<EditText>(R.id.etNoHp)
        val btnRegister = findViewById<Button>(R.id.btnRegister)
        val tvGoLogin = findViewById<TextView>(R.id.tvGoLogin)

        btnRegister.setOnClickListener {

            val nama = etNama.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val noHp = etNoHp.text.toString().trim()
            val pass = password.text.toString()

            // VALIDASI INPUT
            if (nama.isEmpty()) {
                etNama.error = "Nama wajib diisi"
                etNama.requestFocus()
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                etEmail.error = "Email tidak valid"
                etEmail.requestFocus()
                return@setOnClickListener
            }

            if (noHp.isEmpty()) {
                etNoHp.error = "Nomor HP wajib diisi"
                etNoHp.requestFocus()
                return@setOnClickListener
            }

            if (pass.length < 8) {
                password.error = "Minimal 8 karakter"
                password.requestFocus()
                return@setOnClickListener
            }

            btnRegister.isEnabled = false
            btnRegister.text = "MEMPROSES..."
            tvGoLogin.isEnabled = false

            registerUser(
                nama,
                email,
                noHp,
                pass,
                btnRegister,
                tvGoLogin
            )
        }
    }

    // API REGISTER
    private fun registerUser(
        nama: String,
        email: String,
        noHp: String,
        password: String,
        btnRegister: Button,
        tvGoLogin: TextView
    ) {

        Thread {

            var connection: HttpURLConnection? = null

            try {

                val url = URL(BASE_URL + "auth/register.php")

                connection =
                    url.openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.doOutput = true

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=UTF-8"
                )

                // MEMBUAT DATA JSON
                val json = JSONObject()

                json.put("nama", nama)
                json.put("email", email)
                json.put("no_hp", noHp)
                json.put("password", password)

                // MENGIRIM JSON KE PHP
                connection.outputStream.use {
                    it.write(
                        json.toString().toByteArray(Charsets.UTF_8)
                    )
                }

                // MEMBACA RESPONS SERVER
                val responseCode = connection.responseCode

                val stream =
                    if (responseCode in 200..299)
                        connection.inputStream
                    else
                        connection.errorStream

                val response = stream
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: throw Exception("Respons server kosong")

                val result = JSONObject(response)

                val status = result.optBoolean("status", false)

                val message = result.optString(
                    "message",
                    "Registrasi gagal"
                )

                runOnUiThread {

                    btnRegister.isEnabled = true
                    btnRegister.text = "DAFTAR"
                    tvGoLogin.isEnabled = true

                    Toast.makeText(
                        this,
                        message,
                        Toast.LENGTH_LONG
                    ).show()

                    if (status && responseCode in 200..299) {
                        showLogin()
                    }
                }

            } catch (e: Exception) {

                runOnUiThread {

                    btnRegister.isEnabled = true
                    btnRegister.text = "DAFTAR"
                    tvGoLogin.isEnabled = true

                    Toast.makeText(
                        this,
                        "Gagal terhubung atau membaca respons server",
                        Toast.LENGTH_LONG
                    ).show()
                }

            } finally {
                connection?.disconnect()
            }

        }.start()
    }

    // TAMBAHAN: API LOGIN
    private fun loginUser(
        email: String,
        password: String,
        btnLogin: Button
    ) {

        Thread {

            var connection: HttpURLConnection? = null

            try {

                val url = URL(BASE_URL + "auth/login.php")

                connection =
                    url.openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.doOutput = true
                connection.instanceFollowRedirects = false

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=UTF-8"
                )

                // MEMBUAT DATA JSON
                val json = JSONObject()

                json.put("email", email)
                json.put("password", password)

                // MENGIRIM JSON KE PHP
                connection.outputStream.use {
                    it.write(
                        json.toString().toByteArray(Charsets.UTF_8)
                    )
                }

                // MEMBACA RESPONS SERVER
                val responseCode = connection.responseCode

                val stream =
                    if (responseCode in 200..299)
                        connection.inputStream
                    else
                        connection.errorStream

                val response = stream
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: throw Exception("Respons server kosong")

                val result = JSONObject(response)

                val status = result.optBoolean("status", false)

                val message = result.optString(
                    "message",
                    "Login gagal"
                )

                runOnUiThread {

                    btnLogin.isEnabled = true
                    btnLogin.text = "MASUK"

                    if (status && responseCode in 200..299) {

                        val data = result.getJSONObject("data")

                        val idUser = data.getString("id_user")
                        val nama = data.getString("nama")
                        val emailUser = data.getString("email")
                        val role = data.getString("role")
                        val token = data.optString("token")
                        if (!token.matches(Regex("[a-f0-9]{64}")) || role !in listOf("admin", "pelanggan")) {
                            Toast.makeText(this, "Sesi login tidak valid", Toast.LENGTH_LONG).show()
                            return@runOnUiThread
                        }
                        sessionToken = token

                        Toast.makeText(
                            this,
                            "Selamat datang $nama!",
                            Toast.LENGTH_LONG
                        ).show()

                        roleAdminAktif = role == "admin"
                        namaAdmin = if (roleAdminAktif) nama else ""
                        if (roleAdminAktif) {
                            idPelangganRiwayat = ""
                            namaProfil = ""
                            emailProfil = emailUser
                            noHpProfil = ""
                            alamatProfil = ""
                            showAdmin()
                        }
                        if (role == "pelanggan") {
                            idPelangganRiwayat = idUser
                            namaProfil = nama
                            emailProfil = emailUser
                            noHpProfil = data.optString("no_hp", "")
                            alamatProfil = data.optString("alamat", "")
                            showHome()
                        }

                        // LOGIN BERHASIL
                        // Dashboard Admin dan Pelanggan
                        // akan dibuat pada tahap berikutnya.

                    } else {

                        Toast.makeText(
                            this,
                            message,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

            } catch (e: Exception) {

                runOnUiThread {

                    btnLogin.isEnabled = true
                    btnLogin.text = "MASUK"

                    Toast.makeText(
                        this,
                        "Gagal menghubungi server",
                        Toast.LENGTH_LONG
                    ).show()
                }

            } finally {
                connection?.disconnect()
            }

        }.start()
    }

    // LANGKAH 182: API TRANSAKSI ADMIN (JSON + SESSION TOKEN)
    private fun requestTransaksiAdmin(
        endpoint: String, payload: JSONObject,
        selesai: (JSONObject?, String) -> Unit
    ) {
        val token = sessionToken
        if (!roleAdminAktif || token.isBlank()) {
            showLogin()
            return
        }
        payload.put("token", token)
        Thread {
            var koneksi: HttpURLConnection? = null
            try {
                val c = URL(BASE_URL + "transaksi/" + endpoint).openConnection() as HttpURLConnection
                koneksi = c
                c.requestMethod = "POST"
                c.connectTimeout = 15000
                c.readTimeout = 15000
                c.instanceFollowRedirects = false
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                c.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val kode = c.responseCode
                val isi = (if (kode in 200..299) c.inputStream else c.errorStream)
                    ?.bufferedReader()?.use { it.readText() } ?: "{}"
                val json = JSONObject(isi)
                val sukses = kode in 200..299 && json.optBoolean("status")
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && sessionToken == token && roleAdminAktif) {
                        if (!sesiBerakhir(token, kode)) {
                            selesai(if (sukses) json else null, json.optString("message", "Permintaan gagal"))
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && sessionToken == token && roleAdminAktif) {
                        selesai(null, "Hasil permintaan belum dapat dipastikan. Muat ulang data sebelum mencoba lagi.")
                    }
                }
            } finally {
                payload.remove("token")
                koneksi?.disconnect()
            }
        }.start()
    }

    private fun showKelolaTransaksi(filterAwal: String = "Semua", pembayaranAwal: Boolean = false) {
        if (!roleAdminAktif || sessionToken.isBlank()) {
            showLogin()
            return
        }
        setContentView(R.layout.activity_kelola_transaksi)
        val root = findViewById<View>(R.id.kelolaTransaksiRoot)
        val container = findViewById<android.widget.LinearLayout>(R.id.containerTransaksi)
        val kosong = findViewById<TextView>(R.id.tvTransaksiKosong)
        val search = findViewById<EditText>(R.id.etSearchTransaksi)
        val kembali = findViewById<View>(R.id.btnKembaliTransaksi)
        val filters = linkedMapOf(
            "Semua" to R.id.filterTransaksiSemua,
            "Menunggu" to R.id.filterTransaksiMenunggu,
            "Disetujui" to R.id.filterTransaksiDisetujui,
            "Ditolak" to R.id.filterTransaksiDitolak,
            "Sedang Disewa" to R.id.filterTransaksiDisewa,
            "Selesai" to R.id.filterTransaksiSelesai,
            "Dibatalkan" to R.id.filterTransaksiDibatalkan
        )
        val stats = mapOf(
            "total_transaksi" to R.id.tvTotalTransaksi,
            "menunggu_persetujuan" to R.id.tvMenungguTransaksi,
            "disetujui" to R.id.tvDisetujuiTransaksi,
            "menunggu_pembayaran" to R.id.tvMenungguPembayaranTransaksi
        )
        var aktif = filterAwal
        var hanyaPembayaran = pembayaranAwal
        var data = org.json.JSONArray()
        var sibuk = false
        var dimuat = false
        var pesanError = ""
        fun halamanAktif() = findViewById<View>(R.id.kelolaTransaksiRoot) === root
        fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
        val format = java.text.NumberFormat.getNumberInstance(java.util.Locale("id", "ID"))
        fun rupiah(n: Double) = "Rp${format.format(n)}"
        fun nilai(o: JSONObject, key: String): String = if (o.isNull(key)) "" else o.optString(key)
        fun detailAlat(o: JSONObject): List<JSONObject> {
            val a = o.optJSONArray("detail") ?: org.json.JSONArray()
            return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
        }
        fun teks(isi: String, ukuran: Float = 13f, warna: String = "#24352A", tebal: Boolean = false) = TextView(this).apply {
            text = isi
            textSize = ukuran
            setTextColor(Color.parseColor(warna))
            if (tebal) setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(3))
        }
        fun detailTransaksi(o: JSONObject) {
            val isi = buildString {
                append("ID: ${nilai(o, "id_penyewaan")}\n")
                append("Pelanggan: ${nilai(o, "nama_pelanggan")}\n")
                append("Email: ${nilai(o, "email")}\n")
                append("No. HP: ${nilai(o, "no_hp")}\n\n")
                detailAlat(o).forEach { a ->
                    append("${nilai(a, "nama_alat")} — ${a.optInt("jumlah")} unit\n")
                    append("${rupiah(a.optDouble("harga_perhari", 0.0))}/hari\n")
                    append("Subtotal: ${rupiah(a.optDouble("subtotal", 0.0))}\n")
                }
                append("\n${nilai(o, "tgl_mulai")} – ${nilai(o, "tgl_selesai")}\n")
                append("Durasi: ${o.optInt("durasi")} hari\n")
                append("Total: ${rupiah(o.optDouble("total_biaya", 0.0))}\n")
                append("Penyewaan: ${nilai(o, "status")}\n")
                append("Metode: ${nilai(o, "metode_pembayaran")}\n")
                append("Pembayaran: ${nilai(o, "status_pembayaran")}\n")
                append("Tanggal bayar: ${nilai(o, "tgl_bayar").ifBlank { "—" }}")
            }
            android.app.AlertDialog.Builder(this).setTitle("Detail Transaksi")
                .setMessage(isi).setPositiveButton("Tutup", null).show()
        }
        // Callback lokal untuk memuat ulang sesudah aksi, tanpa kehilangan filter.
        lateinit var muatUlang: () -> Unit
        fun aksi(o: JSONObject, label: String, statusBaru: String? = null) {
            if (sibuk || !dimuat || !halamanAktif()) return
            val id = nilai(o, "id_penyewaan")
            if (id.isBlank()) return
            val pesan = when (statusBaru) {
                null -> "Pastikan pembayaran tunai benar-benar sudah diterima sebelum mencatat Lunas."
                "Ditolak", "Dibatalkan" -> "Ubah status menjadi $statusBaru? Stok akan dikembalikan oleh server."
                "Selesai" -> "Pastikan alat sudah dikembalikan. Selesaikan penyewaan dan kembalikan stok?"
                "Sedang Disewa" -> "Pastikan alat sudah diserahkan kepada pelanggan. Mulai penyewaan?"
                else -> "Setujui pengajuan penyewaan ini?"
            }
            android.app.AlertDialog.Builder(this).setTitle(label).setMessage(pesan)
                .setNegativeButton("Batal", null).setPositiveButton("Konfirmasi") { _, _ ->
                    if (!sibuk && halamanAktif()) {
                        sibuk = true
                        kembali.isEnabled = false
                        container.removeAllViews()
                        kosong.visibility = View.VISIBLE
                        kosong.text = "Memproses transaksi..."
                        val payload = JSONObject().put("id_penyewaan", id)
                        if (statusBaru != null) payload.put("status", statusBaru)
                        requestTransaksiAdmin(if (statusBaru == null) "konfirmasi_pembayaran.php" else "ubah_status.php", payload) { _, message ->
                            if (halamanAktif()) {
                                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                                sibuk = false
                                muatUlang()
                            }
                        }
                    }
                }.show()
        }
        fun render() {
            if (sibuk) return
            container.removeAllViews()
            filters.forEach { (nama, id) ->
                findViewById<TextView>(id).apply {
                    val pilih = !hanyaPembayaran && aktif == nama
                    backgroundTintList = ColorStateList.valueOf(Color.parseColor(if (pilih) "#245C36" else "#E8F2E5"))
                    setTextColor(Color.parseColor(if (pilih) "#FFFFFF" else "#69756D"))
                }
            }
            if (!dimuat) {
                kosong.visibility = View.VISIBLE
                kosong.text = pesanError.ifBlank { "Memuat transaksi..." }
                return
            }
            val q = search.text.toString().trim()
            var jumlah = 0
            for (i in 0 until data.length()) {
                val o = data.optJSONObject(i) ?: continue
                val status = nilai(o, "status")
                val bayar = nilai(o, "status_pembayaran")
                val alat = detailAlat(o)
                if (hanyaPembayaran && !(status in listOf("Disetujui", "Sedang Disewa") && bayar == "Menunggu")) continue
                if (!hanyaPembayaran && aktif != "Semua" && aktif != status) continue
                if (!nilai(o, "nama_pelanggan").contains(q, true) && !nilai(o, "id_penyewaan").contains(q, true) && alat.none { nilai(it, "nama_alat").contains(q, true) }) continue
                jumlah++
                val card = android.widget.LinearLayout(this).apply {
                    orientation = android.widget.LinearLayout.VERTICAL
                    setBackgroundResource(R.drawable.bg_product)
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                }
                container.addView(card, android.widget.LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
                card.addView(teks(nilai(o, "nama_pelanggan"), 16f, "#24352A", true))
                card.addView(teks("Penyewaan: $status", 12f, if (status in listOf("Ditolak", "Dibatalkan")) "#B91C1C" else "#245C36", true))
                alat.forEach { a -> card.addView(teks("${nilai(a, "nama_alat")} · ${a.optInt("jumlah")} unit")) }
                card.addView(teks("${nilai(o, "tgl_mulai")} – ${nilai(o, "tgl_selesai")} · ${o.optInt("durasi")} hari", 12f, "#69756D"))
                card.addView(teks("Total: ${rupiah(o.optDouble("total_biaya", 0.0))}", 15f, "#245C36", true))
                card.addView(teks("${nilai(o, "metode_pembayaran")} · Pembayaran: $bayar", 12f))
                fun tombol(label: String, warna: String = "#245C36", klik: () -> Unit) {
                    card.addView(TextView(this).apply {
                        text = label
                        textSize = 13f
                        gravity = android.view.Gravity.CENTER
                        setTextColor(Color.WHITE)
                        setTypeface(null, android.graphics.Typeface.BOLD)
                        setBackgroundResource(R.drawable.bg_category)
                        backgroundTintList = ColorStateList.valueOf(Color.parseColor(warna))
                        minHeight = dp(44)
                        setOnClickListener { klik() }
                    }, android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
                }
                if (status == "Menunggu") {
                    tombol("Setujui") { aksi(o, "Setujui", "Disetujui") }
                    if (bayar == "Menunggu") tombol("Tolak", "#B91C1C") { aksi(o, "Tolak", "Ditolak") }
                }
                if (status in listOf("Menunggu", "Disetujui") && bayar == "Menunggu") {
                    tombol("Batalkan", "#69756D") { aksi(o, "Batalkan", "Dibatalkan") }
                }
                if (status in listOf("Disetujui", "Sedang Disewa") && bayar == "Menunggu") {
                    tombol("Konfirmasi Pembayaran") { aksi(o, "Konfirmasi Pembayaran") }
                }
                if (status == "Disetujui") tombol("Mulai Penyewaan") { aksi(o, "Mulai Penyewaan", "Sedang Disewa") }
                if (status == "Sedang Disewa" && bayar == "Lunas") tombol("Selesaikan Penyewaan") { aksi(o, "Selesaikan Penyewaan", "Selesai") }
                tombol("Detail", "#526B59") { detailTransaksi(o) }
            }
            kosong.visibility = if (jumlah == 0) View.VISIBLE else View.GONE
            kosong.text = if (hanyaPembayaran) "Tidak ada pembayaran menunggu konfirmasi" else "Tidak ada transaksi yang cocok"
        }
        muatUlang = {
            if (!sibuk && halamanAktif()) {
                sibuk = true
                dimuat = false
                kembali.isEnabled = false
                container.removeAllViews()
                kosong.visibility = View.VISIBLE
                kosong.text = "Memuat transaksi..."
                stats.values.forEach { findViewById<TextView>(it).text = "—" }
                requestTransaksiAdmin("tampil.php", JSONObject()) { json, message ->
                    if (halamanAktif()) {
                        sibuk = false
                        kembali.isEnabled = true
                        val isi = json?.optJSONObject("data")
                        val daftar = isi?.optJSONArray("transaksi")
                        val statistik = isi?.optJSONObject("statistik")
                        dimuat = daftar != null && statistik != null
                        data = daftar ?: org.json.JSONArray()
                        pesanError = if (dimuat) "" else if (json != null) "Format data transaksi tidak sesuai" else message
                        if (statistik != null) stats.forEach { (key, id) -> findViewById<TextView>(id).text = statistik.optInt(key).toString() }
                        render()
                    }
                }
            }
        }
        kembali.setOnClickListener { if (!sibuk) showAdmin() }
        filters.forEach { (nama, id) -> findViewById<View>(id).setOnClickListener { aktif = nama; hanyaPembayaran = false; render() } }
        findViewById<View>(R.id.tvMenungguPembayaranTransaksi).setOnClickListener { hanyaPembayaran = true; render() }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render() }
            override fun afterTextChanged(s: Editable?) {}
        })
        kosong.setOnClickListener { if (!sibuk && !dimuat) muatUlang() }
        muatUlang()
    }

    // LANGKAH 184: DASHBOARD ADMIN DINAMIS
    private fun muatDashboardAdmin() {
        if (!roleAdminAktif || sessionToken.isBlank()) return
        val root = findViewById<View>(R.id.adminRoot)
        val token = sessionToken
        val wadah = findViewById<android.widget.LinearLayout>(R.id.containerPengajuanTerbaru)
        fun aktif() = !isFinishing && !isDestroyed && roleAdminAktif &&
                sessionToken == token && findViewById<View>(R.id.adminRoot) === root
        fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
        fun teks(isi: String, ukuran: Float = 13f, tebal: Boolean = false) = TextView(this).apply {
            text = isi
            textSize = ukuran
            setTextColor(Color.parseColor(if (tebal) "#245C36" else "#69756D"))
            if (tebal) setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(3))
        }
        fun pesan(isi: String, ulang: Boolean = false) {
            wadah.removeAllViews()
            wadah.addView(teks(isi).apply {
                setPadding(dp(16), dp(12), dp(16), dp(12))
                if (ulang) setOnClickListener { if (aktif()) muatDashboardAdmin() }
            })
        }
        val statistik = mapOf(
            "menunggu_persetujuan" to R.id.tvPengajuanMenunggu,
            "disetujui" to R.id.tvPenyewaanDisetujui,
            "menunggu_pembayaran" to R.id.tvPembayaranMenunggu
        )
        statistik.values.forEach { findViewById<TextView>(it).text = "—" }
        findViewById<TextView>(R.id.tvTotalAlat).text = "—"
        pesan("Memuat pengajuan terbaru...")
        muatProdukPelanggan { hasil, _ ->
            if (aktif()) {
                findViewById<TextView>(R.id.tvTotalAlat).text = hasil?.size?.toString() ?: "—"
                if (hasil == null) Toast.makeText(this, "Gagal memuat total alat. Buka kembali dashboard untuk mencoba lagi.", Toast.LENGTH_SHORT).show()
            }
        }
        requestTransaksiAdmin("tampil.php", JSONObject()) { json, message ->
            if (aktif()) {
                val data = json?.optJSONObject("data")
                val angka = data?.optJSONObject("statistik")
                val daftar = data?.optJSONArray("transaksi")
                if (angka == null || daftar == null || statistik.keys.any { angka.optInt(it, -1) < 0 }) {
                    pesan(if (json == null) "$message\nKetuk untuk memuat ulang." else "Format data tidak sesuai. Ketuk untuk memuat ulang.", true)
                } else {
                    statistik.forEach { (key, id) -> findViewById<TextView>(id).text = angka.getInt(key).toString() }
                    val terbaru = (0 until daftar.length()).mapNotNull { daftar.optJSONObject(it) }
                        .filter { it.optString("status") == "Menunggu" }.take(3)
                    if (terbaru.isEmpty()) {
                        pesan("Tidak ada pengajuan menunggu persetujuan.")
                    } else {
                        wadah.removeAllViews()
                        val format = java.text.NumberFormat.getNumberInstance(java.util.Locale("id", "ID"))
                        terbaru.forEach { item ->
                            val detail = item.optJSONArray("detail") ?: org.json.JSONArray()
                            val namaAlat = (0 until detail.length()).mapNotNull { detail.optJSONObject(it) }
                                .joinToString(", ") { "${it.optString("nama_alat")} (${it.optInt("jumlah")} unit)" }
                            val card = android.widget.LinearLayout(this).apply {
                                orientation = android.widget.LinearLayout.VERTICAL
                                setBackgroundResource(R.drawable.bg_product)
                                setPadding(dp(14), dp(10), dp(14), dp(10))
                                addView(teks(item.optString("nama_pelanggan"), 15f, true))
                                addView(teks(namaAlat.ifBlank { "Detail alat tidak tersedia" }))
                                addView(teks("${item.optString("tgl_mulai")} – ${item.optString("tgl_selesai")}"))
                                addView(teks("Rp${format.format(item.optDouble("total_biaya", 0.0))} · Menunggu", 13f, true))
                                addView(teks("Lihat transaksi"))
                                setOnClickListener {
                                    if (aktif()) {
                                        showKelolaTransaksi("Menunggu")
                                        findViewById<EditText>(R.id.etSearchTransaksi).setText(item.optString("id_penyewaan"))
                                    }
                                }
                            }
                            wadah.addView(card, android.widget.LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
                        }
                    }
                }
            }
        }
    }

    // LANGKAH 190: API PROFIL ADMIN (SESSION TOKEN)
    private fun requestProfilAdmin190(
        payload: JSONObject,
        selesai: (JSONObject?, String, Int) -> Unit
    ) {
        val token = sessionToken
        if (!roleAdminAktif || token.isBlank()) {
            selesai(null, "Silakan login kembali", 401)
            return
        }
        payload.put("token", token)
        Thread {
            var koneksi: HttpURLConnection? = null
            try {
                val c = URL(BASE_URL + "auth/profil_admin.php").openConnection() as HttpURLConnection
                koneksi = c
                c.requestMethod = "POST"
                c.connectTimeout = 15000
                c.readTimeout = 15000
                c.instanceFollowRedirects = false
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                c.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val kode = c.responseCode
                val isi = (if (kode in 200..299) c.inputStream else c.errorStream)
                    ?.bufferedReader()?.use { it.readText() } ?: "{}"
                val json = JSONObject(isi)
                val sukses = kode in 200..299 && json.optBoolean("status")
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && sessionToken == token && roleAdminAktif) {
                        selesai(if (sukses) json else null, json.optString("message", "Permintaan gagal"), kode)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && sessionToken == token && roleAdminAktif) {
                        selesai(null, "Hasil permintaan belum dapat dipastikan. Periksa koneksi server.", 0)
                    }
                }
            } finally {
                payload.remove("token")
                payload.remove("password")
                payload.remove("password_baru")
                koneksi?.disconnect()
            }
        }.start()
    }

    // LANGKAH 190: HALAMAN PROFIL ADMIN
    private fun showProfilAdmin190() {
        if (!roleAdminAktif || sessionToken.isBlank()) {
            showLogin()
            return
        }
        setContentView(R.layout.activity_profil_admin)
        val root = findViewById<View>(R.id.profilAdminRoot)
        val token = sessionToken
        fun aktif() = !isFinishing && !isDestroyed && roleAdminAktif &&
                sessionToken == token && findViewById<View>(R.id.profilAdminRoot) === root
        val nama = findViewById<TextView>(R.id.tvNamaProfilAdmin)
        val email = findViewById<TextView>(R.id.tvEmailProfilAdmin)
        val hp = findViewById<TextView>(R.id.tvNoHpProfilAdmin)
        val header = findViewById<TextView>(R.id.tvNamaHeaderAdmin)
        val edit = findViewById<View>(R.id.btnEditProfilAdmin)
        val password = findViewById<View>(R.id.btnUbahPasswordAdmin)
        header.text = namaAdmin.ifBlank { "Administrator" }
        nama.text = "Memuat profil..."
        edit.isEnabled = false
        edit.alpha = 0.5f
        password.isEnabled = false
        password.alpha = 0.5f
        findViewById<View>(R.id.btnKembaliProfilAdmin).setOnClickListener { showAdmin() }
        findViewById<View>(R.id.navAdminDashboard).setOnClickListener { showAdmin() }
        findViewById<View>(R.id.navAdminAlat).setOnClickListener { showKelolaAlat() }
        findViewById<View>(R.id.navAdminTransaksi).setOnClickListener { showKelolaTransaksi() }
        findViewById<View>(R.id.navAdminProfil).setOnClickListener { showProfilAdmin190() }
        findViewById<View>(R.id.btnLogoutAdmin).setOnClickListener {
            android.app.AlertDialog.Builder(this)
                .setTitle("Keluar akun")
                .setMessage("Apakah kamu yakin ingin keluar?")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Keluar") { _, _ -> if (aktif()) showLogin() }
                .show()
        }
        requestProfilAdmin190(JSONObject().put("aksi", "tampil")) { json, pesan, kode ->
            if (aktif()) {
                if (kode == 401 || kode == 403) {
                    Toast.makeText(this, pesan, Toast.LENGTH_LONG).show()
                    showLogin()
                } else {
                    val data = json?.optJSONObject("data")
                    if (data == null || data.optString("role") != "admin") {
                        nama.text = "Gagal memuat profil. Ketuk untuk mencoba lagi."
                        nama.setOnClickListener { if (aktif()) showProfilAdmin190() }
                        Toast.makeText(this, pesan, Toast.LENGTH_LONG).show()
                    } else {
                        val namaAktif = data.optString("nama")
                        val hpAktif = data.optString("no_hp")
                        namaAdmin = namaAktif
                        header.text = namaAktif
                        nama.text = namaAktif
                        email.text = data.optString("email")
                        hp.text = hpAktif.ifBlank { "Belum tersedia" }
                        findViewById<TextView>(R.id.tvRoleProfilAdmin).text = "Administrator"
                        edit.isEnabled = true
                        edit.alpha = 1f
                        password.isEnabled = true
                        password.alpha = 1f
                        edit.setOnClickListener { if (aktif()) formProfilAdmin190(false, namaAktif, hpAktif) }
                        password.setOnClickListener { if (aktif()) formProfilAdmin190(true, namaAktif, hpAktif) }
                    }
                }
            }
        }
    }

    // LANGKAH 190: FORM EDIT PROFIL DAN UBAH KATA SANDI ADMIN
    private fun formProfilAdmin190(ubahPassword: Boolean, namaAwal: String, hpAwal: String) {
        val root = findViewById<View>(R.id.profilAdminRoot)
        val token = sessionToken
        fun aktif() = !isFinishing && !isDestroyed && roleAdminAktif &&
                sessionToken == token && findViewById<View>(R.id.profilAdminRoot) === root
        val isi = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            val p = (20 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }
        fun input(label: String, awal: String = "", tipe: Int = 1) = EditText(this).apply {
            hint = label
            inputType = tipe
            setSingleLine(true)
            setText(awal)
            isi.addView(this)
        }
        val nama = if (!ubahPassword) input("Nama lengkap", namaAwal) else null
        val hp = if (!ubahPassword) input("Nomor HP", hpAwal, 3) else null
        val lama = if (ubahPassword) input("Kata sandi lama", tipe = 129) else null
        val baru = if (ubahPassword) input("Kata sandi baru", tipe = 129) else null
        val ulang = if (ubahPassword) input("Ulangi kata sandi baru", tipe = 129) else null
        val scroll = android.widget.ScrollView(this).apply { addView(isi) }
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle(if (ubahPassword) "Ubah Kata Sandi" else "Edit Profil Admin")
            .setView(scroll)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan", null)
            .create()
        dialog.setOnDismissListener {
            lama?.text?.clear()
            baru?.text?.clear()
            ulang?.text?.clear()
        }
        dialog.setOnShowListener {
            val simpan = dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
            val batal = dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE)
            simpan.setOnClickListener {
                if (!aktif()) { dialog.dismiss(); return@setOnClickListener }
                val data = JSONObject().put("aksi", if (ubahPassword) "password" else "profil")
                if (ubahPassword) {
                    val inputLama = lama ?: return@setOnClickListener
                    val inputBaru = baru ?: return@setOnClickListener
                    val inputUlang = ulang ?: return@setOnClickListener
                    val sandiLama = inputLama.text.toString()
                    val sandiBaru = inputBaru.text.toString()
                    if (sandiLama.isEmpty()) { inputLama.error = "Wajib diisi"; return@setOnClickListener }
                    if (sandiBaru.toByteArray(Charsets.UTF_8).size !in 8..72 || sandiBaru.contains('\u0000')) {
                        inputBaru.error = "Kata sandi harus 8-72 byte"; return@setOnClickListener
                    }
                    if (sandiBaru == sandiLama) { inputBaru.error = "Harus berbeda dari kata sandi lama"; return@setOnClickListener }
                    if (sandiBaru != inputUlang.text.toString()) { inputUlang.error = "Kata sandi tidak sama"; return@setOnClickListener }
                    data.put("password", sandiLama).put("password_baru", sandiBaru)
                } else {
                    val inputNama = nama ?: return@setOnClickListener
                    val inputHp = hp ?: return@setOnClickListener
                    val n = inputNama.text.toString().trim()
                    val h = inputHp.text.toString().trim()
                    if (n.isBlank() || n.length > 100) { inputNama.error = "Nama wajib diisi, maksimal 100 karakter"; return@setOnClickListener }
                    if (!h.matches(Regex("\\+?[0-9]{8,15}"))) { inputHp.error = "Nomor HP tidak valid"; return@setOnClickListener }
                    data.put("nama", n).put("no_hp", h)
                }
                simpan.isEnabled = false
                batal.isEnabled = false
                dialog.setCancelable(false)
                dialog.setCanceledOnTouchOutside(false)
                requestProfilAdmin190(data) { json, pesan, kode ->
                    if (!aktif()) {
                        dialog.dismiss()
                    } else {
                        Toast.makeText(this, pesan, Toast.LENGTH_LONG).show()
                        when {
                            kode == 401 || kode == 403 -> { dialog.dismiss(); showLogin() }
                            json != null -> {
                                dialog.dismiss()
                                if (ubahPassword) showLogin() else showProfilAdmin190()
                            }
                            kode == 0 || kode >= 500 -> {
                                dialog.dismiss()
                                if (ubahPassword) showLogin() else showProfilAdmin190()
                            }
                            else -> {
                                simpan.isEnabled = true
                                batal.isEnabled = true
                                dialog.setCancelable(true)
                            }
                        }
                    }
                }
            }
        }
        dialog.show()
    }

}

