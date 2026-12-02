import Button from "@/registry/components/button/button";
import { Popover, PopoverTrigger, PopoverContent } from "@/registry/components/popover/popover";
import { Tooltip } from "@/registry/components/tooltip/tooltip";
import { Dialog, DialogContent } from "@/registry/components/dialog/dialog";
import { DropdownMenu } from "@/registry/components/dropdown-menu/dropdown-menu";
import { Select } from "@/registry/components/select/select";
import { Pencil, Copy, Archive, Trash2 } from "lucide-react";

const menuItems = [{ label: "Rename", icon: <Pencil size={16} /> }, { label: "Duplicate", icon: <Copy size={16} /> }, { label: "Archive", icon: <Archive size={16} /> }, { label: "Delete", icon: <Trash2 size={16} />, destructive: true, separatorBefore: true }];
const regions = [{ value: "eu", label: "Europe (Frankfurt)" }, { value: "us", label: "United States (Virginia)" }, { value: "ap", label: "Asia Pacific (Tokyo)" }, { value: "sa", label: "South America (São Paulo)", disabled: true }];

const note = { margin: 0, fontSize: 14, lineHeight: 1.4, color: "var(--text-secondary)" };

// The dialog is compared open, at rest: Chrome stalls frames for it under virtual time, so its motion is not sampled.
function DialogOpen() { return <div className="stage" style={{ width: "100vw", height: "100vh" }}><Button>Open</Button><Dialog open><DialogContent title="Delete project" description="This permanently removes the project and its files."><p style={note}>Type the project name to confirm.</p></DialogContent></Dialog></div>; }
export const pages = { "dialog-open": DialogOpen };
export const scenes = {
  dropdown: () => <div style={{ alignSelf: "start", justifySelf: "end", padding: 24 }}><DropdownMenu label="Options" items={menuItems} /></div>,
  select: () => <div style={{ alignSelf: "start", width: "100%", padding: 24, boxSizing: "border-box" }}><Select label="Region" options={regions} defaultValue="us" description="Where your data is stored." /></div>,
  popover: ({ changed }) => <div style={{ alignSelf: "start", justifySelf: "start", padding: 24 }}><Popover open={changed}><PopoverTrigger asChild><Button variant="secondary">Share</Button></PopoverTrigger><PopoverContent><p style={{ margin: 0, fontSize: 14, fontWeight: 500 }}>Share this project</p><p style={{ ...note, marginTop: 4 }}>Anyone with the link can view it.</p></PopoverContent></Popover></div>,
  tooltip: () => <div style={{ alignSelf: "end", paddingBottom: 20 }}><Tooltip content="Copy to clipboard"><Button variant="secondary">Copy</Button></Tooltip></div>,
  dialog: ({ changed }) => <><Button>Open</Button><Dialog open={changed}><DialogContent title="Delete project" description="This permanently removes the project and its files."><p style={note}>Type the project name to confirm.</p></DialogContent></Dialog></>,
};
