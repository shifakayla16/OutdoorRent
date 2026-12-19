
<?php

header("Content-Type: application/json");

require_once __DIR__ . "/../koneksi.php";
require_once __DIR__ . "/../session.php";

// VALIDASI METODE REQUEST
if ($_SERVER["REQUEST_METHOD"] !== "POST") {

    http_response_code(405);

    echo json_encode([
        "status" => false,
        "message" => "Gunakan metode POST"
    ]);

    exit;
}

// MENGAMBIL DATA JSON
$data = json_decode(
    file_get_contents("php://input"),
    true
);

$token = $data["token"] ?? "";

// VALIDASI FORMAT TOKEN
if (!is_string($token) ||
    !preg_match('/^[a-f0-9]{64}$/D', $token)) {

    http_response_code(400);

    echo json_encode([
        "status" => false,
        "message" => "Token tidak valid"
    ]);

    exit;
}

// MENGHAPUS SESSION TOKEN
try {

    if (!hapusSessionToken($conn, $token)) {
        throw new RuntimeException("Gagal menghapus sesi");
    }

    http_response_code(200);

    echo json_encode([
        "status" => true,
        "message" => "Logout berhasil"
    ]);

} catch (Throwable $e) {

    error_log("Gagal menghapus session");

    http_response_code(500);

    echo json_encode([
        "status" => false,
        "message" => "Logout gagal"
    ]);
}
