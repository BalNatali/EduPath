package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.DiagnosticTest;

import java.util.List;

public interface DiagnosticTestRepository
        extends JpaRepository<DiagnosticTest, Long> {

    List<DiagnosticTest> findAllBySection_IdOrderByIdAsc(Long sectionId);

    List<DiagnosticTest> findAllBySection_IdAndActiveTrueOrderByIdAsc(
            Long sectionId
    );

    boolean existsBySection_Id(Long sectionId);
}
