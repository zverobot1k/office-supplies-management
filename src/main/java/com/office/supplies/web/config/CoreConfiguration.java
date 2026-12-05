package com.office.supplies.web.config;

/* REST flow: Собирает REST-зависимости: SessionFactory и Hibernate-репозитории связывает с общими сервисами и контроллерами; это определяет реализации для REST. */

import com.office.supplies.controller.EmployeeController;
import com.office.supplies.controller.ExportController;
import com.office.supplies.controller.RequestController;
import com.office.supplies.controller.SeedController;
import com.office.supplies.controller.StatisticsController;
import com.office.supplies.db.ConnectionProvider;
import com.office.supplies.db.DatabaseBootstrap;
import com.office.supplies.repository.EmployeeRepository;
import com.office.supplies.repository.StatisticsRepository;
import com.office.supplies.repository.SupplyRequestRepository;
import com.office.supplies.repository.hibernate.HibernateEmployeeRepository;
import com.office.supplies.repository.hibernate.HibernateStatisticsRepository;
import com.office.supplies.repository.hibernate.HibernateSupplyRequestRepository;
import com.office.supplies.repository.hibernate.entity.HibernateAppUserEntity;
import com.office.supplies.repository.hibernate.entity.HibernateAuthSessionEntity;
import com.office.supplies.repository.hibernate.entity.HibernateEmployeeEntity;
import com.office.supplies.repository.hibernate.entity.HibernateSupplyItemEntity;
import com.office.supplies.repository.hibernate.entity.HibernateSupplyRequestEntity;
import com.office.supplies.service.EmployeeService;
import com.office.supplies.service.ExcelExportService;
import com.office.supplies.service.ExportService;
import com.office.supplies.service.RequestService;
import com.office.supplies.service.SeedDataService;
import com.office.supplies.service.StatisticsService;
import com.office.supplies.web.db.DataSourceConnectionProvider;
import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;

import javax.sql.DataSource;
import java.time.Clock;

/**
 * Java-конфигурация прикладных бинов.
 *
 * <p>REST-режим собирает доменные сервисы поверх Hibernate-репозиториев.
 * Консоль и JavaFX продолжают создавать JDBC-репозитории в {@code AppContext}.</p>
 */
@Configuration
public class CoreConfiguration {

    @Bean
    public ConnectionProvider connectionProvider(DataSource dataSource) {
        return new DataSourceConnectionProvider(dataSource);
    }

    /**
     * {@code initMethod = "initializeSchema"} заставляет Spring вызвать
     * идемпотентный DDL-скрипт при создании бина, до старта веб-сервера.
     */
    @Bean(initMethod = "initializeSchema")
    public DatabaseBootstrap databaseBootstrap(ConnectionProvider connectionProvider) {
        return new DatabaseBootstrap(connectionProvider);
    }

    @Bean(destroyMethod = "close")
    public HibernateRegistry hibernateRegistry(DataSource dataSource) {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting(AvailableSettings.DATASOURCE, dataSource)
                .applySetting(AvailableSettings.HBM2DDL_AUTO, "none")
                .applySetting(AvailableSettings.SHOW_SQL, false)
                .build();
        return new HibernateRegistry(registry);
    }

    @Bean(destroyMethod = "close")
    @DependsOn("databaseBootstrap")
    public SessionFactory sessionFactory(HibernateRegistry hibernateRegistry) {
        return new MetadataSources(hibernateRegistry.registry())
                .addAnnotatedClass(HibernateEmployeeEntity.class)
                .addAnnotatedClass(HibernateSupplyRequestEntity.class)
                .addAnnotatedClass(HibernateSupplyItemEntity.class)
                .addAnnotatedClass(HibernateAppUserEntity.class)
                .addAnnotatedClass(HibernateAuthSessionEntity.class)
                .buildMetadata()
                .buildSessionFactory();
    }

    @Bean
    public EmployeeRepository employeeRepository(SessionFactory sessionFactory) {
        return new HibernateEmployeeRepository(sessionFactory);
    }

    @Bean
    public SupplyRequestRepository supplyRequestRepository(SessionFactory sessionFactory) {
        return new HibernateSupplyRequestRepository(sessionFactory);
    }

    @Bean
    public StatisticsRepository statisticsRepository(SessionFactory sessionFactory) {
        return new HibernateStatisticsRepository(sessionFactory);
    }

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    public EmployeeService employeeService(EmployeeRepository employeeRepository,
                                           SupplyRequestRepository requestRepository) {
        return new EmployeeService(employeeRepository, requestRepository);
    }

    @Bean
    public RequestService requestService(EmployeeRepository employeeRepository,
                                         SupplyRequestRepository requestRepository) {
        return new RequestService(employeeRepository, requestRepository);
    }

    @Bean
    public StatisticsService statisticsService(StatisticsRepository statisticsRepository,
                                               Clock clock) {
        return new StatisticsService(statisticsRepository, clock);
    }

    @Bean
    public ExportService exportService(SupplyRequestRepository requestRepository,
                                       OfficeProperties properties,
                                       Clock clock) {
        return new ExcelExportService(requestRepository, properties.getExportDir(), clock);
    }

    @Bean
    public SeedDataService seedDataService(DatabaseBootstrap databaseBootstrap,
                                           EmployeeRepository employeeRepository,
                                           ConnectionProvider connectionProvider) {
        return new SeedDataService(databaseBootstrap, employeeRepository, connectionProvider);
    }

    @Bean
    public EmployeeController employeeController(EmployeeService employeeService) {
        return new EmployeeController(employeeService);
    }

    @Bean
    public RequestController requestController(RequestService requestService) {
        return new RequestController(requestService);
    }

    @Bean
    public StatisticsController statisticsController(StatisticsService statisticsService) {
        return new StatisticsController(statisticsService);
    }

    @Bean
    public ExportController exportController(ExportService exportService) {
        return new ExportController(exportService);
    }

    @Bean
    public SeedController seedController(SeedDataService seedDataService) {
        return new SeedController(seedDataService);
    }

    public static final class HibernateRegistry implements AutoCloseable {
        private final StandardServiceRegistry registry;

        private HibernateRegistry(StandardServiceRegistry registry) {
            this.registry = registry;
        }

        private StandardServiceRegistry registry() {
            return registry;
        }

        @Override
        public void close() {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}
