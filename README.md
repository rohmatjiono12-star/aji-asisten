# Melati AI Assistant

Aplikasi Android WebView untuk membantu membuka Melati Learning Hub dan membaca materi pelatihan.

## Fitur

- Membuka situs pelatihan di dalam aplikasi Android (WebView).
- Membaca teks halaman dan kontrol/opsi yang terlihat.
- Menganalisis materi dan soal menggunakan Gemini API.
- Membantu memilih opsi jawaban yang cocok dengan rekomendasi AI pada halaman yang terdeteksi.
- Mode Agent melanjutkan pembacaan setelah navigasi halaman, dengan tombol berhenti dan batas langkah pengaman.
- API key disimpan terenkripsi di perangkat menggunakan Android Keystore; API key tidak ditanam di source code atau APK.

## Penggunaan pertama

1. Buka aplikasi dan masuk ke akun pelatihan bila situs meminta login.
2. Masukkan API key Gemini milik sendiri, lalu tekan **Jalankan Agent** satu kali.
3. API key disimpan terenkripsi di perangkat. Pada pembukaan aplikasi berikutnya, Agent akan mulai otomatis jika API key tersimpan dan dapat dibuka kembali.
4. Pantau hasil analisis dan periksa pilihan yang dibuat. Tombol **Hentikan Agent** dapat digunakan kapan saja.

## Build APK

Build otomatis dijalankan melalui GitHub Actions setiap ada perubahan di branch `main`. Buka tab Actions, pilih workflow **Build Android APK**, lalu unduh artifact `Melati-AI-Assistant-debug-apk` setelah proses berhasil.

## Batasan penting

- Agent hanya dapat berinteraksi dengan elemen halaman yang terlihat dan dikenali. Struktur halaman, login, perubahan desain situs, atau soal yang dimuat dinamis dapat memerlukan penyesuaian.
- Agent tidak mengirim jawaban akhir, tidak menekan tombol submit/selesai, dan tidak menjamin seluruh modul dapat diselesaikan tanpa pemeriksaan pengguna.
- Periksa kembali jawaban dan progres pelatihan sebelum melanjutkan atau mengirim hasil.
- API key yang pernah dibagikan di chat atau tempat publik sebaiknya dicabut/dirotasi dan diganti dengan key baru.
