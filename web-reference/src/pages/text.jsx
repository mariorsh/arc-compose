import { useState } from "react";
import { TextReveal } from "@/registry/components/text-reveal/text-reveal";
import { TextMorph } from "@/registry/components/text-morph/text-morph";
import { InViewTitle } from "@/registry/components/in-view-title/in-view-title";
import { AnimatedCounter } from "@/registry/components/animated-counter/animated-counter";
import { MetricCard } from "@/registry/components/metric-card/metric-card";
import { TextShimmer } from "@/registry/components/text-shimmer/text-shimmer";
import { SlotText } from "@/registry/components/slot-text/slot-text";
import { ExpandableText } from "@/registry/components/expandable-text/expandable-text";
import { Countdown } from "@/registry/components/countdown/countdown";

// Headline style shared with the Compose demos: Geist 600, 28px, line-height 1.1, tracking -0.03em.
const title = { fontFamily: "var(--font-display)", fontSize: 28, fontWeight: 600, lineHeight: 1.1, letterSpacing: "-0.03em", margin: 0 };
const lead = { fontSize: 16, lineHeight: 1.4, margin: 0 };
const NOW = Date.UTC(2026, 11, 2, 12, 0, 0);
const clock = () => NOW;
const LONG = "Arc is a library of components with motion built in. Every item is plain source you own, built on a small set of design tokens, with keyboard support and a reduced motion path for every animation. Install anything or copy the files by hand.";

function Text() {
  return <div className="page" style={{ gap: 28 }}>
    <TextReveal text="Motion that feels considered" className="t" />
    <TextMorph>Published</TextMorph>
    <InViewTitle text="Built for the details" />
    <AnimatedCounter value={12480} label="Downloads" />
    <MetricCard label="Revenue" value={48200} suffix="" context="Compared with last month" change="+12.4%" />
    <TextShimmer active={false}>Generating summary</TextShimmer>
    <SlotText value={12480} style={{ fontSize: 28, fontWeight: 500 }} />
    <ExpandableText>{LONG}</ExpandableText>
    <Countdown target={NOW + 3 * 86400e3 + 4 * 3600e3 + 25 * 60e3 + 9e3} clock={clock} />
    <Countdown variant="compact" target={NOW + 2 * 3600e3 + 5 * 60e3} clock={clock} units={["hours", "minutes", "seconds"]} />
  </div>;
}

export const pages = { text: Text };
export const scenes = {
  "text-morph": ({ changed }) => <TextMorph>{changed ? "Published" : "Publish"}</TextMorph>,
  "text-reveal": ({ changed }) => <div style={{ width: "100%" }}>{changed ? <TextReveal text="Motion that feels considered" /> : null}</div>,
  "inview-blur": ({ changed }) => <div style={{ width: "100%" }}>{changed ? <InViewTitle text="Built for the details" /> : null}</div>,
  "inview-word": ({ changed }) => <div style={{ width: "100%" }}>{changed ? <InViewTitle variant="word" text="Built for the details" /> : null}</div>,
  counter: ({ changed }) => <AnimatedCounter value={changed ? 12480 : 9875} label="Downloads" />,
  "slot-text": ({ changed }) => <SlotText value={changed ? 13095 : 12480} style={{ fontSize: 28, fontWeight: 500 }} />,
  "metric-card": ({ changed }) => <div style={{ width: "100%" }}><MetricCard label="Revenue" value={changed ? 51800 : 48200} context={changed ? "Up from last month" : "Compared with last month"} change={changed ? "+18.1%" : "+12.4%"} /></div>,
  expandable: ({ changed }) => <div style={{ width: "100%", alignSelf: "start" }}><ExpandableText expanded={changed}>{LONG}</ExpandableText></div>,
  "countdown-done": ({ changed }) => <div style={{ width: "100%" }}><Countdown target={changed ? NOW - 1000 : NOW + 3 * 86400e3 + 4 * 3600e3 + 25 * 60e3 + 9e3} clock={clock} /></div>,
};
