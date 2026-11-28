package com.office.supplies.config;

import com.office.supplies.exception.ConfigurationException;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Конфигурация приложения.
 *
 * <p>Порядок источников (последующий перекрывает предыдущий):
 * значения из classpath application.properties, локальный config.properties,
 * переменные окружения.</p>
 */
public record AppConfig(
        String dbUrl,
        String dbUser,
        String dbPassword,
        int poolSize,
        Path exportDirectory,
        Path configFile
) {

    private static final String DEFAULT_CONFIG_FILE = "config.properties";

    public static AppConfig load() {
        Properties properties = new Properties();
        loadClasspathProperties(properties);

        Path configFile = resolveConfigPath();
        if (Files.isRegularFile(configFile)) {
            loadFileProperties(properties, configFile);
        }

        String dbUrl = environment("DB_URL", properties.getProperty("db.url",
                "jdbc:postgresql://localhost:5433/office_supplies"));
        String dbUser = environment("DB_USER", properties.getProperty("db.user"));
        String dbPassword = environment("DB_PASSWORD", properties.getProperty("db.password"));
        String poolSizeValue = environment("DB_POOL_SIZE", properties.getProperty("db.poolSize", "5"));
        String exportDirValue = environment("EXPORT_DIR", properties.getProperty("app.exportDir", "exports"));

        if (isBlank(dbUrl)) {
            throw new ConfigurationException("Не задан URL базы данных. Укажите db.url в config.properties "
                    + "или переменную окружения DB_URL.");
        }
        if (!dbUrl.startsWith("jdbc:postgresql://")) {
            throw new ConfigurationException("Поддерживается только PostgreSQL JDBC URL (jdbc:postgresql://...).");
        }
        if (isBlank(dbUser)) {
            throw new ConfigurationException("Не задан пользователь БД. Скопируйте config.properties.example "
                    + "в config.properties или задайте переменную DB_USER.");
        }

        int poolSize;
        try {
            poolSize = Integer.parseInt(poolSizeValue.trim());
        } catch (NumberFormatException e) {
            throw new ConfigurationException("db.poolSize должен быть целым числом.");
        }
        if (poolSize < 1 || poolSize > 20) {
            throw new ConfigurationException("db.poolSize должен быть в диапазоне от 1 до 20.");
        }

        if (isBlank(exportDirValue)) {
            throw new ConfigurationException("Каталог экспорта не должен быть пустым.");
        }
        Path exportDirectory = Path.of(exportDirValue.trim()).toAbsolutePath().normalize();

        return new AppConfig(dbUrl.trim(), dbUser.trim(), dbPassword == null ? "" : dbPassword,
                poolSize, exportDirectory, configFile.toAbsolutePath().normalize());
    }

    private static Path resolveConfigPath() {
        String systemProperty = System.getProperty("app.config");
        if (systemProperty != null && !systemProperty.isBlank()) {
            return Path.of(systemProperty.trim());
        }
        String env = System.getenv("APP_CONFIG");
        if (env != null && !env.isBlank()) {
            return Path.of(env.trim());
        }
        return Path.of(DEFAULT_CONFIG_FILE);
    }

    private static void loadClasspathProperties(Properties target) {
        try (InputStream input = AppConfig.class.getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (input == null) {
                return;
            }
            try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                target.load(reader);
            }
        } catch (IOException e) {
            throw new ConfigurationException("Не удалось прочитать application.properties.", e);
        }
    }

    private static void loadFileProperties(Properties target, Path path) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            target.load(reader);
        } catch (IOException e) {
            throw new ConfigurationException("Не удалось прочитать файл конфигурации: " + path, e);
        }
    }

    private static String environment(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
