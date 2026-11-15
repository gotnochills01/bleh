package com.example.mahila.utils;

import com.example.mahila.dto.NutritionDTO;

/** Shared identifiers and predicate semantics for backend and cached nutrition filters. */
public final class NutritionFilterRules {
    private NutritionFilterRules() { }

    public static String endpoint(String basePath, String phase, String diet, String budget) {
        StringBuilder result = new StringBuilder(basePath);
        append(result, "phase", phase);
        append(result, "dietaryType", diet);
        append(result, "budgetLevel", budget);
        return result.toString();
    }
    private static void append(StringBuilder target, String key, String value) {
        String normalized = normalize(value);
        if ("ALL".equals(normalized)) return;
        target.append(target.indexOf("?") < 0 ? "?" : "&").append(key).append("=").append(normalized);
    }
    private static String normalize(String value) {
        return value == null || value.trim().isEmpty() ? "ALL" : value.trim().toUpperCase(java.util.Locale.ROOT);
    }
    public static boolean matches(NutritionDTO item, String phase, String diet, String budget) {
        if (item == null) return false;
        String p = normalize(phase), d = normalize(diet), b = normalize(budget);
        return ("ALL".equals(p) || equals(item.getCyclePhase(), p) || equals(item.getCyclePhase(), "GENERAL"))
                && ("ALL".equals(d) || equals(item.getDietaryType(), d) || equals(item.getDietaryType(), "ALL"))
                && ("ALL".equals(b) || equals(item.getBudgetLevel(), b));
    }
    private static boolean equals(String left, String right) {
        return left != null && left.trim().equalsIgnoreCase(right);
    }
}
