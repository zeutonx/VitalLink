package com.vitallink.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.vitallink.api.nutrition.OpenFoodFacts;
import com.vitallink.api.support.ApiTest;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** The Android app's food log with the phone token: scan, search, add a food, log, undo, today's totals. */
class PhoneFoodTest extends ApiTest {

    @MockitoBean
    OpenFoodFacts openFoodFacts;

    @Override
    protected String user() {
        return afternoonUser();
    }

    Res phone(String token, String method, String path, Object body) {
        var req = switch (method) {
            case "GET" -> MockMvcRequestBuilders.get(path);
            case "DELETE" -> MockMvcRequestBuilders.delete(path);
            default -> MockMvcRequestBuilders.post(path);
        };
        req.header(HttpHeaders.AUTHORIZATION, "Phone " + token);
        return call(req, null, body);
    }

    String link(String t) {
        String c = post(t, "/v1/me/phones/code", Map.of()).at("/code").asString();
        Res linked = call(MockMvcRequestBuilders.post("/v1/phone/link"), null, Map.of("code", c));
        assertThat(linked.status()).as(linked.text()).isEqualTo(200);
        return linked.at("/token").asString();
    }

    static Map<String, Object> meal(String foodId, double grams) {
        return Map.of(
                "slot", "snack",
                "eaten_at", OffsetDateTime.now().toString(),
                "items", List.of(Map.of("food_id", foodId, "quantity_g", grams)));
    }

    @Test
    void aScannedFoodIsLoggedAndCountsTowardsToday() {
        String t = user();
        String token = link(t);
        when(openFoodFacts.lookup("5201054017593"))
                .thenReturn(Optional.of(
                        new OpenFoodFacts.Product("Greek Yogurt Plain", "Fage", 170.0, 59, 10, 3.6, 0.4, 0.0)));

        Res food = phone(token, "GET", "/v1/phone/foods/barcode/5201054017593", null);
        assertThat(food.status()).as(food.text()).isEqualTo(200);
        assertThat(food.at("/serving_g").asDouble()).isEqualTo(170);

        int before = phone(token, "GET", "/v1/phone/nutrition/today", null)
                .at("/kcal")
                .asInt();
        Res logged = phone(token, "POST", "/v1/phone/meals", meal(food.at("/id").asString(), 170));
        assertThat(logged.status()).as(logged.text()).isEqualTo(201);
        assertThat(logged.at("/kcal").asInt()).isEqualTo(100); // 59 kcal per 100 g x 170 g

        Res today = phone(token, "GET", "/v1/phone/nutrition/today", null);
        assertThat(today.at("/kcal").asInt()).isEqualTo(before + 100);
        // The website sees the same meal.
        assertThat(get(t, "/v1/me/nutrition/day").at("/kcal").asInt()).isEqualTo(before + 100);

        // Undo.
        String id = logged.at("/id").asString();
        assertThat(phone(token, "DELETE", "/v1/phone/meals/" + id, null).status())
                .isEqualTo(204);
        assertThat(phone(token, "GET", "/v1/phone/nutrition/today", null)
                        .at("/kcal")
                        .asInt())
                .isEqualTo(before);
    }

    @Test
    void anOwnFoodCanBeAddedSearchedAndLogged() {
        String t = user();
        String token = link(t);
        Res made = phone(
                token,
                "POST",
                "/v1/phone/foods",
                Map.of("name", "Mum's lentil soup", "kcal", 80, "protein_g", 5, "carbs_g", 11, "fat_g", 2));
        assertThat(made.status()).as(made.text()).isEqualTo(201);

        Res found = phone(token, "GET", "/v1/phone/foods/search?q=lentil", null);
        assertThat(found.text()).contains(made.at("/id").asString());

        Res logged = phone(token, "POST", "/v1/phone/meals", meal(made.at("/id").asString(), 250));
        assertThat(logged.at("/kcal").asInt()).isEqualTo(200);
    }

    @Test
    void thePhoneTokenStillCantReadTheAccount() {
        String t = user();
        String token = link(t);
        Res read = call(
                MockMvcRequestBuilders.get("/v1/me/nutrition/day").header(HttpHeaders.AUTHORIZATION, "Phone " + token),
                null,
                null);
        assertThat(read.status()).isEqualTo(401);
        assertThat(phone("not-a-token", "GET", "/v1/phone/nutrition/today", null)
                        .status())
                .isEqualTo(401);
    }

    @Test
    void theIphoneShortcutKeyCanOnlySendReadings() {
        String t = user();
        String key = post(t, "/v1/me/phones/shortcut", Map.of()).at("/token").asString();
        assertThat(phone(key, "GET", "/v1/phone/nutrition/today", null).status())
                .isEqualTo(403);
        assertThat(phone(key, "GET", "/v1/phone/foods/search?q=banana", null).status())
                .isEqualTo(403);
        assertThat(phone(key, "GET", "/v1/phone/status", null).status()).isEqualTo(200);
    }
}
