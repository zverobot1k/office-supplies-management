package com.office.supplies.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.office.supplies.android.util.FormatUtils;
import com.office.supplies.android.util.ValidationUtils;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Модульные тесты чистой клиентской логики без Android runtime.
 */
public final class ValidationUtilsTest {

    @Test
    public void passwordPolicyRequiresLengthAndCharacterClasses() {
        assertNotNull(ValidationUtils.validatePassword("short"));
        assertNotNull(ValidationUtils.validatePassword("alllowercase1!"));
        assertNotNull(ValidationUtils.validatePassword("ALLUPPERCASE1!"));
        assertNotNull(ValidationUtils.validatePassword("NoDigitsHere!!"));
        assertNotNull(ValidationUtils.validatePassword("NoSymbols1234"));
        assertNull(ValidationUtils.validatePassword("Adm1!750DF9E52689"));
    }

    @Test
    public void tagsAreParsedTrimmedAndDeduplicated() {
        List<String> errors = new ArrayList<>();
        List<String> tags = ValidationUtils.parseTags(" Срочно, офис ; Срочно  ", errors);
        assertTrue(errors.isEmpty());
        assertEquals(Arrays.asList("Срочно", "офис"), tags);

        List<String> invalid = new ArrayList<>();
        ValidationUtils.parseTags("ok, bad/tag", invalid);
        assertEquals(1, invalid.size());
    }

    @Test
    public void moneyAndIntParsingWorks() {
        assertEquals(new BigDecimal("123.45"), ValidationUtils.parseMoney("123,45"));
        assertNull(ValidationUtils.parseMoney("-1"));
        assertNull(ValidationUtils.parseMoney("abc"));
        assertEquals(Integer.valueOf(7), ValidationUtils.parsePositiveInt("7", "q"));
        assertNull(ValidationUtils.parsePositiveInt("0", "q"));
        assertNull(ValidationUtils.parsePositiveInt("x", "q"));
    }

    @Test
    public void statusDisplayAndFormatting() {
        assertEquals("Согласована", ValidationUtils.displayStatus("APPROVED"));
        assertEquals("OTHER", ValidationUtils.displayStatus("OTHER"));
        assertFalse(FormatUtils.money(new BigDecimal("1234.5")).isEmpty());
        assertTrue(FormatUtils.money(new BigDecimal("1234.5")).contains("₽"));
        assertEquals("01.02.2026", FormatUtils.date("2026-02-01"));
    }
}
