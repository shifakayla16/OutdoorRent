
<?php

header("Content-Type: application/json; charset=UTF-8");

require_once "../koneksi.php";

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
$nama = trim($data["nama"] ?? "");
$email = trim($data["email"] ?? "");
$no_hp = trim($data["no_hp"] ?? "");
$password = $data["password"] ?? "";

// Validasi
if ($nama === "" || $email === "" ||
    $no_hp === "" || $password === "") {
    http_response_code(400);
    echo json_encode([
        "status" => false,
        "message" => "Semua kolom wajib diisi"
    ]);
    exit;
}

if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
    http_response_code(400);
    echo json_encode([
        "status" => false,
        "message" => "Format email tidak valid"
    ]);
    exit;
}

if (strlen($password) < 8) {
    http_response_code(400);
    echo json_encode([
        "status" => false,
        "message" => "Password minimal 8 karakter"
    ]);
    exit;
}

// Membuat ID dan hash password
$id_user = bin2hex(random_bytes(16));
$password_hash = password_hash($password, PASSWORD_DEFAULT);
$role = "pelanggan";
$alamat = "";

// Menyimpan data
$sql = "INSERT INTO users
(id_user, nama, email, role, no_hp, alamat, password_hash)
VALUES (?, ?, ?, ?, ?, ?, ?)";

$stmt = mysqli_prepare($conn, $sql);

if (!$stmt) {
    http_response_code(500);
    echo json_encode([
        "status" => false,
        "message" => "Gagal menyiapkan query"
    ]);
    exit;
}

mysqli_stmt_bind_param(
    $stmt,
    "sssssss",
    $id_user,
    $nama,
    $email,
    $role,
    $no_hp,
    $alamat,
    $password_hash
);

if (mysqli_stmt_execute($stmt)) {
    http_response_code(201);

    echo json_encode([
        "status" => true,
        "message" => "Registrasi berhasil",
        "data" => [
            "id_user" => $id_user,
            "nama" => $nama,
            "email" => $email,
            "role" => $role
        ]
    ]);
} else {
    if (mysqli_errno($conn) == 1062) {
        http_response_code(409);
        $message = "Email sudah terdaftar";
    } else {
        http_response_code(500);
        $message = "Registrasi gagal";
    }

    echo json_encode([
        "status" => false,
        "message" => $message
    ]);
}

mysqli_stmt_close($stmt);
mysqli_close($conn);

?>
