// Every screen's view-model builds from the sample data, and mock mode never pretends to save.
import { describe, expect, it } from "vitest";
import * as api from "../src";
import { VitalLinkClient } from "../src";

const client = new VitalLinkClient();
// loadX(api) loaders; the ones that need an id are covered below.
const loaders = Object.entries(api).filter(
  ([name, fn]) => name.startsWith("load") && typeof fn === "function" && (fn as (...a: unknown[]) => unknown).length === 1,
) as [string, (c: VitalLinkClient) => Promise<unknown>][];

describe("view-models from the Figma sample data", () => {
  it("finds the screen loaders", () => {
    expect(loaders.length).toBeGreaterThan(15);
  });

  it.each(loaders)("%s builds", async (_, load) => {
    const vm = await load(client);
    expect(vm).toBeTruthy();
    // No formatting gaps leak to the screen.
    expect(JSON.stringify(vm)).not.toMatch(/undefined|NaN|\[object Object\]/);
  });

  it("builds the lab results and a document", async () => {
    const labs = await api.loadLabResults(client);
    expect(labs.rows.length).toBeGreaterThan(0);
    const overview = await client.recordsOverview();
    const withPanel = overview.recent.find((r) => r.panel_id);
    expect(withPanel).toBeTruthy();
    const doc = await api.loadDocument(client, withPanel!.id);
    expect(doc.title).toBeTruthy();
  });
});

describe("tab view-models", () => {
  it("keeps half kilos in the heaviest lift", async () => {
    const c = new VitalLinkClient();
    c.personalRecords = async () => [
      { exercise: "Back Squat", achieved_at: "2026-09-10T07:00:00-05:00", weight_kg: 92.5, reps: 5, time_s: null },
      { exercise: "5 km run", achieved_at: "2026-09-06T07:00:00-05:00", weight_kg: null, reps: null, time_s: 1662 },
    ];
    const vm = await api.loadPersonalRecords(c);
    expect(vm.stats.find((s) => s.key === "heaviest")?.value).toBe("92.5");
    expect(vm.rows.map((r) => r.value)).toEqual(["92.5 kg × 5", "27:42"]);
  });

  it("filters exercises by name and muscle", async () => {
    const vm = await api.loadExerciseLibrary(client);
    expect(api.filterExercises(vm, "row", "all").map((e) => e.name)).toEqual(["Barbell Row"]);
    expect(api.filterExercises(vm, "", "legs").every((e) => e.muscle === "Legs")).toBe(true);
  });

  it("builds a week of nutrition with today's real sample day", async () => {
    const vm = await api.loadNutritionWeek(client);
    expect(vm.bars).toHaveLength(7);
    expect(vm.days[0].kcal).toBe("1,842 kcal"); // newest first: today is the sample day
    expect(vm.bars.some((b) => b.onTarget)).toBe(true);
  });

  it("filters workout history by type", async () => {
    const runs = await api.loadWorkoutHistory(client, 90, "run");
    expect(runs.groups.flatMap((g) => g.rows).every((r) => r.icon === "run")).toBe(true);
    const none = await api.loadWorkoutHistory(client, 30, "strength");
    expect(none.empty === null || none.empty.includes("strength")).toBe(true);
  });
});

describe("found running the submission end to end", () => {
  it("shows dashboard weight in pounds with imperial units, as My Health does", async () => {
    const c = new VitalLinkClient();
    const me = await c.me();
    c.me = async () => ({ ...me, units: "imperial" });
    const weight = (await api.loadDashboard(c)).metrics.find((m) => m.key === "weight")!;
    const kg = (await client.dashboard()).metrics.find((m) => m.metric === "weight")!.latest!;
    expect(weight.unit).toBe("lb");
    expect(weight.value).toBe(String(Math.round(kg * 22.0462) / 10));
  });

  it("names only the person's own sources on My Health", async () => {
    const c = new VitalLinkClient();
    const o = (await c.healthOverview())!;
    expect((await api.loadHealthOverview(c)).subtitle).toMatch(/syncing from Apple Watch, iPhone and 3 home monitors$/);
    c.healthOverview = async () => ({ ...o, sources: [] });
    expect((await api.loadHealthOverview(c)).subtitle).toMatch(/no devices connected yet$/);
  });

  it("opens the Document Viewer only for lab panels and offers Download for uploaded files", async () => {
    const c = new VitalLinkClient();
    const o = await c.recordsOverview();
    const base = o!.recent[0];
    c.recordsOverview = async () => ({
      ...o!,
      recent: [
        { ...base, id: "lab", panel_id: "p1", file: null },
        { ...base, id: "upload", panel_id: null, file: { status: "attached" } as never },
        { ...base, id: "typed", panel_id: null, file: null },
      ],
    });
    const rows = (await api.loadRecords(c)).rows.map((r) => [r.id, r.href, r.canDownload]);
    expect(rows).toEqual([
      ["lab", "/records/lab", false],
      ["upload", null, true],
      ["typed", null, false],
    ]);
  });
});

describe("calorie tracker", () => {
  // The demo account at 9:30 AM: breakfast logged, a plan to lose 0.25 kg a week.
  const day = (o: object = {}) => ({
    date: "2026-12-01T00:00:00-06:00",
    kcal: 624,
    base_burn_kcal: 1682,
    active_burn_kcal: 133,
    weekly_target_kg: -0.25,
    meals: [{ eaten_at: "2026-12-01T07:40:00-06:00" }],
    ...o,
  });
  const morning = "2026-12-01T09:30:00-06:00";

  it("counts only the resting burn of the part of today that has passed", () => {
    const b = api.energyBalance(day(), morning, "metric");
    expect(b.base).toBe(Math.round(1682 * (9.5 / 24)));
    expect(b.baseLabel).toBe("Base burn so far");
    expect(b.net).toBe(624 - b.base! - 133);
    expect(b.note).toBe(`So far today: a ${Math.abs(b.net)} kcal deficit, on track to lose 0.25 kg a week.`);
  });

  it("keeping weight steady is a plan too, not always off track", () => {
    expect(api.energyBalance(day({ weekly_target_kg: 0, kcal: 760 }), morning, "metric").note).toMatch(/on track to keep your weight steady\.$/);
    expect(api.energyBalance(day({ weekly_target_kg: 0, kcal: 3000 }), morning, "metric").note).toMatch(/surplus, while your plan is to keep your weight steady\.$/);
  });

  it("a deficit far bigger than the plan isn't on track", () => {
    const full = day({ kcal: 900, meals: [{ eaten_at: "2026-12-01T19:00:00-06:00" }] });
    const b = api.energyBalance(full, "2026-12-02T08:00:00-06:00", "metric");
    expect(b.baseLabel).toBe("Base burn");
    expect(b.onTarget).toBe(false);
    expect(b.note).toBe("That day: a 915 kcal deficit, faster than your plan to lose 0.25 kg a week.");
    expect(api.energyBalance(day({ kcal: 3600 }), "2026-12-01T21:00:00-06:00", "imperial").note).toMatch(/the opposite of your plan to lose 0.55 lb a week\.$/);
  });

  it("says how far over the goal, never a negative remaining", async () => {
    expect(api.kcalLeft(1842, 2400)).toBe("558 remaining");
    expect(api.kcalLeft(2700, 2400)).toBe("300 over");
    const c = new VitalLinkClient();
    const n = (await c.nutrition())!;
    c.nutrition = async () => ({ ...n, kcal: 2700 });
    const vm = await api.loadNutrition(c);
    expect(vm.subtitle).toMatch(/2,700 of 2,400 kcal · 300 over$/);
    expect(vm.ring.remaining).toBe("300 kcal over");
  });

  it("averages the week over the days with meals logged", async () => {
    const c = new VitalLinkClient();
    const real = c.nutrition;
    // Only today is logged: the other six days are empty, not 0 kcal days.
    c.nutrition = async (date?: string) => {
      const d = (await real(date))!;
      return date && date !== "2026-09-13" ? { ...d, kcal: 0, protein_g: 0, meals: [] } : d;
    };
    const vm = await api.loadNutritionWeek(c);
    expect(vm.stats[0].value).toBe("1,842");
    expect(vm.stats[0].caption).toBe("a day · 1 of 7 days logged");
    expect(vm.totals).toEqual([
      { label: "Consumed", value: "1,842 kcal" },
      { label: "Goal for 1 logged day", value: "2,400 kcal" },
      { label: "Under goal", value: "558 kcal" },
    ]);
  });
});

describe("top-bar search", () => {
  it("finds pages, labs by the tests in them, and medications", async () => {
    const index = await api.buildSearchIndex(client);
    const titles = (q: string) => api.searchIndex(index, q).flatMap((g) => g.hits.map((h) => `${g.group}: ${h.title}`));
    expect(titles("sleep")).toContain("PAGES: My Health › Sleep");
    expect(titles("hemoglobin").some((t) => t.startsWith("RECORDS & LABS"))).toBe(true);
    expect(titles("atorvastatin")).toContain("MEDICATIONS: Atorvastatin 10 mg");
    expect(titles("blood pressure vitals")).toEqual(["PAGES: My Health › Vitals"]);
    expect(titles("   ")).toEqual([]);
    expect(titles("zzzz")).toEqual([]);
  });

  it("names the signed-in person for the top bar", async () => {
    expect(await api.loadShell(client)).toMatchObject({ name: "Alex Carter", initials: "AC" });
  });
});

describe("lab export", () => {
  it("writes the panel as CSV with quoting", async () => {
    const vm = await api.loadLabResults(client);
    const f = api.labCsv({ ...vm, rows: [{ ...vm.rows[0], name: 'LDL, "bad"' }] }, "Lipid Profile", "2026-10-26");
    expect(f.filename).toBe("lipid-profile-2026-10-26.csv");
    const [head, row] = f.text.trim().split("\r\n");
    expect(head).toBe("Test,Result,Unit,Reference range,Status,Previous");
    expect(row.startsWith('"LDL, ""bad"""')).toBe(true);
  });
});

describe("article reader", () => {
  it("parses the library's Markdown subset into safe blocks", () => {
    const blocks = api.parseArticle("Intro with **60 and 100** bpm.\nsame paragraph\n\n## Why it moves\n\n- **Fitness:** lower\n- Sleep\n\nLast <b>raw</b> line.");
    expect(blocks).toEqual([
      { kind: "paragraph", parts: [{ text: "Intro with ", bold: false }, { text: "60 and 100", bold: true }, { text: " bpm. same paragraph", bold: false }] },
      { kind: "heading", text: "Why it moves" },
      { kind: "list", items: [[{ text: "Fitness:", bold: true }, { text: " lower", bold: false }], [{ text: "Sleep", bold: false }]] },
      { kind: "paragraph", parts: [{ text: "Last <b>raw</b> line.", bold: false }] },
    ]);
  });

  it("reads *italic* runs", () => {
    expect(api.parseArticle("*Not advice.* Ask a clinician.")).toEqual([
      { kind: "paragraph", parts: [{ text: "Not advice.", bold: false, italic: true }, { text: " Ask a clinician.", bold: false }] },
    ]);
  });

  it("loads an article with related ones", async () => {
    const lib = await client.library();
    const vm = await api.loadArticle(client, lib.featured.slug ?? lib.featured.id);
    expect(vm.title).toBe(lib.featured.title);
    expect(vm.related.length).toBeGreaterThan(0);
    expect(vm.related.every((r) => r.slug !== (lib.featured.slug ?? lib.featured.id))).toBe(true);
  });
});

describe("mock mode writes", () => {
  it("change nothing and resolve with null", async () => {
    expect(client.isMock).toBe(true);
    await expect(client.addReading("weight", 70, "2026-10-01T08:00:00-05:00")).resolves.toBeNull();
    await expect(client.logMeal({})).resolves.toBeNull();
    await expect(client.cancelAppointment("x")).resolves.toBeNull();
    await expect(client.exportData()).resolves.toBeNull();
    await expect(client.recordDownloadUrl("x")).resolves.toBeNull();
    await expect(client.searchFoods("chicken")).resolves.toEqual([]);
  });

  it("still serves the lists a form needs", async () => {
    expect((await client.goalMetrics()).map((m) => m.code)).toContain("steps");
    expect((await client.conditions()).length).toBeGreaterThan(0);
  });
});

describe("Privacy › Access details and Devices › Permissions", () => {
  it("explains one access-history row and links the share it went through", async () => {
    const v = await api.loadPrivacy(client);
    const d = v.log[0].details;
    expect(d.subtitle).toBe("Dr. Laura Bennett looked at your record on 13 Sep at 9:12 AM.");
    expect(d.rows.map((r) => r.label)).toEqual(["Who", "Signed in as", "Opened", "Reason", "When", "Result"]);
    expect(d.rows.find((r) => r.label === "When")!.value).toBe("Sunday 13 Sep 2026 · 9:12 AM");
    expect(d.share).toMatchObject({ id: "s1", who: "Dr. Laura Bennett", active: true });
    const blocked = v.log[4].details;
    expect(blocked.subtitle).toMatch(/tried to look at/);
    expect(blocked.rows.find((r) => r.label === "Result")!.value).toBe("Blocked: failed authentication");
    expect(blocked.share).toBeNull();
  });

  it("lists each kind of data a device sends", async () => {
    const v = await api.loadDevices(client);
    expect(v.devices[0].dataTypes.length).toBeGreaterThan(0);
    expect(v.devices[0].data).toBe(v.devices[0].dataTypes.join(" · "));
  });
});

