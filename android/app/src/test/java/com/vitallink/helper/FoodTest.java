package com.vitallink.helper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.json.JSONObject;
import org.junit.Test;

public class FoodTest {

    @Test
    public void caloriesAreWorkedOutPer100Grams() {
        assertEquals(100, Food.kcalFor(59, 170));
        assertEquals(0, Food.kcalFor(0, 250));
        assertEquals(445, Food.kcalFor(89, 500));
    }

    @Test
    public void theTimeOfDayPicksTheMeal() {
        assertEquals("breakfast", Food.slotFor(7));
        assertEquals("lunch", Food.slotFor(12));
        assertEquals("snack", Food.slotFor(16));
        assertEquals("dinner", Food.slotFor(19));
        assertEquals("snack", Food.slotFor(23));
        assertEquals("snack", Food.slotFor(2));
    }

    @Test
    public void gramsAreReadAsTyped() {
        assertEquals(170.0, Food.grams("170"), 0);
        assertEquals(170.5, Food.grams("170,5 g"), 0);
        assertNull(Food.grams("0"));
        assertNull(Food.grams("6000"));
        assertNull(Food.grams("a lot"));
    }

    @Test
    public void upcEBecomesUpcA() {
        assertEquals("042100005264", Food.upcEToUpcA("04252614"));
        assertEquals("012345000058", Food.upcEToUpcA("01234558"));
        assertEquals("012300000451", Food.upcEToUpcA("01234531"));
        assertEquals("012340000057", Food.upcEToUpcA("01234547"));
        // EAN-13 and other lengths are left alone.
        assertEquals("5201054017593", Food.upcEToUpcA("5201054017593"));
    }

    @Test
    public void aServerFoodIsRead() throws Exception {
        Food f = Food.from(new JSONObject("""
                {"id": "f1", "name": "Banana, raw", "brand": null, "serving_g": 118, "kcal": 89,
                 "protein_g": 1.1, "carbs_g": 22.8, "fat_g": 0.3, "fibre_g": 2.6, "source": "usda"}
                """));
        assertEquals("Banana, raw", f.title());
        assertEquals("89 kcal per 100 g · USDA", f.per100());
        assertEquals(105, f.kcalFor(118));
    }

    @Test
    public void todaysTotalsAreRead() throws Exception {
        Food.Today t = Food.Today.from(new JSONObject("""
                {"kcal": 1240, "kcal_goal": 2000, "protein_g": 60, "carbs_g": 150, "fat_g": 40,
                 "meals": [{"name": "Greek Yogurt Plain", "kcal": 100}]}
                """));
        assertEquals("1,240 of 2,000 kcal\nProtein 60 g · Carbs 150 g · Fat 40 g", t.summary());
        assertEquals("Greek Yogurt Plain: 100 kcal", t.meals.get(0));
    }
}
