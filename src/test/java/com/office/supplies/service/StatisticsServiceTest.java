package com.office.supplies.service;

import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.stats.MonthlyStat;
import com.office.supplies.model.stats.StatusStat;
import com.office.supplies.repository.StatisticsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StatisticsServiceTest {

    @Mock
    private StatisticsRepository statisticsRepository;

    @Test
    void fillsStatusesWithoutRequests() {
        when(statisticsRepository.byStatus()).thenReturn(List.of(
                new StatusStat(RequestStatus.NEW, 2, new BigDecimal("100.00"))));
        StatisticsService service = new StatisticsService(statisticsRepository);

        List<StatusStat> stats = service.byStatus();

        assertThat(stats).hasSize(RequestStatus.values().length);
        assertThat(stats).extracting(StatusStat::status)
                .containsExactly(RequestStatus.values());
        assertThat(stats).filteredOn(stat -> stat.status() == RequestStatus.COMPLETED)
                .singleElement()
                .extracting(StatusStat::requestCount)
                .isEqualTo(0L);
    }

    @Test
    void fillsMonthsWithoutRequests() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-14T10:00:00Z"), ZoneOffset.UTC);
        when(statisticsRepository.monthly(YearMonth.of(2025, 12))).thenReturn(List.of(
                new MonthlyStat(YearMonth.of(2026, 11), 3, new BigDecimal("500.00"))));
        StatisticsService service = new StatisticsService(statisticsRepository, clock);

        List<MonthlyStat> stats = service.monthly(12);

        assertThat(stats).hasSize(12);
        assertThat(stats.get(0).month()).isEqualTo(YearMonth.of(2025, 12));
        assertThat(stats.get(11).month()).isEqualTo(YearMonth.of(2026, 11));
        assertThat(stats.get(11).requestCount()).isEqualTo(3);
        assertThat(stats.get(10).requestCount()).isZero();
    }

    @Test
    void rejectsInvalidLimit() {
        StatisticsService service = new StatisticsService(statisticsRepository);

        assertThatThrownBy(() -> service.topCategories(0))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.monthly(61))
                .isInstanceOf(ValidationException.class);
    }
}
