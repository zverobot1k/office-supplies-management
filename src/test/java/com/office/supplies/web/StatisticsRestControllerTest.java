package com.office.supplies.web;

import com.office.supplies.controller.StatisticsController;
import com.office.supplies.model.stats.OverallStats;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Проверяет не только JSON, но и method validation query-параметров:
 * для этого контроллер помечен {@code @Validated}.
 */
@WebMvcTest(StatisticsRestController.class)
@AutoConfigureMockMvc(addFilters = false)
class StatisticsRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StatisticsController statisticsController;

    @Test
    void returnsOverallStatistics() throws Exception {
        when(statisticsController.overall()).thenReturn(new OverallStats(
                11, 9, 14, 38,
                new BigDecimal("229471.30"), new BigDecimal("16390.81")));

        mockMvc.perform(get("/api/statistics/overall"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeCount").value(11))
                .andExpect(jsonPath("$.activeEmployeeCount").value(9))
                .andExpect(jsonPath("$.requestCount").value(14));
    }

    @Test
    void rejectsLimitBelowMinimum() throws Exception {
        mockMvc.perform(get("/api/statistics/categories").param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Ошибка валидации"))
                .andExpect(jsonPath("$.errors").exists());
    }

    @Test
    void rejectsMonthsAboveMaximum() throws Exception {
        mockMvc.perform(get("/api/statistics/monthly").param("months", "61"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Ошибка валидации"))
                .andExpect(jsonPath("$.errors").exists());
    }
}
