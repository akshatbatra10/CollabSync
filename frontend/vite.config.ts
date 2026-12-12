import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";
import svgr from "vite-plugin-svgr";

// In development the API and gateway run on their own ports; proxying keeps the browser on one
// origin, exactly like the nginx setup used in Docker.
export default defineConfig({
  plugins: [react(), tailwindcss(), svgr()],
  server: {
    // The gateway only accepts WebSocket upgrades from allowed origins, so a silent fallback to
    // another port would load the board but drop live updates. Fail fast instead.
    port: 5173,
    strictPort: true,
    proxy: {
      "/api": "http://localhost:8080",
      "/ws": { target: "ws://localhost:8081", ws: true },
    },
  },
  test: {
    environment: "jsdom",
    setupFiles: "./src/test/setup.ts",
    css: false,
  },
});
