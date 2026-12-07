package com.thomascup.service;

import com.thomascup.model.MatchResult;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the real upsert SQL against PostgreSQL (H2 can't do ON CONFLICT ... DO UPDATE ... WHERE).
 * Covers the dedup / stale-result rules that used to live in producer memory.
 */
@Testcontainers
class MatchResultDbConsumerPostgresTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15");

    private static JdbcTemplate jdbc;
    private MatchResultDbConsumer consumer;

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 1, 1, 10, 0);

    @BeforeAll
    static void schema() throws Exception {
        var ds = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        try (Connection c = ds.getConnection()) {
            ScriptUtils.executeSqlScript(c, new ClassPathResource("db/migration/V1__init_schema.sql"));
        }
        jdbc = new JdbcTemplate(ds);
    }

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM match_results");
        consumer = new MatchResultDbConsumer();
        ReflectionTestUtils.setField(consumer, "jdbcTemplate", jdbc);
    }

    private static MatchResult result(int a, int b, LocalDateTime at) {
        return new MatchResult("m1", "TeamA", "TeamB", a, b, null, at, 1);
    }

    private static <T> ConsumerRecord<String, T> rec(T value) {
        return new ConsumerRecord<>("topic", 0, 0L, "m1:1", value);
    }

    private Map<String, Object> row() {
        return jdbc.queryForMap("SELECT teamAScore, teamBScore, matchDateTime FROM match_results WHERE id='m1' AND gameNumber=1");
    }

    private int rowCount() {
        return jdbc.queryForObject("SELECT count(*) FROM match_results", Integer.class);
    }

    @Test
    void updateScore_newerResultOverwrites() {
        consumer.updateScoreInDb(rec(result(5, 3, T0)));
        consumer.updateScoreInDb(rec(result(6, 3, T0.plusSeconds(1))));
        assertThat(row().get("teamascore")).isEqualTo(6);
    }

    @Test
    void updateScore_staleResultIsIgnored() {
        consumer.updateScoreInDb(rec(result(6, 3, T0.plusSeconds(1))));
        consumer.updateScoreInDb(rec(result(5, 3, T0))); // arrives late
        assertThat(row().get("teamascore")).isEqualTo(6);
    }

    @Test
    void updateScore_sameTimestampStillApplies() {
        consumer.updateScoreInDb(rec(result(5, 3, T0)));
        consumer.updateScoreInDb(rec(result(5, 4, T0)));
        assertThat(row().get("teambscore")).isEqualTo(4);
    }

    @Test
    void updateScore_duplicateIsHarmless() {
        consumer.updateScoreInDb(rec(result(5, 3, T0)));
        consumer.updateScoreInDb(rec(result(5, 3, T0)));
        assertThat(rowCount()).isEqualTo(1);
        assertThat(row().get("teamascore")).isEqualTo(5);
    }

    @Test
    void updateScore_storedNullTimestampIsOverwritten() {
        consumer.updateScoreInDb(rec(result(1, 0, null)));
        consumer.updateScoreInDb(rec(result(2, 0, T0)));
        assertThat(row().get("teamascore")).isEqualTo(2);
    }

    @Test
    void saveLatest_staleResultIsIgnored() {
        consumer.saveLatestToDb(rec(result(21, 19, T0.plusMinutes(5))));
        consumer.saveLatestToDb(rec(result(20, 19, T0)));
        assertThat(row().get("teamascore")).isEqualTo(21);
    }

    @Test
    void newGame_doesNotOverwriteExisting() {
        consumer.updateScoreInDb(rec(result(5, 3, T0)));
        consumer.saveNewGameToDb(rec(result(0, 0, T0.plusMinutes(1))));
        assertThat(row().get("teamascore")).isEqualTo(5);
    }
}
