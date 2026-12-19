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

$id = $input["id_penyewaan"] ?? "";
if (!is_string($id) || trim($id) === "" || strlen($id)>36) respons(400,false,"ID penyewaan tidak valid");

$baru = $input["status"] ?? "";
if (!is_string($baru)) respons(400,false,"Status tidak valid");
$aturan = ["Menunggu"=>["Disetujui","Ditolak","Dibatalkan"],
           "Disetujui"=>["Sedang Disewa","Dibatalkan"],
           "Sedang Disewa"=>["Selesai"]];
try {
    $conn->begin_transaction();
    $stmt = $conn->prepare("SELECT status FROM penyewaan WHERE id_penyewaan=? FOR UPDATE");
    $stmt->bind_param("s",$id);
    $stmt->execute();
    $sewa = $stmt->get_result()->fetch_assoc();
    $stmt->close();
    if (!$sewa) { $conn->rollback(); respons(404,false,"Penyewaan tidak ditemukan"); }
    $stmt = $conn->prepare("SELECT status_pembayaran FROM pembayaran WHERE id_penyewaan=? FOR UPDATE");
    $stmt->bind_param("s",$id);
    $stmt->execute();
    $bayar = $stmt->get_result()->fetch_assoc();
    $stmt->close();
    if (!$bayar) { $conn->rollback(); respons(409,false,"Data pembayaran tidak ditemukan"); }
    $lama = $sewa["status"];
    if (!in_array($baru, $aturan[$lama] ?? [], true)) {
        $conn->rollback(); respons(409,false,"Perubahan status tidak diizinkan");
    }
    if (in_array($baru,["Ditolak","Dibatalkan"],true) && $bayar["status_pembayaran"] !== "Menunggu") {
        $conn->rollback(); respons(409,false,"Pembayaran sudah diproses; pembatalan memerlukan penanganan manual");
    }
    if ($baru === "Selesai" && $bayar["status_pembayaran"] !== "Lunas") {
        $conn->rollback(); respons(409,false,"Konfirmasi pembayaran terlebih dahulu");
    }
    // Kembalikan stok hanya saat transisi ke status terminal.
    if (in_array($baru,["Ditolak","Dibatalkan","Selesai"],true)) {
        $stmt = $conn->prepare("SELECT id_alat, SUM(jumlah) AS jumlah FROM detail_penyewaan WHERE id_penyewaan=? GROUP BY id_alat ORDER BY id_alat");
        $stmt->bind_param("s",$id);
        $stmt->execute();
        $items = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);
        $stmt->close();
        if (!$items) throw new RuntimeException("Detail kosong");
        $stmt = $conn->prepare("UPDATE alat SET stok=stok+? WHERE id_alat=?");
        foreach ($items as $item) {
            $jumlah = (int)$item["jumlah"];
            $alat = $item["id_alat"];
            if ($jumlah<1) throw new RuntimeException("Jumlah tidak valid");
            $stmt->bind_param("is",$jumlah,$alat);
            $stmt->execute();
            if ($stmt->affected_rows !== 1) throw new RuntimeException("Stok gagal dikembalikan");
        }
        $stmt->close();
    }
    if (in_array($baru,["Ditolak","Dibatalkan"],true)) {
        $stmt = $conn->prepare("UPDATE pembayaran SET status_pembayaran='Dibatalkan' WHERE id_penyewaan=? AND status_pembayaran='Menunggu'");
        $stmt->bind_param("s",$id);
        $stmt->execute();
        if ($stmt->affected_rows !== 1) throw new RuntimeException("Pembayaran gagal dibatalkan");
        $stmt->close();
    }
    $stmt = $conn->prepare("UPDATE penyewaan SET status=? WHERE id_penyewaan=? AND status=?");
    $stmt->bind_param("sss",$baru,$id,$lama);
    $stmt->execute();
    if ($stmt->affected_rows !== 1) throw new RuntimeException("Status gagal diperbarui");
    $stmt->close();
    $conn->commit();
    respons(200,true,"Status penyewaan berhasil diperbarui",["id_penyewaan"=>$id,"status"=>$baru]);
} catch (Throwable $e) {
    $conn->rollback();
    error_log("Gagal mengubah status transaksi");
    respons(500,false,"Gagal memperbarui status penyewaan");
}
