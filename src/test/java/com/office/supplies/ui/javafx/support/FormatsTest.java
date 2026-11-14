package com.office.supplies.ui.javafx.support;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

class FormatsTest {

    @Test
    void formatsDates() {
        assertThat(Formats.date(LocalDate.of(2026, 11, 14))).isEqualTo("14.11.2026");
        assertThat(Formats.date(null)).isEqualTo("—");
        assertThat(Formats.dateTime(LocalDateTime.of(2026, 11, 14, 9, 5)))
                .isEqualTo("14.11.2026 09:05");
    }

    @Test
    void formatsMoneyWithRussianSeparators() {
        assertThat(Formats.money(new BigDecimal("1234.5")))
                .isEqualTo("1\u00A0234,50\u00A0₽");
        assertThat(Formats.money(null)).isEqualTo("0,00\u00A0₽");
    }

    @Test
    void formatsMonthAndNumber() {
        assertThat(Formats.month(YearMonth.of(2026, 11))).isEqualTo("нояб. 26");
        assertThat(Formats.number(12_345)).isEqualTo("12\u00A0345");
    }

    @Test
    void nullTextIsReplacedWithDash() {
        assertThat(Formats.textOrDash(null)).isEqualTo("—");
        assertThat(Formats.textOrDash("  ")).isEqualTo("—");
        assertThat(Formats.textOrDash("Комментарий")).isEqualTo("Комментарий");
    }
}
