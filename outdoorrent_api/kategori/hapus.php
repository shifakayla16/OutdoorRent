<?php

header("Content-Type: application/json; charset=UTF-8");

require_once __DIR__ . "/../koneksi.php";
require_once __DIR__ . "/../session.php";

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

// FUNGSI RESPONS JSON
function respons($kode, $status, $message) {

    http_response_code($kode);

    echo json_encode([
        "status" => $status,
        "message" => $message
    ], JSON_UNESCAPED_UNICODE);

    exit;
}

// HANYA MENERIMA POST
if ($_SERVER["REQUEST_METHOD"] !== "POST") {
    respons(405, false, "Gunakan metode POST");
}

// MEMBACA DATA JSON
$data = json_decode(
    file_get_contents("php://input"),
    true
);

if (!is_array($data)) {
    respons(400, false, "Format JSON tidak valid");
}

// MENGAMBIL DATA
$token = $data["token"] ?? "";

if (!is_string($data["id_kategori"] ?? "")) {
    respons(400, false, "Data kategori tidak valid");
}

$id_kategori = trim($data["id_kategori"] ?? "");

// VALIDASI DATA
if (!is_string($token) || !preg_match('/^[a-f0-9]{64}$/D', $token)) {
    respons(401, false, "Autentikasi admin diperlukan");
}

if ($id_kategori === "") {
    respons(400, false, "ID kategori wajib diisi");
}

$transaksiAktif = false;

try {

    // VERIFIKASI SESSION TOKEN ADMIN
    $admin = validasiSessionToken($conn, $token);

    if (!$admin) {
        respons(401, false, "Sesi tidak valid atau sudah berakhir. Silakan login kembali.");
    }

    if ($admin["role"] !== "admin") {
        respons(403, false, "Akses khusus admin");
    }

    // MEMULAI TRANSAKSI DATABASE
    mysqli_begin_transaction($conn);
    $transaksiAktif = true;

    // MEMERIKSA KEBERADAAN KATEGORI
    $stmt = mysqli_prepare(
        $conn,
        "SELECT id_kategori
         FROM kategori
         WHERE id_kategori = ?
         FOR UPDATE"
    );

    mysqli_stmt_bind_param(
        $stmt,
        "s",
        $id_kategori
    );

    mysqli_stmt_execute($stmt);

    $kategori = mysqli_fetch_assoc(
        mysqli_stmt_get_result($stmt)
    );

    mysqli_stmt_close($stmt);

    if (!$kategori) {

        mysqli_rollback($conn);

        respons(404, false, "Kategori tidak ditemukan");
    }

    // MEMERIKSA ALAT DALAM KATEGORI
    $stmt = mysqli_prepare(
        $conn,
        "SELECT id_alat
         FROM alat
         WHERE id_kategori = ?
         LIMIT 1"
    );

    mysqli_stmt_bind_param(
        $stmt,
        "s",
        $id_kategori
    );

    mysqli_stmt_execute($stmt);

    $alat = mysqli_fetch_assoc(
        mysqli_stmt_get_result($stmt)
    );

    mysqli_stmt_close($stmt);

    // KATEGORI YANG MASIH DIGUNAKAN
    // TIDAK BOLEH DIHAPUS
    if ($alat) {

        mysqli_rollback($conn);

        respons(
            409,
            false,
            "Kategori tidak dapat dihapus karena masih memiliki alat"
        );
    }

    // MENGHAPUS KATEGORI
    $stmt = mysqli_prepare(
        $conn,
        "DELETE FROM kategori
         WHERE id_kategori = ?"
    );

    mysqli_stmt_bind_param(
        $stmt,
        "s",
        $id_kategori
    );

    if (!mysqli_stmt_execute($stmt)) {
        throw new Exception("Penghapusan gagal");
    }

    if (mysqli_stmt_affected_rows($stmt) !== 1) {
        throw new Exception("Kategori tidak terhapus");
    }

    mysqli_stmt_close($stmt);

    // MENYIMPAN PERUBAHAN
    mysqli_commit($conn);
    $transaksiAktif = false;

} catch (Throwable $e) {

    if ($transaksiAktif) {
        mysqli_rollback($conn);
    }

    respons(500, false, "Gagal menghapus kategori");
}

mysqli_close($conn);

// RESPONS BERHASIL
respons(
    200,
    true,
    "Kategori berhasil dihapus"
);
