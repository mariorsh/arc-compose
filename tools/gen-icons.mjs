// Generates arc/.../theme/ArcIcons.kt from the Lucide icon data in web-reference/node_modules (lucide-react, ISC licence).
// Every SVG element becomes path data, so Compose draws exactly what lucide-react renders.
// Usage: node tools/gen-icons.mjs <registry dir> <output .kt>
import { readdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { pathToFileURL } from "node:url";

const [registry, out] = process.argv.slice(2);
const iconsDir = new URL("../web-reference/node_modules/lucide-react/dist/esm/icons/", import.meta.url);

function walk(dir) { return readdirSync(dir, { withFileTypes: true }).flatMap(e => e.isDirectory() ? walk(join(dir, e.name)) : [join(dir, e.name)]); }
const names = new Set();
for (const file of walk(registry).filter(f => /\.tsx?$/.test(f))) {
  for (const m of readFileSync(file, "utf8").matchAll(/import\s*\{([^}]+)\}\s*from\s*"lucide-react"/g))
    for (const raw of m[1].split(",")) { const n = raw.trim().split(/\s+as\s+/)[0].replace(/^type\s+/, ""); if (n && !/^type |LucideIcon|LucideProps/.test(raw.trim())) names.add(n); }
}
// Icons already in the output stay, so regenerating from a partial registry (web-reference/arc-src) never drops one in use.
try { for (const m of readFileSync(out, "utf8").matchAll(/^    ([A-Z][A-Za-z0-9]*)\("/gm)) names.add(m[1]); } catch {}
// Icons the gallery and ports use on top of the registry's own imports.
for (const extra of ["Copy", "Check", "Plus", "ArrowRight", "Eye", "Underline",
  "Mic", "Keyboard", "Volume2", "Pin", "PinOff", "AudioLines", "WifiOff", "Cpu",
  "ListChecks", "Reply", "Lock", "EllipsisVertical", "SquarePen"]) names.add(extra);

const kebab = n => n.replace(/([a-z0-9])([A-Z])/g, "$1-$2").replace(/([A-Z])([A-Z][a-z])/g, "$1-$2").replace(/([a-zA-Z])(\d)/g, "$1-$2").toLowerCase();
const num = v => Number(v ?? 0);
function toPath([tag, a]) {
  switch (tag) {
    case "path": return a.d;
    case "circle": { const { cx, cy, r } = a; return `M${num(cx) - num(r)} ${num(cy)}a${r} ${r} 0 1 0 ${2 * num(r)} 0a${r} ${r} 0 1 0 ${-2 * num(r)} 0`; }
    case "ellipse": { const { cx, cy, rx, ry } = a; return `M${num(cx) - num(rx)} ${num(cy)}a${rx} ${ry} 0 1 0 ${2 * num(rx)} 0a${rx} ${ry} 0 1 0 ${-2 * num(rx)} 0`; }
    case "line": return `M${a.x1} ${a.y1}L${a.x2} ${a.y2}`;
    case "polyline": return "M" + a.points.trim().split(/\s+/).join("L");
    case "polygon": return "M" + a.points.trim().split(/\s+/).join("L") + "Z";
    case "rect": {
      const x = num(a.x), y = num(a.y), w = num(a.width), h = num(a.height);
      let rx = a.rx != null ? num(a.rx) : a.ry != null ? num(a.ry) : 0, ry = a.ry != null ? num(a.ry) : rx;
      rx = Math.min(rx, w / 2); ry = Math.min(ry, h / 2);
      if (!rx) return `M${x} ${y}h${w}v${h}h${-w}Z`;
      return `M${x + rx} ${y}h${w - 2 * rx}a${rx} ${ry} 0 0 1 ${rx} ${ry}v${h - 2 * ry}a${rx} ${ry} 0 0 1 ${-rx} ${ry}h${-(w - 2 * rx)}a${rx} ${ry} 0 0 1 ${-rx} ${-ry}v${-(h - 2 * ry)}a${rx} ${ry} 0 0 1 ${rx} ${-ry}Z`;
    }
    default: throw new Error(`Unsupported element ${tag}`);
  }
}

// Arc commands are re-serialized with every argument spelled out ("a2 2 0 01-2 2h" becomes "a2 2 0 0 1 -2 2 h"): Compose's
// PathParser misreads packed arc flags. Other commands keep their source text.
const NUM = /^[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?/;
function spellArcs(d) {
  const segs = [...d.matchAll(/([MmLlHhVvCcSsQqTtAaZz])([^MmLlHhVvCcSsQqTtAaZz]*)/g)];
  return segs.map(([, cmd, body], i) => {
    if (cmd !== "a" && cmd !== "A") return cmd + body;
    // Repeated arc groups are joined by a space plus whatever whitespace separated them in the source.
    const groups = []; let rest = body;
    const skip = () => { const ws = rest.match(/^[\s,]*/)[0]; rest = rest.slice(ws.length); return ws.replace(/,/g, ""); };
    for (;;) {
      const lead = skip(); if (!rest) break;
      const args = [];
      for (let k = 0; k < 7; k++) {
        if (k) skip();
        if (k === 3 || k === 4) { args.push(rest[0]); rest = rest.slice(1); continue; }
        const m = rest.match(NUM); if (!m) throw new Error("bad arc in " + d);
        args.push(m[0]); rest = rest.slice(m[0].length);
      }
      groups.push((groups.length ? " " + lead : "") + args.join(" "));
    }
    return cmd + groups.join("") + (i < segs.length - 1 ? " " : "");
  }).join("");
}

const entries = [];
for (const name of [...names].sort()) {
  let mod;
  for (const candidate of [kebab(name), kebab(name).replace(/-(\d)/g, "$1")]) {
    try { mod = await import(pathToFileURL(new URL(candidate + ".mjs", iconsDir).pathname).href); break; } catch {}
  }
  if (!mod) {
    // Renamed icons are re-exported under their old name from the package index.
    const index = await import(pathToFileURL(new URL("../lucide-react.mjs", iconsDir).pathname).href).catch(() => null);
    const found = index?.[name] ?? index?.[name + "Icon"];
    if (!found) { console.error("missing icon", name); continue; }
    const file = readdirSync(iconsDir).find(f => f.endsWith(".mjs") && readFileSync(new URL(f, iconsDir), "utf8").includes(`as ${name},`));
    if (!file) { console.error("missing icon file", name); continue; }
    mod = await import(pathToFileURL(new URL(file, iconsDir).pathname).href);
  }
  let node = mod.__iconData?.node ?? mod.__iconNode ?? mod.default?.iconNode;
  if (!node) {
    // Alias modules (renamed icons) only re-export the real one; follow the import.
    const file = new URL((kebab(name)) + ".mjs", iconsDir);
    const target = readFileSync(file, "utf8").match(/from '\.\/([^']+)'/)?.[1];
    if (target) { const real = await import(pathToFileURL(new URL(target, iconsDir).pathname).href); node = real.__iconData?.node ?? real.__iconNode; }
  }
  if (!node) { console.error("no icon data", name, Object.keys(mod)); continue; }
  entries.push(`    ${name}(${node.map(toPath).map(spellArcs).map(p => JSON.stringify(p)).join(", ")}),`);
}

writeFileSync(out, `// Generated by tools/gen-icons.mjs from lucide-react (ISC licence). Do not edit by hand.
package arc.compose.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Lucide icons as lucide-react draws them: 24 grid, no fill, round caps and joins, stroke 2 unless overridden. */
enum class ArcIcon(vararg val pathData: String) {
${entries.join("\n")}
    ;

    /** One path per SVG element, parsed once. */
    val paths: List<Path> by lazy { pathData.map { PathParser().parsePathString(it).toPath() } }
}

@Composable
fun ArcIconView(icon: ArcIcon, modifier: Modifier = Modifier, size: Dp = 16.dp, color: Color = Color.Unspecified, strokeWidth: Float = 2f) {
    val tint = if (color.isSpecified) color else LocalArcContentColor.current.takeIf { it.isSpecified } ?: ArcTheme.colors.foreground
    val stroke = remember(strokeWidth) { Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round) }
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        scale(s, s, pivot = Offset.Zero) { icon.paths.forEach { drawPath(it, tint, style = stroke) } }
    }
}
`);
console.log(`${entries.length} icons written`);
