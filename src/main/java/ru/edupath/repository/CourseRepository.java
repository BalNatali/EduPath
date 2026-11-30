
package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.Course;

import java.util.List;

// Создаю репозиторий для поиска и хранения учебных курсов.
public interface CourseRepository extends JpaRepository<Course, Long> {

    // Проверяю, существует ли курс с указанным названием.
    boolean existsByTitle(String title);

    // Проверяю, занято ли название другим курсом при редактировании.
    boolean existsByTitleAndIdNot(String title, Long id);

    // Проверяю, есть ли курсы, привязанные к указанному разделу.
    boolean existsBySection_Id(Long sectionId);

    // Ищу курсы по части названия без учёта регистра.
    List<Course> findAllByTitleContainingIgnoreCaseOrderByTitleAsc(
            String title
    );

    // Получаю курсы выбранного направления с подходящим уровнем знаний.
    List<Course> findAllBySection_IdAndKnowledgeLevelIgnoreCaseOrderByTitleAsc(
            Long sectionId,
            String knowledgeLevel
    );

    // Получаю все курсы выбранного направления, если точного уровня нет.
    List<Course> findAllBySection_IdOrderByTitleAsc(Long sectionId);
}
