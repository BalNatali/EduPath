package ru.edupath.entity;

// Определяю роли, доступные в образовательной платформе.
public enum UserRole {
    STUDENT,
    ADULT_STUDENT,
    PARENT,
    TEACHER,
    MANAGER,
    LEADERSHIP,
    ADMIN;

    // Проверяю, относится ли аккаунт к настоящему ученику.
    public boolean isLearner() {
        return this == STUDENT || this == ADULT_STUDENT;
    }

    // Проверяю, относится ли аккаунт к сотрудникам образовательной платформы.
    public boolean isStaff() {
        return this == TEACHER || this == MANAGER || this == LEADERSHIP;
    }

    // Разрешаю ученикам, сотрудникам и администратору пользоваться личным учебным кабинетом.
    // Родитель использует отдельный кабинет и учебные действия ребёнка не выполняет.
    public boolean canAccessLearnerCabinet() {
        return isLearner() || isStaff() || this == ADMIN;
    }
}