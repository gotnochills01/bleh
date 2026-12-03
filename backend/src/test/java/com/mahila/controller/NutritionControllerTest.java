package com.mahila.controller;

import com.mahila.model.NutritionRecommendation;
import com.mahila.repository.NutritionRepository;
import com.mahila.repository.SymptomRepository;
import com.mahila.repository.UserRepository;
import com.mahila.repository.HealthProfileRepository;
import com.mahila.model.Symptom;
import com.mahila.model.User;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NutritionControllerTest {
    private NutritionRepository repository;
    private SymptomRepository symptoms;
    private UserRepository users;
    private HealthProfileRepository profiles;
    private NutritionController controller;

    @BeforeEach void setUp() {
        repository = mock(NutritionRepository.class);
        symptoms = mock(SymptomRepository.class);
        users = mock(UserRepository.class);
        profiles = mock(HealthProfileRepository.class);
        controller = new NutritionController();
        ReflectionTestUtils.setField(controller, "nutritionRepository", repository);
        ReflectionTestUtils.setField(controller, "symptomRepository", symptoms);
        ReflectionTestUtils.setField(controller, "userRepository", users);
        ReflectionTestUtils.setField(controller, "healthProfileRepository", profiles);
    }

    @Test void returnsMappedRecommendationAndPassesAllFiltersToRepository() {
        NutritionRecommendation row = NutritionRecommendation.builder()
                .id(4L).cyclePhase("MENSTRUAL").mealCategory("Main Meal")
                .foodItemName("Lentil Dal").keyNutrients("Iron, folate")
                .healthBenefits("A balanced meal with plant iron.").dietaryType("VEGAN")
                .budgetLevel("BUDGET").evidenceLevel("Dietary guidance")
                .safetyWarnings("").evidenceUrl("https://example.org/research").build();
        when(repository.findByFilters("MENSTRUAL", "VEGAN", "BUDGET")).thenReturn(List.of(row));

        var response = controller.getRecommendations(null, "MENSTRUAL", "VEGAN", "BUDGET");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().size());
        assertEquals("Lentil Dal", response.getBody().get(0).getFoodItemName());
        assertEquals("VEGAN", response.getBody().get(0).getDietaryType());
        assertEquals("BUDGET", response.getBody().get(0).getBudgetLevel());
        verify(repository).findByFilters("MENSTRUAL", "VEGAN", "BUDGET");
    }

    @Test void returnsAnEmptyListForFiltersWithNoMatches() {
        when(repository.findByFilters("LUTEAL", "NON_VEG", "MODERATE")).thenReturn(List.of());
        var response = controller.getRecommendations(null, "LUTEAL", "NON_VEG", "MODERATE");
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
    }

    @Test void ranksDatabaseFoodsAgainstTheAuthenticatedUsersSavedSymptoms() {
        User user = User.builder().id(9L).email("member@example.com").build();
        when(users.findByEmail(user.getEmail())).thenReturn(java.util.Optional.of(user));
        when(symptoms.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(9L)).thenReturn(List.of(
                Symptom.builder().symptomName("Cramps").build()));
        NutritionRecommendation relevant = NutritionRecommendation.builder().id(2L).cyclePhase("GENERAL")
                .mealCategory("Beverage").foodItemName("Ginger drink").keyNutrients("Gingerols")
                .healthBenefits("Warm ginger drink").dietaryType("VEGAN").budgetLevel("BUDGET")
                .evidenceLevel("General nutrition").build();
        NutritionRecommendation other = NutritionRecommendation.builder().id(1L).cyclePhase("GENERAL")
                .mealCategory("Breakfast").foodItemName("Plain toast").keyNutrients("Carbohydrate")
                .healthBenefits("Simple breakfast").dietaryType("VEGAN").budgetLevel("BUDGET")
                .evidenceLevel("General nutrition").build();
        when(repository.findByFilters(null, null, null)).thenReturn(new java.util.ArrayList<>(List.of(other, relevant)));

        var response = controller.getRecommendations(
                new UsernamePasswordAuthenticationToken(user.getEmail(), "token"), null, null, null);

        assertEquals("Ginger drink", response.getBody().get(0).getFoodItemName());
        verify(symptoms).findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(9L);
    }
}
