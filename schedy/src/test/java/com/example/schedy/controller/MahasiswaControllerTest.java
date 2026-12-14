package com.example.schedy.controller;

import com.example.schedy.entity.AnggotaKelompok;
import com.example.schedy.entity.JadwalKuliah;
import com.example.schedy.entity.JadwalPresentasiMahasiswa;
import com.example.schedy.entity.Kelas;
import com.example.schedy.entity.KelompokMahasiswa;
import com.example.schedy.entity.Mahasiswa;
import com.example.schedy.entity.MataKuliah;
import com.example.schedy.entity.PengambilanKelas;
import com.example.schedy.entity.Semester;
import com.example.schedy.entity.SlotPresentasi;
import com.example.schedy.entity.Users;
import com.example.schedy.repository.AnggotaKelompokRepository;
import com.example.schedy.repository.JadwalKuliahRepository;
import com.example.schedy.repository.JadwalPresentasiMahasiswaRepository;
import com.example.schedy.repository.JadwalUjianRepository;
import com.example.schedy.repository.KelasRepository;
import com.example.schedy.repository.KelompokMahasiswaRepository;
import com.example.schedy.repository.MahasiswaRepository;
import com.example.schedy.repository.PengambilanKelasRepository;
import com.example.schedy.repository.SemesterRepository;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MahasiswaControllerTest {

    @Mock
    private MahasiswaRepository mahasiswaRepo;
    @Mock
    private SemesterRepository semesterRepo;
    @Mock
    private KelasRepository kelasRepo;
    @Mock
    private PengambilanKelasRepository pengambilanRepo;
    @Mock
    private JadwalKuliahRepository jadwalKuliahRepo;
    @Mock
    private JadwalUjianRepository jadwalUjianRepo;
    @Mock
    private KelompokMahasiswaRepository kelompokRepo;
    @Mock
    private AnggotaKelompokRepository anggotaRepo;
    @Mock
    private JadwalPresentasiMahasiswaRepository jadwalPresentasiRepo;
    @Mock
    private HttpSession session;

    @InjectMocks
    private MahasiswaController mahasiswaController;

    private Users userMhs;
    private Mahasiswa mhs;
    private Semester semester;

    @BeforeEach
    void siapkanDataAwal() {
        userMhs = new Users();
        userMhs.setIdUser(1);
        userMhs.setUsername("6182301029");
        userMhs.setNama("Cavell Gunawan");
        userMhs.setRole("MAHASISWA");

        mhs = new Mahasiswa();
        mhs.setNpm("6182301029");
        mhs.setUser(userMhs);

        semester = new Semester();
        semester.setIdSemester(1);
        semester.setTahunAjaran("2024/2025");
        semester.setJenisSemester("Ganjil");
        semester.setStatusAktif(true);
    }

    @Test
    void tambahMatkul_jadwalKosong_harusBerhasilDisimpan() {
        Kelas kelasBaru = buatKelas(2, "IF2101", "PBO", "A");

        when(session.getAttribute("loggedUser")).thenReturn(userMhs);
        when(session.getAttribute("idSemester")).thenReturn(1);
        when(mahasiswaRepo.findByUser_IdUser(1)).thenReturn(mhs);
        when(kelasRepo.findById(2)).thenReturn(Optional.of(kelasBaru));
        when(pengambilanRepo.existsByMahasiswa_NpmAndKelas_IdKelas("6182301029", 2)).thenReturn(false);
        when(pengambilanRepo.findByMahasiswa_NpmAndKelas_Semester_IdSemester("6182301029", 1))
                .thenReturn(List.of());
        when(jadwalKuliahRepo.findByKelas_IdKelas(2)).thenReturn(List.of());
        when(jadwalUjianRepo.findByKelas_IdKelas(2)).thenReturn(List.of());

        RedirectAttributes ra = new RedirectAttributesModelMap();

        String hasil = mahasiswaController.tambahMatkul(2, session, ra);

        assertEquals("redirect:/mahasiswa", hasil);
        assertTrue(ra.getFlashAttributes().containsKey("success"));
        verify(pengambilanRepo).save(any(PengambilanKelas.class));
    }

    @Test
    void tambahMatkul_jadwalBentrok_harusBatalDanMunculPeringatan() {
        Kelas kelasLama = buatKelas(1, "AIF220", "Daspro", "A");
        Kelas kelasBaru = buatKelas(2, "IF2101", "PBO", "A");

        PengambilanKelas sudahDiambil = new PengambilanKelas();
        sudahDiambil.setIdPengambilan(10);
        sudahDiambil.setMahasiswa(mhs);
        sudahDiambil.setKelas(kelasLama);

        JadwalKuliah jadwalLama = buatJadwal(kelasLama, "SENIN", LocalTime.of(8, 0), LocalTime.of(10, 0));
        JadwalKuliah jadwalBaru = buatJadwal(kelasBaru, "SENIN", LocalTime.of(9, 0), LocalTime.of(11, 0));

        when(session.getAttribute("loggedUser")).thenReturn(userMhs);
        when(session.getAttribute("idSemester")).thenReturn(1);
        when(mahasiswaRepo.findByUser_IdUser(1)).thenReturn(mhs);
        when(kelasRepo.findById(2)).thenReturn(Optional.of(kelasBaru));
        when(pengambilanRepo.existsByMahasiswa_NpmAndKelas_IdKelas("6182301029", 2)).thenReturn(false);
        when(pengambilanRepo.findByMahasiswa_NpmAndKelas_Semester_IdSemester("6182301029", 1))
                .thenReturn(List.of(sudahDiambil));
        when(jadwalKuliahRepo.findByKelas_IdKelas(2)).thenReturn(List.of(jadwalBaru));
        when(jadwalKuliahRepo.findByKelas_IdKelasIn(List.of(1))).thenReturn(List.of(jadwalLama));

        RedirectAttributes ra = new RedirectAttributesModelMap();

        String hasil = mahasiswaController.tambahMatkul(2, session, ra);

        assertEquals("redirect:/mahasiswa", hasil);
        assertTrue(ra.getFlashAttributes().containsKey("error"));
        verify(pengambilanRepo, never()).save(any());
    }

    @Test
    void submitKelompok_anggotaKurangDariMinimum_harusDitolak() {
        Kelas kelas = buatKelas(1, "AIF220", "Daspro", "A");
        KelompokMahasiswa kelompok = new KelompokMahasiswa();
        kelompok.setIdKelompok(5);
        kelompok.setNamaKelompok("Kelompok 1");
        kelompok.setMinKelompok(3);
        kelompok.setMaxKelompok(5);
        kelompok.setKelas(kelas);

        PengambilanKelas p1 = buatPengambilan(101, kelas);
        PengambilanKelas p2 = buatPengambilan(102, kelas);

        when(session.getAttribute("loggedUser")).thenReturn(userMhs);
        when(mahasiswaRepo.findByUser_IdUser(1)).thenReturn(mhs);
        when(kelompokRepo.findById(5)).thenReturn(Optional.of(kelompok));
        when(pengambilanRepo.findByMahasiswa_NpmAndKelas_IdKelas("6182301029", 1)).thenReturn(p1);
        when(pengambilanRepo.findById(101)).thenReturn(Optional.of(p1));
        when(pengambilanRepo.findById(102)).thenReturn(Optional.of(p2));
        when(anggotaRepo.findByIdKelompok(5)).thenReturn(List.of());

        RedirectAttributes ra = new RedirectAttributesModelMap();

        String hasil = mahasiswaController.submitKelompok(5, List.of(101, 102), session, ra);

        assertEquals("redirect:/mahasiswa/kelompok?idKelas=1", hasil);
        assertTrue(ra.getFlashAttributes().containsKey("error"));
        verify(anggotaRepo, never()).save(any());
    }

    @Test
    void submitKelompok_anggotaTercukupi_harusTersimpan() {
        Kelas kelas = buatKelas(1, "AIF220", "Daspro", "A");
        KelompokMahasiswa kelompok = new KelompokMahasiswa();
        kelompok.setIdKelompok(5);
        kelompok.setNamaKelompok("Kelompok 1");
        kelompok.setMinKelompok(3);
        kelompok.setMaxKelompok(5);
        kelompok.setKelas(kelas);

        PengambilanKelas p1 = buatPengambilan(101, kelas);
        PengambilanKelas p2 = buatPengambilan(102, kelas);
        PengambilanKelas p3 = buatPengambilan(103, kelas);

        when(session.getAttribute("loggedUser")).thenReturn(userMhs);
        when(mahasiswaRepo.findByUser_IdUser(1)).thenReturn(mhs);
        when(kelompokRepo.findById(5)).thenReturn(Optional.of(kelompok));
        when(pengambilanRepo.findByMahasiswa_NpmAndKelas_IdKelas("6182301029", 1)).thenReturn(p1);
        when(pengambilanRepo.findById(101)).thenReturn(Optional.of(p1));
        when(pengambilanRepo.findById(102)).thenReturn(Optional.of(p2));
        when(pengambilanRepo.findById(103)).thenReturn(Optional.of(p3));
        when(anggotaRepo.findByIdKelompok(5)).thenReturn(List.of());

        RedirectAttributes ra = new RedirectAttributesModelMap();

        String hasil = mahasiswaController.submitKelompok(5, List.of(101, 102, 103), session, ra);

        assertEquals("redirect:/mahasiswa/kelompok?idKelas=1", hasil);
        assertTrue(ra.getFlashAttributes().containsKey("success"));
        verify(anggotaRepo, times(3)).save(any(AnggotaKelompok.class));
    }

    @Test
    void lihatJadwal_menampilkanJadwalKelompokMahasiswa() {
        Kelas kelas = buatKelas(1, "AIF220", "Daspro", "A");
        PengambilanKelas pengambilan = buatPengambilan(101, kelas);

        KelompokMahasiswa kelompok = new KelompokMahasiswa();
        kelompok.setIdKelompok(5);
        kelompok.setNamaKelompok("Kelompok 1");
        kelompok.setMinKelompok(3);
        kelompok.setMaxKelompok(5);
        kelompok.setKelas(kelas);

        AnggotaKelompok anggota = new AnggotaKelompok();
        anggota.setIdKelompok(5);
        anggota.setIdPengambilan(101);
        anggota.setPengambilan(pengambilan);

        SlotPresentasi slot = new SlotPresentasi();
        slot.setTanggal(LocalDate.of(2026, 10, 8));
        slot.setJamMulai(LocalTime.of(8, 0));
        slot.setDurasiMenit(60);
        slot.setLokasi("Lab Kom");

        JadwalPresentasiMahasiswa presentasi = new JadwalPresentasiMahasiswa();
        presentasi.setKelompok(kelompok);
        presentasi.setSlot(slot);

        when(session.getAttribute("loggedUser")).thenReturn(userMhs);
        when(session.getAttribute("idSemester")).thenReturn(1);
        when(mahasiswaRepo.findByUser_IdUser(1)).thenReturn(mhs);
        when(pengambilanRepo.findByMahasiswa_NpmAndKelas_Semester_IdSemester("6182301029", 1))
                .thenReturn(List.of(pengambilan));
        when(anggotaRepo.findByIdPengambilanIn(List.of(101))).thenReturn(List.of(anggota));
        when(jadwalPresentasiRepo.findByKelompok_IdKelompokIn(List.of(5)))
                .thenReturn(new ArrayList<>(List.of(presentasi)));
        when(anggotaRepo.findByIdKelompok(5)).thenReturn(List.of(anggota));

        Model model = new ConcurrentModel();

        String hasil = mahasiswaController.lihatJadwal(session, model);

        assertEquals("Mahasiswa/jadwalMahasiswa", hasil);
        List<?> jadwalList = (List<?>) model.getAttribute("jadwalList");
        assertEquals(1, jadwalList.size());
    }

    // ---- helper bikin data dummy buat test ----
    private Kelas buatKelas(int id, String kode, String namaMk, String namaKelas) {
        MataKuliah mk = new MataKuliah();
        mk.setIdMatkul(id);
        mk.setKodeMatkul(kode);
        mk.setNamaMatkul(namaMk);

        Kelas k = new Kelas();
        k.setIdKelas(id);
        k.setNamaKelas(namaKelas);
        k.setMataKuliah(mk);
        k.setSemester(semester);
        return k;
    }

    private JadwalKuliah buatJadwal(Kelas kelas, String hari, LocalTime mulai, LocalTime selesai) {
        JadwalKuliah jk = new JadwalKuliah();
        jk.setKelas(kelas);
        jk.setHari(hari);
        jk.setJamMulai(mulai);
        jk.setJamSelesai(selesai);
        return jk;
    }

    private PengambilanKelas buatPengambilan(int id, Kelas kelas) {
        PengambilanKelas p = new PengambilanKelas();
        p.setIdPengambilan(id);
        p.setMahasiswa(mhs);
        p.setKelas(kelas);
        return p;
    }
}

