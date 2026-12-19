
<?php

header("Content-Type: application/json; charset=UTF-8");

require_once __DIR__ . "/../koneksi.php";
require_once __DIR__ . "/../session.php";

date_default_timezone_set("Asia/Jakarta");

function respons($status, $message, $kode = 200, $data = null)
{
    http_response_code($kode);

    echo json_encode([
        "status" => $status,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE);

    exit;
}

// VALIDASI REQUEST
if ($_SERVER["REQUEST_METHOD"] !== "POST") {
    respons(false, "Metode tidak diizinkan", 405);
}

$data = json_decode(file_get_contents("php://input"), true);

if (!is_array($data)) {
    respons(false, "Data JSON tidak valid", 400);
}

$token = $data["token"] ?? "";
$aksi = $data["aksi"] ?? "";

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

$transaksiAktif = false;

try {

    // VALIDASI SESSION TOKEN
    $user = validasiSessionToken($conn, $token);

    if (!$user) {
        respons(false, "Sesi tidak valid atau telah berakhir", 401);
    }

    // VALIDASI ROLE ADMIN
    if ($user["role"] !== "admin") {
        respons(false, "Akses khusus administrator", 403);
    }

    $id_user = $user["id_user"];

    // MENGAMBIL INFORMASI PROFIL ADMIN
    if ($aksi === "tampil") {

        $stmt = $conn->prepare("
            SELECT id_user, nama, email, no_hp, role
            FROM users
            WHERE id_user = ? AND role = 'admin'
        ");

        $stmt->bind_param("s", $id_user);
        $stmt->execute();

        $hasil = $stmt->get_result()->fetch_assoc();

        $stmt->close();

        if (!$hasil) {
            respons(false, "Data admin tidak ditemukan", 404);
        }

        respons(true, "Profil admin berhasil diambil", 200, $hasil);
    }

    // EDIT PROFIL ADMIN
    if ($aksi === "profil") {

        if (!is_string($data["nama"] ?? null) ||
            !is_string($data["no_hp"] ?? null)) {
            respons(false, "Data profil tidak valid", 400);
        }

        $nama = trim($data["nama"]);
        $no_hp = trim($data["no_hp"]);

        if ($nama === "" || $no_hp === "") {
            respons(false, "Nama dan nomor HP wajib diisi", 400);
        }

        if (mb_strlen($nama, "UTF-8") > 100) {
            respons(false, "Nama maksimal 100 karakter", 400);
        }

        if (!preg_match('/^\+?[0-9]{8,15}$/D', $no_hp)) {
            respons(false, "Nomor HP tidak valid", 400);
        }

        $stmt = $conn->prepare("
            UPDATE users
            SET nama = ?, no_hp = ?
            WHERE id_user = ? AND role = 'admin'
        ");

        $stmt->bind_param("sss", $nama, $no_hp, $id_user);
        $stmt->execute();
        $stmt->close();

        respons(true, "Profil admin berhasil diperbarui");
    }

    // UBAH KATA SANDI ADMIN
    if ($aksi === "password") {

        $password = $data["password"] ?? "";
        $password_baru = $data["password_baru"] ?? "";

        if (!is_string($password) ||
            !is_string($password_baru)) {
            respons(false, "Data kata sandi tidak valid", 400);
        }

        if ($password === "" || $password_baru === "") {
            respons(false, "Kata sandi wajib diisi", 400);
        }

        if (strlen($password_baru) < 8 ||
            strlen($password_baru) > 72 ||
            strpos($password_baru, "\0") !== false) {
            respons(false, "Kata sandi baru harus 8-72 byte", 400);
        }

        $conn->begin_transaction();
        $transaksiAktif = true;

        $stmt = $conn->prepare("
            SELECT password_hash
            FROM users
            WHERE id_user = ? AND role = 'admin'
            FOR UPDATE
        ");

        $stmt->bind_param("s", $id_user);
        $stmt->execute();

        $admin = $stmt->get_result()->fetch_assoc();
        $stmt->close();

        if (!$admin ||
            !password_verify($password, $admin["password_hash"])) {

            $conn->rollback();
            $transaksiAktif = false;

            respons(false, "Kata sandi lama salah", 400);
        }

        if (password_verify($password_baru, $admin["password_hash"])) {

            $conn->rollback();
            $transaksiAktif = false;

            respons(false, "Kata sandi baru harus berbeda", 400);
        }

        $hash = password_hash($password_baru, PASSWORD_DEFAULT);

        $stmt = $conn->prepare("
            UPDATE users
            SET password_hash = ?
            WHERE id_user = ? AND role = 'admin'
        ");

        $stmt->bind_param("ss", $hash, $id_user);
        $stmt->execute();
        $stmt->close();

        // MENGHAPUS SELURUH SESSION TOKEN ADMIN
        $stmt = $conn->prepare("
            DELETE FROM user_sessions
            WHERE id_user = ?
        ");

        $stmt->bind_param("s", $id_user);
        $stmt->execute();
        $stmt->close();

        $conn->commit();
        $transaksiAktif = false;

        respons(
            true,
            "Kata sandi berhasil diubah. Silakan login kembali."
        );
    }

    respons(false, "Aksi tidak dikenal", 400);

} catch (Throwable $e) {

    if ($transaksiAktif) {
        $conn->rollback();
    }

    error_log($e->getMessage());

    respons(false, "Terjadi kesalahan pada server", 500);
}
