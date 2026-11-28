package com.office.supplies.integration;

import com.office.supplies.config.AppConfig;
import com.office.supplies.db.ConnectionProvider;
import com.office.supplies.db.DatabaseBootstrap;
import com.office.supplies.db.HikariConnectionProvider;
import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;
import com.office.supplies.model.EmployeeSortField;
import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestSortField;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.SortDirection;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.model.stats.OverallStats;
import com.office.supplies.repository.hibernate.HibernateEmployeeRepository;
import com.office.supplies.repository.hibernate.HibernateStatisticsRepository;
import com.office.supplies.repository.hibernate.HibernateSupplyRequestRepository;
import com.office.supplies.repository.hibernate.entity.HibernateEmployeeEntity;
import com.office.supplies.repository.hibernate.entity.HibernateSupplyItemEntity;
import com.office.supplies.repository.hibernate.entity.HibernateSupplyRequestEntity;
import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
class HibernateRepositoriesIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("office_supplies")
                    .withUsername("office")
                    .withPassword("office");

    private static ConnectionProvider connectionProvider;
    private static StandardServiceRegistry serviceRegistry;
    private static SessionFactory sessionFactory;
    private static HibernateEmployeeRepository employees;
    private static HibernateSupplyRequestRepository requests;
    private static HibernateStatisticsRepository statistics;

    @BeforeAll
    static void setUp() {
        AppConfig config = new AppConfig(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword(), 4, Path.of("target/test-exports"),
                Path.of("test-config.properties"));
        connectionProvider = new HikariConnectionProvider(config);
        new DatabaseBootstrap(connectionProvider).initializeSchema();

        serviceRegistry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.driver_class", "org.postgresql.Driver")
                .applySetting("hibernate.connection.url", POSTGRES.getJdbcUrl())
                .applySetting("hibernate.connection.username", POSTGRES.getUsername())
                .applySetting("hibernate.connection.password", POSTGRES.getPassword())
                .applySetting("hibernate.hbm2ddl.auto", "none")
                .applySetting("hibernate.show_sql", "false")
                .build();
        sessionFactory = new MetadataSources(serviceRegistry)
                .addAnnotatedClass(HibernateEmployeeEntity.class)
                .addAnnotatedClass(HibernateSupplyRequestEntity.class)
                .addAnnotatedClass(HibernateSupplyItemEntity.class)
                .buildMetadata()
                .buildSessionFactory();

        employees = new HibernateEmployeeRepository(sessionFactory);
        requests = new HibernateSupplyRequestRepository(sessionFactory);
        statistics = new HibernateStatisticsRepository(sessionFactory);
    }

    @AfterAll
    static void tearDown() {
        if (sessionFactory != null) {
            sessionFactory.close();
        }
        if (serviceRegistry != null) {
            StandardServiceRegistryBuilder.destroy(serviceRegistry);
        }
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
    void employeeRepositorySupportsCrudFilteringAndSorting() {
        Employee employee = employees.create(employee("Анна Иванова", "anna@example.ru"));
        assertThat(employee.id()).isPositive();
        assertThat(employee.createdAt()).isNotNull();
        assertThat(employees.findById(employee.id())).contains(employee);
        assertThat(employees.findByEmail("ANNA@example.ru")).contains(employee);
        assertThat(employees.existsByEmail("anna@example.ru", null)).isTrue();
        assertThat(employees.existsByEmail("anna@example.ru", employee.id())).isFalse();
        assertThat(employees.findAll(new EmployeeFilter("иван", true,
                EmployeeSortField.FULL_NAME, SortDirection.ASC))).containsExactly(employee);
        assertThat(employees.count()).isEqualTo(1);
        assertThat(employees.countActive()).isEqualTo(1);
        assertThat(employees.setActive(employee.id(), false)).isTrue();
        assertThat(employees.findAll(EmployeeFilter.activeOnly())).isEmpty();
        assertThat(employees.update(new Employee(employee.id(), "Анна Смирнова", employee.email(),
                employee.department(), employee.position(), false, employee.createdAt()))).isTrue();
        assertThat(employees.findById(employee.id()).orElseThrow().fullName())
                .isEqualTo("Анна Смирнова");
    }

    @Test
    void requestAndStatisticsRepositoriesSupportTheFullRequestLifecycle() {
        Employee employee = employees.create(employee("Иван Петров", "ivan@example.ru"));
        SupplyRequest request = requests.create(new SupplyRequest(0, employee.id(),
                employee.fullName(), employee.department(), LocalDate.of(2026, 11, 12),
                RequestStatus.NEW, "Заказ бумаги", null, null,
                List.of(item("Бумага А4", "Бумага", 2, "349.90"))));

        assertThat(request.id()).isPositive();
        assertThat(request.createdAt()).isNotNull();
        assertThat(request.items()).hasSize(1);
        assertThat(request.total()).isEqualByComparingTo("699.80");
        assertThat(requests.findById(request.id())).contains(request);
        assertThat(requests.findAll(new RequestFilter("бумага", null, employee.id(),
                null, null, new BigDecimal("600.00"), new BigDecimal("800.00"),
                RequestSortField.TOTAL, SortDirection.DESC)))
                .singleElement()
                .satisfies(summary -> {
                    assertThat(summary.id()).isEqualTo(request.id());
                    assertThat(summary.itemCount()).isEqualTo(1);
                    assertThat(summary.total()).isEqualByComparingTo("699.80");
                });

        assertThat(requests.countByEmployeeId(employee.id())).isEqualTo(1);
        assertThat(requests.updateRequest(request.id(), LocalDate.of(2026, 11, 13), "Обновлён"))
                .isTrue();
        SupplyItem storedItem = request.items().getFirst();
        assertThat(requests.findItemById(storedItem.id())).contains(storedItem);
        assertThat(requests.existsItemName(request.id(), "бумага а4", null)).isTrue();
        assertThat(requests.existsItemName(request.id(), "бумага а4", storedItem.id())).isFalse();
        assertThat(requests.updateItem(new SupplyItem(storedItem.id(), request.id(),
                storedItem.name(), storedItem.category(), 3, storedItem.unit(),
                storedItem.unitPrice(), storedItem.createdAt()))).isTrue();
        SupplyItem added = requests.addItem(request.id(),
                item("Ручка синяя", "Канцелярия", 4, "10.00"));
        assertThat(added.id()).isPositive();
        assertThat(requests.deleteItem(added.id())).isTrue();
        assertThat(requests.updateStatus(request.id(), RequestStatus.APPROVED)).isTrue();
        assertThat(requests.findById(request.id()).orElseThrow().status())
                .isEqualTo(RequestStatus.APPROVED);

        OverallStats overall = statistics.overall();
        assertThat(overall.employeeCount()).isEqualTo(1);
        assertThat(overall.requestCount()).isEqualTo(1);
        assertThat(overall.itemCount()).isEqualTo(1);
        assertThat(overall.totalAmount()).isEqualByComparingTo("1049.70");
        assertThat(statistics.byStatus()).singleElement()
                .satisfies(stat -> assertThat(stat.status()).isEqualTo(RequestStatus.APPROVED));
        assertThat(statistics.topCategories(5)).singleElement()
                .satisfies(stat -> assertThat(stat.category()).isEqualTo("Бумага"));
        assertThat(statistics.topEmployees(5)).singleElement()
                .satisfies(stat -> assertThat(stat.employeeId()).isEqualTo(employee.id()));
        assertThat(statistics.monthly(YearMonth.of(2026, 11))).singleElement()
                .satisfies(stat -> {
                    assertThat(stat.month()).isEqualTo(YearMonth.of(2026, 11));
                    assertThat(stat.requestCount()).isEqualTo(1);
                });

        assertThat(requests.delete(request.id())).isTrue();
        assertThat(requests.count()).isZero();
        assertThat(requests.findById(request.id())).isEmpty();
    }

    private static Employee employee(String name, String email) {
        return new Employee(0, name, email, "Офис", "Менеджер", true, null);
    }

    private static SupplyItem item(String name, String category, int quantity, String price) {
        return new SupplyItem(0, 0, name, category, quantity, "шт.",
                new BigDecimal(price), null);
    }
}
