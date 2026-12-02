import { useState } from "react";
import { Copy, Check } from "lucide-react";
import Button from "@/registry/components/button/button";
import { Switch } from "@/registry/components/switch/switch";
import SegmentedControl from "@/registry/components/segmented-control/segmented-control";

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

export const pages = { gallery: Gallery };
export const scenes = {
  segmented: ({ changed }) => { const [v, setV] = useState("day"); return <SegmentedControl options={days} value={changed && v === "day" ? "year" : v} onValueChange={setV} />; },
  switch: ({ changed }) => <Switch checked={changed} onCheckedChange={() => {}} />,
  "switch-press": () => { const [v, setV] = useState(false); return <Switch checked={v} onCheckedChange={setV} />; },
  "button-morph": ({ changed }) => <Button variant="secondary">{copyLabel(changed)}</Button>,
  "button-press": () => <Button>Continue</Button>,
  "button-loading": ({ changed }) => <Button loading={changed}>Save changes</Button>,
};
