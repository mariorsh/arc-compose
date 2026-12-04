import { useState } from "react";
import { Bold, Italic, Underline, Strikethrough, Code } from "lucide-react";
import { Tabs, TabsList, TabsTrigger, TabsContent } from "@/registry/components/tabs/tabs";
import { ToggleGroup, ToggleGroupItem } from "@/registry/components/toggle-group/toggle-group";
import { BillingToggle, BillingPrice } from "@/registry/components/billing-toggle/billing-toggle";
import { Stepper } from "@/registry/components/stepper/stepper";
import { Slider } from "@/registry/components/slider/slider";
import { Rating } from "@/registry/components/rating/rating";
import { ChipGroup } from "@/registry/components/chip-group/chip-group";
import { NumberField } from "@/registry/components/number-field/number-field";
import { ThemeSwitch } from "@/registry/components/theme-switch/theme-switch";
import { OtpInput } from "@/registry/components/otp-input/otp-input";
import { HoldToConfirm } from "@/registry/components/hold-to-confirm/hold-to-confirm";
import { ActionButton } from "@/registry/components/action-button/action-button";
import { ActionSwap } from "@/registry/components/action-swap/action-swap";
import { Plus as PlusIcon, Check as CheckIcon, Mail as MailIcon } from "lucide-react";
import { IconMorph } from "@/registry/components/icon-morph/icon-morph";
import { ButtonGroup } from "@/registry/components/button-group/button-group";
import { Pencil as PencilIcon, Link as LinkIcon, Download as DownloadIcon, Copy as CopyIcon, Trash2 as TrashIcon, Archive as ArchiveIcon, Undo2 as UndoIcon, Redo2 as RedoIcon } from "lucide-react";
import { ConfirmMorph } from "@/registry/components/confirm-morph/confirm-morph";
import { MorphSelect } from "@/registry/components/morph-select/morph-select";
import { CircleDashed as CircleDashedIcon, CircleDot as CircleDotIcon, CircleCheck as CircleCheckIcon, CircleX as CircleXIcon, Clock as ClockIcon } from "lucide-react";
import { useEffect as useEffectMs, useRef as useRefMs } from "react";
import { ExpandingSearch } from "@/registry/components/expanding-search/expanding-search";
import { FileText as FileTextIcon, Folder as FolderIcon, Users as UsersIcon } from "lucide-react";
import { ExpandingButtonGroup } from "@/registry/components/expanding-button-group/expanding-button-group";
import { FloatingButtonGroup } from "@/registry/components/floating-button-group/floating-button-group";
import { ElasticSlider } from "@/registry/components/elastic-slider/elastic-slider";
import { Minus as MinusIcon, Plus as PlusIcon2 } from "lucide-react";
import { RulerSlider } from "@/registry/components/ruler-slider/ruler-slider";
import { RangeHistogramSlider } from "@/registry/components/range-histogram-slider/range-histogram-slider";
import { Calendar } from "@/registry/components/calendar/calendar";
import { DatePicker } from "@/registry/components/date-picker/date-picker";
import { DateRangePicker, defaultDateRangePresets } from "@/registry/components/date-range-picker/date-range-picker";
import { TimePicker } from "@/registry/components/time-picker/time-picker";
import { TagInput } from "@/registry/components/tag-input/tag-input";
import { Combobox } from "@/registry/components/combobox/combobox";
import { MoneyInput } from "@/registry/components/money-input/money-input";
import { PhoneInput } from "@/registry/components/phone-input/phone-input";
import { ScrubInput } from "@/registry/components/scrub-input/scrub-input";
import { MentionInput } from "@/registry/components/mention-input/mention-input";
import { ColorPicker } from "@/registry/components/color-picker/color-picker";
import { PasswordStrength } from "@/registry/components/password-strength/password-strength";
import { RadioCards } from "@/registry/components/radio-cards/radio-cards";
import { InlineEdit } from "@/registry/components/inline-edit/inline-edit";
import { ShortcutRecorder, ShortcutKeys, ShortcutList } from "@/registry/components/shortcut-recorder/shortcut-recorder";
import { MultiSelect } from "@/registry/components/multi-select/multi-select";
import { CopyButton } from "@/registry/components/copy-button/copy-button";

const tabList = [["overview", "Overview"], ["analytics", "Analytics"], ["reports", "Reports"], ["notifications", "Notifications"], ["settings", "Settings"]];
const panels = {
  overview: "A quick look at this week: traffic is up and two deploys shipped.",
  analytics: "Sessions, conversion and retention, broken down by source. Updated every hour from the warehouse, with the last 90 days kept at full resolution.",
  reports: "Scheduled exports land here.",
  notifications: "Choose what reaches your inbox.",
  settings: "Workspace name, members and billing.",
};
const billing = [{ value: "monthly", label: "Monthly" }, { value: "yearly", label: "Yearly", badge: "Save 20%", activeBadge: "You save $48" }];

function TabsDemo({ value, onValueChange, list = tabList }) {
  return <Tabs value={value} onValueChange={onValueChange}>
    <TabsList>{list.map(([v, l]) => <TabsTrigger key={v} value={v}>{l}</TabsTrigger>)}</TabsList>
    {list.map(([v]) => <TabsContent key={v} value={v}>{panels[v]}</TabsContent>)}
  </Tabs>;
}

function Format({ size, multiple, value, onValueChange }) {
  const items = [["bold", Bold], ["italic", Italic], ["underline", Underline], ["strike", Strikethrough], ["code", Code]];
  return <ToggleGroup type={multiple ? "multiple" : "single"} label="Format" size={size} value={value} onValueChange={onValueChange}>
    {items.map(([v, I]) => <ToggleGroupItem key={v} value={v} label={v}><I /></ToggleGroupItem>)}
  </ToggleGroup>;
}

function Controls() {
  const [tab, setTab] = useState("overview"), [tab2, setTab2] = useState("settings"), [align, setAlign] = useState("week"), [fmt, setFmt] = useState(["bold", "italic", "code"]), [one, setOne] = useState("italic"), [plan, setPlan] = useState("yearly"), [plan2, setPlan2] = useState("monthly");
  return <div className="page" style={{ gap: 28 }}>
    <div style={{ maxWidth: 520 }}><TabsDemo value={tab} onValueChange={setTab} /></div>
    <div style={{ maxWidth: 300 }}><TabsDemo value={tab2} onValueChange={setTab2} /></div>
    <div className="row">
      <ToggleGroup label="Range" value={align} onValueChange={setAlign}>{["Day", "Week", "Month"].map(v => <ToggleGroupItem key={v} value={v.toLowerCase()}>{v}</ToggleGroupItem>)}</ToggleGroup>
      <Format size="sm" value={one} onValueChange={setOne} />
      <Format multiple value={fmt} onValueChange={setFmt} />
    </div>
    <div className="row" style={{ gap: 16 }}>
      <BillingToggle value={plan} onValueChange={setPlan} options={billing} />
      <BillingToggle value={plan2} onValueChange={setPlan2} size="lg" />
    </div>
    <BillingPrice amount={19} was={24} period="per month, billed yearly" />
    <div className="row"><CopyButton value="x" label="Copy link" /><CopyButton value="x" label="Copy model id" variant="plain" /><CopyButton value="x" iconOnly /><CopyButton value="x" disabled /></div>
  </div>;
}

const steps = [{ id: "account", label: "Account", description: "Name and email" }, { id: "team", label: "Team", description: "Invite people" }, { id: "plan", label: "Plan", description: "Pick a tier" }, { id: "done", label: "Launch", description: "Go live" }];
const stepsErr = steps.map((s, i) => i === 2 ? { ...s, error: "Card was declined. Try another one." } : s);
function Steps() {
  return <div className="page" style={{ gap: 32 }}>
    <div style={{ width: 640 }}><Stepper steps={steps} current={2} /></div>
    <div style={{ width: 360 }}><Stepper steps={steps} current={1} /></div>
    <div className="row" style={{ alignItems: "flex-start", gap: 48 }}>
      <div style={{ width: 260 }}><Stepper steps={stepsErr} current={2} orientation="vertical" /></div>
      <Stepper steps={steps} current={4} orientation="vertical" compact />
    </div>
  </div>;
}

const money = v => `$${v.toLocaleString("en-US")}`;
function Sliders() {
  const [a, setA] = useState(40), [b, setB] = useState([200, 800]), [c, setC] = useState(50);
  return <div className="page" style={{ gap: 32, width: 420 }}>
    <Slider label="Volume" value={a} onValueChange={setA} />
    <Slider label="Price" value={b} onValueChange={setB} min={0} max={1000} step={10} format={money} marks={[250, 500, 750]} />
    <Slider label="Quality" value={c} onValueChange={setC} step={25} marks={[{ value: 0, label: "Low" }, { value: 25, label: "25" }, { value: 50, label: "Medium" }, { value: 75, label: "75" }, { value: 100, label: "High" }]} />
    <Slider label="Disabled" defaultValue={30} disabled />
  </div>;
}

function Ratings() {
  const [a, setA] = useState(4), [b, setB] = useState(0), [c, setC] = useState(3.5);
  return <div className="page" style={{ gap: 28 }}>
    <Rating label="Overall" value={a} onChange={setA} />
    <Rating label="Delivery" value={b} onChange={setB} size="sm" description="Tap a star to rate." />
    <Rating label="Half stars" value={c} onChange={setC} size="lg" allowHalf />
    <Rating label="Read only" value={2} readOnly />
    <Rating label="Disabled" value={3} disabled />
  </div>;
}

const topics = ["Design", "Engineering", "Product", "Marketing", "Sales", "Research", "Support", "Operations", "Finance", "Legal"].map(l => ({ value: l.toLowerCase(), label: l }));
const sizes = ["XS", "S", "M", "L", "XL"].map(l => ({ value: l, label: l }));
function Chips() {
  const [a, setA] = useState(["design", "product"]), [b, setB] = useState(["M"]), [c, setC] = useState(["research"]);
  return <div className="page" style={{ gap: 28, width: 420 }}>
    <ChipGroup label="Topics" options={topics.slice(0, 6)} value={a} onValueChange={setA} />
    <ChipGroup label="Size" options={sizes} value={b} onValueChange={setB} multiple={false} />
    <ChipGroup label="Teams" options={topics} value={c} onValueChange={setC} maxVisible={4} />
  </div>;
}

const seats = n => n === 1 ? " seat" : " seats";
function Numbers() {
  const [a, setA] = useState(3), [b, setB] = useState(1250), [c, setC] = useState(2.5);
  return <div className="page" style={{ gap: 24 }}>
    <NumberField label="Seats" value={a} onValueChange={setA} min={1} max={10} suffix={seats} description="Billed per seat each month." />
    <NumberField label="Budget" value={b} onValueChange={setB} step={50} prefix="$" scrub size="lg" />
    <NumberField label="Ratio" value={c} onValueChange={setC} step={0.5} max={5} size="sm" />
    <NumberField label="Disabled" defaultValue={4} disabled />
  </div>;
}

function ThemeSwitches() {
  return <div className="page" style={{ gap: 16 }}>
    <div style={{ display: "flex", gap: 12 }}><ThemeSwitch theme="light" onThemeChange={() => {}} /><ThemeSwitch theme="dark" onThemeChange={() => {}} /></div>
    <div style={{ display: "flex", gap: 12 }}><ThemeSwitch theme="light" iconOnly onThemeChange={() => {}} /><ThemeSwitch theme="dark" iconOnly onThemeChange={() => {}} /><ThemeSwitch theme="dark" variant="eclipse" iconOnly onThemeChange={() => {}} /><ThemeSwitch theme="dark" variant="rise" iconOnly onThemeChange={() => {}} /></div>
  </div>;
}

function Otps() {
  const [a, setA] = useState(""), [b, setB] = useState("4821");
  return <div className="page" style={{ gap: 24 }}>
    <OtpInput label="Verification code" value={a} onChange={setA} description="We sent a code to your phone." />
    <OtpInput label="Partial" value={b} onChange={setB} />
    <OtpInput label="Rejected" value="123456" error="That code has expired." />
    <OtpInput label="Disabled" value="12" length={4} disabled />
  </div>;
}

function Holds() {
  return <div className="page" style={{ gap: 16, alignItems: "flex-start" }}>
    <HoldToConfirm label="Hold to delete project" onConfirm={() => {}} />
    <HoldToConfirm label="Hold to revoke access" tone="danger" onConfirm={() => {}} />
    <HoldToConfirm label="Hold to publish" tone="neutral" onConfirm={() => {}} />
    <HoldToConfirm label="Hold to delete project" confirmedLabel="Deleted" confirmed onConfirm={() => {}} />
    <HoldToConfirm label="Hold to archive" disabled onConfirm={() => {}} />
  </div>;
}

const wait = ms => () => new Promise(r => setTimeout(r, ms));
function Actions() {
  return <div className="page" style={{ gap: 16, alignItems: "flex-start" }}>
    <ActionButton label="Save changes" onAction={wait(800)} />
    <ActionButton label="Publish" successLabel="Published" pendingLabel="Publishing" onAction={wait(800)} />
    <ActionButton label="Save changes" disabled onAction={wait(800)} />
  </div>;
}

const follow = [{ id: "follow", label: "Follow", icon: <PlusIcon size={16} strokeWidth={1.75} /> }, { id: "following", label: "Following", icon: <CheckIcon size={16} strokeWidth={1.75} />, tone: "success" }];
const send = [{ id: "send", label: "Send invite", icon: <MailIcon size={16} strokeWidth={1.75} />, tone: "accent" }, { id: "sent", label: "Sent", icon: <CheckIcon size={16} strokeWidth={1.75} />, tone: "success" }];
function Swaps() {
  return <div className="page" style={{ gap: 16, alignItems: "flex-start" }}>
    <ActionSwap states={follow} />
    <ActionSwap states={follow} defaultValue="following" />
    <ActionSwap states={send} size="sm" />
    <ActionSwap states={[{ id: "a", label: "Archive", tone: "quiet" }, { id: "b", label: "Archived", tone: "warning" }]} size="lg" />
  </div>;
}

const morphNames = ["menu", "play", "plus", "copy", "theme", "chevron", "bell", "heart"];
const MorphRow = ({ on }) => <div style={{ display: "flex", gap: 20, color: "var(--foreground)" }}>{morphNames.map(n => <IconMorph key={n} name={n} state={on} size={32} />)}</div>;
function IconMorphs() {
  return <div className="page" style={{ gap: 24 }}><MorphRow on={false} /><MorphRow on /></div>;
}

const bgIcon = C => <C size={16} strokeWidth={1.75} />;
const bgMenu = { label: "More actions", items: [{ id: "dup", label: "Duplicate", icon: bgIcon(CopyIcon) }, { id: "arc", label: "Archive", icon: bgIcon(ArchiveIcon) }, { id: "del", label: "Delete", icon: bgIcon(TrashIcon), destructive: true }] };
const bgDoc = (changed) => [{ id: "edit", label: "Edit", icon: bgIcon(PencilIcon) }, { id: "link", label: changed ? "Copied" : "Copy link", reserve: ["Copied"], icon: bgIcon(changed ? CheckIcon : LinkIcon) }, { id: "export", label: changed ? "Exported as PDF" : "Export", icon: bgIcon(DownloadIcon) }];
function ButtonGroups() {
  return <div className="page" style={{ gap: 16, alignItems: "flex-start" }}>
    <ButtonGroup label="Document" items={bgDoc(false)} menu={bgMenu} />
    <ButtonGroup label="Publish" variant="solid" items={[{ id: "save", label: "Save" }, { id: "preview", label: "Preview" }, { id: "share", label: "Share" }]} menu={bgMenu} />
    <ButtonGroup label="Format" size="sm" items={[{ id: "b", label: "Bold", icon: bgIcon(Bold), iconOnly: true }, { id: "i", label: "Italic", icon: bgIcon(Italic), iconOnly: true }, { id: "u", label: "Underline", icon: bgIcon(Underline), iconOnly: true }]} />
    <ButtonGroup label="History" size="sm" items={[{ id: "undo", label: "Undo", icon: bgIcon(UndoIcon) }, { id: "redo", label: "Redo", icon: bgIcon(RedoIcon), disabled: true }]} />
    <ButtonGroup label="Item" orientation="vertical" items={[{ id: "edit", label: "Edit", icon: bgIcon(PencilIcon) }, { id: "dup", label: "Duplicate", icon: bgIcon(CopyIcon) }, { id: "del", label: "Delete", icon: bgIcon(TrashIcon) }]} />
    <ButtonGroup label="Off" disabled items={[{ id: "a", label: "Previous" }, { id: "b", label: "Next" }]} />
  </div>;
}

const noTimeout = { confirmTimeout: 0, resultTimeout: 0 };
function Confirms() {
  return <div className="page" style={{ gap: 16, alignItems: "flex-start" }}>
    <ConfirmMorph label="Delete project" icon={bgIcon(TrashIcon)} {...noTimeout} />
    <ConfirmMorph label="Delete project" prompt="Delete 3 files?" defaultState="confirming" {...noTimeout} />
    <ConfirmMorph label="Archive" tone="neutral" confirmLabel="Archive" defaultState="confirming" {...noTimeout} />
    <ConfirmMorph label="Delete project" defaultState="done" onUndo={() => {}} {...noTimeout} />
    <ConfirmMorph label="Delete project" defaultState="error" {...noTimeout} />
    <ConfirmMorph label="Delete project" icon={bgIcon(TrashIcon)} disabled {...noTimeout} />
  </div>;
}

const msTz = [{ value: "lisbon", label: "Lisbon", meta: "UTC+0" }, { value: "zurich", label: "Zurich", meta: "UTC+1" }, { value: "athens", label: "Athens", meta: "UTC+2" }, { value: "dubai", label: "Dubai", meta: "UTC+4" }, { value: "tokyo", label: "Tokyo", meta: "UTC+9" }];
const msStatus = [{ value: "backlog", label: "Backlog", icon: bgIcon(CircleDashedIcon) }, { value: "todo", label: "Todo", icon: bgIcon(ClockIcon) }, { value: "progress", label: "In progress", icon: bgIcon(CircleDotIcon) }, { value: "done", label: "Done", icon: bgIcon(CircleCheckIcon) }, { value: "cancelled", label: "Cancelled", icon: bgIcon(CircleXIcon), disabled: true }];
const msGroups = [{ label: "Europe", options: [{ value: "lisbon", label: "Lisbon" }, { value: "zurich", label: "Zurich" }] }, { label: "Asia", options: [{ value: "dubai", label: "Dubai" }, { value: "tokyo", label: "Tokyo" }] }];
const msCities = ["Amsterdam", "Berlin", "Copenhagen", "Dublin", "Helsinki", "Lisbon", "Madrid", "Oslo", "Paris", "Rome", "Vienna", "Zurich"].map(c => ({ value: c.toLowerCase(), label: c }));
function MsOpen({ children }) {
  const ref = useRefMs(null);
  useEffectMs(() => { const b = ref.current?.querySelector("button[role=combobox]"); b?.click(); if (b) b.style.setProperty("outline", "none", "important"); }, []);
  return <div ref={ref} style={{ display: "flex" }}>{children}</div>;
}
const msTop = { alignSelf: "start", justifySelf: "start", padding: 24, display: "flex" };
function MorphSelects() {
  return <div className="page" style={{ gap: 20, alignItems: "flex-start" }}>
    <MorphSelect label="Timezone" items={msTz} defaultValue="lisbon" />
    <MorphSelect label="Status" items={msStatus} defaultValue="progress" />
    <MorphSelect label="Region" items={msGroups} />
    <MorphSelect label="City" items={msCities} defaultValue="oslo" disabled />
  </div>;
}

const esI = C => <C size={16} strokeWidth={1.75} />;
const esItems = [
  { id: "design", title: "Design review", meta: "Doc · Edited 2h ago", group: "Docs", icon: esI(FileTextIcon) },
  { id: "deploy", title: "Deploy checklist", meta: "Doc · Mara", group: "Docs", icon: esI(FileTextIcon) },
  { id: "roadmap", title: "Roadmap 2026", meta: "Doc", group: "Docs", icon: esI(FileTextIcon) },
  { id: "dev", title: "Developer portal", meta: "Project · 12 members", group: "Projects", icon: esI(FolderIcon) },
  { id: "desk", title: "Help desk", meta: "Project", group: "Projects", icon: esI(FolderIcon) },
  { id: "redesign", title: "Website redesign", meta: "Project · 5 members", group: "Projects", icon: esI(FolderIcon) },
  { id: "dana", title: "Dana Reyes", meta: "Person · Design", group: "People", icon: esI(UsersIcon) },
  { id: "devon", title: "Devon Hale", meta: "Person · Engineering", group: "People", icon: esI(UsersIcon) },
];
const esRecent = [esItems[0], esItems[3], esItems[6]];
/** Opens the search on mount, then types `query` into it the way a person would. */
function EsOpen({ query = "", ...props }) {
  const ref = useRefMs(null);
  useEffectMs(() => { ref.current?.querySelector("button")?.click(); }, []);
  useEffectMs(() => {
    const input = ref.current?.querySelector("input");
    if (!input) return;
    Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value").set.call(input, query);
    input.dispatchEvent(new Event("input", { bubbles: true }));
  }, [query]);
  return <div ref={ref} style={{ width: "100%" }}><ExpandingSearch label="Search projects and docs" items={esItems} suggestions={esRecent} {...props} /></div>;
}
const esLane = { alignSelf: "start", width: "100%", boxSizing: "border-box", padding: 24 };
function ExpandingSearches() {
  return <div className="page" style={{ gap: 24, alignItems: "stretch" }}>
    <ExpandingSearch label="Search projects and docs" items={esItems} suggestions={esRecent} />
    <ExpandingSearch label="Search people" items={esItems} anchor="start" />
    <EsOpen query="desk" />
  </div>;
}

const ebgItems = (disabled = false) => [
  { id: "edit", label: "Edit", icon: <PencilIcon /> },
  { id: "copy", label: "Copy", doneLabel: "Copied", icon: <CopyIcon /> },
  { id: "archive", label: "Archive", doneLabel: "Archived", icon: <ArchiveIcon />, disabled },
  { id: "delete", label: "Delete", icon: <TrashIcon />, tone: "danger" },
];
const ebgTop = { alignSelf: "start", justifySelf: "start", padding: 24, display: "flex" };
function ExpandingButtonGroups() {
  return <div className="page" style={{ gap: 24, alignItems: "flex-start" }}>
    <ExpandingButtonGroup label="Message actions" items={ebgItems()} />
    <ExpandingButtonGroup label="Message actions" items={ebgItems()} size="sm" />
    <ExpandingButtonGroup label="Message actions" items={ebgItems(true)} defaultExpanded="archive" />
    <ExpandingButtonGroup label="Message actions" items={ebgItems()} defaultExpanded="delete" />
  </div>;
}

const fbgIcon = C => <C size={16} strokeWidth={1.75} />;
const fbgDoc = [{ id: "edit", label: "Edit", icon: fbgIcon(PencilIcon) }, { id: "link", label: "Copy link", icon: fbgIcon(LinkIcon) }, { id: "export", label: "Export", icon: fbgIcon(DownloadIcon) }];
const fbgFormat = [{ id: "bold", label: "Bold", icon: fbgIcon(Bold), pressed: true, shortcut: "⌘B" }, { id: "italic", label: "Italic", icon: fbgIcon(Italic) }, { id: "underline", label: "Underline", icon: fbgIcon(Underline) }, { type: "separator" }, { id: "undo", label: "Undo", icon: fbgIcon(UndoIcon) }, { id: "redo", label: "Redo", icon: fbgIcon(RedoIcon), disabled: true }];
const fbgSm = [{ id: "edit", label: "Edit", icon: fbgIcon(PencilIcon) }, { id: "archive", label: "Archive", icon: fbgIcon(ArchiveIcon), disabled: true }, { id: "delete", label: "Delete", icon: fbgIcon(TrashIcon) }];
const fbgVert = [{ id: "edit", label: "Edit", icon: fbgIcon(PencilIcon) }, { id: "dup", label: "Duplicate", icon: fbgIcon(CopyIcon) }, { type: "separator" }, { id: "del", label: "Delete", icon: fbgIcon(TrashIcon) }];
const fbgTop = { alignSelf: "start", justifySelf: "start", padding: 24, display: "flex" };
function FloatingButtonGroups() {
  return <div className="page" style={{ gap: 24, alignItems: "flex-start" }}>
    <FloatingButtonGroup label="Document" items={fbgDoc} />
    <FloatingButtonGroup label="Format" items={fbgFormat} iconOnly variant="floating" />
    <FloatingButtonGroup label="Item" items={fbgSm} size="sm" />
    <FloatingButtonGroup label="Item" items={fbgVert} orientation="vertical" />
  </div>;
}

const elMarks = [{ value: 0, label: "Low" }, { value: 25, label: "25" }, { value: 50, label: "Medium" }, { value: 75, label: "75" }, { value: 100, label: "High" }];
function ElasticSliders() {
  const [a, setA] = useState(40), [b, setB] = useState(50);
  return <div className="page" style={{ gap: 32, width: 420 }}>
    <ElasticSlider label="Volume" value={a} onValueChange={setA} startIcon={<MinusIcon size={16} />} endIcon={<PlusIcon2 size={16} />} />
    <ElasticSlider label="Quality" value={b} onValueChange={setB} step={5} marks={elMarks} />
    <ElasticSlider label="Opacity" defaultValue={0.6} min={0} max={1} step={0.05} format={v => `${Math.round(v * 100)}%`} showValue={false} />
    <ElasticSlider label="Disabled" defaultValue={30} disabled />
  </div>;
}

function RulerSliders() {
  const [a, setA] = useState(170), [b, setB] = useState(72.5);
  return <div className="page" style={{ gap: 32, width: 420 }}>
    <RulerSlider label="Height" value={a} onValueChange={setA} min={100} max={220} unit="cm" />
    <RulerSlider label="Weight" value={b} onValueChange={setB} min={30} max={150} step={0.5} unit="kg" />
    <RulerSlider label="Disabled" defaultValue={40} disabled />
  </div>;
}

const hsData = (() => { let seed = 7; const next = () => (seed = (seed * 16807) % 2147483647) / 2147483647; const out = []; for (let i = 0; i < 400; i++) out.push(Math.round(((next() + next() + next()) / 3) * 1000)); return out; })();
const hsMoney = v => "$" + v.toLocaleString("en-US");
function RangeHistograms() {
  const [b, setB] = useState([300, 650]);
  return <div className="page" style={{ gap: 32, width: 420 }}>
    <RangeHistogramSlider label="Price" data={hsData} min={0} max={1000} step={10} defaultValue={[200, 700]} format={hsMoney} />
    <RangeHistogramSlider label="Budget" data={hsData} min={0} max={1000} step={10} bins={20} value={b} onValueChange={setB} format={hsMoney} />
    <RangeHistogramSlider label="Disabled" data={hsData} min={0} max={1000} step={10} defaultValue={[100, 900]} disabled />
  </div>;
}

function Calendars() {
  const [a, setA] = useState(new Date(2025, 2, 12)), [b, setB] = useState(new Date(2025, 2, 18));
  return <div className="page" style={{ flexDirection: "row", gap: 40, alignItems: "flex-start" }}>
    <div style={{ width: 328 }}><Calendar value={a} onChange={setA} showToday /></div>
    <div style={{ width: 328 }}><Calendar value={b} onChange={setB} minDate={new Date(2025, 2, 5)} disabledDates={d => d.getDay() === 0 || d.getDay() === 6} /></div>
  </div>;
}
function CalPick() { const [v, setV] = useState(new Date(2025, 2, 12)); return <div style={{ width: 328, "--focus-outline": "transparent" }}><Calendar value={v} onChange={setV} /></div>; }

function DatePickers() {
  const [a, setA] = useState(new Date(2025, 2, 12)), [b, setB] = useState(undefined);
  return <div className="page" style={{ gap: 24, width: 368 }}>
    <DatePicker label="Due date" value={a} onChange={setA} />
    <DatePicker label="Start date" value={b} onChange={setB} description="When the project kicks off." />
    <DatePicker label="Locked" value={new Date(2025, 0, 6)} disabled />
  </div>;
}
function DpOpen({ children }) {
  const ref = useRefMs(null);
  useEffectMs(() => { const b = ref.current?.querySelector("button[aria-haspopup]"); b?.click(); if (b) b.style.setProperty("outline", "none", "important"); }, []);
  return <div ref={ref} style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}>{children}</div>;
}
function DpPick({ open }) { const [v, setV] = useState(new Date(2025, 2, 12)); const p = <div style={{ width: 320 }}><DatePicker label="Due date" value={v} onChange={setV} /></div>; return open ? <DpOpen>{p}</DpOpen> : <div style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}>{p}</div>; }

const drpToday = new Date(2025, 2, 20);
const drpPresets = defaultDateRangePresets.map(p => ({ label: p.label, range: () => p.range(drpToday) }));
const drpStyle = <style>{".drp [data-date]:focus-visible > span { background: transparent !important; }"}</style>;
function DateRangePickers() {
  const [a, setA] = useState({ start: new Date(2025, 2, 3), end: new Date(2025, 2, 10) }), [b, setB] = useState(null), [c, setC] = useState({ start: new Date(2025, 1, 24), end: new Date(2025, 2, 9) });
  return <div className="page" style={{ gap: 24, alignItems: "flex-start" }}>
    <DateRangePicker value={a} onChange={setA} presets={drpPresets} />
    <DateRangePicker value={b} onChange={setB} presets={drpPresets} />
    <DateRangePicker value={c} onChange={setC} presets={drpPresets} />
  </div>;
}
function DrpScene({ open }) {
  const ref = useRefMs(null);
  const [v, setV] = useState({ start: new Date(2025, 2, 3), end: new Date(2025, 2, 10) });
  useEffectMs(() => { if (open) ref.current?.querySelector("button[aria-haspopup]")?.click(); }, []);
  return <div ref={ref} className="drp" style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}>{drpStyle}<DateRangePicker value={v} onChange={setV} presets={drpPresets} /></div>;
}

function TimePickers() {
  const [a, setA] = useState("09:00"), [b, setB] = useState("17:30");
  return <div className="page" style={{ gap: 24, width: 368 }}>
    <TimePicker label="Start time" value={a} onChange={setA} />
    <TimePicker label="End time" value={b} onChange={setB} format="24h" description="Shown in your local time zone." />
    <TimePicker label="Locked" value="12:00" disabled />
  </div>;
}
function TpScene({ open }) {
  const ref = useRefMs(null);
  const [v, setV] = useState("09:00");
  useEffectMs(() => { if (open) ref.current?.querySelector("button[aria-haspopup]")?.click(); }, []);
  return <div ref={ref} style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 320 }}><TimePicker label="Start time" value={v} onChange={setV} /></div></div>;
}

function TagInputs() {
  return <div className="page" style={{ gap: 24, width: 368 }}>
    <TagInput label="Topics" defaultValue={["Design", "Motion", "Research"]} description="Press Enter to add a topic." />
    <TagInput label="Labels" />
  </div>;
}
const tagBase = ["Design", "Motion", "Research"];
const TagScene = ({ value }) => <div style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 320 }}><TagInput label="Topics" value={value} /></div></div>;

const msOptions = [{ value: "design", label: "Design" }, { value: "engineering", label: "Engineering" }, { value: "marketing", label: "Marketing" }, { value: "sales", label: "Sales" }, { value: "legal", label: "Legal", disabled: true }];
function MultiSelects() {
  return <div className="page" style={{ gap: 24, width: 368 }}>
    <MultiSelect label="Teams" options={msOptions} defaultValue={["design", "engineering", "sales"]} description="Pick every team that should see this." />
    <MultiSelect label="Reviewers" options={msOptions} />
    <MultiSelect label="Locked" options={msOptions} defaultValue={["marketing"]} disabled />
  </div>;
}
function MsScene({ open, value }) {
  const ref = useRefMs(null);
  useEffectMs(() => { if (open) ref.current?.querySelector("button[aria-haspopup]")?.click(); }, []);
  return <div ref={ref} style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 320 }}>{value ? <MultiSelect label="Teams" options={msOptions} value={value} /> : <MultiSelect label="Teams" options={msOptions} defaultValue={["design"]} />}</div></div>;
}

const cbOptions = [{ value: "react", label: "React" }, { value: "vue", label: "Vue" }, { value: "svelte", label: "Svelte" }, { value: "solid", label: "Solid" }, { value: "angular", label: "Angular", disabled: true }, { value: "preact", label: "Preact" }];
function Comboboxes() {
  return <div className="page" style={{ gap: 24, width: 368 }}>
    <Combobox label="Framework" options={cbOptions} defaultValue="react" description="Type to filter the list." />
    <Combobox label="Fallback" options={cbOptions} />
    <Combobox label="Locked" options={cbOptions} defaultValue="vue" disabled />
  </div>;
}
function CbScene({ open, value }) {
  const ref = useRefMs(null);
  useEffectMs(() => { if (open) ref.current?.querySelector("input")?.focus(); }, []);
  return <div ref={ref} style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 320 }}>{value !== undefined ? <Combobox label="Framework" options={cbOptions} value={value} /> : <Combobox label="Framework" options={cbOptions} defaultValue="react" />}</div></div>;
}

function MoneyInputs() {
  return <div className="page" style={{ gap: 24, width: 368 }}>
    <MoneyInput label="Amount" defaultValue={125000} description="Sent the same business day." />
    <MoneyInput label="Budget" defaultCurrency="EUR" min={1000} max={500000} />
    <MoneyInput label="Locked" defaultValue={4200} currencies={["JPY"]} defaultCurrency="JPY" disabled quickAdd={[]} />
  </div>;
}
function MiScene({ open, value, max }) {
  const ref = useRefMs(null);
  useEffectMs(() => { if (open) ref.current?.querySelector("button[aria-haspopup]")?.click(); }, []);
  return <div ref={ref} style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 360 }}>{value !== undefined ? <MoneyInput label="Amount" value={value} max={max} /> : <MoneyInput label="Amount" defaultValue={12000} max={max} />}</div></div>;
}

function PhoneInputs() {
  return <div className="page" style={{ gap: 24, width: 368 }}>
    <PhoneInput label="Phone" defaultValue="+14155550132" description="We text a code to this number." />
    <PhoneInput label="Mobile" defaultCountry="GB" />
    <PhoneInput label="Locked" defaultValue="+33612345678" disabled />
  </div>;
}
function PiScene({ open, value }) {
  const ref = useRefMs(null);
  useEffectMs(() => { if (open) ref.current?.querySelector("button[aria-haspopup]")?.click(); }, []);
  return <div ref={ref} style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 360 }}>{value !== undefined ? <PhoneInput label="Phone" value={value} /> : <PhoneInput label="Phone" defaultValue="+14155550132" />}</div></div>;
}

function ScrubInputs() {
  return <div className="page" style={{ gap: 12, width: 328 }}>
    <ScrubInput label="W" defaultValue={320} unit="px" min={0} max={1200} resetValue={320} />
    <ScrubInput label="Opacity" defaultValue={64} unit="%" min={0} max={100} />
    <ScrubInput label="Rotate" defaultValue={45} unit="°" min={0} max={360} wrap />
    <ScrubInput label="X" defaultValue={24} units={["px", "%"]} size="sm" />
    <ScrubInput label="Y" defaultValue={12} unit="px" disabled />
  </div>;
}
function SiScene({ value, defaultValue = 64, units }) {
  return <div style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 280 }}>
    {units ? <ScrubInput label="X" defaultValue={24} units={units} pointerLock={false} />
      : value !== undefined ? <ScrubInput label="Opacity" value={value} unit="%" min={0} max={100} pointerLock={false} />
      : <ScrubInput label="Opacity" defaultValue={defaultValue} unit="%" min={0} max={100} pointerLock={false} />}
  </div></div>;
}

const MN_PEOPLE = [
  { id: "ada", name: "Ada Lovelace", role: "Engineering lead" },
  { id: "grace", name: "Grace Hopper", role: "Compiler team" },
  { id: "alan", name: "Alan Turing", role: "Research" },
  { id: "katherine", name: "Katherine Johnson", role: "Flight analysis" },
  { id: "margaret", name: "Margaret Hamilton", role: "Apollo software" },
  { id: "linus", name: "Linus Torvalds", role: "Kernel" },
];
const MN_CHANNELS = [
  { id: "design", name: "design", description: "Critiques and reviews", members: 24 },
  { id: "engineering", name: "engineering", description: "Builds, releases, incidents", members: 112 },
  { id: "launch", name: "launch", description: "Launch week planning", members: 18 },
  { id: "random", name: "random", members: 230 },
];
const MN_TEXT = "Thanks @Ada Lovelace, can you post in #design?";
const MN_VALUE = { text: MN_TEXT, mentions: [
  { kind: "person", id: "ada", label: "Ada Lovelace", start: 7, end: 20 },
  { kind: "channel", id: "design", label: "design", start: 38, end: 45 },
] };
function MentionInputs() {
  return <div className="page" style={{ gap: 16, width: 408 }}>
    <MentionInput aria-label="Comment" people={MN_PEOPLE} channels={MN_CHANNELS} defaultValue={MN_VALUE} />
    <MentionInput aria-label="Reply" people={MN_PEOPLE} channels={MN_CHANNELS} placeholder="Write a reply, @ to mention" />
    <MentionInput aria-label="Note" people={MN_PEOPLE} channels={MN_CHANNELS} placeholder="Add a note" minRows={3} />
    <MentionInput aria-label="Locked" people={MN_PEOPLE} defaultValue={{ text: "Read only", mentions: [] }} disabled />
  </div>;
}
function MnScene({ base, typed }) {
  // Types like a person: React's onSelect does not run for a programmatic focus, so only input moves the caret.
  const ref = useRefMs(null);
  useEffectMs(() => { const area = ref.current?.querySelector("textarea"); if (area) { area.focus(); area.setSelectionRange(area.value.length, area.value.length); } }, []);
  useEffectMs(() => { if (typed) document.execCommand("insertText", false, typed); }, [typed]);
  return <div ref={ref} style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 360 }}>
    <MentionInput aria-label="Comment" people={MN_PEOPLE} channels={MN_CHANNELS} defaultValue={{ text: base, mentions: [] }} />
  </div></div>;
}

const CP_SWATCHES = [{ id: "s1", color: "#E11D48" }, { id: "s2", color: "#F59E0B" }, { id: "s3", color: "#10B981" }, { id: "s4", color: "#2F6BFF" }];
function ColorPickers() {
  return <div className="page" style={{ gap: 16, alignItems: "flex-start" }}>
    <ColorPicker label="Accent" defaultValue="#2F6BFF" />
    <ColorPicker label="Overlay" defaultValue="#11182780" />
    <ColorPicker label="Brand" defaultValue="#E11D48" />
  </div>;
}
function CpScene({ open, value, swatches }) {
  const ref = useRefMs(null);
  useEffectMs(() => { if (open) ref.current?.querySelector("button[aria-haspopup]")?.click(); }, []);
  return <div ref={ref} style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}>
    {value !== undefined ? <ColorPicker label="Accent" value={value} defaultSwatches={swatches ? CP_SWATCHES : undefined} />
      : <ColorPicker label="Accent" defaultValue="#2F6BFF" defaultSwatches={swatches ? CP_SWATCHES : undefined} />}
  </div>;
}

const SR_KEYS = { shift: { key: "Shift", code: "ShiftLeft" }, meta: { key: "Meta", code: "MetaLeft" }, k: { key: "k", code: "KeyK" }, w: { key: "w", code: "KeyW" } };
/** Presses keys on the recorder like a keyboard: "meta+shift+k" holds ⌘ and ⇧ and presses K. */
function srPress(target, chord) {
  const parts = chord.split("+");
  const mods = { metaKey: parts.includes("meta"), shiftKey: parts.includes("shift"), altKey: parts.includes("alt"), ctrlKey: parts.includes("ctrl") };
  const key = SR_KEYS[parts[parts.length - 1]];
  target.dispatchEvent(new KeyboardEvent("keydown", { ...key, ...mods, bubbles: true, cancelable: true }));
}
const SR_LIST = [
  { label: "General", items: [{ label: "Command menu", shortcut: "mod+k" }, { label: "Search", shortcut: "mod+f" }, { label: "Settings", shortcut: "mod+," }] },
  { label: "Editing", items: [{ label: "Paste as plain text", shortcut: "mod+shift+v" }, { label: "Duplicate line", shortcut: "alt+shift+down" }, { label: "Toggle sidebar", shortcut: "mod+b" }] },
];
function ShortcutRecorders() {
  return <div className="page" style={{ gap: 20, alignItems: "stretch", width: 320 }}>
    <ShortcutRecorder label="Command menu" platform="mac" defaultValue="mod+k" />
    <ShortcutRecorder label="Quick search" platform="mac" description="Works anywhere in the app" />
    <div style={{ display: "flex", gap: 12, alignItems: "center" }}><ShortcutKeys shortcut="mod+shift+p" platform="mac" /><ShortcutKeys shortcut="ctrl+alt+delete" platform="other" size="sm" /></div>
  </div>;
}
function SrScene({ value, record, pre, keys, defaultValue }) {
  const ref = useRefMs(null);
  const btn = () => ref.current?.querySelector("button[aria-pressed]");
  useEffectMs(() => { if (record) { btn()?.focus(); btn()?.click(); } if (pre) setTimeout(() => srPress(btn(), pre), 60); }, []);
  useEffectMs(() => { if (keys) srPress(btn(), keys); }, [keys]);
  return <div ref={ref} style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 320 }}>
    {value !== undefined ? <ShortcutRecorder label="Command menu" platform="mac" value={value} onValueChange={() => {}} />
      : <ShortcutRecorder label="Command menu" platform="mac" defaultValue={defaultValue ?? null} />}
  </div></div>;
}
function SlScene({ hold, query }) {
  const ref = useRefMs(null);
  useEffectMs(() => { if (hold) window.dispatchEvent(new KeyboardEvent("keydown", { key: "Meta", code: "MetaLeft", metaKey: true })); }, [hold]);
  useEffectMs(() => { if (query) { ref.current?.querySelector("input")?.focus(); document.execCommand("insertText", false, query); } }, [query]);
  return <div ref={ref} style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 320 }}>
    <ShortcutList groups={SR_LIST} platform="mac" />
  </div></div>;
}

const ieWait = (ms, fail) => () => new Promise((resolve, reject) => setTimeout(() => (fail ? reject(new Error("offline")) : resolve()), ms));
const ieValidate = text => text ? null : "Name can’t be empty";
function InlineEdits() {
  return <div className="page" style={{ gap: 16, width: 380 }}>
    <InlineEdit label="Project name" value="Northwind launch" onSave={() => {}} validate={ieValidate} />
    <InlineEdit label="Description" variant="body" multiline value="A quieter onboarding for teams moving over from spreadsheets." onSave={() => {}} />
    <InlineEdit label="Owner" variant="body" value="" placeholder="Add an owner" onSave={() => {}} />
  </div>;
}
/** Opens the editor like a keyboard does, then puts the caret at the end and types or replaces the draft. */
function IeScene({ edit, draft, typed, escape, fail, multiline, value = "Northwind launch" }) {
  const ref = useRefMs(null);
  useEffectMs(() => {
    if (!edit) return;
    ref.current?.querySelector("button")?.click();
    setTimeout(() => {
      const field = ref.current?.querySelector("input, textarea");
      if (!field) return;
      if (draft !== undefined) { field.select(); if (draft) document.execCommand("insertText", false, draft); else document.execCommand("delete"); }
      field.setSelectionRange(field.value.length, field.value.length);
    }, 30);
  }, []);
  useEffectMs(() => { if (typed) document.execCommand("insertText", false, typed); }, [typed]);
  useEffectMs(() => { if (escape) ref.current?.querySelector("input, textarea")?.dispatchEvent(new KeyboardEvent("keydown", { key: "Escape", bubbles: true, cancelable: true })); }, [escape]);
  return <div ref={ref} style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 360 }}>
    {multiline ? <InlineEdit label="Description" variant="body" multiline value={value} onSave={ieWait(200, fail)} />
      : <InlineEdit label="Project name" value={value} onSave={ieWait(200, fail)} validate={ieValidate} />}
  </div></div>;
}
const IE_BODY = "A quieter onboarding for teams moving over.";

function PasswordStrengths() {
  return <div className="page" style={{ gap: 28, width: 380 }}>
    <PasswordStrength label="New password" placeholder="At least 12 characters" />
    <PasswordStrength label="Confirm" defaultValue="Tr0ub4dor&3x" />
  </div>;
}
function PwScene({ value, error, revealed }) {
  return <div style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 320 }}>
    {value === undefined ? <PasswordStrength label="New password" defaultValue="Tr0ub4dor&3x" /> : <PasswordStrength label="New password" value={value} onValueChange={() => {}} error={error} revealed={revealed} />}
  </div></div>;
}

const RC_PLANS = [
  { value: "starter", label: "Starter", description: "For side projects and trying things out.", meta: "$0" },
  { value: "pro", label: "Pro", description: "Unlimited projects and priority support.", meta: "$12" },
  { value: "team", label: "Team", description: "Shared workspaces with roles.", meta: "$29" },
  { value: "enterprise", label: "Enterprise", description: "SSO and audit logs.", meta: "Custom", disabled: true, disabledReason: "Contact sales to enable." },
];
const RC_SHIPPING = [
  { value: "standard", label: "Standard", description: "3–5 business days", meta: "Free" },
  { value: "express", label: "Express", description: "Next business day", meta: "$9" },
  { value: "pickup", label: "Store pickup", description: "Ready in two hours", meta: "Free", disabled: true, disabledReason: "Not available in your area" },
];
function RadioCardsPage() {
  return <div className="page" style={{ gap: 32, width: 380 }}>
    <RadioCards options={RC_PLANS} defaultValue="pro" />
    <RadioCards options={RC_SHIPPING} layout="list" defaultValue="standard" />
  </div>;
}
function RcScene({ list, value, defaultValue }) {
  return <div style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 380 }}>
    {value === undefined ? <RadioCards options={list ? RC_SHIPPING : RC_PLANS} layout={list ? "list" : "grid"} defaultValue={defaultValue} />
      : <RadioCards options={list ? RC_SHIPPING : RC_PLANS} layout={list ? "list" : "grid"} value={value} onValueChange={() => {}} />}
  </div></div>;
}

export const pages = { controls: Controls, stepper: Steps, slider: Sliders, rating: Ratings, chips: Chips, number: Numbers, themeswitch: ThemeSwitches, otp: Otps, hold: Holds, action: Actions, swap: Swaps, iconmorph: IconMorphs, buttongroup: ButtonGroups, confirm: Confirms, morphselect: MorphSelects, expandingsearch: ExpandingSearches, expandingbuttongroup: ExpandingButtonGroups, floatingbuttongroup: FloatingButtonGroups, elasticslider: ElasticSliders, rulerslider: RulerSliders, rangehistogram: RangeHistograms, calendar: Calendars, datepicker: DatePickers, daterangepicker: DateRangePickers, timepicker: TimePickers, taginput: TagInputs, multiselect: MultiSelects, combobox: Comboboxes, moneyinput: MoneyInputs, phoneinput: PhoneInputs, scrubinput: ScrubInputs, mentioninput: MentionInputs, colorpicker: ColorPickers, shortcutrecorder: ShortcutRecorders, inlineedit: InlineEdits, passwordstrength: PasswordStrengths, radiocards: RadioCardsPage, shortcutlist: () => <div className="page"><SlScene /></div> };
export const scenes = {
  "rc-grid": ({ changed }) => <RcScene value={changed ? "team" : "starter"} />,
  "rc-back": ({ changed }) => <RcScene value={changed ? "pro" : "team"} />,
  "rc-first": ({ changed }) => <RcScene value={changed ? "pro" : null} />,
  "rc-list": ({ changed }) => <RcScene list value={changed ? "express" : "standard"} />,
  "rc-press": () => <RcScene list defaultValue="standard" />,
  "pw-type": ({ changed }) => <PwScene value={changed ? "abcdefgh" : "abc"} />,
  "pw-strong": ({ changed }) => <PwScene value={changed ? "Abcdefgh12!x" : "Abcdefgh"} />,
  "pw-clear": ({ changed }) => <PwScene value={changed ? "" : "Abcdefgh12!x"} />,
  "pw-roll": ({ changed }) => <PwScene value={changed ? "abcd" : "a"} />,
  "pw-reveal": () => <PwScene />,
  "pw-shown": ({ changed }) => <PwScene value="Tr0ub4dor&3x" revealed={changed} />,
  "pw-error": ({ changed }) => <PwScene value="Abcdefgh12!x" error={changed ? "You used this password before. Pick a new one." : undefined} />,
  "ie-edit": () => <IeScene />,
  "ie-type": ({ changed }) => <IeScene edit typed={changed ? " beta" : null} />,
  "ie-save": () => <IeScene edit draft="Northwind relaunch" />,
  "ie-fail": () => <IeScene edit draft="Northwind relaunch" fail />,
  "ie-invalid": () => <IeScene edit draft="" />,
  "ie-cancel": ({ changed }) => <IeScene edit draft="Northwind relaunch" escape={changed} />,
  "ie-multi": ({ changed }) => <IeScene edit multiline value={IE_BODY} typed={changed ? " Imports keep their history." : null} />,
  "ie-value": ({ changed }) => <IeScene value={changed ? "Northwind relaunch" : "Northwind launch"} />,
  "sr-record": () => <SrScene />,
  "sr-chord": ({ changed }) => <SrScene record keys={changed ? "meta+shift" : null} />,
  "sr-commit": ({ changed }) => <SrScene record pre="meta+shift" keys={changed ? "meta+shift+k" : null} />,
  "sr-conflict": ({ changed }) => <SrScene record defaultValue="mod+k" keys={changed ? "meta+w" : null} />,
  "sr-nudge": ({ changed }) => <SrScene record keys={changed ? "k" : null} />,
  "sr-clear": () => <SrScene defaultValue="mod+shift+k" />,
  "sr-change": ({ changed }) => <SrScene value={changed ? "mod+shift+k" : "mod+k"} />,
  "sl-hold": ({ changed }) => <SlScene hold={changed} />,
  "sl-search": ({ changed }) => <SlScene query={changed ? "pa" : null} />,
  "cp-open": () => <CpScene />,
  "cp-area": () => <CpScene open swatches />,
  "cp-hue": () => <CpScene open swatches />,
  "cp-format": () => <CpScene open swatches />,
  "cp-swatch": () => <CpScene open swatches />,
  "cp-grade": ({ changed }) => <CpScene open swatches value={changed ? "#FDE68A" : "#2F6BFF"} />,
  "mn-open": ({ changed }) => <MnScene base="Ping " typed={changed ? "@" : null} />,
  "mn-filter": ({ changed }) => <MnScene base="Ping " typed={changed ? "gr" : "@"} />,
  "mn-channel": ({ changed }) => <MnScene base="Shipping to " typed={changed ? "#" : null} />,
  "mn-pick": () => <MnScene base="Ping " typed="@" />,
  "mn-hover": () => <MnScene base="Ping " typed="@" />,
  "si-drag": () => <SiScene />,
  "si-strain": () => <SiScene defaultValue={90} />,
  "si-change": ({ changed }) => <SiScene value={changed ? 80 : 20} />,
  "si-unit": () => <SiScene units={["px", "%"]} />,
  "pi-open": () => <PiScene />,
  "pi-pick": () => <PiScene open />,
  "pi-type": ({ changed }) => <PiScene value={changed ? "+1415555" : "+1415"} />,
  "pi-valid": ({ changed }) => <PiScene value={changed ? "+14155550132" : "+1415555013"} />,
  "pi-country": ({ changed }) => <PiScene value={changed ? "+447400123456" : "+14155550132"} />,
  "mi-chip": () => <MiScene />,
  "mi-menu": () => <MiScene />,
  "mi-pick": () => <MiScene open />,
  "mi-change": ({ changed }) => <MiScene value={changed ? 9876500 : 125000} />,
  "mi-limit": () => <MiScene max={14000} />,
  "cb-open": () => <CbScene />,
  "cb-pick": () => <CbScene open />,
  "cb-change": ({ changed }) => <CbScene value={changed ? "svelte" : "react"} />,
  "cb-clear": ({ changed }) => <CbScene value={changed ? "" : "react"} />,
  "mss-open": () => <MsScene />,
  "mss-toggle": () => <MsScene open />,
  "mss-more": ({ changed }) => <MsScene value={changed ? ["design", "engineering", "sales"] : ["design", "engineering"]} />,
  "mss-clear": ({ changed }) => <MsScene value={changed ? [] : ["design", "engineering"]} />,
  "tag-add": ({ changed }) => <TagScene value={changed ? [...tagBase, "Prototype"] : tagBase} />,
  "tag-remove": ({ changed }) => <TagScene value={changed ? ["Design", "Research"] : tagBase} />,
  "tag-pick": () => <div style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex", "--focus-outline": "transparent" }}><div style={{ width: 320 }}><TagInput label="Topics" defaultValue={tagBase} /></div></div>,
  "tp-open": () => <TpScene />,
  "tp-pick": () => <TpScene open />,
  "tp-change": ({ changed }) => <div style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex" }}><div style={{ width: 320 }}><TimePicker label="Start time" value={changed ? "08:15" : "09:00"} /></div></div>,
  "drp-open": () => <DrpScene />,
  "drp-pick": () => <DrpScene open />,
  "drp-preset": () => <DrpScene open />,
  "drp-next": () => <DrpScene open />,
  "drp-apply": () => <DrpScene open />,
  "drp-compact": () => <DrpScene />,
  "drp-change": ({ changed }) => <div style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex" }}><DateRangePicker value={changed ? { start: new Date(2025, 2, 14), end: new Date(2025, 3, 2) } : { start: new Date(2025, 2, 3), end: new Date(2025, 2, 10) }} presets={drpPresets} /></div>,
  "dp-open": () => <DpPick />,
  "dp-pick": () => <DpPick open />,
  "dp-change": ({ changed }) => <div style={{ alignSelf: "start", justifySelf: "start", padding: 24, display: "flex" }}><div style={{ width: 320 }}><DatePicker label="Due date" value={changed ? new Date(2025, 3, 3) : new Date(2025, 2, 12)} onChange={() => {}} /></div></div>,
  "cal-pick": () => <CalPick />,
  "cal-next": () => <CalPick />,
  "cal-month": ({ changed }) => <div style={{ width: 328 }}><Calendar value={new Date(2025, 2, 12)} month={changed ? new Date(2025, 3, 1) : new Date(2025, 2, 1)} onChange={() => {}} /></div>,
  "hs-set": ({ changed }) => <div style={{ width: 320 }}><RangeHistogramSlider label="Price" data={hsData} min={0} max={1000} step={10} value={changed ? [300, 600] : [200, 700]} onValueChange={() => {}} format={hsMoney} /></div>,
  "hs-press": () => <div style={{ width: 320, "--focus-outline": "transparent" }}><RangeHistogramSlider label="Price" data={hsData} min={0} max={1000} step={10} defaultValue={[200, 700]} format={hsMoney} /></div>,
  "rs-set": ({ changed }) => <div style={{ width: 320 }}><RulerSlider label="Height" value={changed ? 182 : 170} onValueChange={() => {}} min={100} max={220} unit="cm" /></div>,
  "rs-grow": ({ changed }) => <div style={{ width: 320 }}><RulerSlider label="Weight" value={changed ? 100.5 : 99.5} onValueChange={() => {}} min={0} max={200} step={0.5} unit="kg" /></div>,
  "rs-tap": () => <div style={{ width: 320, "--focus-outline": "transparent" }}><RulerSlider label="Height" defaultValue={170} min={100} max={220} unit="cm" /></div>,
  "el-set": ({ changed }) => <div style={{ width: 320 }}><ElasticSlider label="Volume" value={changed ? 80 : 20} onValueChange={() => {}} /></div>,
  "el-press": () => <div style={{ width: 320, "--focus-outline": "transparent" }}><ElasticSlider label="Volume" defaultValue={20} /></div>,
  "el-detent": () => <div style={{ width: 320, "--focus-outline": "transparent" }}><ElasticSlider label="Volume" defaultValue={20} marks={[25, 50, 75]} /></div>,
  "fbg-hover": () => <div style={fbgTop}><FloatingButtonGroup label="Document" items={fbgDoc} /></div>,
  "fbg-press": () => <div style={fbgTop}><FloatingButtonGroup label="Document" items={fbgDoc} /></div>,
  "fbg-format": () => <div style={fbgTop}><FloatingButtonGroup label="Format" items={fbgFormat} iconOnly variant="floating" /></div>,
  "fbg-vertical": () => <div style={fbgTop}><FloatingButtonGroup label="Item" items={fbgVert} orientation="vertical" /></div>,
  "ebg-hover": () => <div style={ebgTop}><ExpandingButtonGroup label="Message actions" items={ebgItems()} /></div>,
  "ebg-done": () => <div style={ebgTop}><ExpandingButtonGroup label="Message actions" items={ebgItems()} /></div>,
  "ebg-danger": () => <div style={ebgTop}><ExpandingButtonGroup label="Message actions" items={ebgItems()} /></div>,
  "es-open": () => <div style={esLane}><ExpandingSearch label="Search projects and docs" items={esItems} suggestions={esRecent} /></div>,
  "es-type": ({ changed }) => <div style={esLane}><EsOpen query={changed ? "d" : ""} /></div>,
  "es-refine": ({ changed }) => <div style={esLane}><EsOpen query={changed ? "de" : "d"} /></div>,
  "es-empty": ({ changed }) => <div style={esLane}><EsOpen query={changed ? "dez" : "de"} /></div>,
  "es-choose": () => <div style={esLane}><EsOpen /></div>,
  "ms-open": () => <div style={msTop}><MorphSelect label="Timezone" items={msTz} defaultValue="lisbon" /></div>,
  "ms-close": () => <div style={msTop}><MsOpen><MorphSelect label="Timezone" items={msTz} defaultValue="lisbon" /></MsOpen></div>,
  "ms-pick": () => <div style={msTop}><MsOpen><MorphSelect label="Status" items={msStatus} defaultValue="todo" /></MsOpen></div>,
  "ms-groups": () => <div style={msTop}><MsOpen><MorphSelect label="Region" items={msGroups} /></MsOpen></div>,
  "ms-search": () => <div style={msTop}><MorphSelect label="City" items={msCities} defaultValue="oslo" maxListHeight={600} /></div>,
  "confirm-open": () => <ConfirmMorph label="Delete project" icon={bgIcon(TrashIcon)} {...noTimeout} />,
  "confirm-done": ({ changed }) => <ConfirmMorph label="Delete project" state={changed ? "done" : "confirming"} onUndo={() => {}} {...noTimeout} />,
  "confirm-pending": ({ changed }) => <ConfirmMorph label="Delete project" state={changed ? "pending" : "confirming"} {...noTimeout} />,
  "confirm-shrink": ({ changed }) => <ConfirmMorph label="Delete project" icon={bgIcon(TrashIcon)} state={changed ? "idle" : "confirming"} {...noTimeout} />,
  "confirm-count": () => <ConfirmMorph label="Delete project" defaultState="confirming" confirmMode="countdown" {...noTimeout} />,
  "confirm-hold": () => <ConfirmMorph label="Delete project" defaultState="confirming" confirmMode="hold" {...noTimeout} />,
  "bg-swap": ({ changed }) => <ButtonGroup label="Document" items={bgDoc(changed)} />,
  "bg-hover": () => <ButtonGroup label="Document" items={bgDoc(false)} menu={bgMenu} />,
  "bg-press": () => <ButtonGroup label="Document" items={bgDoc(false)} menu={bgMenu} />,
  "bg-menu": () => <div style={{ alignSelf: "start", justifySelf: "end", padding: 12 }}><ButtonGroup label="Document" items={bgDoc(false)} menu={bgMenu} /></div>,
  "icon-morph": ({ changed }) => <MorphRow on={changed} />,
  "icon-morph-back": ({ changed }) => <MorphRow on={!changed} />,
  "swap-follow": ({ changed }) => <ActionSwap states={follow} value={changed ? "following" : "follow"} />,
  "swap-fold": () => <ActionSwap states={send} onAction={wait(300)} />,
  "action-run": () => <ActionButton label="Save changes" onAction={wait(200)} resetAfterMs={0} />,
  "hold-done": ({ changed }) => <HoldToConfirm label="Hold to delete project" confirmedLabel="Deleted" confirmed={changed} onConfirm={() => {}} />,
  "hold-press": () => <HoldToConfirm label="Hold to delete project" tone="danger" onConfirm={() => {}} />,
  "otp-paste": ({ changed }) => <OtpInput label="Code" value={changed ? "482193" : ""} />,
  "otp-error": ({ changed }) => <OtpInput label="Code" value="482193" error={changed ? "That code has expired." : undefined} />,
  "theme-switch": ({ changed }) => <div style={{ display: "flex", gap: 12 }}><ThemeSwitch theme={changed ? "dark" : "light"} onThemeChange={() => {}} /><ThemeSwitch theme={changed ? "dark" : "light"} iconOnly onThemeChange={() => {}} /></div>,
  "number-roll": ({ changed }) => <div style={{ width: 240 }}><NumberField label="Budget" value={changed ? 1000 : 950} onValueChange={() => {}} step={50} prefix="$" /></div>,
  "number-seats": ({ changed }) => <div style={{ width: 240 }}><NumberField label="Seats" value={changed ? 2 : 1} onValueChange={() => {}} min={1} max={10} suffix={seats} /></div>,
  "number-limit": () => { const [v, setV] = useState(10); return <div style={{ width: 240 }}><NumberField label="Seats" value={v} onValueChange={setV} min={1} max={10} /></div>; },
  "chip-toggle": ({ changed }) => <div style={{ width: 340 }}><ChipGroup label="Topics" options={topics.slice(0, 6)} value={changed ? ["design", "engineering", "sales"] : ["design"]} onValueChange={() => {}} /></div>,
  "chip-more": () => { const [v, setV] = useState(["research"]); return <div style={{ width: 340 }}><ChipGroup label="Teams" options={topics} value={v} onValueChange={setV} maxVisible={4} /></div>; },
  "rating-set": ({ changed }) => <div style={{ width: 260 }}><Rating label="Overall" value={changed ? 4 : 2} onChange={() => {}} /></div>,
  "rating-down": ({ changed }) => <div style={{ width: 260 }}><Rating label="Overall" value={changed ? 1 : 4} onChange={() => {}} /></div>,
  "rating-click": () => { const [v, setV] = useState(2); return <div style={{ width: 260 }}><Rating label="Overall" value={v} onChange={setV} /></div>; },
  "slider-set": ({ changed }) => <div style={{ width: 320 }}><Slider label="Volume" value={changed ? 80 : 20} onValueChange={() => {}} /></div>,
  "slider-press": () => { const [v, setV] = useState(20); return <div style={{ width: 320 }}><Slider label="Volume" value={v} onValueChange={setV} /></div>; },
  "slider-roll": ({ changed }) => <div style={{ width: 320 }}><Slider label="Price" value={changed ? [1000, 2400] : [950, 2600]} onValueChange={() => {}} min={0} max={5000} step={50} format={money} /></div>,
  "stepper-next": ({ changed }) => <div style={{ width: 560 }}><Stepper steps={steps} current={changed ? 2 : 1} /></div>,
  "stepper-jump": ({ changed }) => <div style={{ width: 260 }}><Stepper steps={steps} current={changed ? 3 : 0} orientation="vertical" /></div>,
  "stepper-error": ({ changed }) => <div style={{ width: 260 }}><Stepper steps={changed ? stepsErr : steps} current={2} orientation="vertical" /></div>,
  "copy": () => <CopyButton value="arc" label="Copy model id" />,
  "copy-icon": () => <CopyButton value="arc" iconOnly />,
  "tabs-switch": ({ changed }) => <div style={{ width: 520, minHeight: 200 }}><TabsDemo value={changed ? "analytics" : "overview"} onValueChange={() => {}} /></div>,
  "tabs-back": ({ changed }) => <div style={{ width: 520, minHeight: 200 }}><TabsDemo value={changed ? "overview" : "analytics"} onValueChange={() => {}} /></div>,
  "toggle-single": ({ changed }) => <ToggleGroup label="Range" value={changed ? "month" : "day"} onValueChange={() => {}}>{["Day", "Week", "Month"].map(v => <ToggleGroupItem key={v} value={v.toLowerCase()}>{v}</ToggleGroupItem>)}</ToggleGroup>,
  "toggle-multi": ({ changed }) => <Format multiple value={changed ? ["bold", "italic", "underline"] : ["bold", "underline", "code"]} onValueChange={() => {}} />,
  "billing": ({ changed }) => <div style={{ display: "flex", flexDirection: "column", gap: 20, alignItems: "flex-start" }}>
    <BillingToggle value={changed ? "yearly" : "monthly"} onValueChange={() => {}} options={billing} />
    <BillingPrice amount={changed ? 19 : 24} was={changed ? 24 : undefined} period={changed ? "per month, billed yearly" : "per month"} />
  </div>,
};
