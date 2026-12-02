import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { fileURLToPath } from "node:url";

export default defineConfig({
  plugins: [react()],
  resolve: { alias: { "@/lib": fileURLToPath(new URL("./arc-src/lib", import.meta.url)) } },
});
