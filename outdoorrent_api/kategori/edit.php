<?php

header("Content-Type: application/json; charset=UTF-8");

require_once __DIR__ . "/../koneksi.php";
require_once __DIR__ . "/../session.php";

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

// FUNGSI RESPONS JSON
function respons($kode, $status, $message, $data = null) {

    http_response_code($kode);

    echo json_encode([
        "status" => $status,
        "message" => $message,
        "data" => $data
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

if (!is_string($data["nama_kategori"] ?? "")) {
    respons(400, false, "Data kategori tidak valid");
}

$nama_kategori = trim($data["nama_kategori"] ?? "");

if (!is_string($data["deskripsi"] ?? "")) {
    respons(400, false, "Data kategori tidak valid");
}

$deskripsi = trim($data["deskripsi"] ?? "");

// VALIDASI AUTENTIKASI
if (!is_string($token) || !preg_match('/^[a-f0-9]{64}$/D', $token)) {
    respons(401, false, "Autentikasi admin diperlukan");
}

try {

    // VERIFIKASI SESSION TOKEN ADMIN
    $admin = validasiSessionToken($conn, $token);

    if (!$admin) {
        respons(401, false, "Sesi tidak valid atau sudah berakhir. Silakan login kembali.");
    }

    if ($admin["role"] !== "admin") {
        respons(403, false, "Akses khusus admin");
    }

    // VALIDASI DATA KATEGORI
    if ($id_kategori === "") {
        respons(400, false, "ID kategori wajib diisi");
    }

    if ($nama_kategori === "" ||
        mb_strlen($nama_kategori) > 100) {

        respons(400, false, "Nama kategori tidak valid");
    }

    if (strlen($deskripsi) > 65535) {
        respons(400, false, "Deskripsi terlalu panjang");
    }

    // MEMERIKSA KEBERADAAN KATEGORI
    $stmt = mysqli_prepare(
        $conn,
        "SELECT id_kategori
         FROM kategori
         WHERE id_kategori = ?
         LIMIT 1"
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
        respons(404, false, "Kategori tidak ditemukan");
    }

    // MEMERIKSA DUPLIKAT NAMA KATEGORI
    $stmt = mysqli_prepare(
        $conn,
        "SELECT id_kategori
         FROM kategori
         WHERE LOWER(nama_kategori) = LOWER(?)
         AND id_kategori != ?
         LIMIT 1"
    );

    mysqli_stmt_bind_param(
        $stmt,
        "ss",
        $nama_kategori,
        $id_kategori
    );

    mysqli_stmt_execute($stmt);

    $duplikat = mysqli_fetch_assoc(
        mysqli_stmt_get_result($stmt)
    );

    mysqli_stmt_close($stmt);

    if ($duplikat) {
        respons(409, false, "Nama kategori sudah digunakan");
    }

    // MEMPERBARUI DATA KATEGORI
    $stmt = mysqli_prepare(
        $conn,
        "UPDATE kategori SET
            nama_kategori = ?,
            deskripsi = ?
         WHERE id_kategori = ?"
    );

    mysqli_stmt_bind_param(
        $stmt,
        "sss",
        $nama_kategori,
        $deskripsi,
        $id_kategori
    );

    if (!mysqli_stmt_execute($stmt)) {
        throw new Exception("Update gagal");
    }

    mysqli_stmt_close($stmt);

} catch (Throwable $e) {

    respons(500, false, "Gagal memperbarui kategori");
}

mysqli_close($conn);

// RESPONS BERHASIL
respons(
    200,
    true,
    "Kategori berhasil diperbarui",
    [
        "id_kategori" => $id_kategori,
        "nama_kategori" => $nama_kategori,
        "deskripsi" => $deskripsi
    ]
);
