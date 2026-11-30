package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.edupath.entity.AssignmentSubmissionUpload;

// Проверяю принадлежность загруженных файлов ученикам и заданиям.
@Repository
public interface AssignmentSubmissionUploadRepository
        extends JpaRepository<AssignmentSubmissionUpload, Long> {

    // Проверяю, загружал ли этот ученик файл именно для этого задания.
    boolean existsByFileUrlAndUser_IdAndAssignment_Id(
            String fileUrl,
            Long userId,
            Long assignmentId
    );
}
