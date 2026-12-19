<?php

// MEMBUAT SESSION TOKEN PENGGUNA
function buatSessionToken($conn, $id_user) {

    $id_session = bin2hex(random_bytes(16));

    $token = bin2hex(random_bytes(32));

    $token_hash = hash("sha256", $token);

    $stmt = $conn->prepare(
        "INSERT INTO user_sessions
        (id_session, id_user, token_hash, expires_at)
        VALUES (?, ?, ?, DATE_ADD(NOW(), INTERVAL 24 HOUR))"
    );

    if (!$stmt) {
        throw new RuntimeException("Gagal menyiapkan sesi");
    }

    $stmt->bind_param(
        "sss",
        $id_session,
        $id_user,
        $token_hash
    );

    if (!$stmt->execute()) {
        $stmt->close();
        throw new RuntimeException("Gagal membuat sesi");
    }

    $stmt->close();

    return $token;
}

// VALIDASI SESSION TOKEN PENGGUNA
function validasiSessionToken($conn, $token) {

    if (!is_string($token) ||
        !preg_match('/^[a-f0-9]{64}$/D', $token)) {
        return null;
    }

    $token_hash = hash("sha256", $token);

    $stmt = $conn->prepare(
        "SELECT
            users.id_user,
            users.nama,
            users.email,
            users.role
        FROM user_sessions
        INNER JOIN users
            ON user_sessions.id_user = users.id_user
        WHERE user_sessions.token_hash = ?
        AND user_sessions.expires_at > NOW()
        LIMIT 1"
    );

    if (!$stmt) {
        throw new RuntimeException("Gagal memvalidasi sesi");
    }

    $stmt->bind_param("s", $token_hash);

    $stmt->execute();

    $result = $stmt->get_result();

    $user = $result->fetch_assoc();

    $stmt->close();

    return $user ?: null;
}

// MENGHAPUS SESSION TOKEN SAAT LOGOUT
function hapusSessionToken($conn, $token) {

    if (!is_string($token) ||
        !preg_match('/^[a-f0-9]{64}$/D', $token)) {
        return false;
    }

    $token_hash = hash("sha256", $token);

    $stmt = $conn->prepare(
        "DELETE FROM user_sessions
        WHERE token_hash = ?"
    );

    if (!$stmt) {
        throw new RuntimeException("Gagal menghapus sesi");
    }

    $stmt->bind_param("s", $token_hash);

    $hasil = $stmt->execute();

    $stmt->close();

    return $hasil;
}