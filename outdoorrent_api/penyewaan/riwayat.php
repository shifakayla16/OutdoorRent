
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

// MENERIMA DATA JSON
$input = json_decode(
    file_get_contents("php://input"),
    true
);

if (!is_array($input)) {

    respons(false, "Data JSON tidak valid", 400);
}

// MENGAMBIL SESSION TOKEN
$token = $input["token"] ?? "";

// VALIDASI SESSION TOKEN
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


// VALIDASI ROLE PELANGGAN
if ($user["role"] !== "pelanggan") {

    respons(false, "Akses hanya untuk pelanggan", 403);
}

// IDENTITAS PELANGGAN
$id_user = $user["id_user"];



// MENGAMBIL DATA RIWAYAT PENYEWAAN
$stmt = $conn->prepare(
    "SELECT
        p.id_penyewaan,
        p.tgl_mulai,
        p.tgl_selesai,
        DATEDIFF(p.tgl_selesai, p.tgl_mulai) AS durasi,
        p.total_biaya,
        p.status,
        p.created_at,
        d.id_alat,
        d.nama_alat,
        d.harga_perhari,
        d.jumlah,
        d.subtotal,
        a.gambar_url,
        b.metode_pembayaran,
        b.status_pembayaran
     FROM penyewaan p
     INNER JOIN detail_penyewaan d
        ON p.id_penyewaan = d.id_penyewaan
     LEFT JOIN alat a
        ON d.id_alat = a.id_alat
     LEFT JOIN pembayaran b
        ON p.id_penyewaan = b.id_penyewaan
     WHERE p.id_user = ?
     ORDER BY p.created_at DESC"
);

$stmt->bind_param("s", $id_user);

$stmt->execute();

$hasil = $stmt->get_result();



// MENAMPUNG DATA RIWAYAT
$daftar_riwayat = [];

while ($row = $hasil->fetch_assoc()) {

    $row["durasi"] = (int) $row["durasi"];

    $row["jumlah"] = (int) $row["jumlah"];

    $row["harga_perhari"] = (float) $row["harga_perhari"];

    $row["subtotal"] = (float) $row["subtotal"];

    $row["total_biaya"] = (float) $row["total_biaya"];

    $row["gambar_url"] = $row["gambar_url"] ?? "";

    $daftar_riwayat[] = $row;
}

$stmt->close();

// RESPONS JSON RIWAYAT PENYEWAAN
respons(
    true,
    "Riwayat penyewaan berhasil diambil",
    200,
    $daftar_riwayat
);

