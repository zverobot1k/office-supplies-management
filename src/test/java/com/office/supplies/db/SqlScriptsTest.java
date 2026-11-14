package com.office.supplies.db;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SqlScriptsTest {

    @Test
    void splitsStatementsAndIgnoresCommentsAndQuotedSemicolons() {
        String script = """
                -- комментарий; с точкой с запятой
                CREATE TABLE test (name VARCHAR(20) DEFAULT 'a;b');
                /* блочный комментарий; */
                INSERT INTO test (name) VALUES ('x');
                """;

        List<String> statements = SqlScripts.split(script);

        assertThat(statements).hasSize(2);
        assertThat(statements.get(0)).contains("CREATE TABLE").contains("'a;b'");
        assertThat(statements.get(1)).contains("INSERT INTO");
    }

    @Test
    void schemaScriptContainsAllDomainTables() {
        String schema = SqlScripts.readResource("db/schema.sql");

        assertThat(schema).contains("CREATE TABLE IF NOT EXISTS employees");
        assertThat(schema).contains("CREATE TABLE IF NOT EXISTS supply_requests");
        assertThat(schema).contains("CREATE TABLE IF NOT EXISTS supply_items");
        assertThat(SqlScripts.split(schema)).hasSizeGreaterThanOrEqualTo(10);
    }
}
