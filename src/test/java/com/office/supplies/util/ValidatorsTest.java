package com.office.supplies.util;

import com.office.supplies.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidatorsTest {

    @Test
    void normalizesWhitespaceAndEmail() {
        assertThat(Validators.requireText("  Анна   Иванова  ", "ФИО", 2, 150))
                .isEqualTo("Анна Иванова");
        assertThat(Validators.requireEmail("  Anna.Ivanova@Example.RU "))
                .isEqualTo("anna.ivanova@example.ru");
    }

    @Test
    void rejectsBlankAndTooLongText() {
        assertThatThrownBy(() -> Validators.requireText("   ", "ФИО", 2, 150))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("обязательно");
        assertThatThrownBy(() -> Validators.requireText("a".repeat(151), "ФИО", 2, 150))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("150");
    }

    @Test
    void rejectsInvalidEmail() {
        assertThatThrownBy(() -> Validators.requireEmail("not-an-email"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Некорректный email");
    }

    @Test
    void validatesMoneyScaleAndRange() {
        assertThat(Validators.requireMoney(new BigDecimal("12.30"), "Цена",
                BigDecimal.ZERO, new BigDecimal("100")))
                .isEqualByComparingTo("12.30");
        assertThatThrownBy(() -> Validators.requireMoney(new BigDecimal("12.345"), "Цена",
                BigDecimal.ZERO, new BigDecimal("100")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("двух знаков");
        assertThatThrownBy(() -> Validators.requireMoney(new BigDecimal("100.01"), "Цена",
                BigDecimal.ZERO, new BigDecimal("100")))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void escapesLikeWildcards() {
        assertThat(Validators.escapeLike("100%_test\\"))
                .isEqualTo("100\\%\\_test\\\\");
    }
}
