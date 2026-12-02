import { useState } from "react";
import { Check as CheckIcon, Sparkles } from "lucide-react";
import { Checkbox } from "@/registry/components/checkbox/checkbox";
import { RadioGroup } from "@/registry/components/radio-group/radio-group";
import { Progress } from "@/registry/components/progress/progress";
import { Skeleton } from "@/registry/components/skeleton/skeleton";
import { Badge } from "@/registry/components/badge/badge";
import { Avatar } from "@/registry/components/avatar/avatar";
import { AvatarGroup } from "@/registry/components/avatar-group/avatar-group";
import { Breadcrumb } from "@/registry/components/breadcrumb/breadcrumb";
import { Pagination } from "@/registry/components/pagination/pagination";
import { Alert } from "@/registry/components/alert/alert";
import { EmptyState } from "@/registry/components/empty-state/empty-state";

const plans = [{ value: "starter", label: "Starter", description: "For individuals" }, { value: "team", label: "Team", description: "For small teams" }, { value: "scale", label: "Scale" }];
const people = ["Ada Lovelace", "Grace Hopper", "Alan Turing", "Katherine Johnson", "Linus Torvalds", "Margaret Hamilton"].map(name => ({ name }));

function Display() {
  const [plan, setPlan] = useState("team"), [page, setPage] = useState(3);
  return <div className="page" style={{ gap: 24 }}>
    <div className="row" style={{ gap: 0, alignItems: "flex-start" }}><Checkbox defaultChecked label="Email me" description="Product news" /><Checkbox label="Unchecked" /><Checkbox checked="indeterminate" label="Mixed" /></div>
    <RadioGroup label="Plan" options={plans} value={plan} onValueChange={setPlan} />
    <Progress value={64} label="Uploading" showValue />
    <Progress value={100} label="Done" showValue />
    <Skeleton avatar lines={3} />
    <div className="row" style={{ gap: 8 }}>
      <Badge>Neutral</Badge><Badge tone="success" dot>Active</Badge><Badge tone="warning">Pending</Badge><Badge tone="danger" outline>Failed</Badge>
      <Badge tone="info" icon={<Sparkles />}>New</Badge><Badge color="violet" pill size="sm">Beta</Badge><Badge color="teal" size="lg">GET</Badge>
    </div>
    <div className="row" style={{ gap: 12 }}><Avatar name="Ada Lovelace" size="sm" /><Avatar name="Grace Hopper" status="online" /><Avatar name="Alan Turing" size="lg" status="offline" /><AvatarGroup members={people} max={4} /></div>
    <Breadcrumb items={[{ label: "Home", href: "#" }, { label: "Projects", href: "#" }, { label: "Arc" }]} />
    <Pagination page={page} pageCount={12} onPageChange={setPage} />
    <Alert tone="success" title="Changes saved" onDismiss={() => {}}>Your profile is up to date.</Alert>
    <Alert tone="danger" title="Payment failed" />
    <EmptyState title="No projects yet" description="Create a project to start tracking your work." />
  </div>;
}

export const pages = { display: Display };
export const scenes = {
  checkbox: ({ changed }) => <Checkbox checked={changed} label="Email me" />,
  "checkbox-mixed": ({ changed }) => <Checkbox checked={changed ? "indeterminate" : true} label="Email me" />,
  radio: ({ changed }) => <div style={{ width: "100%", alignSelf: "start" }}><RadioGroup label="Plan" options={plans} value={changed ? "scale" : "starter"} onValueChange={() => {}} /></div>,
  progress: ({ changed }) => <div style={{ width: "100%" }}><Progress value={changed ? 100 : 40} label={changed ? "Done" : "Uploading"} showValue /></div>,
  "badge-swap": ({ changed }) => <Badge tone={changed ? "success" : "warning"} dot>{changed ? "Deployed" : "Pending"}</Badge>,
  pagination: ({ changed }) => <Pagination page={changed ? 7 : 3} pageCount={12} onPageChange={() => {}} />,
  "alert-tone": ({ changed }) => <div style={{ width: "100%" }}><Alert tone={changed ? "success" : "warning"} title={changed ? "Back online" : "Connection unstable"}>{changed ? "All changes synced." : "Retrying in a few seconds."}</Alert></div>,
  "breadcrumb-add": ({ changed }) => <div style={{ width: "100%" }}><Breadcrumb items={[{ label: "Home", href: "#" }, { label: "Projects", href: "#" }, ...(changed ? [{ label: "Arc", href: "#" }, { label: "Settings" }] : [{ label: "Arc" }])]} /></div>,
  "avatar-group": ({ changed }) => <AvatarGroup members={changed ? people.slice(0, 3) : people} max={4} />,
};
