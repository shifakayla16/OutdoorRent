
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

// MENGAMBIL DATA ALAT DAN KATEGORI
$sql = "SELECT
            alat.id_alat,
            alat.id_kategori,
            alat.nama_alat,
            kategori.nama_kategori,
            alat.deskripsi,
            alat.kapasitas,
            alat.harga_perhari,
            alat.kondisi,
            alat.stok,
            alat.gambar_url
        FROM alat
        LEFT JOIN kategori
            ON alat.id_kategori = kategori.id_kategori
        ORDER BY alat.nama_alat ASC";

try {

    $result = mysqli_query($conn, $sql);

    if (!$result) {
        throw new Exception("Query gagal");
    }

    $daftar_alat = [];

    while ($row = mysqli_fetch_assoc($result)) {

        $row["kapasitas"] = (int) $row["kapasitas"];
        $row["harga_perhari"] = (float) $row["harga_perhari"];
        $row["stok"] = (int) $row["stok"];

        $daftar_alat[] = $row;
    }

    http_response_code(200);

    echo json_encode([
        "status" => true,
        "message" => "Data alat berhasil diambil",
        "jumlah" => count($daftar_alat),
        "data" => $daftar_alat
    ], JSON_UNESCAPED_UNICODE);

} catch (Exception $e) {

    http_response_code(500);

    echo json_encode([
        "status" => false,
        "message" => "Gagal mengambil data alat"
    ]);
}

mysqli_close($conn);

?>
