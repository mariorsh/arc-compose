import { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import "../arc-src/foundation.css";
import "./base.css";
import * as pilot from "./pages/pilot";
import * as fields from "./pages/fields";
import * as display from "./pages/display";
import * as text from "./pages/text";
import * as overlays from "./pages/overlays";
import * as controls from "./pages/controls";

const batches = [pilot, fields, display, text, overlays, controls];
const pages = Object.assign({}, ...batches.map(b => b.pages));
const scenes = Object.assign({}, ...batches.map(b => b.scenes));

const params = new URLSearchParams(location.search);
document.documentElement.dataset.theme = params.get("theme") ?? "light";
document.documentElement.dataset.accent = params.get("accent") ?? "neutral";

/** Scenes get `changed`, which window.__change() flips at t = 0 of the capture. */
function SceneHost({ Scene }) {
  const [changed, setChanged] = useState(false);
  useEffect(() => { window.__change = () => setChanged(true); }, []);
  return <div className="stage" style={{ width: "100vw", height: "100vh" }}><Scene changed={changed} /></div>;
}

const page = params.get("page"), scene = params.get("scene");
// Mount only once every weight of both fonts is loaded, as on a site that preloads them: components that measure text on
// mount (slot reels, counters) would otherwise keep the fallback font's widths.
const weights = ["400", "500", "600"];
Promise.all(weights.flatMap(w => [document.fonts.load(`${w} 16px "Inter Variable"`), document.fonts.load(`${w} 16px "Geist Variable"`)])).then(() => {
  createRoot(document.getElementById("root")).render(page ? (() => { const P = pages[page]; return <P />; })() : <SceneHost Scene={scenes[scene]} />);
});
