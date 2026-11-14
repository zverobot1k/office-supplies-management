package com.office.supplies;

import com.office.supplies.config.AppConfig;
import com.office.supplies.controller.EmployeeController;
import com.office.supplies.controller.ExportController;
import com.office.supplies.controller.RequestController;
import com.office.supplies.controller.SeedController;
import com.office.supplies.controller.StatisticsController;
import com.office.supplies.db.ConnectionProvider;
import com.office.supplies.db.DatabaseBootstrap;
import com.office.supplies.db.HikariConnectionProvider;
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

/**
 * Точка сборки приложения: конфигурация, пул соединений, репозитории, сервисы
 * и контроллеры. Один и тот же контекст используется консольным и JavaFX-интерфейсом.
 */
public final class AppContext implements AutoCloseable {

    private final AppConfig config;
    private final ConnectionProvider connectionProvider;
    private final EmployeeController employeeController;
    private final RequestController requestController;
    private final StatisticsController statisticsController;
    private final ExportController exportController;
    private final SeedController seedController;

    private AppContext(AppConfig config,
                       ConnectionProvider connectionProvider,
                       EmployeeController employeeController,
                       RequestController requestController,
                       StatisticsController statisticsController,
                       ExportController exportController,
                       SeedController seedController) {
        this.config = config;
        this.connectionProvider = connectionProvider;
        this.employeeController = employeeController;
        this.requestController = requestController;
        this.statisticsController = statisticsController;
        this.exportController = exportController;
        this.seedController = seedController;
    }

    public static AppContext create() {
        AppConfig config = AppConfig.load();
        ConnectionProvider connectionProvider = new HikariConnectionProvider(config);
        try {
            DatabaseBootstrap bootstrap = new DatabaseBootstrap(connectionProvider);
            bootstrap.initializeSchema();

            EmployeeRepository employeeRepository = new JdbcEmployeeRepository(connectionProvider);
            SupplyRequestRepository requestRepository = new JdbcSupplyRequestRepository(connectionProvider);
            StatisticsRepository statisticsRepository = new JdbcStatisticsRepository(connectionProvider);

            EmployeeService employeeService = new EmployeeService(employeeRepository, requestRepository);
            RequestService requestService = new RequestService(employeeRepository, requestRepository);
            StatisticsService statisticsService = new StatisticsService(statisticsRepository);
            ExportService exportService = new ExcelExportService(
                    requestRepository, config.exportDirectory());

            return new AppContext(
                    config,
                    connectionProvider,
                    new EmployeeController(employeeService),
                    new RequestController(requestService),
                    new StatisticsController(statisticsService),
                    new ExportController(exportService),
                    new SeedController(new SeedDataService(
                            bootstrap, employeeRepository, connectionProvider))
            );
        } catch (RuntimeException e) {
            connectionProvider.close();
            throw e;
        }
    }

    public AppConfig config() {
        return config;
    }

    public EmployeeController employees() {
        return employeeController;
    }

    public RequestController requests() {
        return requestController;
    }

    public StatisticsController statistics() {
        return statisticsController;
    }

    public ExportController export() {
        return exportController;
    }

    public SeedController seed() {
        return seedController;
    }

    @Override
    public void close() {
        connectionProvider.close();
    }
}
