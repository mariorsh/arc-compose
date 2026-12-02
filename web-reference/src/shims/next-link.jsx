// next/link stand-in for the reference harness: a plain anchor.
export default function Link({ href, children, prefetch, replace, scroll, ...props }) { return <a href={typeof href === "string" ? href : "#"} {...props}>{children}</a>; }
