package com.vitallink.api.nutrition;

import com.vitallink.api.health.PhoneCaller;
import com.vitallink.api.nutrition.NutritionDtos.FoodIn;
import com.vitallink.api.nutrition.NutritionDtos.FoodOut;
import com.vitallink.api.nutrition.NutritionDtos.Meal;
import com.vitallink.api.nutrition.NutritionDtos.MealIn;
import com.vitallink.api.nutrition.NutritionDtos.NutritionDay;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The Android app's food log, with the phone's token ({@code Authorization: Phone <token>}): scan a barcode, search
 * foods (USDA for calories), add a food, log and undo a meal, and today's totals. The same service as the website's
 * Nutrition screens; the token still can't read anything else, and an iPhone Shortcut key gets 403.
 */
@RestController
@RequestMapping("/v1/phone")
@Tag(name = "nutrition")
public class PhoneFoodController {

    private final NutritionService service;

    public PhoneFoodController(NutritionService service) {
        this.service = service;
    }

    @GetMapping("/foods/search")
    @Operation(summary = "Foods by name (yours, VitalLink's list, USDA FoodData Central), per 100 g.")
    public List<FoodOut> search(PhoneCaller phone, @RequestParam @Size(min = 2, max = 60) String q) {
        return service.searchFoods(phone.foodLog(), q);
    }

    @GetMapping("/foods/barcode/{code}")
    @Operation(summary = "A food by its barcode (Open Food Facts, saved as yours). 404 food_not_found.")
    public FoodOut barcode(PhoneCaller phone, @PathVariable String code) {
        return service.foodByBarcode(phone.foodLog(), code);
    }

    @PostMapping("/foods")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add your own food, per 100 g.")
    public FoodOut createFood(PhoneCaller phone, @Valid @RequestBody FoodIn body) {
        return service.createFood(phone.foodLog(), body);
    }

    @PostMapping("/meals")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Log a meal (same body as /me/meals); calories are worked out from the food and grams.")
    public Meal logMeal(PhoneCaller phone, @Valid @RequestBody MealIn body) {
        return service.logMeal(phone.foodLog(), body);
    }

    @DeleteMapping("/meals/{id}")
    @Operation(summary = "Undo a logged meal.")
    public ResponseEntity<Void> deleteMeal(PhoneCaller phone, @PathVariable UUID id) {
        service.deleteMeal(phone.foodLog(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/nutrition/today")
    @Operation(summary = "Today's calories, macros, targets and meals (the account's time zone).")
    public NutritionDay today(PhoneCaller phone) {
        var me = phone.foodLog();
        return service.day(me.id(), me.user().timezone(), null);
    }
}
