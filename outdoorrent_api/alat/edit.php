<?php

header("Content-Type: application/json; charset=UTF-8");

require_once __DIR__ . "/../koneksi.php";
require_once __DIR__ . "/../session.php";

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

// VERIFIKASI SESSION TOKEN ADMIN
$token = $_POST["token"] ?? "";

try {
    $admin = validasiSessionToken($conn, $token);
} catch (Throwable $e) {
    error_log("Gagal memvalidasi sesi admin");
    respons(500, false, "Gagal memvalidasi sesi");
}

if (!$admin) {
    respons(401, false, "Sesi tidak valid atau sudah berakhir. Silakan login kembali.");
}

if ($admin["role"] !== "admin") {
    respons(403, false, "Akses khusus admin");
}

// MENGAMBIL DATA ALAT
$id_alat = trim($_POST["id_alat"] ?? "");
$id_kategori = trim($_POST["id_kategori"] ?? "");
$nama = trim($_POST["nama_alat"] ?? "");
$deskripsi = trim($_POST["deskripsi"] ?? "");
$kondisi = trim($_POST["kondisi"] ?? "");

$kapasitas = filter_var(
    $_POST["kapasitas"] ?? "",
    FILTER_VALIDATE_INT
);

$harga = filter_var(
    $_POST["harga_perhari"] ?? "",
    FILTER_VALIDATE_INT
);

$stok = filter_var(
    $_POST["stok"] ?? "",
    FILTER_VALIDATE_INT
);

// VALIDASI DATA
if ($id_alat === "") {
    respons(400, false, "ID alat wajib diisi");
}

if ($nama === "" || mb_strlen($nama) > 100) {
    respons(400, false, "Nama alat tidak valid");
}

if ($id_kategori === "") {
    respons(400, false, "Kategori wajib dipilih");
}

if ($deskripsi === "" || strlen($deskripsi) > 65535) {
    respons(400, false, "Deskripsi tidak valid");
}

if ($kapasitas === false ||
    $kapasitas < 1 ||
    $kapasitas > 2147483647) {
    respons(400, false, "Kapasitas tidak valid");
}

if ($harga === false ||
    $harga < 1 ||
    $harga > 2147483647) {
    respons(400, false, "Harga tidak valid");
}

if ($stok === false ||
    $stok < 0 ||
    $stok > 2147483647) {
    respons(400, false, "Stok tidak valid");
}

if (!in_array($kondisi, [
    "Baik",
    "Cukup Baik",
    "Perlu Perbaikan"
], true)) {
    respons(400, false, "Kondisi alat tidak valid");
}

// MEMERIKSA KATEGORI
$stmt = mysqli_prepare(
    $conn,
    "SELECT id_kategori FROM kategori
     WHERE id_kategori = ?
     LIMIT 1"
);

mysqli_stmt_bind_param($stmt, "s", $id_kategori);
mysqli_stmt_execute($stmt);

$kategori = mysqli_fetch_assoc(
    mysqli_stmt_get_result($stmt)
);

mysqli_stmt_close($stmt);

if (!$kategori) {
    respons(400, false, "Kategori tidak ditemukan");
}

// MENCARI DATA ALAT
$stmt = mysqli_prepare(
    $conn,
    "SELECT id_alat, gambar_url
     FROM alat
     WHERE id_alat = ?
     LIMIT 1"
);

mysqli_stmt_bind_param($stmt, "s", $id_alat);
mysqli_stmt_execute($stmt);

$alat = mysqli_fetch_assoc(
    mysqli_stmt_get_result($stmt)
);

mysqli_stmt_close($stmt);

if (!$alat) {
    respons(404, false, "Alat tidak ditemukan");
}

// MEMPERTAHANKAN FOTO LAMA
$gambar_lama = $alat["gambar_url"];
$gambar_url = $gambar_lama;

$lokasi_baru = null;

// JIKA ADMIN MEMILIH FOTO BARU
if (isset($_FILES["foto"]) &&
    $_FILES["foto"]["error"] !== UPLOAD_ERR_NO_FILE) {

    $foto = $_FILES["foto"];

    if ($foto["error"] !== UPLOAD_ERR_OK) {
        respons(400, false, "Upload foto gagal");
    }

    if (!is_uploaded_file($foto["tmp_name"])) {
        respons(400, false, "File upload tidak valid");
    }

    if ($foto["size"] <= 0 ||
        $foto["size"] > 5 * 1024 * 1024) {
        respons(400, false, "Ukuran foto maksimal 5 MB");
    }

    // MEMERIKSA FORMAT ASLI
    $finfo = finfo_open(FILEINFO_MIME_TYPE);

    $mime = finfo_file(
        $finfo,
        $foto["tmp_name"]
    );

    finfo_close($finfo);

    $format = [
        "image/jpeg" => "jpg",
        "image/png" => "png"
    ];

    if (!isset($format[$mime])) {
        respons(400, false, "Foto harus JPG atau PNG");
    }

    $infoGambar = @getimagesize($foto["tmp_name"]);

    if (!$infoGambar ||
        $infoGambar["mime"] !== $mime ||
        $infoGambar[0] > 6000 ||
        $infoGambar[1] > 6000 ||
        $infoGambar[0] * $infoGambar[1] > 12000000) {
        respons(400, false, "Resolusi gambar tidak valid");
    }

    $folder = __DIR__ . "/../uploads/alat/";

    if (!is_dir($folder)) {
        respons(500, false, "Folder upload belum tersedia");
    }

    // MEMBUAT NAMA FOTO BARU
    $nama_file = bin2hex(random_bytes(16))
        . "." . $format[$mime];

    $lokasi_baru = $folder . $nama_file;

    // MEMPROSES ULANG GAMBAR
    $gambar = $mime === "image/jpeg"
        ? @imagecreatefromjpeg($foto["tmp_name"])
        : @imagecreatefrompng($foto["tmp_name"]);

    if (!$gambar) {
        respons(400, false, "Foto tidak dapat diproses");
    }

    if ($mime === "image/png") {
        imagealphablending($gambar, false);
        imagesavealpha($gambar, true);
    }

    $berhasil = $mime === "image/jpeg"
        ? imagejpeg($gambar, $lokasi_baru, 90)
        : imagepng($gambar, $lokasi_baru, 6);

    imagedestroy($gambar);

    if (!$berhasil) {

        if (is_file($lokasi_baru)) {
            unlink($lokasi_baru);
        }

        respons(500, false, "Gagal menyimpan foto");
    }

    $gambar_url = "uploads/alat/" . $nama_file;
}

// MEMPERBARUI DATA ALAT
try {

    $sql = "UPDATE alat SET
                id_kategori = ?,
                nama_alat = ?,
                deskripsi = ?,
                kapasitas = ?,
                harga_perhari = ?,
                kondisi = ?,
                stok = ?,
                gambar_url = ?
            WHERE id_alat = ?";

    $stmt = mysqli_prepare($conn, $sql);

    if (!$stmt) {
        throw new Exception("Prepare gagal");
    }

    mysqli_stmt_bind_param(
        $stmt,
        "sssidsiss",
        $id_kategori,
        $nama,
        $deskripsi,
        $kapasitas,
        $harga,
        $kondisi,
        $stok,
        $gambar_url,
        $id_alat
    );

    if (!mysqli_stmt_execute($stmt)) {
        throw new Exception("Update gagal");
    }

    mysqli_stmt_close($stmt);

} catch (Throwable $e) {

    // HAPUS FOTO BARU JIKA UPDATE GAGAL
    if ($lokasi_baru !== null &&
        is_file($lokasi_baru)) {

        unlink($lokasi_baru);
    }

    respons(500, false, "Gagal memperbarui data alat");
}

mysqli_close($conn);

// RESPONS BERHASIL
respons(
    200,
    true,
    "Alat berhasil diperbarui",
    [
        "id_alat" => $id_alat,
        "gambar_url" => $gambar_url
    ]
);
