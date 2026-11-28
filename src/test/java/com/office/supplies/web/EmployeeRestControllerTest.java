package com.office.supplies.web;

import com.office.supplies.controller.EmployeeController;
import com.office.supplies.exception.BusinessException;
import com.office.supplies.exception.EntityNotFoundException;
import com.office.supplies.model.Employee;
import com.office.supplies.model.EmployeeFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Срез web-слоя: поднимается только Spring MVC, зависимости заменяются
 * Mockito-бинами. Тест быстрый и проверяет именно HTTP-контракт.
 */
@WebMvcTest(EmployeeRestController.class)
@AutoConfigureMockMvc(addFilters = false)
class EmployeeRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmployeeController employeeController;

    @Test
    void returnsEmployeeList() throws Exception {
        when(employeeController.findAll(any(EmployeeFilter.class))).thenReturn(List.of(
                new Employee(1, "Анна Иванова", "anna@example.ru", "Административный отдел",
                        "Офис-менеджер", true, LocalDateTime.of(2026, 11, 14, 10, 0))));

        mockMvc.perform(get("/api/employees").param("active", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].fullName").value("Анна Иванова"))
                .andExpect(jsonPath("$[0].active").value(true));
    }

    @Test
    void createsEmployeeAndReturnsLocation() throws Exception {
        when(employeeController.create(any())).thenReturn(
                new Employee(5, "Пётр Петров", "petr@example.ru", "Отдел продаж",
                        "Менеджер", true, LocalDateTime.of(2026, 11, 14, 11, 0)));

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Пётр Петров",
                                  "email": "petr@example.ru",
                                  "department": "Отдел продаж",
                                  "position": "Менеджер"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/employees/5"))
                .andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void rejectsInvalidRequestBodyWithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "",
                                  "email": "not-an-email",
                                  "department": "",
                                  "position": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Ошибка валидации"))
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.fullName").exists());
    }

    @Test
    void mapsEntityNotFoundTo404() throws Exception {
        when(employeeController.get(eq(999L)))
                .thenThrow(new EntityNotFoundException("Сотрудник с ID 999 не найден."));

        mockMvc.perform(get("/api/employees/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Сотрудник с ID 999 не найден."));
    }

    @Test
    void mapsBusinessRuleTo422() throws Exception {
        when(employeeController.create(any()))
                .thenThrow(new BusinessException("Сотрудник с таким email уже существует."));

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Анна Иванова",
                                  "email": "anna@example.ru",
                                  "department": "Административный отдел",
                                  "position": "Офис-менеджер"
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Нарушение бизнес-правила"));
    }
}
