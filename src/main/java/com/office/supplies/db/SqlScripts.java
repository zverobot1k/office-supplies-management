package com.office.supplies.db;

/* REST flow: читает и разбивает SQL bootstrap-скрипт, который DatabaseBootstrap выполняет до старта API. */

import com.office.supplies.exception.ConfigurationException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Чтение SQL-скриптов из classpath и разбиение их на отдельные команды.
 * Учитывает строковые литералы, кавычки идентификаторов и комментарии,
 * чтобы точка с запятой внутри текста не разрывала команду.
 */
public final class SqlScripts {

    private SqlScripts() {
    }

    public static String readResource(String path) {
        try (InputStream input = SqlScripts.class.getClassLoader().getResourceAsStream(path)) {
            if (input == null) {
                throw new ConfigurationException("SQL-скрипт не найден в classpath: " + path);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ConfigurationException("Не удалось прочитать SQL-скрипт: " + path, e);
        }
    }

    public static List<String> split(String script) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean singleQuote = false;
        boolean doubleQuote = false;
        boolean lineComment = false;
        boolean blockComment = false;

        for (int i = 0; i < script.length(); i++) {
            char ch = script.charAt(i);
            char next = i + 1 < script.length() ? script.charAt(i + 1) : '\0';

            if (lineComment) {
                if (ch == '\n') {
                    lineComment = false;
                    current.append('\n');
                }
                continue;
            }
            if (blockComment) {
                if (ch == '*' && next == '/') {
                    blockComment = false;
                    i++;
                }
                continue;
            }
            if (!singleQuote && !doubleQuote && ch == '-' && next == '-') {
                lineComment = true;
                i++;
                continue;
            }
            if (!singleQuote && !doubleQuote && ch == '/' && next == '*') {
                blockComment = true;
                i++;
                continue;
            }

            if (ch == '\'' && !doubleQuote) {
                current.append(ch);
                if (singleQuote && next == '\'') {
                    current.append(next);
                    i++;
                } else {
                    singleQuote = !singleQuote;
                }
                continue;
            }
            if (ch == '"' && !singleQuote) {
                current.append(ch);
                if (doubleQuote && next == '"') {
                    current.append(next);
                    i++;
                } else {
                    doubleQuote = !doubleQuote;
                }
                continue;
            }
            if (ch == ';' && !singleQuote && !doubleQuote) {
                addIfNotBlank(statements, current);
                current.setLength(0);
                continue;
            }
            current.append(ch);
        }
        addIfNotBlank(statements, current);
        return statements;
    }

    private static void addIfNotBlank(List<String> statements, StringBuilder current) {
        String sql = current.toString().trim();
        if (!sql.isEmpty()) {
            statements.add(sql);
        }
    }
}
