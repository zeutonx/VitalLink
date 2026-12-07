package com.vitallink.helper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The VitalLink calls the app makes: link, status and upload, and the Food screen's food log. Plain HttpURLConnection and org.json (both part of Android), so the app
 * has no networking library. The token from {@link #link} can upload readings, say whose account it is, and keep
 * the account's food log (search, barcode, add a food, log, undo, today's totals); it can't read anything else.
 * Blocking: call it off the main thread.
 */
public final class Api {

    public static final int MAX_BATCH = 5000;

    /** An error answer from the server, with its status and code. */
    public static final class Problem extends IOException {
        public final int status;
        public final String code;

        Problem(int status, String code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }
    }

    public static final class Linked {
        public final String token;
        public final String email;

        Linked(String token, String email) {
            this.token = token;
            this.email = email;
        }
    }

    public static final class Uploaded {
        public final int inserted;
        public final int updated;
        public final int unchanged;

        Uploaded(int inserted, int updated, int unchanged) {
            this.inserted = inserted;
            this.updated = updated;
            this.unchanged = unchanged;
        }
    }

    private final String server;

    public Api(String server) {
        this.server = server.endsWith("/") ? server.substring(0, server.length() - 1) : server;
    }

    public Linked link(String code, String deviceName) throws IOException {
        try {
            JSONObject body = new JSONObject().put("code", code).put("device_name", deviceName);
            JSONObject r = call("POST", "/v1/phone/link", null, body);
            return new Linked(r.getString("token"), r.getString("email"));
        } catch (JSONException e) {
            throw new IOException("The server's answer couldn't be read.", e);
        }
    }

    public String status(String token) throws IOException {
        try {
            return call("GET", "/v1/phone/status", token, null).getString("email");
        } catch (JSONException e) {
            throw new IOException("The server's answer couldn't be read.", e);
        }
    }

    /** One batch (at most 5,000 buckets). The idempotency key makes a retried upload count once. */
    public Uploaded upload(String token, String deviceId, String deviceName, List<String> metrics, List<Buckets.Bucket> buckets)
            throws IOException {
        try {
            JSONObject body = ingestBody(UUID.randomUUID(), deviceId, deviceName, metrics, buckets);
            JSONObject r = call("POST", "/v1/phone/ingest", token, body);
            return new Uploaded(r.getInt("inserted"), r.getInt("updated"), r.getInt("unchanged"));
        } catch (JSONException e) {
            throw new IOException("The server's answer couldn't be read.", e);
        }
    }

    static JSONObject ingestBody(UUID key, String deviceId, String deviceName, List<String> metrics, List<Buckets.Bucket> buckets)
            throws JSONException {
        JSONArray arr = new JSONArray();
        for (Buckets.Bucket b : buckets) {
            arr.put(new JSONObject()
                    .put("metric", b.metric)
                    .put("start", b.start.toString())
                    .put("value", b.value)
                    .put("samples", b.samples));
        }
        JSONArray codes = new JSONArray();
        for (String m : metrics) {
            codes.put(m);
        }
        JSONObject device = new JSONObject()
                .put("external_id", deviceId)
                .put("name", deviceName)
                .put("kind", "phone")
                .put("metrics", codes);
        return new JSONObject()
                .put("idempotency_key", key.toString())
                .put("platform", "health_connect")
                .put("devices", new JSONArray().put(device))
                .put("buckets", arr);
    }

    // Food log (Food screen). The same token; these routes only touch the account's foods and meals.

    public Food barcode(String token, String code) throws IOException {
        return food(call("GET", "/v1/phone/foods/barcode/" + code, token, null));
    }

    public List<Food> searchFoods(String token, String q) throws IOException {
        String path = "/v1/phone/foods/search?q=" + java.net.URLEncoder.encode(q, "UTF-8");
        try {
            JSONArray arr = new JSONArray(text("GET", path, token, null));
            List<Food> out = new java.util.ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                out.add(Food.from(arr.getJSONObject(i)));
            }
            return out;
        } catch (JSONException e) {
            throw new IOException("The server's answer couldn't be read.", e);
        }
    }

    /** A food of the person's own; the numbers are per 100 g. */
    public Food createFood(String token, String name, double servingG, double kcal, double protein, double carbs,
            double fat) throws IOException {
        try {
            JSONObject body = new JSONObject()
                    .put("name", name)
                    .put("serving_g", servingG)
                    .put("kcal", kcal)
                    .put("protein_g", protein)
                    .put("carbs_g", carbs)
                    .put("fat_g", fat);
            return food(call("POST", "/v1/phone/foods", token, body));
        } catch (JSONException e) {
            throw new IOException("The food couldn't be sent.", e);
        }
    }

    /** Logs grams of a food; the server works out the calories. Returns the meal (id, kcal). */
    public Food.Logged logFood(String token, Food food, double grams, String slot) throws IOException {
        try {
            JSONObject item = new JSONObject().put("food_id", food.id).put("quantity_g", grams);
            String name = food.name.length() > 60 ? food.name.substring(0, 60).trim() : food.name;
            JSONObject body = new JSONObject()
                    .put("slot", slot)
                    .put("name", name)
                    .put("eaten_at", java.time.OffsetDateTime.now().withNano(0).toString())
                    .put("items", new JSONArray().put(item));
            JSONObject r = call("POST", "/v1/phone/meals", token, body);
            return new Food.Logged(r.getString("id"), r.getInt("kcal"));
        } catch (JSONException e) {
            throw new IOException("The server's answer couldn't be read.", e);
        }
    }

    public void deleteMeal(String token, String mealId) throws IOException {
        text("DELETE", "/v1/phone/meals/" + mealId, token, null);
    }

    public Food.Today today(String token) throws IOException {
        try {
            return Food.Today.from(call("GET", "/v1/phone/nutrition/today", token, null));
        } catch (JSONException e) {
            throw new IOException("The server's answer couldn't be read.", e);
        }
    }

    private static Food food(JSONObject r) throws IOException {
        try {
            return Food.from(r);
        } catch (JSONException e) {
            throw new IOException("The server's answer couldn't be read.", e);
        }
    }

    private JSONObject call(String method, String path, String token, JSONObject body) throws IOException {
        String text = text(method, path, token, body);
        try {
            return new JSONObject(text);
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private String text(String method, String path, String token, JSONObject body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(server + path).openConnection();
        try {
            c.setRequestMethod(method);
            // Render's free server can take about a minute to wake up.
            c.setConnectTimeout(30_000);
            c.setReadTimeout(90_000);
            c.setRequestProperty("Accept", "application/json");
            if (token != null) {
                c.setRequestProperty("Authorization", "Phone " + token);
            }
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                try (OutputStream out = c.getOutputStream()) {
                    out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            int status = c.getResponseCode();
            String text = read(status < 400 ? c.getInputStream() : c.getErrorStream());
            if (status >= 400) {
                JSONObject json;
                try {
                    json = new JSONObject(text);
                } catch (JSONException e) {
                    json = new JSONObject();
                }
                JSONObject e = json.optJSONObject("error");
                String code = e == null ? "error" : e.optString("code", "error");
                String message = e == null ? "" : e.optString("message", "");
                throw new Problem(status, code, message.isEmpty() ? "The server answered " + status + "." : message);
            }
            return text;
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        try (InputStream s = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = s.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
