
package ru.edupath.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.edupath.entity.User;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // Нахожу пользователя по почте без учёта регистра букв.
    Optional<User> findByEmailIgnoreCase(String email);

    // Проверяю, зарегистрирована ли указанная почта.
    boolean existsByEmailIgnoreCase(String email);

    // Получаю всех учеников, привязанных к конкретному родителю.
    List<User> findAllByParent_IdOrderByFullNameAsc(Long parentId);
}
