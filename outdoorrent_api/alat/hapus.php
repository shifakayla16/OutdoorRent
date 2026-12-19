<?php

header("Content-Type: application/json; charset=UTF-8");

require_once __DIR__ . "/../koneksi.php";
require_once __DIR__ . "/../session.php";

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

// MEMBACA JSON
$data = json_decode(
    file_get_contents("php://input"),
    true
);

if (!is_array($data)) {
    respons(400, false, "Format JSON tidak valid");
}

// MENGAMBIL DATA
$token = $data["token"] ?? "";
$id_alat = $data["id_alat"] ?? "";

if (!is_string($id_alat) || trim($id_alat) === "") {
    respons(400, false, "ID alat wajib diisi");
}
$id_alat = trim($id_alat);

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

    // MEMERIKSA KEBERADAAN ALAT
    $stmt = mysqli_prepare(
        $conn,
        "SELECT id_alat, nama_alat
         FROM alat
         WHERE id_alat = ?
         FOR UPDATE"
    );

    mysqli_stmt_bind_param(
        $stmt,
        "s",
        $id_alat
    );

    mysqli_stmt_execute($stmt);

    $alat = mysqli_fetch_assoc(
        mysqli_stmt_get_result($stmt)
    );

    mysqli_stmt_close($stmt);

    if (!$alat) {

        mysqli_rollback($conn);

        respons(404, false, "Alat tidak ditemukan");
    }

    // MEMERIKSA RIWAYAT PENYEWAAN
    $stmt = mysqli_prepare(
        $conn,
        "SELECT id_detail
         FROM detail_penyewaan
         WHERE id_alat = ?
         LIMIT 1"
    );

    mysqli_stmt_bind_param(
        $stmt,
        "s",
        $id_alat
    );

    mysqli_stmt_execute($stmt);

    $riwayat = mysqli_fetch_assoc(
        mysqli_stmt_get_result($stmt)
    );

    mysqli_stmt_close($stmt);

    // ALAT YANG MEMILIKI RIWAYAT TIDAK BOLEH DIHAPUS
    if ($riwayat) {

        mysqli_rollback($conn);

        respons(
            409,
            false,
            "Alat tidak dapat dihapus karena memiliki riwayat penyewaan"
        );
    }

    // MENGHAPUS DATA ALAT
    $stmt = mysqli_prepare(
        $conn,
        "DELETE FROM alat WHERE id_alat = ?"
    );

    mysqli_stmt_bind_param(
        $stmt,
        "s",
        $id_alat
    );

    if (!mysqli_stmt_execute($stmt)) {
        throw new Exception("Penghapusan gagal");
    }

    if (mysqli_stmt_affected_rows($stmt) !== 1) {
        throw new Exception("Data tidak terhapus");
    }

    mysqli_stmt_close($stmt);

    // MENYIMPAN PERUBAHAN
    mysqli_commit($conn);
    $transaksiAktif = false;

} catch (Throwable $e) {

    if ($transaksiAktif) {
        mysqli_rollback($conn);
    }

    respons(500, false, "Gagal menghapus alat");
}

mysqli_close($conn);

// RESPONS BERHASIL
respons(
    200,
    true,
    "Alat berhasil dihapus"
);
