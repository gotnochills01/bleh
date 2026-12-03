-- Additive, rerunnable food suggestions for Mahila's existing nutrition_recommendations table.
-- This script does not update or delete existing recommendations.
-- Review and approve before applying to an existing database.
START TRANSACTION;

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'MENSTRUAL','Main meal','Moong dal and palak khichdi with lemon','Plant protein, iron, folate, fiber','A simple rice-and-lentil meal with greens; lemon adds a vitamin C source alongside plant iron. Balanced food supports everyday nourishment but does not treat anemia or cramps.','VEGAN','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Use a portion that suits your appetite; follow prescribed diets and allergy advice.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='MENSTRUAL' AND dietary_type='VEGAN' AND food_item_name='Moong dal and palak khichdi with lemon');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'MENSTRUAL','Snack','Roasted chana with guava','Plant protein, fiber, vitamin C','Portable, low-cost snack; guava provides vitamin C and roasted chana adds protein and fiber.','VEGAN','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Choose unsalted chana if limiting sodium; avoid foods that trigger your allergy.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='MENSTRUAL' AND dietary_type='VEGAN' AND food_item_name='Roasted chana with guava');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'MENSTRUAL','Main meal','Egg curry with rice and seasonal greens','Protein, vitamin B12, iron, folate','Eggs add protein and B12; greens and rice make this an easy home-style balanced plate.','NON_VEG','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Cook eggs thoroughly; use a suitable alternative if eggs are not safe for you.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='MENSTRUAL' AND dietary_type='NON_VEG' AND food_item_name='Egg curry with rice and seasonal greens');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'FOLLICULAR','Breakfast','Vegetable poha with peanuts and lemon','Carbohydrate, plant protein, fiber, vitamin C','Poha, peanuts and available vegetables make a quick filling breakfast; lemon adds freshness and vitamin C.','VEGAN','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Peanuts are a common allergen; omit them if needed.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='FOLLICULAR' AND dietary_type='VEGAN' AND food_item_name='Vegetable poha with peanuts and lemon');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'FOLLICULAR','Breakfast','Besan vegetable chilla with curd','Plant protein, fiber, calcium','Besan chilla is a practical protein-containing meal; curd adds calcium and can be served separately.','VEGETARIAN','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Use dairy-free curd if avoiding milk; cook chilla fully.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='FOLLICULAR' AND dietary_type='VEGETARIAN' AND food_item_name='Besan vegetable chilla with curd');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'FOLLICULAR','Breakfast','Egg bhurji with whole-wheat roti','Protein, vitamin B12, iron','Egg bhurji and roti make a quick meal with protein and a familiar whole-grain staple.','NON_VEG','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Cook eggs thoroughly; follow any clinician-advised limits.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='FOLLICULAR' AND dietary_type='NON_VEG' AND food_item_name='Egg bhurji with whole-wheat roti');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'OVULATORY','Main meal','Sambar with idli and seasonal vegetables','Pulses, protein, fiber, varied vegetables','Sambar and idli combine pulses with a familiar grain-based meal; vegetables can be varied with what is available.','VEGAN','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Adjust chili and salt to your preference and dietary needs.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='OVULATORY' AND dietary_type='VEGAN' AND food_item_name='Sambar with idli and seasonal vegetables');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'OVULATORY','Main meal','Vegetable curd rice with roasted peanuts','Carbohydrate, protein, calcium, fiber','A simple curd-rice meal with vegetables; peanuts add crunch and some protein.','VEGETARIAN','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Contains dairy and peanuts; substitute or omit ingredients for allergies or intolerance.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='OVULATORY' AND dietary_type='VEGETARIAN' AND food_item_name='Vegetable curd rice with roasted peanuts');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'OVULATORY','Main meal','Sardine curry with rice and vegetables','Protein, omega-3 fats, vitamin B12','Sardines are a commonly available oily fish option; serve with rice and vegetables for a balanced meal.','NON_VEG','MODERATE','General nutrition guidance (ICMR-NIN DGI 2024)','Check for bones and freshness; avoid fish if allergic or advised to limit it.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='OVULATORY' AND dietary_type='NON_VEG' AND food_item_name='Sardine curry with rice and vegetables');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'LUTEAL','Main meal','Chana dal and vegetable millet khichdi','Plant protein, fiber, magnesium','A one-pot grain-and-pulse meal with vegetables; use a locally available millet or rice.','VEGAN','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Increase fiber gradually and drink according to your usual needs.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='LUTEAL' AND dietary_type='VEGAN' AND food_item_name='Chana dal and vegetable millet khichdi');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'LUTEAL','Snack','Plain curd with banana and roasted chana','Calcium, protein, carbohydrate, fiber','A quick snack combining curd and fruit with roasted chana for extra protein and texture.','VEGETARIAN','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Contains dairy; choose a suitable alternative if needed.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='LUTEAL' AND dietary_type='VEGETARIAN' AND food_item_name='Plain curd with banana and roasted chana');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'LUTEAL','Main meal','Masoor dal, egg and whole-wheat roti','Protein, iron, folate, vitamin B12','Dal, egg and roti provide a straightforward mix of pulses, grain and animal-source protein.','NON_VEG','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Cook eggs thoroughly; follow prescribed dietary restrictions.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='LUTEAL' AND dietary_type='NON_VEG' AND food_item_name='Masoor dal, egg and whole-wheat roti');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'GENERAL','Main meal','Dal, rice, seasonal sabzi and lemon','Pulses, protein, fiber, varied micronutrients','An affordable everyday plate built from pulses, a staple grain and locally available vegetables.','VEGAN','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Adjust ingredients and portions to your health needs and clinician advice.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='GENERAL' AND dietary_type='VEGAN' AND food_item_name='Dal, rice, seasonal sabzi and lemon');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'GENERAL','Breakfast','Ragi porridge with milk or fortified soy drink','Calcium, carbohydrate, protein','A warm, low-cost breakfast; the drink adds protein and may contribute calcium depending on the product.','VEGETARIAN','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Check the label on fortified drinks and avoid ingredients that trigger allergies.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='GENERAL' AND dietary_type='VEGETARIAN' AND food_item_name='Ragi porridge with milk or fortified soy drink');

INSERT INTO nutrition_recommendations (cycle_phase, meal_category, food_item_name, key_nutrients, health_benefits, dietary_type, budget_level, evidence_level, safety_warnings, evidence_url)
SELECT 'GENERAL','Main meal','Egg curry, rice and cabbage or beans sabzi','Protein, vitamin B12, fiber','A simple home-cooked meal pairing eggs with a staple and seasonal vegetables.','NON_VEG','BUDGET','General nutrition guidance (ICMR-NIN DGI 2024)','Cook eggs thoroughly and follow any clinician-advised food limits.','https://www.nin.res.in/dietaryguidelines/pdfjs/locale/DGI_2024.pdf' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM nutrition_recommendations WHERE cycle_phase='GENERAL' AND dietary_type='NON_VEG' AND food_item_name='Egg curry, rice and cabbage or beans sabzi');

COMMIT;

-- Read-only verification after approved execution.
SELECT cycle_phase, dietary_type, COUNT(*) AS recommendation_count FROM nutrition_recommendations GROUP BY cycle_phase, dietary_type ORDER BY cycle_phase, dietary_type;
