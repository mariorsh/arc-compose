import { useState } from "react";
import { Input } from "@/registry/components/input/input";
import { Textarea } from "@/registry/components/textarea/textarea";
import { SearchField } from "@/registry/components/search-field/search-field";
import { PasswordField } from "@/registry/components/password-field/password-field";

function Fields() {
  const [search, setSearch] = useState(""), [filled, setFilled] = useState("button");
  return <div className="page" style={{ gap: 24 }}>
    <Input label="Email" placeholder="you@example.com" description="We never share your email." />
    <Input label="Username" defaultValue="ab" error="Use at least 3 characters." />
    <Input label="Disabled" defaultValue="Read only" disabled />
    <Textarea label="Message" placeholder="Write something…" description="Up to 500 characters." />
    <SearchField label="Search" placeholder="Search components" value={search} onValueChange={setSearch} />
    <SearchField label="Search" value={filled} onValueChange={setFilled} />
    <PasswordField label="Password" defaultValue="hunter2secret" description="At least 8 characters." />
  </div>;
}

export const pages = { fields: Fields };
export const scenes = {
  "field-error": ({ changed }) => <div style={{ width: "100%", alignSelf: "start" }}><Input label="Username" defaultValue="ab" error={changed ? "Use at least 3 characters." : undefined} /></div>,
  "field-count": ({ changed }) => <div style={{ width: "100%", alignSelf: "start" }}><Textarea label="Message" description={changed ? "128 characters left" : "12 characters left"} /></div>,
  "search-clear": ({ changed }) => <div style={{ width: "100%", alignSelf: "start" }}><SearchField label="Search" placeholder="Search components" value={changed ? "button" : ""} onValueChange={() => {}} /></div>,
  "password-toggle": () => <div style={{ width: "100%", alignSelf: "start" }}><PasswordField label="Password" defaultValue="hunter2secret" /></div>,
};
