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
    if (!in_array($sewa["status"],["Disetujui","Sedang Disewa"],true) || $bayar["status_pembayaran"] !== "Menunggu") {
        $conn->rollback(); respons(409,false,"Pembayaran tidak dapat dikonfirmasi pada status ini");
    }
    $id_admin = $admin["id_user"];
    $stmt = $conn->prepare("UPDATE pembayaran SET status_pembayaran='Lunas', id_admin=?, tgl_bayar=NOW() WHERE id_penyewaan=? AND status_pembayaran='Menunggu'");
    $stmt->bind_param("ss",$id_admin,$id);
    $stmt->execute();
    if ($stmt->affected_rows !== 1) throw new RuntimeException("Pembayaran gagal diperbarui");
    $stmt->close();
    $conn->commit();
    respons(200,true,"Pembayaran berhasil dikonfirmasi",["id_penyewaan"=>$id,"status_pembayaran"=>"Lunas"]);
} catch (Throwable $e) {
    $conn->rollback();
    error_log("Gagal mengonfirmasi pembayaran");
    respons(500,false,"Gagal mengonfirmasi pembayaran");
}
