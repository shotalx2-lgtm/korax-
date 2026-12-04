import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { Script } from "node:vm";

const website = new URL("../../website/", import.meta.url);

test("KORAX website app script and real API integration are valid", async () => {
  const html = await readFile(new URL("index.html", website), "utf8");
  const scripts = [...html.matchAll(/<script>([\s\S]*?)<\/script>/gi)];
  assert.equal(scripts.length, 1, "expected one main application script");
  assert.doesNotThrow(() => new Script(scripts[0][1], { filename: "website/index.html" }));
  assert.match(html, /https:\/\/hwrsjmdcivdluztnhpxo\.supabase\.co\/functions\/v1\/korax-api/);
  assert.match(html, /apikey:\s*"sb_publishable_/);
  for (const route of [
    "/api/news", "/api/matches", "/api/competitions",
    "/api/teams", "/api/players", "/api/entities/search",
    "/api/entities/catalogue"
  ]) {
    assert.ok(html.includes(route), "missing API integration: " + route);
  }
  for (const page of ["home", "news", "matches", "leagues", "clubs", "players", "quiz"]) {
    assert.ok(html.includes('id="' + page + '"'), "missing website section: " + page);
  }
  assert.match(html, /id="openFavorites"/);
  assert.match(html, /id="resetClubs"/);
  assert.match(html, /id="resetPlayers"/);
});

test("KORAX website PWA manifest is valid and declares an app icon", async () => {
  const manifest = JSON.parse(await readFile(new URL("site.webmanifest", website), "utf8"));
  assert.equal(manifest.name, "KORAX NEWS");
  assert.equal(manifest.lang, "ar");
  assert.equal(manifest.dir, "rtl");
  assert.equal(manifest.display, "standalone");
  assert.ok(manifest.icons.some(icon => icon.src === "/icon.svg"));
  const icon = await readFile(new URL("icon.svg", website), "utf8");
  assert.match(icon, /<svg[\s>]/);
});

test("KORAX offline service worker caches the app shell and API responses", async () => {
  const source = await readFile(new URL("sw.js", website), "utf8");
  assert.doesNotThrow(() => new Script(source, { filename: "website/sw.js" }));
  assert.match(source, /addEventListener\(["']install["']/);
  assert.match(source, /addEventListener\(["']fetch["']/);
  assert.match(source, /hwrsjmdcivdluztnhpxo\.supabase\.co/);
  assert.match(source, /cache\.put\(request, response\.clone\(\)\)/);
});

test("KORAX news comments use the existing guarded comments service", async () => {
  const html = await readFile(new URL("index.html", website), "utf8");
  const scripts = [...html.matchAll(/<script>([\s\S]*?)<\/script>/gi)];
  const app = scripts[0]?.[1] || "";
  assert.match(html, /data-news-comments/);
  assert.ok(app.includes("functions/v1/korax-comments"));
  assert.ok(app.includes('action:"list"'));
  assert.ok(app.includes('action:"submit"'));
  assert.ok(app.includes("installation_id:INSTALLATION_ID"));
  assert.ok(app.includes("korax-display-name"));
  assert.ok(app.includes("/api/topscorers?slug="));
  assert.ok(app.includes("d.meta?.complete===false"));
  assert.ok(app.includes("functions/v1/korax-comments"));
});
