<?php
header("Content-Type: application/json; charset=UTF-8");
header("Cache-Control: no-store");
require_once __DIR__ . "/../koneksi.php";
require_once __DIR__ . "/../session.php";
mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

function respons($kode, $status, $message, $data = null) {
    http_response_code($kode);
    echo json_encode(compact("status", "message", "data"), JSON_UNESCAPED_UNICODE);
    exit;
}
if ($_SERVER["REQUEST_METHOD"] !== "POST") respons(405, false, "Gunakan metode POST");
$input = json_decode(file_get_contents("php://input"), true);
if (!is_array($input)) respons(400, false, "Data JSON tidak valid");
try {
    $admin = validasiSessionToken($conn, $input["token"] ?? "");
} catch (Throwable $e) {
    error_log("Gagal memvalidasi sesi admin");
    respons(500, false, "Kesalahan server");
}
if (!$admin) respons(401, false, "Sesi tidak valid atau sudah berakhir. Silakan login kembali.");
if ($admin["role"] !== "admin") respons(403, false, "Akses khusus admin");

try {
    $hasil = $conn->query("SELECT p.id_penyewaan, p.id_user, u.nama AS nama_pelanggan,
        u.email, u.no_hp, p.tgl_mulai, p.tgl_selesai,
        DATEDIFF(p.tgl_selesai,p.tgl_mulai) AS durasi,
        p.total_biaya, p.status, p.created_at,
        b.id_pembayaran, b.metode_pembayaran, b.jumlah_bayar,
        b.status_pembayaran, b.tgl_bayar
        FROM penyewaan p JOIN users u ON u.id_user=p.id_user
        LEFT JOIN pembayaran b ON b.id_penyewaan=p.id_penyewaan
        ORDER BY p.created_at DESC, p.id_penyewaan DESC");
    $detail = $conn->prepare("SELECT d.id_alat, d.nama_alat, d.harga_perhari, d.jumlah,
        d.subtotal, a.gambar_url FROM detail_penyewaan d
        LEFT JOIN alat a ON a.id_alat=d.id_alat WHERE d.id_penyewaan=?");
    $id = "";
    $detail->bind_param("s", $id);
    $daftar = [];
    $statistik = ["total_transaksi"=>0,"menunggu_persetujuan"=>0,"disetujui"=>0,"menunggu_pembayaran"=>0];
    while ($row = $hasil->fetch_assoc()) {
        $id = $row["id_penyewaan"];
        $detail->execute();
        $r = $detail->get_result();
        $items = [];
        while ($item = $r->fetch_assoc()) {
            $item["jumlah"] = (int)$item["jumlah"];
            $item["harga_perhari"] = (float)$item["harga_perhari"];
            $item["subtotal"] = (float)$item["subtotal"];
            $items[] = $item;
        }
        $row["detail"] = $items;
        $row["durasi"] = (int)$row["durasi"];
        $row["total_biaya"] = (float)$row["total_biaya"];
        $row["jumlah_bayar"] = $row["jumlah_bayar"] === null ? null : (float)$row["jumlah_bayar"];
        $statistik["total_transaksi"]++;
        if ($row["status"] === "Menunggu") $statistik["menunggu_persetujuan"]++;
        if ($row["status"] === "Disetujui") $statistik["disetujui"]++;
        if (in_array($row["status"], ["Disetujui", "Sedang Disewa"], true) && $row["status_pembayaran"] === "Menunggu") $statistik["menunggu_pembayaran"]++;
        $daftar[] = $row;
    }
    $detail->close();
    respons(200,true,"Data transaksi berhasil diambil",["statistik"=>$statistik,"transaksi"=>$daftar]);
} catch (Throwable $e) {
    error_log("Gagal mengambil transaksi admin");
    respons(500,false,"Gagal mengambil transaksi");
}
