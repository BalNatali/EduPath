package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ru.edupath.entity.DiagnosticResult;

import java.util.List;
import java.util.Optional;

// Получаю сохранённые результаты входного контроля знаний.
public interface DiagnosticResultRepository
        extends JpaRepository<DiagnosticResult, Long> {

    // Получаю историю диагностик конкретного ученика.
    List<DiagnosticResult> findAllByUser_IdOrderByCompletedAtDesc(
            Long userId
    );

    // Получаю последнюю завершённую диагностику ученика.
    Optional<DiagnosticResult> findFirstByUser_IdOrderByCompletedAtDesc(
            Long userId
    );

    // Получаю последнюю диагностику ученика по конкретному направлению.
    Optional<DiagnosticResult>
    findFirstByUser_IdAndSection_IdOrderByCompletedAtDesc(
            Long userId,
            Long sectionId
    );

    // Проверяю, проходил ли ученик входной контроль по направлению.
    boolean existsByUser_IdAndSection_Id(
            Long userId,
            Long sectionId
    );

    // Получаю общую историю диагностик для административной панели.
    List<DiagnosticResult> findAllByOrderByCompletedAtDesc();

    // Проверяю, сохранены ли результаты по конкретному тесту.
    boolean existsByDiagnosticTest_Id(Long testId);

    // Отвязываю результаты от раздела, сохраняя историю диагностики.
    @Modifying
    @Query("""
            update DiagnosticResult result
            set result.section = null
            where result.section.id = :sectionId
            """)
    int detachSectionFromResults(@Param("sectionId") Long sectionId);
}
