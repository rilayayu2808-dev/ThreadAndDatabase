import java.awt.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class CatatanApp extends JFrame {

    private static final String DB_URL = "jdbc:mysql://localhost:3306/catatan_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DB_USER = "root";
    private static final String DB_PASS = "";
    private static final int DELAY_DEMO_MS = 2000;

    // ====================== MODEL ======================
    static class Catatan {
        final int id;
        final String judul, isi;
        Catatan(int id, String judul, String isi) {
            this.id = id; this.judul = judul; this.isi = isi;
        }
    }

    // ====================== DAO ======================
    static class CatatanDao {
        private Connection open() throws SQLException {
            return DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
        }

        // READ (ResultSet)
        List<Catatan> findAll() throws SQLException {
            List<Catatan> list = new ArrayList<>();
            String sql = "SELECT id, judul, isi FROM catatan ORDER BY id";
            try (Connection c = open();
                 PreparedStatement ps = c.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Catatan(rs.getInt("id"), rs.getString("judul"), rs.getString("isi")));
                }
            }
            return list;
        }

        // CREATE + catat log, dalam satu TRANSACTION
        void insert(String judul, String isi) throws SQLException {
            try (Connection c = open()) {
                c.setAutoCommit(false);
                try {
                    try (PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO catatan (judul, isi) VALUES (?, ?)")) {
                        ps.setString(1, judul);
                        ps.setString(2, isi);
                        ps.executeUpdate();
                    }
                    catatLog(c, "TAMBAH: " + judul);
                    c.commit();
                } catch (SQLException e) {
                    c.rollback();
                    throw e;
                }
            }
        }

        // UPDATE + log
        void update(int id, String judul, String isi) throws SQLException {
            try (Connection c = open()) {
                c.setAutoCommit(false);
                try {
                    try (PreparedStatement ps = c.prepareStatement(
                            "UPDATE catatan SET judul = ?, isi = ? WHERE id = ?")) {
                        ps.setString(1, judul);
                        ps.setString(2, isi);
                        ps.setInt(3, id);
                        ps.executeUpdate();
                    }
                    catatLog(c, "UBAH id=" + id);
                    c.commit();
                } catch (SQLException e) {
                    c.rollback();
                    throw e;
                }
            }
        }

        // DELETE + log
        void delete(int id) throws SQLException {
            try (Connection c = open()) {
                c.setAutoCommit(false);
                try {
                    try (PreparedStatement ps = c.prepareStatement("DELETE FROM catatan WHERE id = ?")) {
                        ps.setInt(1, id);
                        ps.executeUpdate();
                    }
                    catatLog(c, "HAPUS id=" + id);
                    c.commit();
                } catch (SQLException e) {
                    c.rollback();
                    throw e;
                }
            }
        }

        private void catatLog(Connection c, String aksi) throws SQLException {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO log_aktivitas (aksi) VALUES (?)")) {
                ps.setString(1, aksi);
                ps.executeUpdate();
            }
        }
    }

    // ====================== UI ======================
    private final CatatanDao dao = new CatatanDao();
    private List<Catatan> daftar = new ArrayList<>();
    private final List<JButton> semuaTombol = new ArrayList<>();

    private final DefaultTableModel model = new DefaultTableModel(new String[]{"ID", "Judul", "Isi"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JTextField txtJudul = new JTextField(15);
    private final JTextField txtIsi = new JTextField(25);
    private final JLabel lblStatus = new JLabel("Siap");
    private int idTerpilih = 0;

    public CatatanApp() {
        super("Catatan - Java Thread + JDBC");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(800, 450);
        setLocationRelativeTo(null);
        buildUi();
        muatData();
    }

    private void buildUi() {
        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        form.setBorder(BorderFactory.createTitledBorder("Data Catatan"));
        JButton btnSimpan = tombol("Simpan");
        JButton btnUbah = tombol("Ubah");
        JButton btnHapus = tombol("Hapus");
        JButton btnBersih = tombol("Bersihkan");
        form.add(new JLabel("Judul:")); form.add(txtJudul);
        form.add(new JLabel("Isi:"));   form.add(txtIsi);
        form.add(btnSimpan); form.add(btnUbah); form.add(btnHapus); form.add(btnBersih);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(24);
        table.getColumnModel().getColumn(0).setMaxWidth(50);

        lblStatus.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));

        setLayout(new BorderLayout(8, 8));
        add(form, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(lblStatus, BorderLayout.SOUTH);

        table.getSelectionModel().addListSelectionListener(e -> {
            int r = table.getSelectedRow();
            if (e.getValueIsAdjusting() || r < 0 || r >= daftar.size()) return;
            Catatan c = daftar.get(r);
            idTerpilih = c.id;
            txtJudul.setText(c.judul);
            txtIsi.setText(c.isi);
        });

        // Click handler -> disable tombol + label "Saving..." (di dalam jalankan())
        btnSimpan.addActionListener(e -> simpan());
        btnUbah.addActionListener(e -> ubah());
        btnHapus.addActionListener(e -> hapus());
        btnBersih.addActionListener(e -> bersihkanForm());
    }

    // ============================================================
    //  POLA: klik -> disable tombol + label -> DB di thread
    //        -> invokeLater -> update GUI
    // ============================================================
    private <T> void jalankan(String pesanProses, Callable<T> job, Consumer<T> onSukses, String pesanSukses) {
        setBusy(true, pesanProses);                           // 1. di EDT

        new Thread(() -> {                                    // 2. DB di thread terpisah
            try {
                if (DELAY_DEMO_MS > 0) Thread.sleep(DELAY_DEMO_MS);
                T hasil = job.call();
                SwingUtilities.invokeLater(() -> {            // 3. kembali ke EDT
                    setBusy(false, pesanSukses);
                    onSukses.accept(hasil);                   // 4. update GUI
                });
            } catch (Exception ex) {
                String pesan = ex.getMessage() != null ? ex.getMessage() : ex.toString();
                SwingUtilities.invokeLater(() -> {
                    setBusy(false, "Gagal");
                    JOptionPane.showMessageDialog(this, pesan, "Error", JOptionPane.ERROR_MESSAGE);
                });
            }
        }, "database").start();
    }

    private void setBusy(boolean busy, String pesan) {
        for (JButton b : semuaTombol) b.setEnabled(!busy);
        lblStatus.setText(pesan);
    }

    // ====================== AKSI ======================
    private void muatData() {
        jalankan("Loading…", dao::findAll, list -> {
            daftar = list;
            model.setRowCount(0);
            for (Catatan c : daftar) model.addRow(new Object[]{c.id, c.judul, c.isi});
        }, "Data dimuat");
    }

    private void simpan() {
        String judul = txtJudul.getText().trim(), isi = txtIsi.getText().trim();
        if (judul.isEmpty() || isi.isEmpty()) { info("Judul dan isi wajib diisi."); return; }
        jalankan("Saving…", () -> { dao.insert(judul, isi); return null; },
                r -> { bersihkanForm(); muatData(); }, "Catatan tersimpan");
    }

    private void ubah() {
        if (idTerpilih == 0) { info("Pilih catatan di tabel dulu."); return; }
        String judul = txtJudul.getText().trim(), isi = txtIsi.getText().trim();
        if (judul.isEmpty() || isi.isEmpty()) { info("Judul dan isi wajib diisi."); return; }
        int id = idTerpilih;
        jalankan("Updating…", () -> { dao.update(id, judul, isi); return null; },
                r -> { bersihkanForm(); muatData(); }, "Catatan diubah");
    }

    private void hapus() {
        if (idTerpilih == 0) { info("Pilih catatan di tabel dulu."); return; }
        if (JOptionPane.showConfirmDialog(this, "Hapus catatan ini?", "Konfirmasi",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        int id = idTerpilih;
        jalankan("Deleting…", () -> { dao.delete(id); return null; },
                r -> { bersihkanForm(); muatData(); }, "Catatan dihapus");
    }

    // ====================== UTILITAS ======================
    private void bersihkanForm() {
        idTerpilih = 0;
        txtJudul.setText(""); txtIsi.setText("");
        table.clearSelection();
    }

    private JButton tombol(String teks) {
        JButton b = new JButton(teks);
        semuaTombol.add(b);
        return b;
    }

    private void info(String pesan) { JOptionPane.showMessageDialog(this, pesan); }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ignored) { }
            new CatatanApp().setVisible(true);
        });
    }
}
