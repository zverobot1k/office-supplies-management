package com.office.supplies.repository.hibernate;

/* REST flow: Реализация StatisticsRepository для REST: читает агрегаты БД и возвращает модели статистики сервису. */

import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.stats.CategoryStat;
import com.office.supplies.model.stats.EmployeeStat;
import com.office.supplies.model.stats.MonthlyStat;
import com.office.supplies.model.stats.OverallStats;
import com.office.supplies.model.stats.StatusStat;
import com.office.supplies.repository.StatisticsRepository;
import org.hibernate.SessionFactory;
import org.hibernate.query.NativeQuery;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.List;

public final class HibernateStatisticsRepository extends HibernateRepositorySupport
        implements StatisticsRepository {

    public HibernateStatisticsRepository(SessionFactory sessionFactory) {
        super(sessionFactory);
    }

    @Override
    public OverallStats overall() {
        return read("получении общей статистики", session -> {
            Object[] row = session.createNativeQuery("""
                            SELECT
                                (SELECT count(*) FROM employees),
                                (SELECT count(*) FROM employees WHERE active),
                                (SELECT count(*) FROM supply_requests),
                                (SELECT count(*) FROM supply_items),
                                (SELECT COALESCE(SUM(quantity * unit_price), 0) FROM supply_items),
                                (SELECT COALESCE(AVG(request_total), 0) FROM (
                                    SELECT COALESCE(SUM(si.quantity * si.unit_price), 0) AS request_total
                                    FROM supply_requests r
                                    LEFT JOIN supply_items si ON si.request_id = r.id
                                    GROUP BY r.id
                                ) request_totals)
                            """, Object[].class)
                    .getSingleResult();
            return new OverallStats(number(row[0]), number(row[1]), number(row[2]), number(row[3]),
                    amount((BigDecimal) row[4]), amount((BigDecimal) row[5]));
        });
    }

    @Override
    public List<StatusStat> byStatus() {
        return read("получении статистики по статусам", session ->
                session.createNativeQuery("""
                                SELECT r.status,
                                       count(DISTINCT r.id) AS request_count,
                                       COALESCE(SUM(si.quantity * si.unit_price), 0) AS total_amount
                                FROM supply_requests r
                                LEFT JOIN supply_items si ON si.request_id = r.id
                                GROUP BY r.status
                                """, Object[].class)
                        .getResultList().stream()
                        .map(row -> new StatusStat(
                                RequestStatus.fromDatabase((String) row[0]),
                                number(row[1]),
                                amount((BigDecimal) row[2])))
                        .toList());
    }

    @Override
    public List<CategoryStat> topCategories(int limit) {
        return read("получении статистики по категориям", session -> {
            NativeQuery<Object[]> query = session.createNativeQuery("""
                            SELECT si.category,
                                   count(*) AS item_line_count,
                                   SUM(si.quantity) AS total_quantity,
                                   COALESCE(SUM(si.quantity * si.unit_price), 0) AS total_amount
                            FROM supply_items si
                            GROUP BY si.category
                            ORDER BY total_amount DESC, si.category ASC
                            LIMIT :limit
                            """, Object[].class);
            return query.setParameter("limit", limit).getResultList().stream()
                    .map(row -> new CategoryStat(
                            (String) row[0],
                            number(row[1]),
                            number(row[2]),
                            amount((BigDecimal) row[3])))
                    .toList();
        });
    }

    @Override
    public List<EmployeeStat> topEmployees(int limit) {
        return read("получении статистики по сотрудникам", session -> {
            NativeQuery<Object[]> query = session.createNativeQuery("""
                            SELECT e.id, e.full_name, e.department,
                                   count(DISTINCT r.id) AS request_count,
                                   COALESCE(SUM(si.quantity * si.unit_price), 0) AS total_amount
                            FROM employees e
                            LEFT JOIN supply_requests r ON r.employee_id = e.id
                            LEFT JOIN supply_items si ON si.request_id = r.id
                            GROUP BY e.id
                            HAVING count(r.id) > 0
                            ORDER BY total_amount DESC, request_count DESC, e.full_name ASC
                            LIMIT :limit
                            """, Object[].class);
            return query.setParameter("limit", limit).getResultList().stream()
                    .map(row -> new EmployeeStat(
                            number(row[0]),
                            (String) row[1],
                            (String) row[2],
                            number(row[3]),
                            amount((BigDecimal) row[4])))
                    .toList();
        });
    }

    @Override
    public List<MonthlyStat> monthly(YearMonth fromMonth) {
        return read("получении статистики по месяцам", session -> {
            NativeQuery<Object[]> query = session.createNativeQuery("""
                            SELECT to_char(date_trunc('month', r.request_date), 'YYYY-MM') AS month,
                                   count(DISTINCT r.id) AS request_count,
                                   COALESCE(SUM(si.quantity * si.unit_price), 0) AS total_amount
                            FROM supply_requests r
                            LEFT JOIN supply_items si ON si.request_id = r.id
                            WHERE r.request_date >= :fromDate
                            GROUP BY date_trunc('month', r.request_date)
                            ORDER BY date_trunc('month', r.request_date)
                            """, Object[].class);
            return query.setParameter("fromDate", fromMonth.atDay(1)).getResultList().stream()
                    .map(row -> new MonthlyStat(
                            YearMonth.parse((String) row[0]),
                            number(row[1]),
                            amount((BigDecimal) row[2])))
                    .toList();
        });
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    private static BigDecimal amount(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
