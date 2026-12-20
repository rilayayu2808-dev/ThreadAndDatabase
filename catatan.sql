CREATE DATABASE IF NOT EXISTS catatan_db;
USE catatan_db;

CREATE TABLE IF NOT EXISTS catatan (
    id    INT AUTO_INCREMENT PRIMARY KEY,
    judul VARCHAR(100) NOT NULL,
    isi   VARCHAR(255) NOT NULL
);

CREATE TABLE IF NOT EXISTS log_aktivitas (
    id    INT AUTO_INCREMENT PRIMARY KEY,
    aksi  VARCHAR(100) NOT NULL,
    waktu TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO catatan (judul, isi) VALUES
('Tugas PBO', 'Kumpulkan tugas Thread hari Senin'),
('Belanja', 'Beli buku dan pulpen');
