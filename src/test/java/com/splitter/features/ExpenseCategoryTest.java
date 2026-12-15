package com.splitter.features;

import com.splitter.summary.ExpenseCategory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExpenseCategoryTest {

    @Test
    void picksCategoriesFromKeywords() {
        assertEquals(ExpenseCategory.GROCERIES, ExpenseCategory.of("Eggs and bread"));
        assertEquals(ExpenseCategory.FOOD, ExpenseCategory.of("Swiggy dinner"));
        assertEquals(ExpenseCategory.RENT, ExpenseCategory.of("June RENT"));
        assertEquals(ExpenseCategory.INTERNET, ExpenseCategory.of("Airtel broadband"));
        assertEquals(ExpenseCategory.TRANSPORT, ExpenseCategory.of("Uber to airport"));
    }

    @Test
    void firstMatchWins() {
        // "light bill" is electricity even though it also contains "light".
        assertEquals(ExpenseCategory.ELECTRICITY, ExpenseCategory.of("Light bill"));
    }

    @Test
    void fallsBackToOther() {
        assertEquals(ExpenseCategory.OTHER, ExpenseCategory.of("Misc"));
        assertEquals(ExpenseCategory.OTHER, ExpenseCategory.of(""));
        assertEquals(ExpenseCategory.OTHER, ExpenseCategory.of(null));
    }
}
