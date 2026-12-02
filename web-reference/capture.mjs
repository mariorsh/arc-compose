// Captures the web original with the same scenes, sizes and frame times as gallery/RenderShots.kt.
// Chrome's virtual time drives rAF, timers, CSS transitions and WAAPI alike, so Motion (which runs transforms on WAAPI)
// and CSS colour transitions are sampled at exact times, like the Compose frame clock.
import { chromium } from "playwright";
import { mkdirSync } from "node:fs";

const base = process.argv[2] ?? "http://localhost:5173";
const out = process.argv[3] ?? "shots";
mkdirSync(out, { recursive: true });
const FRAMES = [0, 40, 80, 120, 160, 200, 240, 320, 400, 560];
const scenes = [
  ["segmented", 340, 64], ["switch", 120, 56], ["switch-press", 120, 56, { press: true }],
  ["button-morph", 200, 64], ["button-press", 200, 64, { press: true }], ["button-loading", 200, 64],
];

const browser = await chromium.launch();
for (const theme of ["light", "dark"]) {
  const page = await browser.newPage({ viewport: { width: 420, height: 1120 }, deviceScaleFactor: 2 });
  await page.goto(`${base}/?scene=gallery&theme=${theme}`);
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(400);
  await page.screenshot({ path: `${out}/gallery-${theme}.png` });
  await page.close();

  for (const [name, w, h, opts = {}] of scenes) {
    const p = await browser.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: 2 });
    await p.goto(`${base}/?scene=${name}&theme=${theme}`);
    await p.evaluate(() => document.fonts.ready);
    await p.waitForTimeout(600);
    const cdp = await p.context().newCDPSession(p);
    const advance = ms => new Promise(resolve => {
      cdp.once("Emulation.virtualTimeBudgetExpired", resolve);
      cdp.send("Emulation.setVirtualTimePolicy", { policy: "pauseIfNetworkFetchesPending", budget: ms });
    });
    p.clock = { runFor: advance };
    await cdp.send("Emulation.setVirtualTimePolicy", { policy: "pause" });
    if (opts.press) { await p.mouse.move(w / 2, h / 2); await advance(300); await p.mouse.down(); }
    else await p.evaluate(() => window.__change());
    let t = 0, released = false;
    for (const f of FRAMES) {
      if (opts.press && !released && f >= 160) { await p.clock.runFor(160 - t); t = 160; await p.mouse.up(); released = true; }
      if (f > t) { await p.clock.runFor(f - t); t = f; }
      await p.screenshot({ path: `${out}/${name}-${theme}-${String(f).padStart(3, "0")}.png` });
    }
    await p.close();
  }
}
await browser.close();
