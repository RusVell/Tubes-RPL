package com.example.schedy.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.example.schedy.controller.Admin.AdminController;
import com.example.schedy.entity.JadwalPresentasiMahasiswa;
import com.example.schedy.entity.Kelas;
import com.example.schedy.entity.KelompokMahasiswa;
import com.example.schedy.entity.Semester;
import com.example.schedy.entity.SlotPresentasi;
import com.example.schedy.entity.Users;
import com.example.schedy.repository.JadwalKuliahRepository;
import com.example.schedy.repository.JadwalPresentasiMahasiswaRepository;
import com.example.schedy.repository.JadwalUjianRepository;
import com.example.schedy.repository.KelasRepository;
import com.example.schedy.repository.KelompokMahasiswaRepository;
import com.example.schedy.repository.MataKuliahRepository;
import com.example.schedy.repository.SemesterRepository;
import com.example.schedy.repository.UsersRepository;
import com.example.schedy.service.AkademicDataService;


@ExtendWith(MockitoExtension.class)
public class AdminControllerTest{
    //objek tiruan
    @Mock 
    private SemesterRepository semesterRepository;
    @Mock private KelasRepository kelasRepository;
    @Mock private JadwalUjianRepository ujianRepository;
    @Mock private UsersRepository usersRepository;
    @Mock private MataKuliahRepository matkulRepository;
    @Mock private JadwalKuliahRepository kuliahRepository;
    @Mock private AkademicDataService akademicDataService;
    @Mock private KelompokMahasiswaRepository kelompokRepository;
    @Mock private JadwalPresentasiMahasiswaRepository presentasiRepository;
    @InjectMocks 
    private AuthController authController;
    @InjectMocks 
    private   AdminController adminController;

    private  MockHttpSession session;
     private ExtendedModelMap model;
    private  RedirectAttributesModelMap redirect;

    @BeforeEach 
    void setUp(){
        session=new MockHttpSession();
        redirect= new  RedirectAttributesModelMap();
        model=new ExtendedModelMap();
        Users admin=new Users(); //anggap pengguna login sebagai admin
        admin.setRole("ADMIN");
        session.setAttribute("loggedUser", admin);
    }

    

    @Test 
    void loginadminberhasil(){
        //data tiruan
        Users admin=new Users();
        admin.setUsername("admin");
        admin.setRole("ADMIN");
        admin.setPasswordHash(new BCryptPasswordEncoder().encode("123"));
       
        //menggantikan database
        when(usersRepository.findByUsername("admin")).thenReturn(admin);

        String hasil=authController.processLogin("admin","123",model,session);
        assertEquals("redirect:/admin", hasil);
        assertSame(admin, session.getAttribute("loggedUser"));
    }
    @Test 
    void melihatDashboardPresentasi(){
 Semester semester = new Semester();
        semester.setIdSemester(1);
        semester.setStatusAktif(true);
        //membuat kelas baru
        Kelas kelas = new Kelas();
        kelas.setIdKelas(10);

        //membuat 2 kelompok
        KelompokMahasiswa kelompok1 = new KelompokMahasiswa();
        kelompok1.setIdKelompok(1);
        KelompokMahasiswa kelompok2 = new KelompokMahasiswa();
        kelompok2.setIdKelompok(2);

        //membuat slot
        SlotPresentasi slot = new SlotPresentasi();
        slot.setTanggal(LocalDate.of(2026, 12, 10));
        slot.setJamMulai(LocalTime.of(8, 0));

        //membuat jadwal scheduled
        JadwalPresentasiMahasiswa jadwal =
                new JadwalPresentasiMahasiswa();

        jadwal.setKelompok(kelompok1);
        jadwal.setSlot(slot);

        //database dummy
        when(semesterRepository.findAllByOrderByIdSemesterDesc())
                .thenReturn(List.of(semester));

        when(kelasRepository.findBySemester_IdSemester(1))
                .thenReturn(List.of(kelas));

        when(kelompokRepository.findByKelas_IdKelasIn(List.of(10)))
                .thenReturn(List.of(kelompok1, kelompok2));

        when(presentasiRepository.findByKelompok_IdKelompokIn(
                List.of(1, 2)
        )).thenReturn(List.of(jadwal));

        String hasil = adminController.dashboard(session, model);

        // Controller menyimpan kedua jumlah ini sebagai long.
        long sudahDijadwalkan =
                (long) model.getAttribute("jumlahscheduled");

        long belumDijadwalkan =
                (long) model.getAttribute("jumlahunscheduled");

        assertEquals("Admin/Dashboard_Admin", hasil); //pengecekan nama halaman apakah sudah sesuai
        assertEquals(2, model.getAttribute("TotalKelompok"));
        assertEquals(1, sudahDijadwalkan);//cek apakah benar scheduledmnya
        assertEquals(1, belumDijadwalkan);//cek apakah salah unschedulednya
        assertEquals(List.of(jadwal), model.getAttribute("jadwallist"));//cek jadwal dummy dan di controller
    
    }

    @Test
    void menggantiSemesterMembukaDashboardDenganSemesterPilihan() {
        Semester semesterAktif = new Semester();
        semesterAktif.setIdSemester(1);
        semesterAktif.setStatusAktif(true);

        Semester semesterPilihan = new Semester();
        semesterPilihan.setIdSemester(2);
        semesterPilihan.setStatusAktif(false);

        session.setAttribute("idSemester", 1);
        when(semesterRepository.existsById(2)).thenReturn(true);
        when(semesterRepository.findAllByOrderByIdSemesterDesc())
                .thenReturn(List.of(semesterAktif, semesterPilihan));

        SemesterController semesterController = new SemesterController(semesterRepository);
        String tujuan = semesterController.pilihSemester(2, session);
        assertEquals("redirect:/admin", tujuan);

        String halaman = adminController.dashboard(session, model);
        assertEquals("Admin/Dashboard_Admin", halaman);
        assertEquals(2, session.getAttribute("idSemester"));
        assertEquals(2, model.getAttribute("idSemester"));
        verify(kelasRepository).findBySemester_IdSemester(2);
    }

    @Test  
    void menambahkansemesterbaru(){
        Semester semester=new Semester();
        semester.setIdSemester(1);

        //database dummy untuk menjawab bahwa si 2026/2027 ganjil belum ada
        when(semesterRepository.existsByTahunAjaranAndJenisSemester("2026/2027", "Ganjil")).thenReturn(false);

        //simulasi proses menyimpan
        when(semesterRepository.save(any(Semester.class))).thenReturn(semester);
        //method asli
        String hasil=adminController.tambahSemester(session, "2026/2027", "Ganjil", redirect);
       
        verify(semesterRepository).save(any(Semester.class));//memastikan bahwa metode save repository benar benar dipanggil sebanyak 1kali


         assertEquals("redirect:/admin/semester", hasil); // meastikan setelah pengguna berhasil menyimpan redirect lagi  ke halaman semester
        assertEquals(1, session.getAttribute("idSemester")); //memastikan id semester 1 masuk ke dalam session

        assertEquals(
                "Semester berhasil ditambahkan.",
                redirect.getFlashAttributes().get("semesterSuccess") // memastikan controller mengirim pesan sementara
        );
    }
}
