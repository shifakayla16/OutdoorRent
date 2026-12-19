
<?php

header("Content-Type: application/json; charset=UTF-8");

require_once __DIR__ . "/../koneksi.php";
// TAMBAHAN AUTENTIKASI SESSION TOKEN
require_once __DIR__ . "/../session.php";

date_default_timezone_set("Asia/Jakarta");

function respons($status, $message, $kode = 200, $data = null) {

    http_response_code($kode);

    echo json_encode([
        "status" => $status,
        "message" => $message,
        "data" => $data
    ]);

    exit;
}

// VALIDASI METODE REQUEST
if ($_SERVER["REQUEST_METHOD"] !== "POST") {

    respons(false, "Gunakan metode POST", 405);
}

// MENERIMA DATA JSON DARI ANDROID
$input = json_decode(
    file_get_contents("php://input"),
    true
);

if (!is_array($input)) {

    respons(false, "Data JSON tidak valid", 400);
}

// DATA PENGAJUAN PENYEWAAN
// MENGAMBIL SESSION TOKEN
$token = $input["token"] ?? "";
$id_alat = trim($input["id_alat"] ?? "");

$tgl_mulai = trim($input["tgl_mulai"] ?? "");
$tgl_selesai = trim($input["tgl_selesai"] ?? "");

$jumlah = filter_var(
    $input["jumlah"] ?? null,
    FILTER_VALIDATE_INT
);

$metode = trim($input["metode_pembayaran"] ?? "");


// VALIDASI DATA WAJIB
if (
    $id_alat === "" ||
    $tgl_mulai === "" ||
    $tgl_selesai === "" ||
    $jumlah === false ||
    $jumlah < 1
) {

    respons(false, "Lengkapi data penyewaan", 400);
}


// VALIDASI METODE PEMBAYARAN
if (!in_array($metode, ["COD", "Bayar di Tempat"], true)) {

    respons(false, "Metode pembayaran tidak valid", 400);
}



// VALIDASI SESSION TOKEN PELANGGAN
try {

    $user = validasiSessionToken($conn, $token);

} catch (Throwable $e) {

    error_log("Gagal memvalidasi sesi pelanggan");

    respons(false, "Gagal memvalidasi sesi", 500);
}

// MEMERIKSA KEABSAHAN SESI
if (!$user) {

    respons(
        false,
        "Sesi tidak valid atau sudah berakhir. Silakan login kembali.",
        401
    );
}
// MEMERIKSA ROLE PELANGGAN
if ($user["role"] !== "pelanggan") {

    respons(false, "Akses hanya untuk pelanggan", 403);
}

// MENYIMPAN IDENTITAS PELANGGAN
$id_user = $user["id_user"];

$nama_pelanggan = $user["nama"];


// VALIDASI FORMAT TANGGAL
$mulai = DateTime::createFromFormat("!Y-m-d", $tgl_mulai);

$selesai = DateTime::createFromFormat("!Y-m-d", $tgl_selesai);

if (
    !$mulai ||
    !$selesai ||
    $mulai->format("Y-m-d") !== $tgl_mulai ||
    $selesai->format("Y-m-d") !== $tgl_selesai
) {

    respons(false, "Format tanggal tidak valid", 400);
}

// TANGGAL HARI INI
$hari_ini = new DateTime("today");

// TANGGAL MULAI TIDAK BOLEH SEBELUM HARI INI
if ($mulai < $hari_ini) {

    respons(false, "Tanggal mulai tidak boleh sebelum hari ini", 400);
}

// TANGGAL SELESAI HARUS SETELAH TANGGAL MULAI
if ($selesai <= $mulai) {

    respons(false, "Tanggal pengembalian harus setelah tanggal mulai", 400);
}

// MENGHITUNG DURASI PENYEWAAN
$durasi = (int) $mulai->diff($selesai)->days;


// MENGAMBIL DATA ALAT DARI MYSQL
$stmt = $conn->prepare(
    "SELECT id_alat, nama_alat, harga_perhari, kondisi, stok
     FROM alat
     WHERE id_alat = ?
     LIMIT 1"
);

$stmt->bind_param("s", $id_alat);

$stmt->execute();

$hasil = $stmt->get_result();

$alat = $hasil->fetch_assoc();

$stmt->close();

// MEMERIKSA KEBERADAAN ALAT
if (!$alat) {

    respons(false, "Alat tidak ditemukan", 404);
}

// MEMERIKSA KONDISI ALAT
if (strcasecmp($alat["kondisi"], "Perlu Perbaikan") === 0) {

    respons(false, "Alat sedang dalam perbaikan", 409);
}

// MEMERIKSA KETERSEDIAAN STOK
if ((int) $alat["stok"] <= 0) {

    respons(false, "Stok alat habis", 409);
}

// MEMERIKSA JUMLAH PENYEWAAN
if ($jumlah > (int) $alat["stok"]) {

    respons(false, "Jumlah penyewaan melebihi stok", 409);
}

// MENYIMPAN INFORMASI ALAT
$nama_alat = $alat["nama_alat"];

$harga_perhari = $alat["harga_perhari"];

$stok_alat = (int) $alat["stok"];


// VALIDASI HARGA SEWA
if (!is_numeric($harga_perhari) || $harga_perhari <= 0) {

    respons(false, "Harga sewa tidak valid", 409);
}

// MENGHITUNG SUBTOTAL PENYEWAAN
$subtotal = round(
    $harga_perhari * $durasi * $jumlah,
    2
);

// MENGHITUNG TOTAL BIAYA
$total_biaya = $subtotal;

// VALIDASI TOTAL BIAYA
if (
    $total_biaya <= 0 ||
    $total_biaya > 9999999999.99
) {

    respons(false, "Total biaya penyewaan tidak valid", 400);
}


// MEMBUAT ID TRANSAKSI
$id_penyewaan = bin2hex(random_bytes(16));

$id_detail = bin2hex(random_bytes(16));

$id_pembayaran = bin2hex(random_bytes(16));

// STATUS AWAL TRANSAKSI
$status_penyewaan = "Menunggu";

$status_pembayaran = "Menunggu";



 // MEMULAI TRANSAKSI DATABASE
mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

try {

    $conn->begin_transaction();

    // PENGUNCIAN DATA ALAT
    $stmt = $conn->prepare(
        "SELECT nama_alat, harga_perhari, kondisi, stok
         FROM alat
         WHERE id_alat = ?
         FOR UPDATE"
    );

    $stmt->bind_param("s", $id_alat);

    $stmt->execute();

    $alat = $stmt->get_result()->fetch_assoc();

    $stmt->close();

    // VALIDASI ULANG KETERSEDIAAN ALAT
    if (
        !$alat ||
        strcasecmp($alat["kondisi"], "Perlu Perbaikan") === 0 ||
        $jumlah > (int) $alat["stok"]
    ) {

        $conn->rollback();

        respons(false, "Alat tidak tersedia", 409);
    }

    // MEMPERBARUI DATA HARGA
    $nama_alat = $alat["nama_alat"];

    $harga_perhari = $alat["harga_perhari"];

    $subtotal = round(
        $harga_perhari * $durasi * $jumlah,
        2
    );

    $total_biaya = $subtotal;

    if (
        $harga_perhari <= 0 ||
        $total_biaya <= 0 ||
        $total_biaya > 9999999999.99
    ) {

        $conn->rollback();

        respons(false, "Total biaya tidak valid", 400);
    }

    // PENYIMPANAN DATA PENYEWAAN

    $stmt = $conn->prepare(
        "INSERT INTO penyewaan (
            id_penyewaan,
            id_user,
            tgl_mulai,
            tgl_selesai,
            total_biaya,
            status
        ) VALUES (?, ?, ?, ?, ?, ?)"
    );

    $stmt->bind_param(
        "ssssds",
        $id_penyewaan,
        $id_user,
        $tgl_mulai,
        $tgl_selesai,
        $total_biaya,
        $status_penyewaan
    );

    $stmt->execute();

    $stmt->close();


    // PENYIMPANAN DETAIL PENYEWAAN

    $stmt = $conn->prepare(
        "INSERT INTO detail_penyewaan (
            id_detail,
            id_penyewaan,
            id_alat,
            nama_alat,
            harga_perhari,
            jumlah,
            subtotal
        ) VALUES (?, ?, ?, ?, ?, ?, ?)"
    );

    $stmt->bind_param(
        "ssssdid",
        $id_detail,
        $id_penyewaan,
        $id_alat,
        $nama_alat,
        $harga_perhari,
        $jumlah,
        $subtotal
    );

    $stmt->execute();

    $stmt->close();


    // PENYIMPANAN DATA PEMBAYARAN

    $stmt = $conn->prepare(
        "INSERT INTO pembayaran (
            id_pembayaran,
            id_penyewaan,
            metode_pembayaran,
            jumlah_bayar,
            status_pembayaran
        ) VALUES (?, ?, ?, ?, ?)"
    );

    $stmt->bind_param(
        "sssds",
        $id_pembayaran,
        $id_penyewaan,
        $metode,
        $total_biaya,
        $status_pembayaran
    );

    $stmt->execute();

    $stmt->close();


    // MENCADANGKAN STOK ALAT
    $stmt = $conn->prepare(
        "UPDATE alat
         SET stok = stok - ?
         WHERE id_alat = ?
         AND stok >= ?"
    );

    $stmt->bind_param(
        "isi",
        $jumlah,
        $id_alat,
        $jumlah
    );

    $stmt->execute();

    if ($stmt->affected_rows !== 1) {

        $stmt->close();

        $conn->rollback();

        respons(false, "Stok alat tidak mencukupi", 409);
    }

    $stmt->close();



    // MENYIMPAN TRANSAKSI SECARA PERMANEN
    $conn->commit();

    // RESPONS PENGAJUAN BERHASIL
    respons(
        true,
        "Pengajuan penyewaan berhasil dikirim",
        201,
        [
            "id_penyewaan" => $id_penyewaan,
            "id_pembayaran" => $id_pembayaran,
            "nama_alat" => $nama_alat,
            "tgl_mulai" => $tgl_mulai,
            "tgl_selesai" => $tgl_selesai,
            "durasi" => $durasi,
            "jumlah" => $jumlah,
            "total_biaya" => $total_biaya,
            "metode_pembayaran" => $metode,
            "status" => $status_penyewaan,
            "status_pembayaran" => $status_pembayaran,
            "stok_tersisa" => (int) $alat["stok"] - $jumlah
        ]
    );
} catch (Throwable $e) {

    $conn->rollback();

    error_log($e->getMessage());

    respons(false, "Gagal memproses penyewaan", 500);
}
