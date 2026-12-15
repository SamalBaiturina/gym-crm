package com.epam.gymcrm.support;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

/**
 * Direct access to the in-memory H2 database of the Cucumber scenarios. Only for what a scenario cannot do through
 * the API: emptying the tables before a scenario and finding the id of a training type by its name. The training
 * types themselves are inserted once at start-up by {@code db/test-training-types.sql} and are never deleted.
 */
public class GymCrmDatabase {

    /** Children before parents, so no foreign key is broken. */
    private static final List<String> TABLES = List.of("training", "trainee_trainer", "trainee", "trainer", "users");

    private final JdbcTemplate jdbc;

    public GymCrmDatabase(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Deletes all trainees, trainers and trainings; the training types stay. */
    public void deleteAllUsers() {
        TABLES.forEach(table -> jdbc.execute("delete from " + table));
    }

    /** The id of the training type with this name, for example YOGA. */
    public long trainingTypeId(String name) {
        Long id = jdbc.queryForObject("select id from training_type where name = ?", Long.class, name);
        if (id == null) {
            throw new IllegalArgumentException("Unknown training type: " + name);
        }
        return id;
    }
}
