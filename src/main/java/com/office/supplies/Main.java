package com.office.supplies;

import com.office.supplies.config.AppConfig;
import com.office.supplies.controller.EmployeeController;
import com.office.supplies.controller.ExportController;
import com.office.supplies.controller.RequestController;
import com.office.supplies.controller.StatisticsController;
import com.office.supplies.db.ConnectionProvider;
import com.office.supplies.db.DatabaseBootstrap;
import com.office.supplies.db.HikariConnectionProvider;
import com.office.supplies.exception.AppException;
import com.office.supplies.exception.ConfigurationException;
import com.office.supplies.repository.EmployeeRepository;
import com.office.supplies.repository.StatisticsRepository;
import com.office.supplies.repository.SupplyRequestRepository;
import com.office.supplies.repository.jdbc.JdbcEmployeeRepository;
import com.office.supplies.repository.jdbc.JdbcStatisticsRepository;
import com.office.supplies.repository.jdbc.JdbcSupplyRequestRepository;
import com.office.supplies.service.EmployeeService;
import com.office.supplies.service.ExcelExportService;
import com.office.supplies.service.ExportService;
import com.office.supplies.service.RequestService;
import com.office.supplies.service.SeedDataService;
import com.office.supplies.service.StatisticsService;
import com.office.supplies.ui.ConsoleApp;
import com.office.supplies.ui.ConsoleIO;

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
        List<String> unknown = arguments.stream()
                .filter(argument -> !argument.equals("--seed"))
                .toList();
        if (!unknown.isEmpty()) {
            System.err.println("Неизвестные аргументы: " + String.join(", ", unknown));
            printHelp();
            System.exit(2);
            return;
        }

        try {
            AppConfig config = AppConfig.load();
            try (ConnectionProvider connectionProvider = new HikariConnectionProvider(config)) {
                DatabaseBootstrap bootstrap = new DatabaseBootstrap(connectionProvider);
                bootstrap.initializeSchema();

                EmployeeRepository employeeRepository = new JdbcEmployeeRepository(connectionProvider);
                SupplyRequestRepository requestRepository = new JdbcSupplyRequestRepository(connectionProvider);
                StatisticsRepository statisticsRepository = new JdbcStatisticsRepository(connectionProvider);

                if (seedOnly) {
                    SeedDataService seedDataService = new SeedDataService(
                            bootstrap, employeeRepository, connectionProvider);
                    SeedDataService.SeedResult result = seedDataService.seed();
                    System.out.printf("Демонстрационные данные добавлены: сотрудников — %d, заявок — %d, позиций — %d.%n",
                            result.employees(), result.requests(), result.items());
                    return;
                }

                EmployeeService employeeService = new EmployeeService(employeeRepository, requestRepository);
                RequestService requestService = new RequestService(employeeRepository, requestRepository);
                StatisticsService statisticsService = new StatisticsService(statisticsRepository);
                ExportService exportService = new ExcelExportService(
                        requestRepository, config.exportDirectory());
                SeedDataService seedDataService = new SeedDataService(
                        bootstrap, employeeRepository, connectionProvider);

                ConsoleApp application = new ConsoleApp(
                        new ConsoleIO(),
                        new EmployeeController(employeeService),
                        new RequestController(requestService),
                        new StatisticsController(statisticsService),
                        new ExportController(exportService),
                        seedDataService
                );
                application.run();
            }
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

    private static void printHelp() {
        System.out.println("""
                Office Supplies Management — консольная система заявок на офисные материалы.

                Использование:
                  java -jar office-supplies-management.jar           запустить интерактивное меню
                  java -jar office-supplies-management.jar --seed    добавить демонстрационные данные
                  java -jar office-supplies-management.jar --help    показать эту справку

                Конфигурация:
                  config.properties в рабочем каталоге или путь из -Dapp.config / APP_CONFIG.
                  Переменные окружения: DB_URL, DB_USER, DB_PASSWORD, DB_POOL_SIZE, EXPORT_DIR.

                Пример config.properties — в config.properties.example.
                """);
    }
}
