package com.office.supplies.integration;

import com.office.supplies.config.AppConfig;
import com.office.supplies.db.ConnectionProvider;
import com.office.supplies.db.DatabaseBootstrap;
import com.office.supplies.db.HikariConnectionProvider;
import com.office.supplies.exception.BusinessException;
import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;
import com.office.supplies.model.EmployeeInput;
import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestInput;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.RequestSummary;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyItemInput;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.model.stats.OverallStats;
import com.office.supplies.model.stats.StatusStat;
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
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.zip.ZipFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
class PostgresIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("office_supplies")
                    .withUsername("office")
                    .withPassword("office");

    @TempDir
    static Path exportDirectory;

    private static ConnectionProvider connectionProvider;
    private static DatabaseBootstrap bootstrap;
    private static EmployeeRepository employeeRepository;
    private static SupplyRequestRepository requestRepository;
    private static StatisticsRepository statisticsRepository;
    private static EmployeeService employeeService;
    private static RequestService requestService;
    private static StatisticsService statisticsService;
    private static ExportService exportService;
    private static SeedDataService seedDataService;

    @BeforeAll
    static void setUpDatabase() {
        AppConfig config = new AppConfig(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword(), 4, exportDirectory, Path.of("test-config.properties"));
        connectionProvider = new HikariConnectionProvider(config);
        bootstrap = new DatabaseBootstrap(connectionProvider);
        bootstrap.initializeSchema();
        bootstrap.initializeSchema(); // повторный запуск не должен ломать схему

        employeeRepository = new JdbcEmployeeRepository(connectionProvider);
        requestRepository = new JdbcSupplyRequestRepository(connectionProvider);
        statisticsRepository = new JdbcStatisticsRepository(connectionProvider);
        employeeService = new EmployeeService(employeeRepository, requestRepository);
        requestService = new RequestService(employeeRepository, requestRepository);
        statisticsService = new StatisticsService(statisticsRepository);
        exportService = new ExcelExportService(requestRepository, exportDirectory);
        seedDataService = new SeedDataService(bootstrap, employeeRepository, connectionProvider);
    }

    @AfterAll
    static void closeDatabase() {
        if (connectionProvider != null) {
            connectionProvider.close();
        }
    }

    @BeforeEach
    void cleanTables() throws Exception {
        try (Connection connection = connectionProvider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("TRUNCATE supply_items, supply_requests, employees RESTART IDENTITY CASCADE");
        }
    }

    @Test
    void fullRequestLifecycleWorksAgainstPostgres() throws Exception {
        Employee employee = employeeService.create(new EmployeeInput(
                "Анна Иванова", "anna@example.ru", "Административный отдел", "Офис-менеджер"));

        SupplyRequest request = requestService.create(new RequestInput(
                employee.id(), LocalDate.now(), "Плановый заказ",
                List.of(
                        new SupplyItemInput("Бумага А4", "Бумага", 2, "пачка", new BigDecimal("349.90")),
                        new SupplyItemInput("Ручка синяя", "Письменные принадлежности", 3, "шт.",
                                new BigDecimal("100.00"))
                )));

        assertThat(request.id()).isPositive();
        assertThat(request.status()).isEqualTo(RequestStatus.NEW);
        assertThat(request.items()).hasSize(2);
        assertThat(request.total()).isEqualByComparingTo("999.80");

        List<RequestSummary> byItemName = requestService.findAll(new RequestFilter(
                "бумага", null, null, null, null, null, null, null, null));
        assertThat(byItemName).singleElement()
                .satisfies(summary -> assertThat(summary.total()).isEqualByComparingTo("999.80"));

        List<RequestSummary> byStatus = requestService.findAll(new RequestFilter(
                null, RequestStatus.NEW, null, null, null, null, null, null, null));
        assertThat(byStatus).hasSize(1);

        assertThat(requestService.findAll(new RequestFilter(
                null, null, null, null, null, new BigDecimal("1000.00"), null, null, null)))
                .isEmpty();
        assertThat(requestService.findAll(new RequestFilter(
                null, null, null, null, null, null, new BigDecimal("1000.00"), null, null)))
                .hasSize(1);

        assertThatThrownBy(() -> requestService.addItem(request.id(),
                new SupplyItemInput("  бумага   а4 ", "Бумага", 1, "пачка",
                        new BigDecimal("349.90"))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("уже есть");

        SupplyItem added = requestService.addItem(request.id(),
                new SupplyItemInput("Степлер", "Офисные инструменты", 1, "шт.",
                        new BigDecimal("500.00")));
        assertThat(added.id()).isPositive();

        requestService.updateItem(request.id(), added.id(),
                new SupplyItemInput("Степлер большой", "Офисные инструменты", 2, "шт.",
                        new BigDecimal("500.00")));
        SupplyItem refreshed = requestService.get(request.id()).items().stream()
                .filter(item -> item.id() == added.id())
                .findFirst()
                .orElseThrow();
        assertThat(refreshed.name()).isEqualTo("Степлер большой");
        assertThat(refreshed.lineTotal()).isEqualByComparingTo("1000.00");

        requestService.deleteItem(request.id(), added.id());
        assertThat(requestService.get(request.id()).items()).hasSize(2);

        SupplyRequest approved = requestService.changeStatus(request.id(), RequestStatus.APPROVED);
        assertThat(approved.status()).isEqualTo(RequestStatus.APPROVED);

        assertThatThrownBy(() -> requestService.addItem(request.id(),
                new SupplyItemInput("Степлер", "Офисные инструменты", 1, "шт.",
                        new BigDecimal("500.00"))))
                .isInstanceOf(BusinessException.class);

        OverallStats overall = statisticsService.overall();
        assertThat(overall.requestCount()).isEqualTo(1);
        assertThat(overall.itemCount()).isEqualTo(2);
        assertThat(overall.totalAmount()).isEqualByComparingTo("999.80");
        assertThat(overall.averageRequestAmount()).isEqualByComparingTo("999.80");

        List<StatusStat> statusStats = statisticsService.byStatus();
        assertThat(statusStats).filteredOn(stat -> stat.status() == RequestStatus.APPROVED)
                .singleElement()
                .satisfies(stat -> assertThat(stat.requestCount()).isEqualTo(1));

        Path exported = exportService.exportRequests(RequestFilter.all());
        assertThat(exported).exists();
        assertThat(Files.size(exported)).isGreaterThan(1_000);
        try (ZipFile zip = new ZipFile(exported.toFile())) {
            assertThat(zip.getEntry("xl/worksheets/sheet1.xml")).isNotNull();
            assertThat(zip.getEntry("xl/worksheets/sheet2.xml")).isNotNull();
        }

        assertThatThrownBy(() -> employeeService.delete(employee.id()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("есть заявки");

        employeeService.setActive(employee.id(), false);
        assertThat(employeeService.findAll(EmployeeFilter.activeOnly())).isEmpty();
        assertThatThrownBy(() -> requestService.create(new RequestInput(
                employee.id(), LocalDate.now(), null,
                List.of(new SupplyItemInput("Блокнот", "Бумага", 1, "шт.",
                        new BigDecimal("100.00"))))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("неактивного");
    }

    @Test
    void seedScriptCreatesDemoDataAndStatistics() {
        SeedDataService.SeedResult result = seedDataService.seed();

        assertThat(result.employees()).isEqualTo(11);
        assertThat(result.requests()).isEqualTo(14);
        assertThat(result.items()).isEqualTo(38);

        assertThatThrownBy(seedDataService::seed)
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("уже содержит");

        OverallStats overall = statisticsService.overall();
        assertThat(overall.employeeCount()).isEqualTo(11);
        assertThat(overall.activeEmployeeCount()).isEqualTo(10);
        assertThat(overall.requestCount()).isEqualTo(14);

        List<RequestSummary> completed = requestService.findAll(new RequestFilter(
                null, RequestStatus.COMPLETED, null, null, null, null, null, null, null));
        assertThat(completed).hasSize(5);

        assertThat(statisticsService.topCategories(3)).hasSize(3);
        assertThat(statisticsService.topEmployees(5)).hasSize(5);
        assertThat(statisticsService.monthly(12)).hasSize(12);
    }
}
