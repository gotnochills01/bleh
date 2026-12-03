package com.mahila.controller;

import com.mahila.dto.NutritionRecommendationDTO;
import com.mahila.model.NutritionRecommendation;
import com.mahila.repository.NutritionRepository;
import com.mahila.repository.SymptomRepository;
import com.mahila.repository.UserRepository;
import com.mahila.repository.HealthProfileRepository;
import com.mahila.model.Symptom;
import com.mahila.model.User;
import org.springframework.security.core.Authentication;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/nutrition")
@CrossOrigin(origins = "*")
public class NutritionController {

    @Autowired
    private NutritionRepository nutritionRepository;
    @Autowired private SymptomRepository symptomRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private HealthProfileRepository healthProfileRepository;

    @GetMapping
    public ResponseEntity<List<NutritionRecommendationDTO>> getRecommendations(
            Authentication authentication,
            @RequestParam(name = "phase", required = false) String phase,
            @RequestParam(name = "dietaryType", required = false) String dietaryType,
            @RequestParam(name = "budgetLevel", required = false) String budgetLevel) {

        List<NutritionRecommendation> items = nutritionRepository.findByFilters(phase, dietaryType, budgetLevel);
        List<String> symptoms = new java.util.ArrayList<>();
        String profileNote = null;
        String profileConditions = "";
        if (authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getName())) {
            User user = userRepository.findByEmail(authentication.getName()).orElse(null);
            if (user != null) {
                symptoms = symptomRepository.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(user.getId())
                        .stream().limit(20).map(Symptom::getSymptomName).filter(java.util.Objects::nonNull).toList();
                // Read the saved profile as part of this user's recommendation context. Medical conditions
                // are not used to infer treatment; each recommendation remains general food guidance.
                com.mahila.model.HealthProfile profile = healthProfileRepository.findByUserId(user.getId()).orElse(null);
                if (profile != null && profile.getDiagnosedConditions() != null && !profile.getDiagnosedConditions().isBlank()) {
                    profileConditions = profile.getDiagnosedConditions().toLowerCase(java.util.Locale.ROOT);
                    profileNote = "Your profile contains health notes. These food ideas are general and do not account for prescribed dietary restrictions; follow your clinician's advice.";
                }
            }
        }
        final List<String> savedSymptoms = symptoms;
        final String savedConditions = profileConditions;
        items.sort(java.util.Comparator
                .comparingInt((NutritionRecommendation item) -> symptomRelevance(item, savedSymptoms, savedConditions)).reversed()
                .thenComparingInt(item -> phase != null && phase.equalsIgnoreCase(item.getCyclePhase()) ? 0 : 1)
                .thenComparing(NutritionRecommendation::getId));
        final String savedProfileNote = profileNote;
        List<NutritionRecommendationDTO> dtos = items.stream().map(item -> mapToDTO(item, savedProfileNote)).collect(Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    private int symptomRelevance(NutritionRecommendation item, List<String> symptoms, String conditions) {
        String details = (item.getFoodItemName() + " " + item.getKeyNutrients() + " " + item.getHealthBenefits()).toLowerCase(java.util.Locale.ROOT);
        int score = 0;
        if (symptoms != null) for (String symptom : symptoms) {
            if (symptom == null) continue;
            String s = symptom.toLowerCase(java.util.Locale.ROOT);
            if ((s.contains("cramp") || s.contains("pain")) && containsAny(details, "ginger", "magnesium", "omega-3", "calcium")) score += 3;
            else if ((s.contains("fatigue") || s.contains("tired") || s.contains("weak")) && containsAny(details, "iron", "protein", "folate", "vitamin b12")) score += 3;
            else if ((s.contains("mood") || s.contains("stress") || s.contains("anxious")) && containsAny(details, "calcium", "magnesium", "vitamin b6", "omega-3")) score += 2;
            else if ((s.contains("bloat") || s.contains("nausea")) && containsAny(details, "ginger", "hydration")) score += 2;
        }
        String warnings = item.getSafetyWarnings() == null ? "" : item.getSafetyWarnings().toLowerCase(java.util.Locale.ROOT);
        if ((conditions.contains("kidney") || conditions.contains("renal")) && (details.contains("potassium") || warnings.contains("kidney"))) score -= 5;
        if (conditions.contains("anemia") && containsAny(details, "iron", "folate", "vitamin b12")) score += 2;
        return score;
    }

    private boolean containsAny(String text, String... terms) {
        for (String term : terms) if (text.contains(term)) return true;
        return false;
    }

    @GetMapping("/{id}")
    public ResponseEntity<NutritionRecommendationDTO> getById(@PathVariable("id") Long id) {
        return nutritionRepository.findById(id)
                .map(item -> ResponseEntity.ok(mapToDTO(item, null)))
                .orElse(ResponseEntity.notFound().build());
    }

    private NutritionRecommendationDTO mapToDTO(NutritionRecommendation item, String personalizationNote) {
        return NutritionRecommendationDTO.builder()
                .id(item.getId())
                .cyclePhase(item.getCyclePhase())
                .mealCategory(item.getMealCategory())
                .foodItemName(item.getFoodItemName())
                .keyNutrients(item.getKeyNutrients())
                .healthBenefits(item.getHealthBenefits())
                .dietaryType(item.getDietaryType())
                .budgetLevel(item.getBudgetLevel())
                .evidenceLevel(item.getEvidenceLevel())
                .safetyWarnings(item.getSafetyWarnings())
                .evidenceUrl(item.getEvidenceUrl())
                .personalizationNote(personalizationNote)
                .build();
    }
}
