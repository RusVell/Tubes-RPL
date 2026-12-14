package com.example.schedy.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.schedy.entity.Dosen;
import com.example.schedy.entity.JadwalMengawasUjianGuru;
import com.example.schedy.entity.Kelas;
import com.example.schedy.entity.KelompokMahasiswa;
import com.example.schedy.entity.SlotPresentasi;
import com.example.schedy.entity.Users;
import com.example.schedy.repository.DosenRepository;
import com.example.schedy.repository.JadwalMengawasUjianGuruRepository;
import com.example.schedy.repository.JadwalPresentasiMahasiswaRepository;
import com.example.schedy.repository.KelasRepository;
import com.example.schedy.repository.KelompokMahasiswaRepository;
import com.example.schedy.repository.SlotPresentasiRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

@ExtendWith(MockitoExtension.class)
class DosenControllerTest {
    @Mock
    private KelasRepository kelasRepository;
    @Mock
    private KelompokMahasiswaRepository kelompokMahasiswaRepository;
    @Mock
    private SlotPresentasiRepository slotPresentasiRepository;
    @Mock
    private JadwalPresentasiMahasiswaRepository jadwalPresentasiMahasiswaRepository;
    @Mock
    private DosenRepository dosenRepo;
    @Mock
    private JadwalMengawasUjianGuruRepository jadwalMengawasUjianGuruRepository;

    @InjectMocks
    private DosenController controller;

    private MockHttpSession session;
    private RedirectAttributesModelMap redirect;

    @BeforeEach
    void setUp() {
        Users dosen = new Users();
        dosen.setRole("DOSEN");
        session = new MockHttpSession();
        session.setAttribute("loggedUser", dosen);
        redirect = new RedirectAttributesModelMap();
    }

    @ParameterizedTest
    @CsvSource(value = { "1,2", "2,1", "4,3", "2,7", "7,7", "NULL,3", "2,NULL" }, nullValues = "NULL")
    void menolakBatasAnggotaTidakValidTanpaMenyimpan(Integer min, Integer max) {
        String hasil = controller.buatKelompok(1, "Tim A", min, max, session, redirect);

        assertEquals("redirect:/dosen/dashboard", hasil);
        assertTrue(redirect.getFlashAttributes().containsKey("error"));
        assertFalse(redirect.getFlashAttributes().containsKey("berhasil"));
        verifyNoInteractions(kelasRepository, kelompokMahasiswaRepository);
    }

    @ParameterizedTest
    @CsvSource({ "2,2", "2,6", "3,5", "6,6" })
    void menyimpanBatasAnggotaValidTermasukBatasYangSama(Integer min, Integer max) {
        Kelas kelas = new Kelas();
        kelas.setIdKelas(1);
        when(kelasRepository.findById(1)).thenReturn(Optional.of(kelas));

        String hasil = controller.buatKelompok(1, "Tim A", min, max, session, redirect);

        assertEquals("redirect:/dosen/dashboard", hasil);
        verify(kelompokMahasiswaRepository).save(argThat(kelompok -> kelompok.getKelas() == kelas
                && "Tim A".equals(kelompok.getNamaKelompok())
                && min.equals(kelompok.getMinKelompok())
                && max.equals(kelompok.getMaxKelompok())));
        assertEquals("Kelompok berhasil ditambahkan", redirect.getFlashAttributes().get("berhasil"));
        assertFalse(redirect.getFlashAttributes().containsKey("error"));
    }

    // Jika tidak ada kelompok yang didaftarkan lebih dari 1 slot presentasi
    @Test
    void daftarkanSlotSukses() {
        Kelas kelas = new Kelas();
        kelas.setIdKelas(1);

        KelompokMahasiswa kelompok1 = new KelompokMahasiswa();
        kelompok1.setIdKelompok(1);
        KelompokMahasiswa kelompok2 = new KelompokMahasiswa();
        kelompok2.setIdKelompok(2);

        SlotPresentasi slotPresentasi1 = new SlotPresentasi();
        slotPresentasi1.setKelas(kelas);
        SlotPresentasi slotPresentasi2 = new SlotPresentasi();
        slotPresentasi2.setKelas(kelas);

        when(kelompokMahasiswaRepository.findById(1)).thenReturn(Optional.of(kelompok1));
        when(kelompokMahasiswaRepository.findById(2)).thenReturn(Optional.of(kelompok2));
        when(slotPresentasiRepository.findById(1)).thenReturn(Optional.of(slotPresentasi1));
        when(slotPresentasiRepository.findById(2)).thenReturn(Optional.of(slotPresentasi2));

        List<Integer> listIdKelompok = List.of(1, 2);
        List<Integer> listIdSlot = List.of(1, 2);

        String hasil = controller.daftarkanKelompok(listIdKelompok, listIdSlot, session, redirect);

        verify(jadwalPresentasiMahasiswaRepository, times(2)).save(any());
        assertEquals("redirect:/dosen/penetapanJadwal", hasil);
        assertEquals("1", redirect.getAttribute("filterIdKelas"));
    }

    @Test
    void tambahSlotPresentasiSukses() {
        Kelas kelas = new Kelas();
        kelas.setIdKelas(1);

        when(kelasRepository.findById(1)).thenReturn(Optional.of(kelas));

        Users user = new Users();
        user.setIdUser(8);
        user.setRole("DOSEN");
        session.setAttribute("loggedUser", user);

        Dosen dosen = new Dosen();
        dosen.setUser(user);

        when(dosenRepo.findByUser_IdUser(8)).thenReturn(dosen);

        String hasil = controller.buatSlot(1, "Lab Informatika ", LocalDate.of(2026, 11, 30), LocalTime.of(11, 0),
                LocalTime.of(12, 0), 60, session);

        verify(slotPresentasiRepository).save(any(SlotPresentasi.class));
        verify(jadwalMengawasUjianGuruRepository).save(any(JadwalMengawasUjianGuru.class));

        assertEquals("redirect:/dosen/penetapanJadwal", hasil);
    }

    @Test
    void tambahKelompokSukses() {
        Kelas kelas = new Kelas();
        kelas.setIdKelas(1);

        when(kelasRepository.findById(1)).thenReturn(Optional.of(kelas));

        String hasil = controller.buatKelompok(1, "Kelompok 3 - CDE", 2, 5, session, redirect);

        verify(kelompokMahasiswaRepository).save(any(KelompokMahasiswa.class));

        assertEquals("redirect:/dosen/dashboard", hasil);
    }
}
