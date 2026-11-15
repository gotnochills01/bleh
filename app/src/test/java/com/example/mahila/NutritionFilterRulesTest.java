package com.example.mahila;

import com.example.mahila.dto.NutritionDTO;
import com.example.mahila.utils.NutritionFilterRules;
import org.junit.Test;
import static org.junit.Assert.*;

public class NutritionFilterRulesTest {
    private NutritionDTO item(String phase, String diet, String budget) {
        return new NutritionDTO(1L, phase, "Meal", "Food", "Nutrients", "Info", diet, budget, "", "", "");
    }
    @Test public void allSelectionsDoNotExcludeRecommendations() {
        assertTrue(NutritionFilterRules.matches(item("MENSTRUAL", "VEGAN", "BUDGET"), "ALL", "ALL", "ALL"));
        assertEquals("api/nutrition", NutritionFilterRules.endpoint("api/nutrition", "ALL", "ALL", "ALL"));
    }
    @Test public void selectedPhaseDietAndBudgetMustMatchConsistently() {
        assertEquals("api/nutrition?phase=MENSTRUAL&dietaryType=VEGAN&budgetLevel=BUDGET",
                NutritionFilterRules.endpoint("api/nutrition", "menstrual", "vegan", "budget"));
        assertTrue(NutritionFilterRules.matches(item("MENSTRUAL", "VEGAN", "BUDGET"), "MENSTRUAL", "VEGAN", "BUDGET"));
        assertFalse(NutritionFilterRules.matches(item("MENSTRUAL", "VEGAN", "MODERATE"), "MENSTRUAL", "VEGAN", "BUDGET"));
    }
    @Test public void generalPhaseAndAllDietAreCompatibleWithPhaseFilter() {
        assertTrue(NutritionFilterRules.matches(item("GENERAL", "VEGAN", "BUDGET"), "LUTEAL", "ALL", "ALL"));
        assertTrue(NutritionFilterRules.matches(item("LUTEAL", "ALL", "MODERATE"), "LUTEAL", "VEGETARIAN", "MODERATE"));
        assertFalse(NutritionFilterRules.matches(item("LUTEAL", "NON_VEG", "MODERATE"), "LUTEAL", "VEGAN", "MODERATE"));
    }
}
