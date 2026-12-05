package com.office.supplies;

/* REST flow: режим --web передаёт запуск в OfficeSuppliesSpringApplication; тот поднимает Spring, Security и MVC. Другие флаги запускают консоль/JavaFX. */

import com.office.supplies.exception.AppException;
import com.office.supplies.exception.ConfigurationException;
import com.office.supplies.ui.ConsoleApp;
import com.office.supplies.ui.ConsoleIO;
import com.office.supplies.ui.javafx.OfficeSuppliesApplication;
import com.office.supplies.web.OfficeSuppliesSpringApplication;

import java.util.Arrays;
import java.util.List;

public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        List<String> arguments = Arrays.asList(args);
        if (arguments.contains("--help") || arguments.contains("-h")) {
            printHelp();
            return;
        }

        boolean seedOnly = arguments.contains("--seed");
        boolean console = arguments.contains("--console");
        boolean gui = arguments.contains("--gui");
        boolean web = arguments.contains("--web");
        if (web) {
            if (console || gui || seedOnly) {
                System.err.println("Режим --web нельзя сочетать с --console, --gui или --seed.");
                System.exit(2);
                return;
            }
            // Spring Boot получает остальные аргументы (например, --server.port=9090).
            OfficeSuppliesSpringApplication.main(args);
            return;
        }
        List<String> unknown = arguments.stream()
                .filter(argument -> !argument.equals("--seed")
                        && !argument.equals("--console")
                        && !argument.equals("--gui"))
                .toList();
        if (!unknown.isEmpty()) {
            System.err.println("Неизвестные аргументы: " + String.join(", ", unknown));
            printHelp();
            System.exit(2);
            return;
        }
        if (console && gui) {
            System.err.println("Нельзя одновременно указать --console и --gui.");
            System.exit(2);
            return;
        }

        try {
            if (seedOnly) {
                try (AppContext context = AppContext.create()) {
                    seed(context);
                }
                return;
            }
            if (console) {
                runConsole();
                return;
            }
            runGui();
        } catch (ConfigurationException e) {
            System.err.println("Ошибка конфигурации: " + e.getMessage());
            System.exit(1);
        } catch (AppException e) {
            System.err.println("Ошибка: " + e.getMessage());
            System.exit(1);
        } catch (RuntimeException e) {
            System.err.println("Критическая ошибка: " + e.getMessage());
            e.printStackTrace(System.err);
            System.exit(1);
        }
    }

    private static void runConsole() {
        try (AppContext context = AppContext.create()) {
            ConsoleApp application = new ConsoleApp(
                    new ConsoleIO(),
                    context.employees(),
                    context.requests(),
                    context.statistics(),
                    context.export(),
                    context.seed()
            );
            application.run();
        }
    }

    private static void runGui() {
        AppContext context = AppContext.create();
        try {
            OfficeSuppliesApplication.launchWith(context);
        } finally {
            context.close();
        }
    }

    private static void seed(AppContext context) {
        var result = context.seed().seed();
        System.out.printf("Демонстрационные данные добавлены: сотрудников — %d, заявок — %d, позиций — %d.%n",
                result.employees(), result.requests(), result.items());
    }

    private static void printHelp() {
        System.out.println("""
                Office Supplies Management — система заявок на офисные материалы.

                Использование:
                  java -jar office-supplies-management.jar             запустить JavaFX-интерфейс
                  java -jar office-supplies-management.jar --console   запустить консольный интерфейс
                  java -jar office-supplies-management.jar --web       запустить Spring Boot REST API
                  java -jar office-supplies-management.jar --seed      добавить демонстрационные данные
                  java -jar office-supplies-management.jar --help      показать эту справку

                Режимы --gui, --console и --web взаимоисключающие; без аргументов открывается JavaFX.
                В режиме --web дополнительные аргументы передаются Spring Boot, например:
                  java -jar office-supplies-management.jar --web --server.port=9090

                Конфигурация:
                  config.properties в рабочем каталоге или путь из -Dapp.config / APP_CONFIG.
                  Переменные окружения: DB_URL, DB_USER, DB_PASSWORD, DB_POOL_SIZE, EXPORT_DIR.

                Пример config.properties — в config.properties.example.
                """);
    }
}
