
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
    ]);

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
$aksi = $data["aksi"] ?? "";

// VALIDASI AKSI
if (!in_array($aksi, ["profil", "password"], true)) {

    respons(400, false, "Aksi tidak valid");
}

// VALIDASI SESSION TOKEN
try {

    $user = validasiSessionToken($conn, $token);

} catch (Throwable $e) {

    error_log("Gagal memvalidasi sesi profil");

    respons(500, false, "Terjadi kesalahan server");
}

if (!$user) {

    respons(
        401,
        false,
        "Sesi tidak valid atau sudah berakhir. Silakan login kembali."
    );
}

// MEMERIKSA ROLE
if ($user["role"] !== "pelanggan") {

    respons(403, false, "Akses tidak diizinkan");
}

$id_user = $user["id_user"];

// ======================================
// EDIT PROFIL PELANGGAN
// ======================================

if ($aksi === "profil") {

    $nama = $data["nama"] ?? "";
    $no_hp = $data["no_hp"] ?? "";
    $alamat = $data["alamat"] ?? "";

    // VALIDASI TIPE DATA
    if (
        !is_string($nama) ||
        !is_string($no_hp) ||
        !is_string($alamat)
    ) {

        respons(400, false, "Data profil tidak valid");
    }

    $nama = trim($nama);
    $no_hp = trim($no_hp);
    $alamat = trim($alamat);

    // VALIDASI NAMA
    if ($nama === "") {

        respons(400, false, "Nama wajib diisi");
    }

    if (mb_strlen($nama) > 100) {

        respons(400, false, "Nama maksimal 100 karakter");
    }

    // VALIDASI NOMOR HP
    if ($no_hp === "") {

        respons(400, false, "Nomor HP wajib diisi");
    }

    if (strlen($no_hp) > 20) {

        respons(400, false, "Nomor HP maksimal 20 karakter");
    }

    if (!preg_match('/^[0-9+() -]+$/', $no_hp)) {

        respons(400, false, "Format nomor HP tidak valid");
    }

    // VALIDASI ALAMAT
    if (strlen($alamat) > 65535) {

        respons(400, false, "Alamat terlalu panjang");
    }

    // UPDATE DATA PROFIL
    try {

        $stmt = $conn->prepare(
            "UPDATE users
             SET nama = ?,
                 no_hp = ?,
                 alamat = ?
             WHERE id_user = ?
               AND role = 'pelanggan'"
        );

        $stmt->bind_param(
            "ssss",
            $nama,
            $no_hp,
            $alamat,
            $id_user
        );

        if (!$stmt->execute()) {

            throw new RuntimeException(
                "Gagal memperbarui profil"
            );
        }

        $stmt->close();

        // MEMASTIKAN DATA PROFIL TERSIMPAN
        $stmt = $conn->prepare(
            "SELECT id_user FROM users
             WHERE id_user = ?
               AND nama = ?
               AND no_hp = ?
               AND alamat = ?
               AND role = 'pelanggan'"
        );

        $stmt->bind_param(
            "ssss",
            $id_user,
            $nama,
            $no_hp,
            $alamat
        );

        $stmt->execute();

        $tersimpan = $stmt
            ->get_result()
            ->fetch_assoc();

        $stmt->close();

        if (!$tersimpan) {

            respons(
                409,
                false,
                "Data akun berubah. Silakan login ulang"
            );
        }

        respons(
            200,
            true,
            "Profil berhasil diperbarui"
        );

    } catch (Throwable $e) {

        error_log("Gagal memperbarui profil");

        respons(
            500,
            false,
            "Profil gagal diperbarui"
        );
    }
}

// ======================================
// UBAH KATA SANDI
// ======================================

if ($aksi === "password") {

    $password = $data["password"] ?? "";

    $password_baru =
        $data["password_baru"] ?? "";

    // VALIDASI TIPE DATA
    if (
        !is_string($password) ||
        !is_string($password_baru)
    ) {

        respons(400, false, "Data kata sandi tidak valid");
    }

    if ($password === "") {

        respons(
            400,
            false,
            "Kata sandi saat ini wajib diisi"
        );
    }

    // VALIDASI PASSWORD BARU
    if (mb_strlen($password_baru) < 8) {

        respons(
            400,
            false,
            "Kata sandi baru minimal 8 karakter"
        );
    }

    if (
        strlen($password_baru) > 72 ||
        strpos($password_baru, "\0") !== false
    ) {

        respons(
            400,
            false,
            "Kata sandi baru tidak valid atau terlalu panjang"
        );
    }

    mysqli_report(
        MYSQLI_REPORT_ERROR |
        MYSQLI_REPORT_STRICT
    );

    try {

        $conn->begin_transaction();

        // MENGAMBIL PASSWORD HASH PENGGUNA
        $stmt = $conn->prepare(
            "SELECT password_hash
             FROM users
             WHERE id_user = ?
               AND role = 'pelanggan'
             FOR UPDATE"
        );

        $stmt->bind_param("s", $id_user);

        $stmt->execute();

        $akun = $stmt
            ->get_result()
            ->fetch_assoc();

        $stmt->close();

        // VERIFIKASI KATA SANDI LAMA
        if (
            !$akun ||
            !password_verify(
                $password,
                $akun["password_hash"]
            )
        ) {

            $conn->rollback();

            respons(
                401,
                false,
                "Kata sandi saat ini salah"
            );
        }

        // PASSWORD BARU HARUS BERBEDA
        if (password_verify(
            $password_baru,
            $akun["password_hash"]
        )) {

            $conn->rollback();

            respons(
                400,
                false,
                "Kata sandi baru harus berbeda dari kata sandi lama"
            );
        }

        // MEMBUAT HASH PASSWORD BARU
        $password_hash = password_hash(
            $password_baru,
            PASSWORD_DEFAULT
        );

        // UPDATE PASSWORD
        $stmt = $conn->prepare(
            "UPDATE users
             SET password_hash = ?
             WHERE id_user = ?
               AND password_hash = ?"
        );

        $stmt->bind_param(
            "sss",
            $password_hash,
            $id_user,
            $akun["password_hash"]
        );

        $stmt->execute();

        if ($stmt->affected_rows !== 1) {

            $stmt->close();

            $conn->rollback();

            respons(
                409,
                false,
                "Data akun berubah. Silakan login ulang"
            );
        }

        $stmt->close();

        // MENGHAPUS SELURUH SESI LAMA PENGGUNA
        $stmt = $conn->prepare(
            "DELETE FROM user_sessions
             WHERE id_user = ?"
        );

        $stmt->bind_param("s", $id_user);

        $stmt->execute();

        $stmt->close();

        // MENYIMPAN PERUBAHAN
        $conn->commit();

        respons(
            200,
            true,
            "Kata sandi berhasil diperbarui. Silakan login kembali."
        );

    } catch (Throwable $e) {

        $conn->rollback();

        error_log("Gagal memperbarui kata sandi");

        respons(
            500,
            false,
            "Kata sandi gagal diperbarui"
        );
    }
}
