// Captures the web original for every page and scene in ../scenes.txt, at the frame times the Compose renderers use.
// Chrome's virtual time drives rAF, timers, CSS transitions and WAAPI alike, so Motion (which runs transforms on WAAPI)
// and CSS transitions are sampled at exact times, like the Compose frame clock.
// Usage: node capture.mjs <base url> <out dir> [name filter regex]
import { chromium } from "playwright";
import { mkdirSync, readFileSync } from "node:fs";

const base = process.argv[2] ?? "http://localhost:5173";
const out = process.argv[3] ?? "shots";
const filter = new RegExp(process.argv[4] ?? ".");
mkdirSync(out, { recursive: true });
const FRAMES = [0, 40, 80, 120, 160, 200, 240, 320, 400, 560];
const entries = readFileSync(new URL("../scenes.txt", import.meta.url), "utf8").split("\n").map(l => l.trim()).filter(l => l && !l.startsWith("#"))
  .map(l => { const [kind, name, w, h, action, px, py, dx] = l.split(/\s+/); return { kind, name, w: +w, h: +h, press: action === "press" ? [+px, +py] : null, hover: action === "hover" ? [+px, +py] : null, context: action === "context" ? [+px, +py] : null, drag: action === "drag" ? [+px, +py, +dx] : null }; })
  .filter(e => filter.test(e.name));

const browser = await chromium.launch();
for (const theme of ["light", "dark"]) {
  for (const e of entries.filter(e => e.kind === "page")) {
    const page = await browser.newPage({ viewport: { width: e.w, height: e.h }, deviceScaleFactor: 2 });
    await page.goto(`${base}/?page=${e.name}&theme=${theme}`);
    await page.evaluate(() => document.fonts.ready);
    await page.waitForTimeout(600);
    await page.screenshot({ path: `${out}/${e.name}-${theme}.png` });
    await page.close();
  }
  for (const e of entries.filter(e => e.kind === "scene")) {
    const p = await browser.newPage({ viewport: { width: e.w, height: e.h }, deviceScaleFactor: 2 });
    await p.goto(`${base}/?scene=${e.name}&theme=${theme}`);
    // Load every weight now: a font fetched later, while virtual time is paused, would stall the frames.
    await p.evaluate(() => Promise.all(["400", "500", "600"].flatMap(w => [document.fonts.load(`${w} 16px "Geist Variable"`), document.fonts.load(`${w} 16px "Inter Variable"`)])));
    await p.evaluate(() => document.fonts.ready);
    await p.waitForTimeout(600);
    const cdp = await p.context().newCDPSession(p);
    const advance = ms => new Promise(resolve => {
      cdp.once("Emulation.virtualTimeBudgetExpired", resolve);
      cdp.send("Emulation.setVirtualTimePolicy", { policy: "pauseIfNetworkFetchesPending", budget: ms });
    });
    await cdp.send("Emulation.setVirtualTimePolicy", { policy: "pause" });
    await advance(100);
    // A drag presses at t = 0, moves in 8ms steps to dx by 160ms, and releases at 240ms.
    const events = [];
    if (e.drag) {
      for (let ms = 8; ms <= 160; ms += 8) events.push([ms, () => p.mouse.move(e.drag[0] + e.drag[2] * ms / 160, e.drag[1])]);
      events.push([240, () => p.mouse.up()]);
    }
    if (e.drag) { await p.mouse.move(e.drag[0], e.drag[1]); await advance(300); await p.mouse.down(); }
    else if (e.press) { await p.mouse.move(...e.press); await advance(300); await p.mouse.down(); }
    else if (e.hover) { await p.mouse.move(e.hover[0], e.hover[1], { steps: 2 }); }
    else if (e.context) { await p.mouse.move(...e.context); await p.mouse.down({ button: "right" }); await p.mouse.up({ button: "right" }); }
    else await p.evaluate(() => window.__change());
    let t = 0, released = false, prevF = 0, cdpOnly = false;
    for (const f of FRAMES) {
      if (e.press && !released && f >= 160) { await advance(160 - t); t = 160; await p.mouse.up(); released = true; }
      while (events.length && events[0][0] <= f) { const [at, run] = events.shift(); if (at > t) { await advance(at - t); t = at; } await run(); }
      if (f > t) { await advance(f - t); t = f; }
      // A paused virtual clock can leave a screenshot waiting for a frame. At 2x, a page with large filtered layers can stop
      // answering Playwright's frame wait altogether; CDP's own capture renders the same pixels without advancing time, so
      // the frame keeps its exact moment. Only if that fails too is the clock nudged by 1ms to let a frame through.
      const path = `${out}/${e.name}-${theme}-${String(f).padStart(3, "0")}.png`;
      for (let attempt = 0; ; attempt++) {
        try {
          if (cdpOnly) throw new Error("Playwright already stalled in this scene");
          await p.screenshot({ path, caret: "hide", animations: "allow", timeout: 4000 }); break;
        } catch (error) {
          if (attempt === 0) {
            cdpOnly = true;
            const shot = await Promise.race([cdp.send("Page.captureScreenshot", { format: "png", clip: { x: 0, y: 0, width: e.w, height: e.h, scale: 2 } }).then(r => r.data), new Promise(r => setTimeout(() => r(null), 4000))]);
            if (shot) { (await import("node:fs")).writeFileSync(path, Buffer.from(shot, "base64")); break; }
          }
          if (attempt >= 12) { console.warn(`${e.name}-${theme} frame ${f}: no frame came, kept the previous one`); const fs = await import("node:fs"); fs.copyFileSync(`${out}/${e.name}-${theme}-${String(prevF).padStart(3, "0")}.png`, path); break; }
          const n = attempt < 6 ? 1 : 8; await advance(n); t += n;
        }
      }
      prevF = f;
    }
    await p.close();
  }
}
await browser.close();
