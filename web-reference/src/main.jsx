import { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import "../arc-src/foundation.css";
import "./base.css";
import * as pilot from "./pages/pilot";
import * as fields from "./pages/fields";
import * as display from "./pages/display";

const batches = [pilot, fields, display];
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
createRoot(document.getElementById("root")).render(page ? (() => { const P = pages[page]; return <P />; })() : <SceneHost Scene={scenes[scene]} />);
