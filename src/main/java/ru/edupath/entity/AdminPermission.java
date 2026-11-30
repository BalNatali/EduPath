
package ru.edupath.entity;

// Перечисляю разделы, доступ к которым можно отдельно выдавать сотрудникам.
public enum AdminPermission {
    MANAGE_USERS,
    MANAGE_STAFF,
    MANAGE_COURSES,
    MANAGE_LESSONS,
    MANAGE_ASSIGNMENTS,
    MANAGE_CRM,
    MANAGE_SCHEDULES,
    MANAGE_COURSE_ACCESS
}
