package com.example.schedy.controller.Admin;

import com.example.schedy.entity.Users;
import com.example.schedy.entity.JadwalUjian;
import com.example.schedy.entity.Kelas;
import com.example.schedy.entity.Semester;
import com.example.schedy.service.AkademicDataService;
import com.example.schedy.service.AkademicDataService.*;
import org.springframework.dao.DataIntegrityViolationException;
import com.example.schedy.repository.UsersRepository;
import com.example.schedy.repository.MataKuliahRepository;
import com.example.schedy.repository.JadwalKuliahRepository;
import com.example.schedy.repository.SemesterRepository;
import com.example.schedy.repository.KelasRepository;
import com.example.schedy.repository.JadwalUjianRepository;
import jakarta.servlet.http.HttpSession;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.example.schedy.entity.KelompokMahasiswa;
import com.example.schedy.entity.JadwalKuliah;
import com.example.schedy.entity.JadwalPresentasiMahasiswa;
import com.example.schedy.repository.KelompokMahasiswaRepository;
import com.example.schedy.repository.JadwalPresentasiMahasiswaRepository;

@Controller
public class AdminController {
    private final SemesterRepository semesterRepository;
    private final KelasRepository kelasRepository;
    private final JadwalUjianRepository jadwalUjianRepository;
    private final UsersRepository usersRepository;
    private final MataKuliahRepository mataKuliahRepository;
    private final JadwalKuliahRepository jadwalKuliahRepository;
    private final AkademicDataService AkademicDataService;
    private final KelompokMahasiswaRepository kelompokRepository;
    private final JadwalPresentasiMahasiswaRepository presentasiRepository;

    public AdminController(SemesterRepository semesterRepository, KelasRepository kelasRepository,
            JadwalUjianRepository jadwalUjianRepository, UsersRepository usersRepository,
            MataKuliahRepository mataKuliahRepository, JadwalKuliahRepository jadwalKuliahRepository,
            AkademicDataService AkademicDataService, KelompokMahasiswaRepository kelompokMahasiswaRepository,
            JadwalPresentasiMahasiswaRepository presentasiMahasiswaRepository) {
        this.semesterRepository = semesterRepository;
        this.kelasRepository = kelasRepository;
        this.jadwalUjianRepository = jadwalUjianRepository;
        this.usersRepository = usersRepository;
        this.mataKuliahRepository = mataKuliahRepository;
        this.jadwalKuliahRepository = jadwalKuliahRepository;
        this.AkademicDataService = AkademicDataService;
        this.kelompokRepository = kelompokMahasiswaRepository;
        this.presentasiRepository = presentasiMahasiswaRepository;
    }

    @GetMapping("/admin")
    public String dashboard(HttpSession session, Model model) {
        String halaman = adminOnly(session, "Admin/Dashboard_Admin");
        if (halaman.startsWith("redirect:"))
            return halaman;
        Integer idSemester = isiPilihanSemester(session, model);

        List<KelompokMahasiswa> kelompokList = new ArrayList<>();
        List<JadwalPresentasiMahasiswa> jadwalList = new ArrayList<>();

        if (idSemester != null) {
            // Ambil kelas pada semester yang dipilih.
            List<Kelas> daftarKelas = kelasRepository.findBySemester_IdSemester(idSemester);
            List<Integer> kelasIds = new ArrayList<>();

            for (Kelas kelas : daftarKelas) {
                kelasIds.add(kelas.getIdKelas());
            }

            if (!kelasIds.isEmpty()) {
                kelompokList = kelompokRepository
                        .findByKelas_IdKelasIn(kelasIds);
            }

            // Ambil jadwal milik kelompok pada semester tersebut.
            List<Integer> kelompokIds = new ArrayList<>();

            for (KelompokMahasiswa kelompok : kelompokList) {
                kelompokIds.add(kelompok.getIdKelompok());
            }

            if (!kelompokIds.isEmpty()) {
                jadwalList.addAll(
                        presentasiRepository
                                .findByKelompok_IdKelompokIn(kelompokIds));
            }
        }

        // Urutkan berdasarkan tanggal, lalu jam mulai.
        jadwalList.sort((jadwal1, jadwal2) -> {
            LocalDate tanggal1 = jadwal1.getSlot().getTanggal();
            LocalDate tanggal2 = jadwal2.getSlot().getTanggal();

            int hasilTanggal = tanggal1.compareTo(tanggal2);

            // Jika tanggal berbeda, urutkan berdasarkan tanggal.
            if (hasilTanggal != 0) {
                return hasilTanggal;
            }

            // Jika tanggal sama, urutkan berdasarkan jam mulai.
            LocalTime jam1 = jadwal1.getSlot().getJamMulai();
            LocalTime jam2 = jadwal2.getSlot().getJamMulai();

            return jam1.compareTo(jam2);
        });

        // Set menyimpan ID unik agar setiap kelompok dihitung sekali.
        Set<Integer> kelompokTerjadwal = new HashSet<>();

        for (JadwalPresentasiMahasiswa jadwal : jadwalList) {
            kelompokTerjadwal.add(jadwal.getKelompok().getIdKelompok());
        }

        long sudahDijadwalkan = kelompokTerjadwal.size();

        model.addAttribute("TotalKelompok", kelompokList.size());
        model.addAttribute("jumlahscheduled", sudahDijadwalkan);
        model.addAttribute(
                "jumlahunscheduled",
                kelompokList.size() - sudahDijadwalkan);

        model.addAttribute("jadwallist", jadwalList);

        return halaman;
    }

    @GetMapping("/admin/semester")
    public String kelolaSemester(HttpSession session, Model model) {
        String view = adminOnly(session, "Admin/Kelola_Semester_Admin");
        if (view.startsWith("redirect:"))
            return view;
        isiPilihanSemester(session, model);
        int tahunSekarang = LocalDate.now().getYear();
        int tahunTerakhir = tahunSekarang + 10;

        List<String> daftarTahunAjaran = new ArrayList<>();

        // Tetap menyediakan tahun lama mulai 2024.
        for (int tahun = 2024; tahun <= tahunTerakhir; tahun++) {
            daftarTahunAjaran.add(tahun + "/" + (tahun + 1));
        }

        model.addAttribute("daftarTahunAjaran", daftarTahunAjaran);
        return view;
    }

    @PostMapping("/admin/semester/tambah")
    public String tambahSemester(HttpSession session,
            @RequestParam String tahunAjaran,
            @RequestParam String jenisSemester,
            RedirectAttributes redirect) {

        String halaman = adminOnly(session, "Admin/Kelola_Semester_Admin");
        if (halaman.startsWith("redirect:"))
            return halaman;

        boolean tahunValid = tahunAjaran.matches("\\d{4}/\\d{4}"); // mengecek tahun dengan d adalah 1 digit angka
                                                                   // diikuti {4} 4kali pola
        boolean jenisValid = jenisSemester.equals("Ganjil")
                || jenisSemester.equals("Genap");

        if (tahunValid) {
            String[] tahun = tahunAjaran.split("/");
            tahunValid = Integer.parseInt(tahun[1]) == Integer.parseInt(tahun[0]) + 1;
        }

        if (!tahunValid || !jenisValid) {
            redirect.addFlashAttribute("semesterError", "Data semester tidak valid.");
            return "redirect:/admin/semester";
        }

        if (semesterRepository.existsByTahunAjaranAndJenisSemester(tahunAjaran, jenisSemester)) {
            redirect.addFlashAttribute("semesterError", "Semester sudah terdaftar.");
            return "redirect:/admin/semester";
        }

        Semester semester = new Semester();
        semester.setTahunAjaran(tahunAjaran);
        semester.setJenisSemester(jenisSemester);
        semester.setStatusAktif(semesterRepository.count() == 0);

        try {
            semester = semesterRepository.save(semester);
            session.setAttribute("idSemester", semester.getIdSemester());
        } catch (DataIntegrityViolationException e) {
            redirect.addFlashAttribute("semesterError", "Semester sudah terdaftar.");
            return "redirect:/admin/semester";
        }

        redirect.addFlashAttribute("semesterSuccess", "Semester berhasil ditambahkan.");
        return "redirect:/admin/semester";
    }

    @GetMapping("/admin/import-csv")
    public String importCsv(HttpSession session, Model model) {
        String view = adminOnly(session, "Admin/Import_CSV_Admin");
        if (view.startsWith("redirect:"))
            return view;
        isiPilihanSemester(session, model);
        return view;
    }

    @GetMapping("/admin/data-akademik")
    public String dataAkademik(HttpSession session, Model model,
            @RequestParam(defaultValue = "akun") String kategori) {
        String view = adminOnly(session, "Admin/Data_Akademik_Admin");
        if (view.startsWith("redirect:"))
            return view;
        isiDataAkademik(session, model, kategori);
        return view;
    }

    @PostMapping("/admin/data-akademik/akun")
    public String tambahAkun(HttpSession session,
            @ModelAttribute("akunForm") AkunForm form,
            BindingResult errors, Model model, RedirectAttributes redirect) {

        String halaman = adminOnly(session, "Admin/Data_Akademik_Admin");
        if (halaman.startsWith("redirect:"))
            return halaman;

        isiDataAkademik(session, model, "akun");

        if (inputKosongAtauKepanjangan(form.nama(), 100)
                || inputKosongAtauKepanjangan(form.nomor_induk(), 20)
                || !AkademicDataService.ROLES.contains(form.role())) {
            errors.reject("akun.invalid", "Data akun tidak valid.");
        }

        if (errors.hasErrors())
            return halaman;

        try {
            AccountCredentials akun = AkademicDataService.tambahAkun(form);
            redirect.addFlashAttribute("accountCredentials", akun);
            redirect.addFlashAttribute("academicSuccess", "Akun berhasil ditambahkan.");
            return "redirect:/admin/data-akademik?kategori=akun";
        } catch (IllegalArgumentException e) {
            errors.reject("akun.invalid", e.getMessage());
        } catch (DataIntegrityViolationException e) {
            errors.reject("akun.duplicate", "NPM/NIDN sudah digunakan.");
        }

        return halaman;
    }

    @PostMapping("/admin/data-akademik/mata-kuliah")
    public String tambahMataKuliah(HttpSession session, @ModelAttribute("matkulForm") MatkulForm form,
            BindingResult errors, Model model, RedirectAttributes redirect) {
        String view = adminOnly(session, "Admin/Data_Akademik_Admin");
        if (view.startsWith("redirect:"))
            return view;
        Integer semesterId = isiDataAkademik(session, model, "mata-kuliah");
        if (inputKosongAtauKepanjangan(form.kode_matkul(), 20) || inputKosongAtauKepanjangan(form.nama_matkul(), 100)// inputkosongatau kepanjangan                                                                                                     
                || inputKosongAtauKepanjangan(form.nama_kelas(), 20) || inputKosongAtauKepanjangan(form.nip_dosen(), 20)
                || form.sks() == null || form.sks() < 1 || form.sks() > 24)
            errors.reject("matkul.required", "Isi seluruh kolom; SKS harus berupa angka 1 sampai 24.");
        if (semesterId == null)
            errors.reject("matkul.semester", "Pilih semester terlebih dahulu.");
        if (errors.hasErrors())
            return view;
        try {
            AkademicDataService.tambahMatkul(form, semesterId);
            redirect.addFlashAttribute("academicSuccess", "Mata kuliah dan kelas berhasil ditambahkan.");
            return "redirect:/admin/data-akademik?kategori=mata-kuliah";
        } catch (IllegalArgumentException e) {
            errors.reject("matkul.invalid", e.getMessage());
        } catch (DataIntegrityViolationException e) {
            errors.reject("matkul.data", "Data kelas tidak dapat disimpan. Periksa data dosen dan mata kuliah.");
        }
        return view;
    }

    @PostMapping("/admin/data-akademik/jadwal-kuliah")
    public String tambahJadwalKuliah(HttpSession session,
            @ModelAttribute("kuliahForm") KuliahForm form,
            BindingResult errors, Model model, RedirectAttributes redirect) {

        String halaman = adminOnly(session, "Admin/Data_Akademik_Admin");
        if (halaman.startsWith("redirect:"))
            return halaman;

        Integer semesterId = isiDataAkademik(session, model, "jadwal");

        if (semesterId == null) {
            errors.reject("kuliah.semester", "Pilih semester terlebih dahulu.");
        }

        if (inputKosongAtauKepanjangan(form.kode_matkul(), 20) || inputKosongAtauKepanjangan(form.nama_kelas(), 20)
                || inputKosongAtauKepanjangan(form.ruangan(), 100)
                || form.hari() == null
                || !AkademicDataService.DAYS.contains(form.hari())
                || form.jam_mulai() == null
                || form.jam_selesai() == null) {
            errors.reject("kuliah.required", "Data jadwal belum lengkap atau tidak valid.");
        }

        if (errors.hasErrors())
            return halaman;

        if (!form.jam_selesai().isAfter(form.jam_mulai())) {
            errors.reject("kuliah.time", "Jam selesai harus setelah jam mulai.");
            return halaman;
        }

        try {
            AkademicDataService.tambahKuliah(form, semesterId);
            redirect.addFlashAttribute("academicSuccess", "Jadwal kuliah berhasil ditambahkan.");
            return "redirect:/admin/data-akademik?kategori=jadwal";
        } catch (IllegalArgumentException e) {
            errors.reject("kuliah.invalid", e.getMessage());
        } catch (DataIntegrityViolationException e) {
            errors.reject("kuliah.data", "Jadwal tidak dapat disimpan. Periksa data kelas.");
        }

        return halaman;
    }

    public record JadwalUjianForm(String kode_matkul, String nama_kelas, String jenis_ujian,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime jam_mulai,
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime jam_selesai, String ruangan) {
    }

    @PostMapping("/admin/data-akademik/jadwal-ujian")
    public String tambahUjianAkademik(HttpSession session,
            @ModelAttribute("ujianForm") JadwalUjianForm form,
            BindingResult errors, Model model, RedirectAttributes redirect) {

        String halaman = adminOnly(session, "Admin/Data_Akademik_Admin");
        if (halaman.startsWith("redirect:"))
            return halaman;

        Integer semesterId = isiDataAkademik(session, model, "jadwal-ujian");

        if (semesterId == null) {
            errors.reject("ujian.semester", "Pilih semester terlebih dahulu.");
        }

        if (inputKosongAtauKepanjangan(form.kode_matkul(), 20)
                || inputKosongAtauKepanjangan(form.nama_kelas(), 20)
                || inputKosongAtauKepanjangan(form.jenis_ujian(), 50)
                || inputKosongAtauKepanjangan(form.ruangan(), 100)
                || form.tanggal() == null
                || form.jam_mulai() == null
                || form.jam_selesai() == null) {
            errors.reject("ujian.required", "Data ujian belum lengkap atau tidak valid.");
        }

        if (errors.hasErrors())
            return halaman;

        // Gunakan service yang sama dengan impor CSV untuk memeriksa bentrok.
        UjianForm dataUjian = new UjianForm(form.kode_matkul(), form.nama_kelas(), form.jenis_ujian(),
                form.tanggal(), form.jam_mulai(), form.jam_selesai(), form.ruangan());
        try {
            AkademicDataService.tambahJadwalUjian(dataUjian, semesterId);
            redirect.addFlashAttribute("ujianSuccess", "Jadwal ujian berhasil ditambahkan.");
            return "redirect:/admin/data-akademik?kategori=jadwal-ujian";
        } catch (IllegalArgumentException e) {
            errors.reject("ujian.invalid", e.getMessage());
        } catch (DataIntegrityViolationException e) {
            errors.reject("ujian.data", "Jadwal ujian tidak dapat disimpan. Periksa data kelas.");
        }
        return halaman;
    }

    private boolean inputKosongAtauKepanjangan(String value, int max) {
        return value == null || value.isBlank() || value.strip().length() > max;
    }

    private Integer isiPilihanSemester(HttpSession session, Model model) {//menyiapkan dropdown semester dan menentukan semester yang digunakan
        List<Semester> daftarSemester = semesterRepository.findAllByOrderByIdSemesterDesc(); // semester terbesar terus kebawah
        Integer semesterSebelumnya = null;
        Object semesterSession = session.getAttribute("idSemester"); //mengecek session sebelumnya 

        if (semesterSession instanceof Integer) {
            semesterSebelumnya = (Integer) semesterSession;
        }

        Integer idSemester = null;

        // Cari semester yang sebelumnya dipilih pengguna.
        for (Semester semester : daftarSemester) {
            if (semester.getIdSemester().equals(semesterSebelumnya)) {
                idSemester = semester.getIdSemester();
                break;
            }
        }

        // Jika pilihan sebelumnya tidak ditemukan, cari semester aktif.
        if (idSemester == null) {
            for (Semester semester : daftarSemester) {
                if (Boolean.TRUE.equals(semester.getStatusAktif())) {
                    idSemester = semester.getIdSemester();
                    break;
                }
            }
        }

        // Jika tidak ada semester aktif, ambil semester pertama.
        if (idSemester == null && !daftarSemester.isEmpty()) {
            idSemester = daftarSemester.get(0).getIdSemester();
        }

        if (idSemester != null) {
            session.setAttribute("idSemester", idSemester);
        } else {
            session.removeAttribute("idSemester");
        }

        model.addAttribute("semesters", daftarSemester);
        model.addAttribute("idSemester", idSemester);

        return idSemester;
    }

    private Integer isiDataAkademik(HttpSession session, Model model, String kategori) {
        Integer idSemester = isiPilihanSemester(session, model);

        List<Kelas> daftarKelas = new ArrayList<>();
        if (idSemester != null) {
            daftarKelas = kelasRepository.findBySemester_IdSemester(idSemester);
        }
        List<Integer> kelasIds = new ArrayList<>(); // id kelas untuk mencari jadwal
        for (Kelas kelas : daftarKelas) {
            kelasIds.add(kelas.getIdKelas());
        }
        String kategoridipilih = "akun";
        if ("akun".equals(kategori) || "mata-kuliah".equals(kategori)
                || "jadwal".equals(kategori)
                || "jadwal-ujian".equals(kategori)) {
            kategoridipilih = kategori;
        }
        List<JadwalKuliah> daftarJadwal = new ArrayList<>();
        List<JadwalUjian> daftarUjian = new ArrayList<>();
        if (!kelasIds.isEmpty()) {
            daftarJadwal = jadwalKuliahRepository.findByKelas_IdKelasIn(kelasIds);

            daftarUjian = jadwalUjianRepository.findByKelas_IdKelasIn(kelasIds);
        }

        // Kirim data yang akan ditampilkan ke HTML karena memakai satu function maka langsung semua.
        model.addAttribute("kategori", kategoridipilih);
        model.addAttribute("akunList", usersRepository.findAll());
        model.addAttribute("mataKuliahList", mataKuliahRepository.findAll());
        model.addAttribute("kelasList", daftarKelas);
        model.addAttribute("roles", AkademicDataService.ROLES);
        model.addAttribute("hariList", AkademicDataService.DAYS);
        model.addAttribute("jadwalList", daftarJadwal);
        model.addAttribute("ujianList", daftarUjian);

        // Siapkan form kosong jika pertama kali dibuka.
        if (!model.containsAttribute("akunForm")) {
            AkunForm akunForm = new AkunForm(null, null, null);
            model.addAttribute("akunForm", akunForm);
        }

        if (!model.containsAttribute("matkulForm")) {
            MatkulForm matkulForm = new MatkulForm(null, null, null, null, null);

            model.addAttribute("matkulForm", matkulForm);
        }

        if (!model.containsAttribute("kuliahForm")) {
            KuliahForm kuliahForm = new KuliahForm(null, null, null, null, null, null);

            model.addAttribute("kuliahForm", kuliahForm);
        }

        if (!model.containsAttribute("ujianForm")) {
            JadwalUjianForm ujianForm = new JadwalUjianForm(
                    null, null, null, null, null, null, null);

            model.addAttribute("ujianForm", ujianForm);
        }

        return idSemester;
    }

    private String adminOnly(HttpSession session, String view) {
        Users user = (Users) session.getAttribute("loggedUser");
        if (user == null || !"ADMIN".equals(user.getRole())) {
            return "redirect:/login";
        }
        return view;
    }

}
