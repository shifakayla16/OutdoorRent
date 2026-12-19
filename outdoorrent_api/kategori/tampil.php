
<?php

header("Content-Type: application/json; charset=UTF-8");

require_once __DIR__ . "/../koneksi.php";

// HANYA MENERIMA GET
if ($_SERVER["REQUEST_METHOD"] !== "GET") {

    http_response_code(405);

    echo json_encode([
        "status" => false,
        "message" => "Gunakan metode GET"
    ]);

    exit;
}

// MENGAMBIL DATA KATEGORI
try {

    $sql = "SELECT
                id_kategori,
                nama_kategori,
                deskripsi
            FROM kategori
            ORDER BY nama_kategori ASC";

    $result = mysqli_query($conn, $sql);

    if (!$result) {
        throw new Exception("Query gagal");
    }

    $daftar_kategori = [];

    while ($row = mysqli_fetch_assoc($result)) {

        $daftar_kategori[] = $row;
    }

    http_response_code(200);

    echo json_encode([
        "status" => true,
        "message" => "Data kategori berhasil diambil",
        "jumlah" => count($daftar_kategori),
        "data" => $daftar_kategori
    ], JSON_UNESCAPED_UNICODE);

} catch (Throwable $e) {

    http_response_code(500);

    echo json_encode([
        "status" => false,
        "message" => "Gagal mengambil data kategori"
    ]);
}

mysqli_close($conn);

?>
