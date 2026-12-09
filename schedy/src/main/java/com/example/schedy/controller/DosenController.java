package com.example.schedy.controller;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

import org.aspectj.weaver.patterns.ConcreteCflowPointcut.Slot;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.schedy.entity.AnggotaKelompok;
import com.example.schedy.entity.Dosen;
import com.example.schedy.entity.JadwalMengawasUjianGuru;
import com.example.schedy.entity.JadwalPresentasiMahasiswa;
import com.example.schedy.entity.Kelas;
import com.example.schedy.entity.KelompokMahasiswa;
import com.example.schedy.entity.MataKuliah;
import com.example.schedy.entity.Semester;
import com.example.schedy.entity.SlotPresentasi;
import com.example.schedy.entity.Users;
import com.example.schedy.repository.AnggotaKelompokRepository;
import com.example.schedy.repository.DosenRepository;
import com.example.schedy.repository.JadwalMengawasUjianGuruRepository;
import com.example.schedy.repository.JadwalPresentasiMahasiswaRepository;
import com.example.schedy.repository.KelasRepository;
import com.example.schedy.repository.KelompokMahasiswaRepository;
import com.example.schedy.repository.MahasiswaRepository;
import com.example.schedy.repository.MataKuliahRepository;
import com.example.schedy.repository.SemesterRepository;
import com.example.schedy.repository.SlotPresentasiRepository;
import com.example.schedy.repository.UsersRepository;
import com.example.schedy.entity.SlotPresentasi;
import com.example.schedy.entity.JadwalPresentasiMahasiswa;
import com.example.schedy.repository.SlotPresentasiRepository;
import com.example.schedy.repository.JadwalPresentasiMahasiswaRepository;

import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/dosen")
public class DosenController {
    @Autowired
    private DosenRepository dosenRepo;

    @Autowired
    private SemesterRepository semesterRepo;

    @Autowired
    private KelompokMahasiswaRepository kelompokMahasiswaRepository;

    @Autowired
    private KelasRepository kelasRepository;

    @Autowired
    private AnggotaKelompokRepository anggotaKelompokRepository;

    @Autowired
    private UsersRepository usersRepository;

    @Autowired
    private MahasiswaRepository mahasiswaRepository;

    @Autowired
    private SlotPresentasiRepository slotPresentasiRepository;

    @Autowired
    private JadwalPresentasiMahasiswaRepository jadwalPresentasiMahasiswaRepository;

    @Autowired
    private JadwalMengawasUjianGuruRepository jadwalMengawasUjianGuruRepository;

    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(required = false) Integer filterIdKelas, HttpSession session, Model model) {
        Users user = (Users) session.getAttribute("loggedUser");
        if (user == null || !user.getRole().equals("DOSEN"))
            return "redirect:/login";

        Dosen dosen = dosenRepo.findByUser_IdUser(user.getIdUser());
        Integer idSemester = getIdSemester(session);

        List<Kelas> daftarKelas = kelasRepository.findByDosen_NidnAndSemester_idSemester(dosen.getNidn(), idSemester);
        List<KelompokMahasiswa> daftarKelompok;

        if (filterIdKelas != null) {
            daftarKelompok = kelompokMahasiswaRepository.findByKelas_IdKelas(filterIdKelas);
        } else {
            daftarKelompok = new ArrayList<>();
        }

        for (KelompokMahasiswa k : daftarKelompok) {
            Integer jumlahAnggota = anggotaKelompokRepository.countByIdKelompok(k.getIdKelompok());
            k.setJumlahAnggota(jumlahAnggota);
        }

        model.addAttribute("daftarKelompok", daftarKelompok);
        model.addAttribute("daftarKelas", daftarKelas);
        model.addAttribute("selectedIdKelas", filterIdKelas);

        isiTopbar(model, user, idSemester);

        return "Dosen/Dashboard_Dosen";
    }

    @GetMapping("/JadwalPresentasi")
    public String jadwalPresentasi(
            @RequestParam(required = false) Integer filterIdSemester,
            @RequestParam(required = false) Integer filterIdMatkul,
            @RequestParam(required = false) LocalDate tanggal,
            HttpSession session,
            Model model) {

        Users user = (Users) session.getAttribute("loggedUser");

        if (user == null || !user.getRole().equals("DOSEN")) {
            return "redirect:/login";
        }

        Dosen dosen = dosenRepo.findByUser_IdUser(user.getIdUser());

        Integer idSemester = filterIdSemester != null
                ? filterIdSemester
                : getIdSemester(session);

        List<Semester> daftarSemester = semesterRepo.findAllByOrderByIdSemesterDesc();

        model.addAttribute("daftarSemester", daftarSemester);
        model.addAttribute("selectedIdSemester", idSemester);

        List<Kelas> daftarKelas = kelasRepository.findByDosen_NidnAndSemester_idSemester(
                dosen.getNidn(),
                idSemester);

        model.addAttribute("daftarKelas", daftarKelas);

        List<MataKuliah> daftarMataKuliah = new ArrayList<>();

        for (Kelas kelas : daftarKelas) {
            MataKuliah mataKuliah = kelas.getMataKuliah();

            if (mataKuliah != null && daftarMataKuliah.stream()
                    .noneMatch(m -> m.getIdMatkul().equals(mataKuliah.getIdMatkul()))) {
                daftarMataKuliah.add(mataKuliah);
            }
        }

        model.addAttribute("daftarMataKuliah", daftarMataKuliah);

        model.addAttribute("selectedIdMatkul", filterIdMatkul);

        LocalDate tanggalReferensi = tanggal != null ? tanggal : LocalDate.now();

        LocalDate tanggalAwalMinggu = tanggalReferensi.with(
                TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        LocalDate tanggalAkhirMinggu = tanggalAwalMinggu.plusDays(4);

        LocalDate mingguSebelumnya = tanggalAwalMinggu.minusWeeks(1);
        LocalDate mingguBerikutnya = tanggalAwalMinggu.plusWeeks(1);

        List<Integer> idKelas = new ArrayList<>();

        for (Kelas kelas : daftarKelas) {
            if (filterIdMatkul == null ||
                    (kelas.getMataKuliah() != null &&
                            kelas.getMataKuliah().getIdMatkul().equals(filterIdMatkul))) {

                idKelas.add(kelas.getIdKelas());
            }
        }

        List<SlotPresentasi> daftarSlot = new ArrayList<>();

        if (!idKelas.isEmpty()) {
            daftarSlot = slotPresentasiRepository.findByKelas_IdKelasInAndTanggalBetween(
                    idKelas,
                    tanggalAwalMinggu,
                    tanggalAkhirMinggu);
        }

        model.addAttribute("daftarSlot", daftarSlot);

        List<Integer> idSlot = new ArrayList<>();

        for (SlotPresentasi slot : daftarSlot) {
            idSlot.add(slot.getIdSlot());
        }

        List<JadwalPresentasiMahasiswa> daftarPenetapan = new ArrayList<>();

        if (!idSlot.isEmpty()) {
            daftarPenetapan = jadwalPresentasiMahasiswaRepository.findBySlot_IdSlotIn(idSlot);
        }

        model.addAttribute("daftarPenetapan", daftarPenetapan);

        Map<Integer, JadwalPresentasiMahasiswa> penetapanPerSlot = new HashMap<>();

        for (JadwalPresentasiMahasiswa penetapan : daftarPenetapan) {
            penetapanPerSlot.put(
                    penetapan.getSlot().getIdSlot(),
                    penetapan);
        }

        model.addAttribute("penetapanPerSlot", penetapanPerSlot);

        List<LocalDate> daftarHari = new ArrayList<>();

        for (int i = 0; i < 5; i++) {
            daftarHari.add(tanggalAwalMinggu.plusDays(i));
        }

        model.addAttribute("daftarHari", daftarHari);

        List<String> daftarWaktu = new ArrayList<>();

        for (int jam = 8; jam <= 17; jam++) {
            daftarWaktu.add(String.format("%02d:00", jam));
            if(jam<17){
            daftarWaktu.add(String.format("%02d:30", jam));}
        }
        

        model.addAttribute("daftarWaktu", daftarWaktu);

        model.addAttribute("tanggalAwalMinggu", tanggalAwalMinggu);
        model.addAttribute("tanggalAkhirMinggu", tanggalAkhirMinggu);
        model.addAttribute("mingguSebelumnya", mingguSebelumnya);
        model.addAttribute("mingguBerikutnya", mingguBerikutnya);

        isiTopbar(model, user, getIdSemester(session));

        return "Dosen/Jadwal_Presentasi";
    }

    @PostMapping("/dashboard/buatKelompok")
    public String buatKelompok(@RequestParam Integer idKelas, @RequestParam String namaKelompok,
            @RequestParam Integer minAnggota, @RequestParam Integer maxAnggota, HttpSession session,
            RedirectAttributes redirectAttributes) {
        Users user = (Users) session.getAttribute("loggedUser");
        if (user == null || !user.getRole().equals("DOSEN"))
            return "redirect:/login";

        if (namaKelompok.length() < 3 || namaKelompok.length() > 25) {
            redirectAttributes.addFlashAttribute("error", "Nama kelompok harus terdiri dari 3 sampai 10 karakter.");
            return "redirect:/dosen/dashboard";
        }

        if (minAnggota == null || maxAnggota == null
                || minAnggota < 2 || minAnggota > 6
                || maxAnggota < 2 || maxAnggota > 6 || maxAnggota < minAnggota) {
            redirectAttributes.addFlashAttribute("error",
                    "Batas anggota harus 2 sampai 6 orang, dan maksimum tidak boleh kurang dari minimum.");
            return "redirect:/dosen/dashboard";
        }

        Optional<Kelas> kelasOpt = kelasRepository.findById(idKelas);
        Kelas kelas = kelasOpt.get();

        KelompokMahasiswa newKelompok = new KelompokMahasiswa();
        newKelompok.setKelas(kelas);
        newKelompok.setNamaKelompok(namaKelompok);
        newKelompok.setMinKelompok(minAnggota);
        newKelompok.setMaxKelompok(maxAnggota);

        kelompokMahasiswaRepository.save(newKelompok);

        redirectAttributes.addFlashAttribute("berhasil", "Kelompok berhasil ditambahkan");
        return "redirect:/dosen/dashboard";
    }

    @GetMapping("/detailKelompok/{idKelompok}")
    @ResponseBody
    public ResponseEntity<?> detailKelompok(@PathVariable Integer idKelompok, HttpSession session) {
        Users user = (Users) session.getAttribute("loggedUser");
        if (user == null || !user.getRole().equals("DOSEN"))
            return null;

        List<AnggotaKelompok> anggotaKelompok = anggotaKelompokRepository.findByIdKelompok(idKelompok);

        List<Map<String, String>> daftarAnggota = new ArrayList<>();

        for (AnggotaKelompok anggota : anggotaKelompok) {
            String npm = anggota.getPengambilan().getMahasiswa().getNpm();
            Integer idUser = mahasiswaRepository.findIdUserByNpm(npm);
            String name = anggota.getPengambilan().getMahasiswa().getUser().getNama();

            Map<String, String> mahasiswa = new HashMap<>();
            mahasiswa.put("npm", npm);
            mahasiswa.put("nama", name);
            daftarAnggota.add(mahasiswa);
        }

        return ResponseEntity.ok(daftarAnggota);
    }

    private Integer getIdSemester(HttpSession session) {
        Integer idSemester = (Integer) session.getAttribute("idSemester");
        if (idSemester == null) {
            Semester aktif = semesterRepo.findFirstByStatusAktifTrue();
            if (aktif != null) {
                idSemester = aktif.getIdSemester();
                session.setAttribute("idSemester", idSemester);
            }
        }
        return idSemester;
    }

    @GetMapping("/penetapanJadwal")
    public String penetapanJadwal(@RequestParam(required = false) Integer filterIdKelas,
            HttpSession session, Model model) {
        Users user = (Users) session.getAttribute("loggedUser");
        if (user == null || !user.getRole().equals("DOSEN"))
            return "redirect:/login";

        Dosen dosen = dosenRepo.findByUser_IdUser(user.getIdUser());
        Integer idSemester = getIdSemester(session);

        List<Kelas> daftarKelas = kelasRepository.findByDosen_NidnAndSemester_idSemester(dosen.getNidn(), idSemester);
        List<KelompokMahasiswa> daftarKelompok;
        List<SlotPresentasi> daftarSlotPresentasi;
        if (filterIdKelas != null) {
            daftarKelompok = kelompokMahasiswaRepository.findByKelas_IdKelas(filterIdKelas);
            daftarSlotPresentasi = slotPresentasiRepository.findByKelas_IdKelas(filterIdKelas);
        } else {
            daftarKelompok = new ArrayList<>();
            daftarSlotPresentasi = new ArrayList<>();
        }

        List<KelompokMahasiswa> daftarKelompokBelumTerdaftar = new ArrayList<>();

        for (KelompokMahasiswa kelompok : daftarKelompok) {
            boolean terdaftar = jadwalPresentasiMahasiswaRepository.findByKelompok_IdKelompok(kelompok.getIdKelompok())
                    .isPresent();

            if (terdaftar) {
                kelompok.setTerdaftar("Terdaftar");
            } else {
                daftarKelompokBelumTerdaftar.add(kelompok);
                kelompok.setTerdaftar("Belum Terdaftar");
            }
        }

        for (SlotPresentasi slotPresentasi : daftarSlotPresentasi) {
            Optional<JadwalPresentasiMahasiswa> jadwalOpt = jadwalPresentasiMahasiswaRepository
                    .findBySlot_IdSlot(slotPresentasi.getIdSlot());

            if (jadwalOpt.isEmpty()) {
                slotPresentasi.setTerdaftar("Belum Terdaftar");
            } else {
                JadwalPresentasiMahasiswa jadwalPresentasiMahasiswa = jadwalOpt.get();
                slotPresentasi.setTerdaftar("Terdaftar");

                String namaKelompok = jadwalPresentasiMahasiswa.getKelompok().getNamaKelompok();
                slotPresentasi.setNamaKelompok(namaKelompok);
            }
        }

        model.addAttribute("daftarKelompok", daftarKelompok);
        model.addAttribute("daftarKelas", daftarKelas);
        model.addAttribute("daftarSlotPresentasi", daftarSlotPresentasi);
        model.addAttribute("daftarKelompokBelumTerdaftar", daftarKelompokBelumTerdaftar);
        model.addAttribute("selectedIdKelas", filterIdKelas);

        isiTopbar(model, user, idSemester);

        return "Dosen/PenetapanJadwal";
    }

    @PostMapping("/penetapanJadwal/buatslotpresentasi")
    public String buatSlot(
            @RequestParam Integer idKelas,
            @RequestParam String lokasiRuangan,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime waktuMulai,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime waktuSelesai,
            @RequestParam Integer durasi,
            HttpSession session) {
        Users user = (Users) session.getAttribute("loggedUser");
        if (user == null || !user.getRole().equals("DOSEN"))
            return "redirect:/login";

        if (lokasiRuangan.length() < 5) {
            return "redirect:/dosen/penetapanJadwal";
        }

        Optional<Kelas> kelasopt = kelasRepository.findById(idKelas);
        Kelas kelas = kelasopt.get();

        SlotPresentasi slotPresentasi = new SlotPresentasi();
        slotPresentasi.setKelas(kelas);
        slotPresentasi.setTanggal(tanggal);
        slotPresentasi.setJamMulai(waktuMulai);
        slotPresentasi.setDurasiMenit(durasi);
        slotPresentasi.setLokasi(lokasiRuangan);

        Dosen dosen = dosenRepo.findByUser_IdUser(user.getIdUser());

        JadwalMengawasUjianGuru jadwalMengawasUjianGuru = new JadwalMengawasUjianGuru();
        jadwalMengawasUjianGuru.setDosen(dosen);
        jadwalMengawasUjianGuru.setJamMulai(waktuMulai);
        jadwalMengawasUjianGuru.setJamSelesai(waktuSelesai);
        jadwalMengawasUjianGuru.setTanggal(tanggal);

        slotPresentasiRepository.save(slotPresentasi);
        jadwalMengawasUjianGuruRepository.save(jadwalMengawasUjianGuru);

        return "redirect:/dosen/penetapanJadwal";
    }

    @PostMapping("/penetapanJadwal/daftarjadwalkelompok")
    public String daftarkanKelompok(
            @RequestParam(required = false) List<Integer> idKelompokSelect,
            @RequestParam(required = false) List<Integer> idSlot,
            HttpSession session,
            RedirectAttributes redirectAttributes
            ) {
        Users user = (Users) session.getAttribute("loggedUser");
        if (user == null || !user.getRole().equals("DOSEN")) {
            return "redirect:/login";
        }

        if (idKelompokSelect == null || idSlot == null) {
            return "redirect:/dosen/penetapanJadwal";
        }
        if (idKelompokSelect.size() != idSlot.size()) {
            return "redirect:/dosen/penetapanJadwal";
        }
        // Untuk Mengecek apakah ada kelas yang dilih 2 kali ke slot presentasi
        HashSet<Integer> cekDuplikat = new HashSet<>();

        for (int i = 0; i < idKelompokSelect.size(); i++) {
            Integer idKelompok = idKelompokSelect.get(i);
            if (idKelompok == null) {
                continue;
            }
            if (!cekDuplikat.add(idKelompok)) {
                Optional<KelompokMahasiswa> kelompok = kelompokMahasiswaRepository.findById(idKelompok);
                String namaKelompok = kelompok.get().getNamaKelompok();
                redirectAttributes.addFlashAttribute("error",
                        "Kelompok " + namaKelompok + " Didaftarkan lebih dari 1 slot presentasi");
                return "redirect:/dosen/penetapanJadwal";
            }
        }

        Integer idKelas = null;

        for (int i = 0; i < idKelompokSelect.size(); i++) {
            Integer idKelompok = idKelompokSelect.get(i);

            if (idKelompok == null) {
                continue;
            }
            Optional<KelompokMahasiswa> kelompokOpt = kelompokMahasiswaRepository.findById(idKelompokSelect.get(i));
            KelompokMahasiswa kelompok = kelompokOpt.get();

            Optional<SlotPresentasi> slotOpt = slotPresentasiRepository.findById(idSlot.get(i));
            SlotPresentasi slotPresentasi = slotOpt.get();

            JadwalPresentasiMahasiswa jadwalPresentasiMahasiswa = new JadwalPresentasiMahasiswa();
            jadwalPresentasiMahasiswa.setKelompok(kelompok);
            jadwalPresentasiMahasiswa.setSlot(slotPresentasi);

            jadwalPresentasiMahasiswaRepository.save(jadwalPresentasiMahasiswa);

            idKelas = slotPresentasi.getKelas().getIdKelas();
        }

        if (idKelas != null) {
            redirectAttributes.addAttribute("filterIdKelas", idKelas);
        }

        return "redirect:/dosen/penetapanJadwal";
    }

    private void isiTopbar(Model model, Users user, Integer idSemester) {
        model.addAttribute("namaUser", user.getNama());
        model.addAttribute("semesterList", semesterRepo.findAllByOrderByIdSemesterDesc());
        model.addAttribute("idSemester", idSemester);
    }
}
