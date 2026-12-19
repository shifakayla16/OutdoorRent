
<?php

header("Content-Type: application/json; charset=UTF-8");

require_once "../koneksi.php";
require_once __DIR__ . "/../session.php";

// Hanya menerima POST
if ($_SERVER["REQUEST_METHOD"] !== "POST") {
    http_response_code(405);
    echo json_encode([
        "status" => false,
        "message" => "Gunakan metode POST"
    ]);
    exit;
}

// Membaca JSON
$data = json_decode(file_get_contents("php://input"), true);

if (!is_array($data)) {
    http_response_code(400);
    echo json_encode([
        "status" => false,
        "message" => "Format JSON tidak valid"
    ]);
    exit;
}

// Mengambil data
$email = trim($data["email"] ?? "");
$password = $data["password"] ?? "";

// Validasi
if ($email === "" || $password === "") {
    http_response_code(400);
    echo json_encode([
        "status" => false,
        "message" => "Email dan password wajib diisi"
    ]);
    exit;
}

// Mencari pengguna
// TAMBAHAN: no_hp dan alamat untuk profil pelanggan
$sql = "SELECT id_user, nama, email, role, password_hash,
               no_hp, alamat
        FROM users
        WHERE email = ?
        LIMIT 1";

$stmt = mysqli_prepare($conn, $sql);

if (!$stmt) {
    http_response_code(500);
    echo json_encode([
        "status" => false,
        "message" => "Terjadi kesalahan server"
    ]);
    exit;
}

mysqli_stmt_bind_param($stmt, "s", $email);
mysqli_stmt_execute($stmt);

$result = mysqli_stmt_get_result($stmt);
$user = mysqli_fetch_assoc($result);

// Memeriksa password
if (!$user || !password_verify(
    $password,
    $user["password_hash"]
)) {
    http_response_code(401);
    echo json_encode([
        "status" => false,
        "message" => "Email atau password salah"
    ]);
    exit;
}

// MEMBUAT SESSION TOKEN SETELAH LOGIN BERHASIL
try {

    $token = buatSessionToken(
        $conn,
        $user["id_user"]
    );

} catch (Throwable $e) {

    error_log("Gagal membuat session login");

    http_response_code(500);

    echo json_encode([
        "status" => false,
        "message" => "Gagal membuat sesi login",
        "data" => null
    ]);

    exit;
}

// Login berhasil
http_response_code(200);

echo json_encode([
    "status" => true,
    "message" => "Login berhasil",
    "data" => [
        "id_user" => $user["id_user"],
        "nama" => $user["nama"],
        "email" => $user["email"],
        "role" => $user["role"],
        "token" => $token,

        // TAMBAHAN: DATA PROFIL PELANGGAN
        "no_hp" => $user["no_hp"],
        "alamat" => $user["alamat"]
    ]
]);

mysqli_stmt_close($stmt);
mysqli_close($conn);

?>
