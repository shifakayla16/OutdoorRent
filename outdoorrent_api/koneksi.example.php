<?php

$host = "localhost";
$user = "root";
$password = "";
$database = "outdoorrent_db";

$conn = mysqli_connect($host, $user, $password, $database);

if (!$conn) {
    http_response_code(500);

    echo json_encode([
        "status" => false,
        "message" => "Koneksi database gagal"
    ]);

    exit;
}

mysqli_set_charset($conn, "utf8mb4");

?>