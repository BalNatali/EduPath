package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.edupath.entity.AssignmentFile;

import java.util.List;

// Получаю и сохраняю дополнительные файлы заданий.
@Repository
public interface AssignmentFileRepository
        extends JpaRepository<AssignmentFile, Long> {

    void deleteAllByAssignment_Id(Long assignmentId);

    // Получаю все файлы выбранного задания по дате добавления.
    List<AssignmentFile> findAllByAssignment_IdOrderByCreatedAtAsc(
            Long assignmentId
    );

    // Проверяю, переносился ли старый файл в новую таблицу.
    boolean existsByAssignment_IdAndFileUrl(
            Long assignmentId,
            String fileUrl
    );
}