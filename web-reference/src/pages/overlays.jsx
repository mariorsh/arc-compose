import Button from "@/registry/components/button/button";
import { Popover, PopoverTrigger, PopoverContent } from "@/registry/components/popover/popover";
import { Tooltip } from "@/registry/components/tooltip/tooltip";
import { Dialog, DialogContent } from "@/registry/components/dialog/dialog";
import { DropdownMenu } from "@/registry/components/dropdown-menu/dropdown-menu";
import { Select } from "@/registry/components/select/select";
import { Pencil, Copy, Archive, Trash2, MapPin } from "lucide-react";
import { HoverCard, HoverCardProfile } from "@/registry/components/hover-card/hover-card";
import { ContextMenu } from "@/registry/components/context-menu/context-menu";
import Toast from "@/registry/components/toast/toast";
import { Drawer, DrawerContent } from "@/registry/components/drawer/drawer";
import { BottomSheet } from "@/registry/components/bottom-sheet/bottom-sheet";
import { ToastStackProvider, ToastStack, useToastStack } from "@/registry/components/toast-stack/toast-stack";
import { useEffect } from "react";
import { CommandPalette } from "@/registry/components/command-palette/command-palette";
import { SplitButton } from "@/registry/components/split-button/split-button";
import { NotificationCenter } from "@/registry/components/notification-center/notification-center";
import { CookieConsent } from "@/registry/components/cookie-consent/cookie-consent";
const notes = [
  { id: "1", title: "Deploy finished", description: "Version 2.4 is live in production.", time: "2m", tone: "success" },
  { id: "2", title: "New comment", time: "14m" },
  { id: "3", title: "Usage at 80%", description: "You are close to your monthly limit.", time: "1h", tone: "warning" },
  { id: "4", title: "Weekly report", time: "Mon", read: true },
];
import { Check as CheckIcon } from "lucide-react";
const splitActions = [{ label: "Copy as Markdown", icon: <Copy size={16} /> }, { label: "Duplicate", icon: <Archive size={16} /> }, { label: "Delete page", icon: <Trash2 size={16} />, destructive: true }];
import { Plus, Settings, Users, Moon, LogOut, Search as SearchIcon } from "lucide-react";
const commands = [
  { id: "new", label: "New project", description: "Start from a template", group: "Projects", icon: <Plus />, shortcut: "⌘ N" },
  { id: "search", label: "Search projects", group: "Projects", icon: <SearchIcon />, shortcut: "⌘ P" },
  { id: "invite", label: "Invite teammates", description: "Share access", group: "Team", icon: <Users /> },
  { id: "theme", label: "Toggle dark mode", group: "Preferences", icon: <Moon />, shortcut: "Shift+D" },
  { id: "settings", label: "Open settings", group: "Preferences", icon: <Settings /> },
  { id: "logout", label: "Log out", group: "Account", icon: <LogOut /> },
];

function StackDemo({ changed }) {
  const api = useToastStack();
  useEffect(() => { api.toast({ type: "success", title: "Deployed to production", description: "Version 2.4 is live.", duration: Infinity }); api.toast({ type: "info", title: "New comment", description: "Ada replied to your note.", duration: Infinity }); }, []);
  useEffect(() => { if (changed) api.toast({ type: "loading", title: "Uploading files", description: "3 of 12 done." }); }, [changed]);
  return <ToastStack />;
}

const menuItems = [{ label: "Rename", icon: <Pencil size={16} /> }, { label: "Duplicate", icon: <Copy size={16} /> }, { label: "Archive", icon: <Archive size={16} /> }, { label: "Delete", icon: <Trash2 size={16} />, destructive: true, separatorBefore: true }];
const regions = [{ value: "eu", label: "Europe (Frankfurt)" }, { value: "us", label: "United States (Virginia)" }, { value: "ap", label: "Asia Pacific (Tokyo)" }, { value: "sa", label: "South America (São Paulo)", disabled: true }];

const note = { margin: 0, fontSize: 14, lineHeight: 1.4, color: "var(--text-secondary)" };

// The dialog is compared open, at rest: Chrome stalls frames for it under virtual time, so its motion is not sampled.
function DialogOpen() { return <div className="stage" style={{ width: "100vw", height: "100vh" }}><Button>Open</Button><Dialog open><DialogContent title="Delete project" description="This permanently removes the project and its files."><p style={note}>Type the project name to confirm.</p></DialogContent></Dialog></div>; }
function DrawerOpen() { return <div className="stage" style={{ width: "100vw", height: "100vh" }}><Button>Open</Button><Drawer open><DrawerContent title="Filters" description="Narrow the list by status and owner."><p style={note}>Show archived projects too.</p></DrawerContent></Drawer></div>; }
function Palette() { return <div className="page"><CommandPalette items={commands} onClose={() => {}} /></div>; }
function Notifications() { return <div className="stage" style={{ width: "100vw", height: "100vh", alignItems: "start", paddingTop: 16, boxSizing: "border-box" }}><NotificationCenter notifications={notes} open onOpenChange={() => {}} /></div>; }
function CookieBar() { try { localStorage.clear(); } catch {} return <CookieConsent storageKey="arc-reference-cookie" />; }
function CookiePanel() { try { localStorage.clear(); } catch {} return <CookieConsent storageKey="arc-reference-cookie" preferencesOpen onPreferencesOpenChange={() => {}} />; }
export const pages = { "cookie-bar": CookieBar, "cookie-panel": CookiePanel, notifications: Notifications, "dialog-open": DialogOpen, "drawer-open": DrawerOpen, "command-palette": Palette };
export const scenes = {
  "split-morph": ({ changed }) => <SplitButton label={changed ? "Copied" : "Copy page"} icon={changed ? <CheckIcon size={16} /> : <Copy size={16} />} actions={splitActions} />,
  "split-menu": () => <div style={{ alignSelf: "start", justifySelf: "end", padding: 12 }}><SplitButton label="Copy page" icon={<Copy size={16} />} actions={splitActions} /></div>,
  "toast-stack": ({ changed }) => <ToastStackProvider><StackDemo changed={changed} /></ToastStackProvider>,
  "bottom-sheet": ({ changed }) => <><Button>Open</Button><BottomSheet open={changed} onOpenChange={() => {}} title="Share" description="Send this project to your team."><p style={note}>Anyone with the link can view it.</p></BottomSheet></>,
  toast: ({ changed }) => <div style={{ width: "100%", padding: 24, boxSizing: "border-box" }}><Toast open={changed} title="Changes saved" description="Your profile is up to date." duration={0} /></div>,
  "hover-card": () => <div style={{ alignSelf: "start", justifySelf: "start", padding: 24 }}><HoverCard openDelay={100} content={<HoverCardProfile name="Ada Lovelace" role="Analyst" bio="Writes the first algorithms meant for a machine." stats={[{ label: "Notes", value: 12 }, { label: "Followers", value: "2.4k" }]} />}><button type="button" style={{ font: "inherit", fontSize: 14, fontWeight: 500, background: "none", border: 0, padding: "4px 2px", color: "var(--accent-strong)" }}>@ada</button></HoverCard></div>,
  "context-menu": () => <div style={{ width: "100%", height: "100%" }}><ContextMenu items={menuItems}><div style={{ height: 300, display: "grid", placeItems: "center", color: "var(--text-muted)", fontSize: 14 }}>Right click anywhere</div></ContextMenu></div>,
  dropdown: () => <div style={{ alignSelf: "start", justifySelf: "end", padding: 24 }}><DropdownMenu label="Options" items={menuItems} /></div>,
  select: () => <div style={{ alignSelf: "start", width: "100%", padding: 24, boxSizing: "border-box" }}><Select label="Region" options={regions} defaultValue="us" description="Where your data is stored." /></div>,
  popover: ({ changed }) => <div style={{ alignSelf: "start", justifySelf: "start", padding: 24 }}><Popover open={changed}><PopoverTrigger asChild><Button variant="secondary">Share</Button></PopoverTrigger><PopoverContent><p style={{ margin: 0, fontSize: 14, fontWeight: 500 }}>Share this project</p><p style={{ ...note, marginTop: 4 }}>Anyone with the link can view it.</p></PopoverContent></Popover></div>,
  tooltip: () => <div style={{ alignSelf: "end", paddingBottom: 20 }}><Tooltip content="Copy to clipboard"><Button variant="secondary">Copy</Button></Tooltip></div>,
  dialog: ({ changed }) => <><Button>Open</Button><Dialog open={changed}><DialogContent title="Delete project" description="This permanently removes the project and its files."><p style={note}>Type the project name to confirm.</p></DialogContent></Dialog></>,
};
