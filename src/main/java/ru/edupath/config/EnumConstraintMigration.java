package ru.edupath.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.edupath.entity.AdminPermission;
import ru.edupath.entity.UserRole;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

// Синхронизирую CHECK-ограничения PostgreSQL с текущими значениями перечислений.
// Hibernate создаёт такие ограничения один раз и не обновляет их при добавлении ролей и прав,
// поэтому без этой миграции нельзя сохранить нового преподавателя, менеджера или руководителя.
// Миграцию можно запускать повторно: если ограничение уже актуально, оно не меняется.
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class EnumConstraintMigration implements CommandLineRunner {

    private static final Logger log =
            LoggerFactory.getLogger(EnumConstraintMigration.class);

    // Разрешаю в значениях перечислений только заглавные буквы и подчёркивание.
    private static final Pattern SAFE_VALUE = Pattern.compile("[A-Z][A-Z0-9_]*");

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    public EnumConstraintMigration(
            JdbcTemplate jdbcTemplate,
            PlatformTransactionManager transactionManager
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public void run(String... args) {
        // Обрабатываю только два столбца, для которых ограничения реально создаёт Hibernate.
        transactionTemplate.executeWithoutResult(status -> {
            syncEnumCheck("users", "role", UserRole.values());
            syncEnumCheck("user_admin_permissions", "permission", AdminPermission.values());
        });
    }

    // Проверяю ограничение одного столбца и при необходимости пересоздаю его.
    private void syncEnumCheck(String table, String column, Enum<?>[] values) {
        // Пропускаю таблицу, которой ещё нет в текущей схеме.
        String relation = jdbcTemplate.queryForObject(
                "SELECT to_regclass(current_schema() || '.' || ?)::text",
                String.class,
                table
        );

        if (relation == null) {
            log.warn("Таблица {} не найдена в текущей схеме, ограничения не обновлены", table);
            return;
        }

        List<String> allowedValues = Arrays.stream(values).map(Enum::name).toList();

        for (String value : allowedValues) {
            if (!SAFE_VALUE.matcher(value).matches()) {
                throw new IllegalStateException(
                        "Недопустимое значение перечисления для SQL: " + value
                );
            }
        }

        // Ищу только одностолбцовые CHECK-ограничения нужного столбца текущей схемы.
        List<ConstraintInfo> constraints = jdbcTemplate.query(
                """
                SELECT con.conname, pg_get_constraintdef(con.oid) AS definition
                FROM pg_constraint con
                JOIN pg_class rel ON rel.oid = con.conrelid
                JOIN pg_namespace ns ON ns.oid = rel.relnamespace
                JOIN pg_attribute att
                  ON att.attrelid = rel.oid AND att.attnum = con.conkey[1]
                WHERE ns.nspname = current_schema()
                  AND rel.relname = ?
                  AND con.contype = 'c'
                  AND array_length(con.conkey, 1) = 1
                  AND att.attname = ?
                """,
                (resultSet, rowNumber) -> new ConstraintInfo(
                        resultSet.getString("conname"),
                        resultSet.getString("definition")
                ),
                table,
                column
        );

        boolean alreadyActual = constraints.size() == 1
                && allowedValues.stream()
                .allMatch(value -> constraints.get(0).definition().contains("'" + value + "'"));

        if (alreadyActual) {
            return;
        }

        for (ConstraintInfo constraint : constraints) {
            jdbcTemplate.execute(
                    "ALTER TABLE " + table + " DROP CONSTRAINT \"" + constraint.name() + "\""
            );
        }

        String quotedValues = allowedValues.stream()
                .map(value -> "'" + value + "'")
                .reduce((left, right) -> left + ", " + right)
                .orElseThrow();

        // NOT VALID не блокирует запуск на заполненной базе, но проверяет все новые записи.
        jdbcTemplate.execute(
                "ALTER TABLE " + table + " ADD CONSTRAINT " + table + "_" + column
                        + "_check CHECK (" + column + " IN (" + quotedValues + ")) NOT VALID"
        );

        log.info("Ограничение значений {}.{} приведено к текущим перечислениям", table, column);
    }

    // Храню имя и определение найденного ограничения.
    private record ConstraintInfo(String name, String definition) {
    }
}
