package com.example.schedy.service;

import com.example.schedy.entity.Dosen;
import com.example.schedy.entity.Kelas;
import com.example.schedy.entity.MataKuliah;
import com.example.schedy.entity.Semester;
import com.example.schedy.repository.DosenRepository;
import com.example.schedy.repository.KelasRepository;
import com.example.schedy.repository.MataKuliahRepository;
import com.example.schedy.repository.SemesterRepository;
import com.example.schedy.service.AkademicDataService.MatkulForm;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TambahMatkulServiceTest {
    @Mock private SemesterRepository semesters;
    @Mock private DosenRepository dosen;
    @Mock private MataKuliahRepository matakuliah;
    @Mock private KelasRepository kelas;

    // Service asli dijalankan, sedangkan repository diganti objek tiruan.
    @InjectMocks
    private AkademicDataService service;

    @Test
    void menambahMataKuliahDanKelasDenganDataValid() {
        // 1. Siapkan semester dan dosen yang sudah terdaftar.
        Semester semester = new Semester();
        semester.setIdSemester(1);
        Dosen pengajar = new Dosen();
        pengajar.setNidn("618221");

        when(semesters.findById(1)).thenReturn(Optional.of(semester));
        when(dosen.findById("618221")).thenReturn(Optional.of(pengajar));
        when(kelas.findBySemester_IdSemester(1)).thenReturn(List.of());
        when(matakuliah.findByKodeMatkulIgnoreCase("AIF23302")).thenReturn(List.of());

        // 2. Jalankan fitur tambah mata kuliah yang sebenarnya.
        MatkulForm form = new MatkulForm("AIF23302", "Basis Data", 3, "A", "618221");
        service.tambahMatkul(form, 1);

        // 3. Periksa langsung data yang dikirim ke save().
        verify(matakuliah).save(argThat((MataKuliah matkul) -> // argthat memeriksa apakah data yang dikirim ke save() sesuai kode , nama dll
                "AIF23302".equals(matkul.getKodeMatkul())
                && "Basis Data".equals(matkul.getNamaMatkul())
                && matkul.getSks() == 3));

        verify(kelas).save(argThat((Kelas kelas) ->
                "A".equals(kelas.getNamaKelas())
                && kelas.getMataKuliah() != null
                && "AIF23302".equals(kelas.getMataKuliah().getKodeMatkul())
                && "Basis Data".equals(kelas.getMataKuliah().getNamaMatkul())
                && kelas.getMataKuliah().getSks() == 3
                && kelas.getSemester() == semester
                && kelas.getDosen() == pengajar));
    }
}
