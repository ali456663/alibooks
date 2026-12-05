package se.cloudshop.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * Runs the production migration statement for step 2 of the ore migration
 * (journal_entries.debit/credit to numeric(19,2)) from the reviewed file in
 * db/migrations against a real PostgreSQL schema.
 */
class JournalNumericMigrationIT {
  private SingleConnectionDataSource dataSource;
  private JdbcTemplate jdbc;
  private String schema;

  @BeforeEach
  void openIsolatedSchema() throws Exception {
    String url = System.getenv("TEST_DATABASE_URL");
    if (url == null || !url.matches("jdbc:postgresql://[^/]+/alibooks_test")) {
      throw new IllegalStateException("TEST_DATABASE_URL must point to the isolated alibooks_test database.");
    }
    dataSource = new SingleConnectionDataSource(DriverManager.getConnection(url,
        System.getenv("TEST_DATABASE_USERNAME"), System.getenv("TEST_DATABASE_PASSWORD")), true);
    jdbc = new JdbcTemplate(dataSource);
    schema = "journal_numeric_test_" + UUID.randomUUID().toString().replace("-", "");
    jdbc.execute("CREATE SCHEMA " + schema);
    jdbc.execute("SET search_path TO " + schema);
  }

  @AfterEach
  void closeIsolatedSchema() {
    try {
      if (jdbc != null && schema != null) jdbc.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
    } finally {
      if (dataSource != null) dataSource.destroy();
    }
  }

  @Test
  void wholeKronaIntegerColumnsBecomeExactNumericAndAcceptOre() throws Exception {
    legacyTable("integer");
    jdbc.update("INSERT INTO journal_entries (voucher_number, debit, credit, debit_minor, credit_minor) VALUES "
        + "('F-1', 1250, 0, 125000, 0), ('F-1', 0, 1250, 0, 125000), ('F-2', 2147483647, 0, 214748364700, 0)");
    List<Map<String, Object>> before = rows();

    migrate();

    assertThat(columnType("debit")).isEqualTo("numeric(19,2)");
    assertThat(columnType("credit")).isEqualTo("numeric(19,2)");
    assertThat(jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns WHERE table_schema = current_schema() "
        + "AND table_name = 'journal_entries' AND column_name = 'debit'", String.class)).isEqualTo("NO");
    List<Map<String, Object>> after = rows();
    assertThat(after).hasSameSizeAs(before);
    for (int i = 0; i < before.size(); i++) {
      assertThat((BigDecimal) after.get(i).get("debit"))
          .isEqualByComparingTo(new BigDecimal(before.get(i).get("debit").toString()));
      assertThat((BigDecimal) after.get(i).get("credit"))
          .isEqualByComparingTo(new BigDecimal(before.get(i).get("credit").toString()));
      assertThat(after.get(i).get("debit_minor")).isEqualTo(before.get(i).get("debit_minor"));
    }
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM journal_entries "
        + "WHERE debit_minor <> debit * 100 OR credit_minor <> credit * 100", Long.class)).isZero();

    jdbc.update("INSERT INTO journal_entries (voucher_number, debit, credit, debit_minor, credit_minor) "
        + "VALUES ('M-1', ?, 0, 125050, 0)", new BigDecimal("1250.50"));
    assertThat(jdbc.queryForObject("SELECT debit FROM journal_entries WHERE voucher_number = 'M-1'", BigDecimal.class))
        .isEqualTo(new BigDecimal("1250.50"));
  }

  @Test
  void migrationIsIdempotent() throws Exception {
    legacyTable("integer");
    jdbc.update("INSERT INTO journal_entries (voucher_number, debit, credit, debit_minor, credit_minor) "
        + "VALUES ('F-1', 10, 0, 1000, 0)");
    migrate();
    jdbc.update("INSERT INTO journal_entries (voucher_number, debit, credit, debit_minor, credit_minor) "
        + "VALUES ('M-1', 0.01, 0, 1, 0)");
    migrate();
    assertThat(columnType("debit")).isEqualTo("numeric(19,2)");
    assertThat(jdbc.queryForObject("SELECT debit FROM journal_entries WHERE voucher_number = 'M-1'", BigDecimal.class))
        .isEqualTo(new BigDecimal("0.01"));
  }

  @Test
  void stopsInsteadOfRoundingAmountsWithMoreThanTwoDecimals() throws Exception {
    legacyTable("numeric");
    jdbc.update("INSERT INTO journal_entries (voucher_number, debit, credit, debit_minor, credit_minor) "
        + "VALUES ('F-1', 1.005, 0, 101, 0)");

    assertThatThrownBy(this::migrate).hasMessageContaining("cannot hold exactly");
    assertThat(columnType("debit")).isEqualTo("numeric");
    assertThat(jdbc.queryForObject("SELECT debit FROM journal_entries", BigDecimal.class))
        .isEqualTo(new BigDecimal("1.005"));
  }

  private void legacyTable(String moneyType) {
    jdbc.execute("CREATE TABLE journal_entries (id bigserial PRIMARY KEY, voucher_number text, debit " + moneyType
        + " NOT NULL, credit " + moneyType + " NOT NULL, debit_minor bigint, credit_minor bigint)");
  }

  private List<Map<String, Object>> rows() {
    return jdbc.queryForList("SELECT debit, credit, debit_minor, credit_minor FROM journal_entries ORDER BY id");
  }

  private String columnType(String column) {
    return jdbc.queryForObject("SELECT format_type(atttypid, atttypmod) FROM pg_attribute "
        + "WHERE attrelid = 'journal_entries'::regclass AND attname = ?", String.class, column);
  }

  private void migrate() throws Exception {
    jdbc.execute(migrationStatement());
  }

  static String migrationStatement() throws Exception {
    Path file = Path.of("..", "db", "migrations", "001_startup_schema_patch.sql");
    String sql = Files.readString(file);
    List<String> matches = Arrays.stream(sql.split("\n"))
        .filter(line -> line.contains("ALTER COLUMN debit TYPE numeric(19,2)"))
        .toList();
    assertThat(matches).hasSize(1);
    String statement = matches.getFirst().trim();
    return statement.endsWith(";") ? statement.substring(0, statement.length() - 1) : statement;
  }
}
