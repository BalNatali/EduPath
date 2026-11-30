# Краткий перечень изменений этой итерации

Исходная точка: `EduPath_final.zip` (предыдущая поставка). Проверка: «lint/build» — ESLint и сборка frontend выполнены; «не запускалось» — требует Maven и PostgreSQL, в среде подготовки их не было.

| Файл | Причина | Результат | Проверка |
|---|---|---|---|
| `service/CourseAccessService.java` (новый) | Задания открывались без входа и без проверки доступа к курсу (`GET /api/assignments/{id}`, `/api/lessons/{id}/assignments`) | Единая проверка доступа к курсу, урока и задания | Unit-тесты написаны (`CourseAccessServiceTest`), не запускались |
| `controller/AssignmentsController.java` | То же | Чтение заданий требует входа и доступа к курсу | Тесты безопасности написаны, не запускались |
| `controller/LessonsController.java` | Дублирование проверки доступа | Использует `CourseAccessService` | Синтаксис проверен парсером |
| `config/SecurityConfig.java` | Публичное чтение уроков и заданий; жёстко заданный CORS | Эти маршруты требуют входа, CORS настраивается `EDUPATH_CORS_ORIGINS` | Не запускалось |
| `controller/ParentStudentController.java`, `dto/LinkStudentRequest.java` | Родитель мог привязать любого ученика по одной почте | Нужен пароль ученика | Не запускалось |
| `controller/PrivateAssignmentFileController.java` | Сотрудник без права на задания не мог скачать собственную работу в своём кабинете | Владелец проверяется первым | Не запускалось |
| `config/EnumConstraintMigration.java` | Поиск ограничений по тексту, без привязки к схеме, ошибки глушились | Ограничения только двух столбцов текущей схемы, пересоздание по значениям перечислений, `NOT VALID`, в транзакции, ошибки не скрываются | Не запускалось |
| `resources/application.properties` | Личное имя пользователя БД в конфигурации, SQL в консоли | Параметры через `EDUPATH_*`, безопасные значения по умолчанию | Не запускалось |
| `test/resources/application.properties`, `META-INF/spring.factories`, `TestDatabaseGuard.java` | Риск запуска тестов на рабочей базе | Тесты останавливаются, если база не `*_test` | Не запускалось |
| `test/.../AdaptiveScheduleServiceTest.java` (новый) | Не было теста расчёта расписания | 4 теста ранжирования и построения расписания | Не запускалось |
| `test/.../CourseAccessServiceTest.java` (новый) | Не было теста доступа к курсу | 7 тестов | Не запускалось |
| `test/.../SecurityAuthorizationTest.java` | Мало проверок на реальной цепочке безопасности | +5 тестов (ученик, преподаватель без права, анонимный доступ, родитель) | Не запускалось |
| `frontend/src/CabinetPage.jsx` | Привязка ребёнка без пароля | Поле «Пароль ученика» | lint, build |
| `frontend/src/AdminPage.jsx` | Подтверждения удаления не предупреждали о потере данных | Явное предупреждение | lint, build |
| `service/AdaptiveScheduleService.java`, `service/GamificationService.java` | Дублирующиеся комментарии | Убраны | — |
| `.env.example`, `README.md`, `docs/*` | Переносимость и подготовка к защите | Переписано на русском | — |

Изменения предыдущей итерации (каскадное удаление, дети у родителя, кабинет сотрудников, ленивая загрузка, `config.js`) описаны в `docs/FINAL_AUDIT_REPORT.md`.
