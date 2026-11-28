package com.office.supplies.web;

import com.office.supplies.controller.RequestController;
import com.office.supplies.exception.BusinessException;
import com.office.supplies.model.RequestFilter;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.RequestSummary;
import com.office.supplies.model.SupplyItem;
import com.office.supplies.model.SupplyRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RequestRestController.class)
@AutoConfigureMockMvc(addFilters = false)
class RequestRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RequestController requestController;

    @Test
    void returnsFilteredRequestList() throws Exception {
        when(requestController.findAll(any(RequestFilter.class))).thenReturn(List.of(
                new RequestSummary(10, 1, "Анна Иванова", "Административный отдел",
                        LocalDate.of(2026, 11, 14), RequestStatus.NEW, 2,
                        new BigDecimal("999.80"), "Плановый заказ")));

        mockMvc.perform(get("/api/requests").param("status", "NEW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].status").value("NEW"))
                .andExpect(jsonPath("$[0].statusName").value("Новая"))
                .andExpect(jsonPath("$[0].total").value(999.80));
    }

    @Test
    void createsRequestAndReturnsLocation() throws Exception {
        when(requestController.create(any())).thenReturn(sampleRequest(RequestStatus.NEW));

        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeId": 1,
                                  "requestDate": "2026-11-14",
                                  "comment": "Плановый заказ",
                                  "items": [
                                    {
                                      "name": "Бумага А4",
                                      "category": "Бумага",
                                      "quantity": 2,
                                      "unit": "пачка",
                                      "unitPrice": 349.90
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/requests/10"))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.editable").value(true))
                .andExpect(jsonPath("$.allowedTransitions[0]").value("APPROVED"));
    }

    @Test
    void rejectsEmptyItems() throws Exception {
        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeId": 1,
                                  "items": []
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.items").exists());
    }

    @Test
    void changesStatus() throws Exception {
        when(requestController.changeStatus(eq(10L), eq(RequestStatus.APPROVED)))
                .thenReturn(sampleRequest(RequestStatus.APPROVED));

        mockMvc.perform(patch("/api/requests/10/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.editable").value(false))
                .andExpect(jsonPath("$.deletable").value(false));
    }

    @Test
    void mapsBusinessRuleTo422() throws Exception {
        when(requestController.changeStatus(any(Long.class), any(RequestStatus.class)))
                .thenThrow(new BusinessException("Недопустимый переход статуса."));

        mockMvc.perform(patch("/api/requests/10/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Нарушение бизнес-правила"));
    }

    @Test
    void rejectsUnknownStatusQueryParameter() throws Exception {
        mockMvc.perform(get("/api/requests").param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Некорректный параметр"));
    }

    private static SupplyRequest sampleRequest(RequestStatus status) {
        SupplyItem item = new SupplyItem(100, 10, "Бумага А4", "Бумага", 2, "пачка",
                new BigDecimal("349.90"), LocalDateTime.of(2026, 11, 14, 10, 0));
        return new SupplyRequest(10, 1, "Анна Иванова", "Административный отдел",
                LocalDate.of(2026, 11, 14), status, "Плановый заказ",
                LocalDateTime.of(2026, 11, 14, 10, 0),
                LocalDateTime.of(2026, 11, 14, 10, 0),
                List.of(item));
    }
}
