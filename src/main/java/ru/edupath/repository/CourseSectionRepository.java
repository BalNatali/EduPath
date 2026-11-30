
package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.CourseSection;

// Создаю репозиторий для работы с разделами курсов в базе данных
public interface CourseSectionRepository
        extends JpaRepository<CourseSection, Long> {

    // Проверяю, существует ли раздел с указанным названием
    boolean existsByName(String name);

    // Проверяю, занято ли название другим разделом при редактировании
    boolean existsByNameAndIdNot(String name, Long id);
}
