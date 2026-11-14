package com.office.supplies.util;

import com.office.supplies.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InputParsersTest {

    @Test
    void parsesRussianAndEnglishDecimalFormats() {
        assertThat(InputParsers.parseDecimal("1 234,56", "Сумма"))
                .isEqualByComparingTo(new BigDecimal("1234.56"));
        assertThat(InputParsers.parseDecimal("1234.56", "Сумма"))
                .isEqualByComparingTo(new BigDecimal("1234.56"));
        assertThat(InputParsers.parseDecimal("1.234,56 ₽", "Сумма"))
                .isEqualByComparingTo(new BigDecimal("1234.56"));
        assertThat(InputParsers.parseDecimal("1,234.56", "Сумма"))
                .isEqualByComparingTo(new BigDecimal("1234.56"));
    }

    @Test
    void blankOptionalValueMeansNoFilter() {
        assertThat(InputParsers.parseOptionalDecimal("", "Сумма")).isNull();
        assertThat(InputParsers.parseOptionalDecimal("   ", "Сумма")).isNull();
        assertThat(InputParsers.parseOptionalDecimal(null, "Сумма")).isNull();
    }

    @Test
    void blankRequiredValueIsRejected() {
        assertThatThrownBy(() -> InputParsers.parseDecimal(" ", "Цена"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Цена")
                .hasMessageContaining("обязательно");
    }

    @Test
    void invalidNumberIsRejected() {
        assertThatThrownBy(() -> InputParsers.parseDecimal("двадцать", "Сумма"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("числом");
        assertThatThrownBy(() -> InputParsers.parseDecimal("1.2.3", "Сумма"))
                .isInstanceOf(ValidationException.class);
    }
}
