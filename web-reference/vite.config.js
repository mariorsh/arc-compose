import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { fileURLToPath } from "node:url";

const here = path => fileURLToPath(new URL(path, import.meta.url));

export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: {
      "@/lib": here("./arc-src/lib"),
      "@/registry/components": here("./arc-src/components"),
      "next/link": here("./src/shims/next-link.jsx"),
      "next/image": here("./src/shims/next-image.jsx"),
    },
  },
});
