package com.vitallink.helper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * A food from VitalLink (numbers per 100 g, as the server keeps them), today's totals, and the small rules the Food
 * screen needs: calories for an amount, which meal the time of day is, and turning a UPC-E barcode into UPC-A.
 */
public final class Food {

    public final String id;
    public final String name;
    public final String brand;
    public final double servingG;
    public final double kcal;
    public final double proteinG;
    public final double carbsG;
    public final double fatG;
    /** seeded, user or usda. */
    public final String source;

    public Food(String id, String name, String brand, double servingG, double kcal, double proteinG, double carbsG,
            double fatG, String source) {
        this.id = id;
        this.name = name;
        this.brand = brand;
        this.servingG = servingG;
        this.kcal = kcal;
        this.proteinG = proteinG;
        this.carbsG = carbsG;
        this.fatG = fatG;
        this.source = source;
    }

    static Food from(JSONObject o) throws JSONException {
        String brand = o.isNull("brand") ? null : o.optString("brand", null);
        return new Food(
                o.getString("id"),
                o.getString("name"),
                brand,
                o.optDouble("serving_g", 100),
                o.getDouble("kcal"),
                o.optDouble("protein_g", 0),
                o.optDouble("carbs_g", 0),
                o.optDouble("fat_g", 0),
                o.optString("source", "user"));
    }

    /** "Greek Yogurt Plain (Fage)". */
    public String title() {
        return brand == null || brand.isEmpty() ? name : name + " (" + brand + ")";
    }

    /** "59 kcal per 100 g · USDA". */
    public String per100() {
        String s = Math.round(kcal) + " kcal per 100 g";
        return "usda".equals(source) ? s + " · USDA" : s;
    }

    /** Calories for an amount, as the server works them out (per 100 g, rounded). */
    public long kcalFor(double grams) {
        return kcalFor(kcal, grams);
    }

    static long kcalFor(double kcalPer100, double grams) {
        return Math.round(kcalPer100 * grams / 100.0);
    }

    /** The meal a time of day belongs to: before 11 breakfast, before 15 lunch, 17 to 21 dinner, else a snack. */
    static String slotFor(int hour) {
        if (hour >= 4 && hour < 11) {
            return "breakfast";
        }
        if (hour >= 11 && hour < 15) {
            return "lunch";
        }
        if (hour >= 17 && hour < 21) {
            return "dinner";
        }
        return "snack";
    }

    /** "1,234". */
    static String grouped(long n) {
        return String.format(Locale.US, "%,d", n);
    }

    /** Grams as typed: "170", "170.5", "170 g"; null when it isn't a usable amount (above 0, at most 5,000). */
    static Double grams(String typed) {
        String s = typed.trim().toLowerCase(Locale.US).replace(",", ".");
        if (s.endsWith("g")) {
            s = s.substring(0, s.length() - 1).trim();
        }
        try {
            double g = Double.parseDouble(s);
            return g > 0 && g <= 5000 ? g : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * A UPC-E barcode (8 digits) as the UPC-A code shops and Open Food Facts list the product under (12 digits).
     * Anything else is returned unchanged.
     */
    static String upcEToUpcA(String upcE) {
        if (upcE == null || !upcE.matches("[01]\\d{7}")) {
            return upcE;
        }
        char ns = upcE.charAt(0);
        String d = upcE.substring(1, 7);
        char check = upcE.charAt(7);
        char last = d.charAt(5);
        String body;
        switch (last) {
            case '0', '1', '2' -> body = d.substring(0, 2) + last + "0000" + d.substring(2, 5);
            case '3' -> body = d.substring(0, 3) + "00000" + d.substring(3, 5);
            case '4' -> body = d.substring(0, 4) + "00000" + d.charAt(4);
            default -> body = d.substring(0, 5) + "0000" + last;
        }
        return ns + body + check;
    }

    /** A logged meal: its id (for Undo) and calories. */
    public static final class Logged {
        public final String id;
        public final int kcal;

        Logged(String id, int kcal) {
            this.id = id;
            this.kcal = kcal;
        }
    }

    /** Today's totals and meals. */
    public static final class Today {
        public final int kcal;
        public final int kcalGoal;
        public final int proteinG;
        public final int carbsG;
        public final int fatG;
        public final List<String> meals;

        Today(int kcal, int kcalGoal, int proteinG, int carbsG, int fatG, List<String> meals) {
            this.kcal = kcal;
            this.kcalGoal = kcalGoal;
            this.proteinG = proteinG;
            this.carbsG = carbsG;
            this.fatG = fatG;
            this.meals = meals;
        }

        static Today from(JSONObject o) throws JSONException {
            List<String> meals = new ArrayList<>();
            JSONArray arr = o.optJSONArray("meals");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject m = arr.getJSONObject(i);
                    meals.add(m.getString("name") + ": " + grouped(m.getInt("kcal")) + " kcal");
                }
            }
            return new Today(
                    o.getInt("kcal"),
                    o.optInt("kcal_goal", 0),
                    o.optInt("protein_g", 0),
                    o.optInt("carbs_g", 0),
                    o.optInt("fat_g", 0),
                    meals);
        }

        /** "1,240 of 2,000 kcal" (or just the total without a goal). */
        public String summary() {
            String s = grouped(kcal) + (kcalGoal > 0 ? " of " + grouped(kcalGoal) : "") + " kcal";
            return s + "\nProtein " + proteinG + " g · Carbs " + carbsG + " g · Fat " + fatG + " g";
        }
    }
}
