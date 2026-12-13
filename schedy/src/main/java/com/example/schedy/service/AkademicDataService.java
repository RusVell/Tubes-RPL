package com.example.schedy.service;

import com.example.schedy.entity.*;
import com.example.schedy.repository.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Service
public class AkademicDataService {
    public static final List<String> ROLES = List.of("MAHASISWA", "DOSEN", "ADMIN");
    public static final List<String> DAYS = List.of("SENIN", "SELASA", "RABU", "KAMIS", "JUMAT");

    // Data Transfer Object agar mudah dikirim dari controller ke service ,
    // penyederhaan dari constructor
    public record AkunForm(String nama, String nomor_induk, String role) {
    }

    public record MatkulForm(String kode_matkul, String nama_matkul, Integer sks, String nama_kelas, String nip_dosen) {
    }

    public record KuliahForm(String kode_matkul, String nama_kelas, String hari,
            LocalTime jam_mulai,
            LocalTime jam_selesai, String ruangan) {
    }

    public record UjianForm(
            String kode_matkul,
            String nama_kelas,
            String jenis_ujian,
            LocalDate tanggal,
            LocalTime jam_mulai,
            LocalTime jam_selesai,
            String ruangan) {
    }

    public record AccountCredentials(String username, String password) {
    }

    public record PengawasForm(String nip_dosen, LocalDate tanggal, LocalTime jam_mulai, LocalTime jam_selesai) {
    }

    private final UsersRepository users;
    private final MahasiswaRepository mahasiswa;
    private final DosenRepository dosen;
    private final AdminRepository admins;
    private final SemesterRepository semesters;
    private final MataKuliahRepository courses;
    private final KelasRepository classes;
    private final JadwalKuliahRepository schedules;
    private final JadwalUjianRepository ujianRepository;
    private final JadwalMengawasUjianGuruRepository pengawasRepository;

    public AkademicDataService(UsersRepository users, MahasiswaRepository mahasiswa, DosenRepository dosen,
            AdminRepository admins, SemesterRepository semesters, MataKuliahRepository courses,
            KelasRepository classes, JadwalKuliahRepository schedules, JadwalUjianRepository ujianRepository,
            JadwalMengawasUjianGuruRepository pengawasRepository) {
        this.users = users;
        this.mahasiswa = mahasiswa;
        this.dosen = dosen;
        this.admins = admins;
        this.semesters = semesters;
        this.courses = courses;
        this.classes = classes;
        this.schedules = schedules;
        this.ujianRepository = ujianRepository;
        this.pengawasRepository = pengawasRepository;
    }

    @Transactional
    public void tambahJadwalmengawas(PengawasForm form) {
        if (form == null || form.nip_dosen() == null || form.nip_dosen().isBlank()
                || form.nip_dosen().strip().length() > 20 || form.tanggal() == null
                || form.jam_mulai() == null || form.jam_selesai() == null) {
            throw new IllegalArgumentException("Data jadwal pengawas belum lengkap atau tidak valid.");
        }
        if (!form.jam_selesai().isAfter(form.jam_mulai())) {
            throw new IllegalArgumentException("Jam selesai harus setelah jam mulai.");
        }

        String nidn = form.nip_dosen().strip();
        Dosen pengawas = dosen.findById(nidn).orElse(null);
        if (pengawas == null) {
            throw new IllegalArgumentException("NIP/NIDN dosen " + nidn + " belum terdaftar.");
        }

        List<JadwalMengawasUjianGuru> listmengawas = new ArrayList<>();
        listmengawas = pengawasRepository.findByDosen_NidnAndTanggal(nidn, form.tanggal());
        boolean bentrok = false;

        for (JadwalMengawasUjianGuru jadwalLama : listmengawas) {
            boolean mulaiSebelumSelesai = form.jam_mulai().isBefore(jadwalLama.getJamSelesai());
            boolean Selesaisetelahmulai = form.jam_selesai().isAfter(jadwalLama.getJamMulai());
            if (mulaiSebelumSelesai && Selesaisetelahmulai) {
                bentrok = true;
                break;
            }
        }

        if (bentrok) {
            throw new IllegalArgumentException("Jadwal mengawas dosen " + nidn
                    + " sudah ada atau bertabrakan pada tanggal " + form.tanggal() + ".");
        }

        JadwalMengawasUjianGuru jadwal = new JadwalMengawasUjianGuru();
        jadwal.setDosen(pengawas);
        jadwal.setTanggal(form.tanggal());
        jadwal.setJamMulai(form.jam_mulai());
        jadwal.setJamSelesai(form.jam_selesai());
        pengawasRepository.save(jadwal);
    }

    public void cekBentrokMengawas(String nidn, LocalDate tanggal, LocalTime jamMulai, LocalTime jamselesai) {
        if (!jamselesai.isAfter(jamMulai)) { // buat cek bentrok ngawas di controller si guru
            throw new IllegalArgumentException(
                    "Jam selesai harus setelah jam mulai.");
        }

        for (JadwalMengawasUjianGuru jadwal : pengawasRepository.findByDosen_NidnAndTanggal(nidn, tanggal)) {

            if (jamMulai.isBefore(jadwal.getJamSelesai())
                    && jamselesai.isAfter(jadwal.getJamMulai())) {
                throw new IllegalArgumentException(
                        "Slot presentasi bentrok dengan jadwal mengawas ujian.");
            }
        }
    }

    @Transactional
    public AccountCredentials tambahAkun(AkunForm form) {
        if (form == null || inputKosongAtauKepanjangan(form.nama(), 100)
                || inputKosongAtauKepanjangan(form.nomor_induk(), 20)
                || form.role() == null || !ROLES.contains(form.role())) {
            throw new IllegalArgumentException("Data akun belum lengkap atau tidak valid.");
        }

        String number = form.nomor_induk().strip();
        if (users.existsByUsername(number) || mahasiswa.existsById(number) || dosen.existsById(number))
            throw new IllegalArgumentException("NPM/NIDN sudah digunakan oleh akun lain.");

        String password;
        if (number.length() >= 2) {
           
            password = "123" + number.substring(number.length()-2);
        } else {
            password = "123";
        }

        Users user = new Users();
        user.setNama(form.nama().strip());
        user.setUsername(number);
        user.setRole(form.role());
        user.setPasswordHash(new BCryptPasswordEncoder().encode(password));
        users.save(user);
        switch (form.role()) {
            case "MAHASISWA" -> {
                Mahasiswa m = new Mahasiswa();
                m.setNpm(number);
                m.setUser(user);
                mahasiswa.save(m);
            }
            case "DOSEN" -> {
                Dosen d = new Dosen();
                d.setNidn(number);
                d.setUser(user);
                dosen.save(d);
            }
            case "ADMIN" -> {
                Admin a = new Admin();
                a.setUser(user);
                admins.save(a);
            }
            default -> throw new IllegalArgumentException("Role tidak valid.");
        }
        return new AccountCredentials(number, password);
    }

    @Transactional
    public void tambahMatkul(MatkulForm form, Integer semesterId) {
        if (form == null || inputKosongAtauKepanjangan(form.kode_matkul(), 20)
                || inputKosongAtauKepanjangan(form.nama_matkul(), 100)
                || inputKosongAtauKepanjangan(form.nama_kelas(), 20)
                || inputKosongAtauKepanjangan(form.nip_dosen(), 20)) {
            throw new IllegalArgumentException("Data mata kuliah belum lengkap atau tidak valid.");
        }
        if (form.sks() == null || form.sks() < 1 || form.sks() > 24) {
            throw new IllegalArgumentException("SKS harus berupa angka 1 sampai 24.");
        }

        Semester semester = semesterId == null ? null : semesters.findById(semesterId).orElse(null);
        if (semester == null)
            throw new IllegalArgumentException("Pilih semester terlebih dahulu.");
        Dosen lecturer = dosen.findById(form.nip_dosen().strip()).orElseThrow(
                () -> new IllegalArgumentException(
                        "NIP/NIDN dosen belum terdaftar. Tambahkan akun dosen terlebih dahulu."));
        String code = form.kode_matkul().strip();
        if (!cariKelas(code, form.nama_kelas().strip(), semesterId).isEmpty())
            throw new IllegalArgumentException("Kelas mata kuliah ini sudah terdaftar pada semester yang dipilih.");
        List<MataKuliah> matches = courses.findByKodeMatkulIgnoreCase(code);
        if (matches.size() > 1)
            throw new IllegalArgumentException("Kode mata kuliah tidak unik. Periksa data mata kuliah.");
        MataKuliah course;
        if (matches.isEmpty()) {
            course = new MataKuliah();
            course.setKodeMatkul(code);
            course.setNamaMatkul(form.nama_matkul().strip());
            course.setSks(form.sks());
            courses.save(course);
        } else {
            course = matches.getFirst();
            if (!form.nama_matkul().strip().equalsIgnoreCase(course.getNamaMatkul())
                    || !form.sks().equals(course.getSks()))
                throw new IllegalArgumentException("Kode mata kuliah sudah ada dengan nama atau SKS berbeda.");
        }
        Kelas kelas = new Kelas();
        kelas.setNamaKelas(form.nama_kelas().strip());
        kelas.setMataKuliah(course);
        kelas.setSemester(semester);
        kelas.setDosen(lecturer);
        classes.save(kelas);
    }

    public List<Kelas> cariKelas(String code, String name, Integer semesterId) {
        List<Kelas> hasilpencarian = new ArrayList<>();
        if (semesterId == null) {
            return hasilpencarian;
        }
        List<Kelas> daftarkelas = classes.findBySemester_IdSemester(semesterId);
        for (Kelas kelas : daftarkelas) {
            if (kelas.getMataKuliah() == null) {
                continue;
            }
            String kode = kelas.getMataKuliah().getKodeMatkul();
            String nama = kelas.getNamaKelas();
            boolean kodeSesuai = code.equalsIgnoreCase(kode);
            boolean kelasSesuai = name.equalsIgnoreCase(nama);

            if (kodeSesuai && kelasSesuai) {
                hasilpencarian.add(kelas);
            }
        }
        return hasilpencarian;
    }

    @Transactional
    public void tambahKuliah(KuliahForm form, Integer semesterId) {
        if (form == null || inputKosongAtauKepanjangan(form.kode_matkul(), 20)
                || inputKosongAtauKepanjangan(form.nama_kelas(), 20)
                || inputKosongAtauKepanjangan(form.ruangan(), 100)
                || form.hari() == null || !DAYS.contains(form.hari())
                || form.jam_mulai() == null || form.jam_selesai() == null) {
            throw new IllegalArgumentException("Data jadwal kuliah belum lengkap atau tidak valid.");
        }
        if (!form.jam_selesai().isAfter(form.jam_mulai())) {
            throw new IllegalArgumentException("Jam selesai harus setelah jam mulai.");
        }

        List<Kelas> matches = cariKelas(form.kode_matkul().strip(), form.nama_kelas().strip(), semesterId);
        if (matches.size() != 1)
            throw new IllegalArgumentException(
                    "Kode mata kuliah dan nama kelas harus cocok dengan satu kelas pada semester yang dipilih.");
        Kelas kelas = matches.getFirst();
        List<JadwalKuliah> daftarjadwal = schedules.findByKelas_IdKelas(kelas.getIdKelas());
        boolean bentrok = false;
        for (JadwalKuliah jadwal : daftarjadwal) {
            if (jadwal.getJamMulai() == null || jadwal.getJamSelesai() == null) {
                continue;
            }
            boolean hariSama = form.hari().equals(jadwal.getHari());
            boolean mulaiSebelumsSelesai = form.jam_mulai().isBefore(jadwal.getJamSelesai());
            boolean selesaiSetelahMulai = form.jam_selesai().isAfter(jadwal.getJamMulai());
            if (hariSama && mulaiSebelumsSelesai && selesaiSetelahMulai) {
                bentrok = true;
                break;
            }
        }

        if (bentrok) {
            throw new IllegalArgumentException(
                    "Jadwal kelas ini sudah ada atau bertabrakan " + "pada hari dan jam tersebut");
        }
        JadwalKuliah jadwal = new JadwalKuliah();
        jadwal.setKelas(kelas);
        jadwal.setHari(form.hari());
        jadwal.setJamMulai(form.jam_mulai());
        jadwal.setJamSelesai(form.jam_selesai());
        jadwal.setRuangan(form.ruangan().strip());
        schedules.save(jadwal);
    }

    @Transactional
    public void tambahJadwalUjian(UjianForm form, Integer semesterId) {
        // 1. Periksa apakah semua data sudah diisi.
        if (form == null || form.kode_matkul() == null || form.nama_kelas() == null
                || form.jenis_ujian() == null || form.ruangan() == null
                || form.tanggal() == null || form.jam_mulai() == null
                || form.jam_selesai() == null) {
            throw new IllegalArgumentException("Data ujian belum lengkap.");
        }

        String kodeMatkul = form.kode_matkul().strip();
        String namaKelas = form.nama_kelas().strip();
        String jenisUjian = form.jenis_ujian().strip();
        String ruangan = form.ruangan().strip();

        if (kodeMatkul.isEmpty() || namaKelas.isEmpty()
                || jenisUjian.isEmpty() || ruangan.isEmpty()) {
            throw new IllegalArgumentException("Data ujian tidak boleh kosong.");
        }

        if (kodeMatkul.length() > 20 || namaKelas.length() > 20
                || jenisUjian.length() > 50 || ruangan.length() > 100) {
            throw new IllegalArgumentException(
                    "Data ujian terlalu panjang. Periksa kode, kelas, jenis ujian, dan ruangan.");
        }

        // 2. Jam selesai harus lebih besar dari jam mulai.
        if (!form.jam_selesai().isAfter(form.jam_mulai())) {
            throw new IllegalArgumentException("Jam selesai harus setelah jam mulai.");
        }

        // 3. Cari kelas pada semester yang dipilih.
        List<Kelas> daftarKelas = cariKelas(kodeMatkul, namaKelas, semesterId);

        if (daftarKelas.size() != 1) {
            throw new IllegalArgumentException("Kelas tidak ditemukan pada semester ini.");
        }

        Kelas kelas = daftarKelas.get(0);

        // 4. Periksa apakah jadwal bertabrakan dengan ujian lain di kelas ini.
        List<JadwalUjian> daftarUjian = ujianRepository.findByKelas_IdKelas(kelas.getIdKelas());
        for (JadwalUjian lama : daftarUjian) {
            if (lama.getJamMulai() == null || lama.getJamSelesai() == null) {
                continue;
            }

            boolean tanggalSama = form.tanggal().equals(lama.getTanggal());
            boolean mulaiSebelumSelesai = form.jam_mulai().isBefore(lama.getJamSelesai());
            boolean selesaiSetelahMulai = form.jam_selesai().isAfter(lama.getJamMulai());

            if (tanggalSama && mulaiSebelumSelesai && selesaiSetelahMulai) {
                throw new IllegalArgumentException("Jadwal ujian bertabrakan.");
            }
        }

        // 5. Simpan jadwal setelah semua pemeriksaan berhasil.
        JadwalUjian ujian = new JadwalUjian();
        ujian.setKelas(kelas);
        ujian.setJenisUjian(jenisUjian);
        ujian.setTanggal(form.tanggal());
        ujian.setJamMulai(form.jam_mulai());
        ujian.setJamSelesai(form.jam_selesai());
        ujian.setRuangan(ruangan);

        ujianRepository.save(ujian);
    }

    private boolean inputKosongAtauKepanjangan(String teks, int maksimal) {
        return teks == null || teks.isBlank() || teks.strip().length() > maksimal;
    }

}
