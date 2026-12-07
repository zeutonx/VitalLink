package com.vitallink.helper;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.activity.ComponentActivity;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;
import java.io.IOException;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The food log. Scan a barcode: the product is looked up (Open Food Facts, through VitalLink) and one serving is
 * logged straight away, with Undo and Change amount. Search: foods by name (VitalLink's list, your own and USDA
 * FoodData Central), then grams; the calories are worked out from the food. Add your own food when nothing matches.
 * Everything lands in the same Nutrition log the website shows. Google's code scanner does the camera work, so the
 * app needs no camera permission.
 */
public final class FoodActivity extends ComponentActivity {

    private static final String[] SLOTS = {"breakfast", "lunch", "dinner", "snack"};
    private static final String[] SLOT_LABELS = {"Breakfast", "Lunch", "Dinner", "Snack"};

    private final ExecutorService background = Executors.newSingleThreadExecutor();
    private Store store;
    private Api api;
    private LinearLayout root;
    private TextView today;
    private TextView meals;
    private LinearLayout panel;
    private TextView message;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        if (!store.isLinked()) {
            finish();
            return;
        }
        api = new Api(store.server());
        int pad = dp(20);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        build();
        refreshToday();
    }

    @Override
    protected void onDestroy() {
        background.shutdown();
        super.onDestroy();
    }

    // Layout helpers (the app builds its views in code, like MainActivity).

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private TextView text(LinearLayout into, String s, float size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        if (bold) {
            t.setTypeface(t.getTypeface(), Typeface.BOLD);
        }
        t.setPadding(0, dp(6), 0, dp(6));
        into.addView(t);
        return t;
    }

    private Button button(LinearLayout into, String label, Runnable onClick) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> onClick.run());
        into.addView(b);
        return b;
    }

    private EditText field(LinearLayout into, String hint, String value, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setInputType(type);
        e.setSingleLine();
        into.addView(e);
        return e;
    }

    private EditText number(LinearLayout into, String hint, String value) {
        return field(into, hint, value, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
    }

    private Spinner slotPicker(LinearLayout into) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, SLOT_LABELS);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        String now = Food.slotFor(LocalTime.now().getHour());
        for (int i = 0; i < SLOTS.length; i++) {
            if (SLOTS[i].equals(now)) {
                s.setSelection(i);
            }
        }
        into.addView(s);
        return s;
    }

    private static String error(IOException e) {
        return e.getMessage() != null ? e.getMessage() : "Couldn't reach VitalLink.";
    }

    /** Runs a call off the main thread; the answer (or the error's message) comes back on it. */
    private <T> void run(Call<T> call, Done<T> done) {
        background.execute(() -> {
            try {
                T value = call.run();
                runOnUiThread(() -> done.ok(value));
            } catch (IOException e) {
                runOnUiThread(() -> {
                    if (e instanceof Api.Problem p && p.status == 401) {
                        // The phone was removed on the website.
                        store.unlink();
                        finish();
                        return;
                    }
                    say(error(e));
                    if (done instanceof Failable<T> f) {
                        f.failed(e);
                    }
                });
            }
        });
    }

    interface Call<T> {
        T run() throws IOException;
    }

    interface Done<T> {
        void ok(T value);
    }

    /** A Done that also wants to know about a failure (to show the Add a food form, say). */
    interface Failable<T> extends Done<T> {
        void failed(IOException e);
    }

    private void say(String s) {
        message.setText(s);
        message.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    // The screen.

    private void build() {
        text(root, "Food", 24f, true);
        text(root, "Logs to " + store.email() + ". The website's Nutrition page shows the same log.", 14f, false);

        text(root, "Today", 18f, true);
        today = text(root, "Loading…", 16f, false);
        meals = text(root, "", 14f, false);

        button(root, "Scan a barcode", this::scan);

        text(root, "Search for a food", 18f, true);
        EditText q = field(root, "e.g. banana, oatmeal, chicken breast", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        q.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        q.setOnEditorActionListener((v, action, ev) -> {
            search(q.getText().toString());
            return true;
        });
        button(root, "Search", () -> search(q.getText().toString()));
        button(root, "Add your own food", () -> showAddFood(""));

        message = text(root, "", 15f, false);
        message.setVisibility(View.GONE);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        root.addView(panel);
    }

    private void refreshToday() {
        run(() -> api.today(store.token()), t -> {
            today.setText(t.summary());
            meals.setText(t.meals.isEmpty() ? "Nothing logged yet today." : String.join("\n", t.meals));
        });
    }

    // Scan: look the product up and log one serving straight away.

    private void scan() {
        GmsBarcodeScannerOptions options = new GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                        Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
                .build();
        GmsBarcodeScanner scanner = GmsBarcodeScanning.getClient(this, options);
        scanner.startScan()
                .addOnSuccessListener(barcode -> {
                    String code = barcode.getRawValue();
                    if (barcode.getFormat() == Barcode.FORMAT_UPC_E) {
                        code = Food.upcEToUpcA(code);
                    }
                    lookUp(code);
                })
                .addOnFailureListener(e -> say("The scanner couldn't start: " + e.getMessage()));
    }

    private void lookUp(String code) {
        if (code == null || !code.matches("\\d{8,14}")) {
            say("That barcode couldn't be read. Try again, or search for the food.");
            return;
        }
        panel.removeAllViews();
        say("Looking up " + code + "…");
        run(() -> api.barcode(store.token(), code), new Failable<Food>() {
            @Override
            public void ok(Food food) {
                String slot = Food.slotFor(LocalTime.now().getHour());
                log(food, food.servingG, slot);
            }

            @Override
            public void failed(IOException e) {
                if (e instanceof Api.Problem p && "food_not_found".equals(p.code)) {
                    say("Barcode " + code + " isn't in Open Food Facts. Add it below with the numbers on the label.");
                    showAddFood("");
                }
            }
        });
    }

    // Log, then offer Undo and Change amount.

    private void log(Food food, double grams, String slot) {
        say("Logging " + food.title() + "…");
        run(() -> api.logFood(store.token(), food, grams, slot), logged -> {
            panel.removeAllViews();
            say("Logged " + food.title() + ", " + Math.round(grams) + " g: " + Food.grouped(logged.kcal) + " kcal.");
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            panel.addView(row);
            button(row, "Undo", () -> run(() -> {
                api.deleteMeal(store.token(), logged.id);
                return true;
            }, ok -> {
                panel.removeAllViews();
                say("Removed " + food.title() + ".");
                refreshToday();
            }));
            button(row, "Change amount", () -> run(() -> {
                api.deleteMeal(store.token(), logged.id);
                return true;
            }, ok -> {
                refreshToday();
                showAmount(food);
            }));
            refreshToday();
        });
    }

    // Search: pick a food, then the amount.

    private void search(String q) {
        String s = q.trim();
        panel.removeAllViews();
        if (s.length() < 2) {
            say("Type at least 2 letters.");
            return;
        }
        say("Searching…");
        run(() -> api.searchFoods(store.token(), s), foods -> showResults(s, foods));
    }

    private void showResults(String q, List<Food> foods) {
        panel.removeAllViews();
        if (foods.isEmpty()) {
            say("No foods match \"" + q + "\". Add it yourself.");
            showAddFood(q);
            return;
        }
        say(foods.size() == 1 ? "1 food" : foods.size() + " foods");
        for (Food f : foods) {
            Button b = button(panel, f.title() + "\n" + f.per100(), () -> showAmount(f));
            b.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
        }
    }

    private void showAmount(Food food) {
        panel.removeAllViews();
        say("");
        text(panel, food.title(), 18f, true);
        text(panel, food.per100(), 14f, false);
        EditText grams = number(panel, "Amount in grams", String.valueOf(Math.round(food.servingG)));
        TextView kcal = text(panel, "", 16f, true);
        Runnable update = () -> {
            Double g = Food.grams(grams.getText().toString());
            kcal.setText(g == null ? "Enter an amount up to 5,000 g." : "= " + Food.grouped(food.kcalFor(g)) + " kcal");
        };
        grams.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void afterTextChanged(Editable s) {
                update.run();
            }
        });
        update.run();
        Spinner slot = slotPicker(panel);
        button(panel, "Log it", () -> {
            Double g = Food.grams(grams.getText().toString());
            if (g == null) {
                say("Enter an amount up to 5,000 g.");
                return;
            }
            log(food, g, SLOTS[slot.getSelectedItemPosition()]);
        });
    }

    // Add your own food (per 100 g, from the label), then log it.

    private void showAddFood(String name) {
        panel.removeAllViews();
        text(panel, "Add a food", 18f, true);
        text(panel, "Use the label's numbers per 100 g.", 14f, false);
        EditText n = field(panel, "Name", name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText kcal = number(panel, "Calories (kcal) per 100 g", "");
        EditText protein = number(panel, "Protein (g) per 100 g", "");
        EditText carbs = number(panel, "Carbs (g) per 100 g", "");
        EditText fat = number(panel, "Fat (g) per 100 g", "");
        EditText serving = number(panel, "One serving, in grams", "100");
        button(panel, "Save and choose amount", () -> {
            String nm = n.getText().toString().trim();
            Double k = value(kcal, 900);
            Double p = value(protein, 100);
            Double c = value(carbs, 100);
            Double f = value(fat, 100);
            Double s = Food.grams(serving.getText().toString());
            if (nm.isEmpty() || nm.length() > 80) {
                say("Give the food a name (up to 80 letters).");
            } else if (k == null) {
                say("Calories per 100 g are 0 to 900.");
            } else if (p == null || c == null || f == null) {
                say("Protein, carbs and fat per 100 g are 0 to 100 g each (0 if the label leaves one out).");
            } else if (s == null) {
                say("A serving is more than 0 and up to 5,000 g.");
            } else {
                say("Saving…");
                run(() -> api.createFood(store.token(), nm, s, k, p, c, f), food -> {
                    say("Saved " + food.title() + ".");
                    showAmount(food);
                });
            }
        });
    }

    /** A number from 0 to max; an empty field counts as 0. */
    private static Double value(EditText e, double max) {
        String s = e.getText().toString().trim().replace(",", ".");
        if (s.isEmpty()) {
            return 0.0;
        }
        try {
            double v = Double.parseDouble(s);
            return v >= 0 && v <= max ? v : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
