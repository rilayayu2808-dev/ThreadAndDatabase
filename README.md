# ThreadAndDatabase
# Catatan Sederhana: Java Thread + Database (JDBC)

- **Nama:** Rila Yayu Wahyuningsih
- **NIM:** F1D02510024
- **Kelas:** B

Aplikasi desktop **Java Swing** untuk mengelola catatan (CRUD). Semua proses database berjalan di **thread terpisah** sehingga tampilan tidak *freeze*.

## Fitur
1. Tambah, ubah, dan hapus catatan.
2. Setiap perubahan dicatat ke tabel `log_aktivitas` dalam satu transaksi.
3. Saat proses berjalan, semua tombol di-*disable* dan label status berubah (`Saving…`, `Updating…`, `Deleting…`, `Loading…`).

## Struktur File
```
.
├── CatatanApp.java   # model, DAO, GUI, dan pola thread
├── catatan.sql       # struktur tabel + data contoh
├── lib/
│   └── mysql-connector-j-26.10.0.jar
├── screenshots/
│   └── 01-tampilan-awal.png
└── README.md
```

## Sesuai Ketentuan Tugas

### 1. Database
Download MySQL Connector/J (.jar), copy ke folder `lib/`, lalu di VS Code: **JAVA PROJECTS, Referenced Libraries, +**.

### 2. CRUD dengan DAO
Kelas `CatatanDao`:

| Komponen | Implementasi |
|---|---|
| Connection | `DriverManager.getConnection(...)` di `open()` |
| PreparedStatement | Semua query memakai parameter `?` |
| ResultSet | `findAll()` |
| Transaction | `insert()`, `update()`, `delete()`: ubah catatan + tulis log, lalu `commit` atau `rollback` |

### 3. Pola: DB di thread, lalu invokeLater, lalu GUI
Method `jalankan()`: proses DB di `new Thread(...)`, hasilnya dikirim kembali ke EDT lewat `SwingUtilities.invokeLater`, lalu tabel dan label diperbarui.

### 4. GUI dan thread
```
klik Simpan -> disable semua tombol -> label "Saving…"
            -> thread database (JDBC)
            -> invokeLater -> update tabel + label -> enable tombol
```

## Screenshot

### Tampilan aplikasi (data berhasil dimuat dari database)
![Tampilan aplikasi](screenshots/01-tampilan-awal.png)

## Cara Menjalankan
1. Nyalakan MySQL (Laragon), jalankan `catatan.sql` lewat HeidiSQL atau phpMyAdmin.
2. Pastikan `.jar` ada di `lib/` dan terbaca di Referenced Libraries.
3. Sesuaikan `DB_URL`, `DB_USER`, `DB_PASS` di `CatatanApp.java` bila perlu.
4. Jalankan `CatatanApp.java`.

## Tips
| Masalah | Solusi |
|---|---|
| `No suitable driver found` | `.jar` belum terbaca, cek Referenced Libraries |
| `Communications link failure` | MySQL belum aktif |
| `Unknown database 'catatan_db'` | Jalankan dulu `catatan.sql` |
| Ingin melihat label "Saving…" lebih lama | Ubah `DELAY_DEMO_MS` menjadi `2000` |
