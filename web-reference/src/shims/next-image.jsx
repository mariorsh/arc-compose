// next/image stand-in for the reference harness: a plain img with the same sizing props.
export default function Image({ src, alt, width, height, fill, priority, quality, placeholder, sizes, style, ...props }) {
  return <img src={typeof src === "string" ? src : src?.src} alt={alt} width={fill ? undefined : width} height={fill ? undefined : height} style={fill ? { position: "absolute", inset: 0, width: "100%", height: "100%", ...style } : style} {...props} />;
}
