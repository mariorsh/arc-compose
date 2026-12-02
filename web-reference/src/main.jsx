import { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import "../arc-src/foundation.css";
import "./base.css";
import { Copy, Check } from "lucide-react";
import Button from "../arc-src/components/button/button";
import { Switch } from "../arc-src/components/switch/switch";
import SegmentedControl from "../arc-src/components/segmented-control/segmented-control";

const params = new URLSearchParams(location.search);
const scene = params.get("scene") ?? "gallery";
document.documentElement.dataset.theme = params.get("theme") ?? "light";
document.documentElement.dataset.accent = params.get("accent") ?? "neutral";

/** Each scene exposes window.__change() so the capture script can trigger its animation at t = 0. */
function useTrigger(initial, next) {
  const [value, setValue] = useState(initial);
  useEffect(() => { window.__change = () => setValue(next); }, [next]);
  return [value, setValue];
}

const days = [{ value: "day", label: "Day" }, { value: "week", label: "Week" }, { value: "month", label: "Month" }, { value: "year", label: "Year" }];
const tabs = [["overview", "Overview"], ["analytics", "Analytics"], ["reports", "Reports"], ["notifications", "Notifications"], ["settings", "Settings"], ["billing", "Billing"]].map(([value, label]) => ({ value, label }));

// Inline children (not a wrapper component): Arc keys the label crossfade on the children's element names and text.
const copyLabel = done => done ? <><Check className="icon" />Copied</> : <><Copy className="icon" />Copy link</>;

function Gallery() {
  const [a, setA] = useState(true), [b, setB] = useState(false), [view, setView] = useState("week"), [tab, setTab] = useState("overview");
  return <div className="page">
    <h1 className="title">Arc for Compose</h1>
    <div className="section"><div className="section-title">Button</div>
      <div className="row"><Button>Primary</Button><Button variant="secondary">Secondary</Button><Button variant="ghost">Ghost</Button><Button variant="danger">Delete</Button></div>
      <div className="row"><Button size="sm" variant="secondary">Small</Button><Button size="md" variant="secondary">Medium</Button><Button size="lg" variant="secondary">Large</Button><Button disabled>Disabled</Button><Button disabled variant="secondary">Disabled</Button></div>
      <div className="row"><Button variant="secondary">{copyLabel(false)}</Button><Button>Save changes</Button></div>
    </div>
    <div className="section"><div className="section-title">Switch</div>
      <Switch checked={a} onCheckedChange={setA} label="Email notifications" />
      <Switch checked={b} onCheckedChange={setB} label="Weekly digest" />
      <Switch checked disabled label="Disabled" />
    </div>
    <div className="section"><div className="section-title">Segmented control</div>
      <SegmentedControl options={days} value={view} onValueChange={setView} />
      <div style={{ maxWidth: 300 }}><SegmentedControl options={tabs} value={tab} onValueChange={setTab} /></div>
    </div>
  </div>;
}

function Scene() {
  if (scene === "segmented") { const [v, setV] = useTrigger("day", "year"); return <SegmentedControl options={days} value={v} onValueChange={setV} />; }
  if (scene === "switch") { const [v, setV] = useTrigger(false, true); return <Switch checked={v} onCheckedChange={setV} />; }
  if (scene === "switch-press") { const [v, setV] = useState(false); return <Switch checked={v} onCheckedChange={setV} />; }
  if (scene === "button-morph") { const [v] = useTrigger(false, true); return <Button variant="secondary">{copyLabel(v)}</Button>; }
  if (scene === "button-press") return <Button>Continue</Button>;
  if (scene === "button-loading") { const [v] = useTrigger(false, true); return <Button loading={v}>Save changes</Button>; }
  return null;
}

createRoot(document.getElementById("root")).render(scene === "gallery" ? <Gallery /> : <div className="stage" style={{ width: "100vw", height: "100vh" }}><Scene /></div>);
