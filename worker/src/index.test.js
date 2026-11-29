import test from "node:test";
import assert from "node:assert/strict";
import { fantasyPosition, numericStat, calculateSeasonFantasyPoints } from "./index.js";

test("fantasyPosition maps provider position names", () => {
  assert.equal(fantasyPosition({ name: "Goalkeeper" }), "GK");
  assert.equal(fantasyPosition({ name: "Defender" }), "DEF");
  assert.equal(fantasyPosition("Midfielder"), "MID");
  assert.equal(fantasyPosition("Attacker"), "FWD");
  assert.equal(fantasyPosition("Coach"), "");
});

test("numericStat reads numeric and nested provider values", () => {
  const details = [
    { type: { name: "Goals" }, value: 4 },
    { type: { name: "Assists" }, value: { total: 3 } },
    { type: { name: "Saves" }, value: { all: { count: 7 } } },
  ];
  assert.equal(numericStat(details, "Goals"), 4);
  assert.equal(numericStat(details, "Assists"), 3);
  assert.equal(numericStat(details, "Saves"), 7);
  assert.equal(numericStat(details, "Yellow Cards"), 0);
});

test("season fantasy scoring applies position-specific goal and clean-sheet values", () => {
  const details = [
    { type: { name: "Appearances" }, value: 2 },
    { type: { name: "Goals" }, value: 1 },
    { type: { name: "Assists" }, value: 1 },
    { type: { name: "Clean Sheets" }, value: 1 },
    { type: { name: "Goals Conceded" }, value: 2 },
    { type: { name: "Yellow Cards" }, value: 1 },
    { type: { name: "Red Cards" }, value: 1 },
    { type: { name: "Own Goals" }, value: 1 },
  ];
  assert.equal(calculateSeasonFantasyPoints("DEF", details), 10);
  assert.equal(calculateSeasonFantasyPoints("MID", details), 7);
  assert.equal(calculateSeasonFantasyPoints("FWD", details), 5);
});

test("goalkeeper scoring includes saves and penalty events", () => {
  const details = [
    { type: { name: "Appearances" }, value: 2 },
    { type: { name: "Goals" }, value: 1 },
    { type: { name: "Assists" }, value: 1 },
    { type: { name: "Clean Sheets" }, value: 1 },
    { type: { name: "Saves" }, value: 6 },
    { type: { name: "Penalty Saves" }, value: 1 },
    { type: { name: "Penalties Missed" }, value: 1 },
    { type: { name: "Yellow Cards" }, value: 1 },
    { type: { name: "Red Cards" }, value: 1 },
    { type: { name: "Own Goals" }, value: 1 },
    { type: { name: "Goals Conceded" }, value: 2 },
  ];
  assert.equal(calculateSeasonFantasyPoints("GK", details), 15);
});

test("provider retry policy retries transient upstream failures only", async () => {
  const { shouldRetryProviderStatus } = await import("./index.js");
  assert.equal(shouldRetryProviderStatus(408), true);
  assert.equal(shouldRetryProviderStatus(429), true);
  assert.equal(shouldRetryProviderStatus(503), true);
  assert.equal(shouldRetryProviderStatus(404), false);
  assert.equal(shouldRetryProviderStatus(403), false);
});

test("football search normalization handles common Arabic spelling variants", async () => {
  const { normalizeFootballQuery } = await import("./index.js");
  assert.equal(normalizeFootballQuery("أَهْلِيّ"), "اهلي");
  assert.equal(normalizeFootballQuery("ريال   مدريد"), "ريال مدريد");
  assert.equal(normalizeFootballQuery("Barcelona"), "barcelona");
});

test("global search merges local competition fallbacks without provider duplicates", async () => {
  const { mergeFootballSearchResults } = await import("./index.js");
  const provider = [
    { id: "arsenal", kind: "team", name: "Arsenal" },
    { id: "premier", kind: "competition", name: "Premier League", source: "provider" },
  ];
  const fallback = [
    { id: "premier", kind: "competition", name: "الدوري الإنجليزي", source: "local" },
    { id: "laliga", kind: "competition", name: "LaLiga", source: "local" },
  ];
  const merged = mergeFootballSearchResults(provider, fallback, 10);
  assert.equal(merged.length, 3);
  assert.equal(merged[1].source, "provider");
  assert.equal(merged[2].id, "laliga");
});


test("match event normalization preserves assist names and secure event images", async () => {
  const { normalizeFixture } = await import("./index.js");
  const match = normalizeFixture({
    id: "match-1",
    home_team: { id: 1, name: "Home" },
    away_team: { id: 2, name: "Away" },
    events: [{
      minute: 67,
      type: { name: "Goal" },
      player: { id: 10, name: "Scorer", image_path: "https://images.example/scorer.png" },
      assist_player: { id: 11, name: "Assister", image_path: "https://images.example/assister.png" },
      team: { id: 1, name: "Home", image_path: "https://images.example/home.png" },
      addition: "Header"
    }]
  });
  assert.equal(match.events[0].player_name, "Scorer");
  assert.equal(match.events[0].assist_player_name, "Assister");
  assert.equal(match.events[0].player_image_url, "https://images.example/scorer.png");
  assert.equal(match.events[0].assist_player_image_url, "https://images.example/assister.png");
  assert.equal(match.events[0].team_image_url, "https://images.example/home.png");
});
