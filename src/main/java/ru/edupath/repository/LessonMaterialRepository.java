package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.edupath.entity.LessonMaterial;

import java.util.List;

// Получаю и сохраняю дополнительные материалы уроков.
@Repository
public interface LessonMaterialRepository
        extends JpaRepository<LessonMaterial, Long> {

    void deleteAllByLesson_Id(Long lessonId);

    // Получаю все файлы выбранного урока по дате добавления.
    List<LessonMaterial> findAllByLesson_IdOrderByCreatedAtAsc(Long lessonId);

    // Проверяю, переносился ли старый материал в новую таблицу.
    boolean existsByLesson_IdAndFileUrl(Long lessonId, String fileUrl);
}