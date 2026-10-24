import { fileURLToPath, URL } from "node:url";

import react from "@vitejs/plugin-react";
import { defineConfig, loadEnv } from "vite";

export default defineConfig(({ mode }) => ({
  server: { proxy: { "/api": {
    target: loadEnv(mode, process.cwd(), "").BACKEND_PROXY_URL || "http://localhost:8080",
    changeOrigin: true
  } } },
  plugins: [react()],
  resolve: {
    alias: {
      "@": fileURLToPath(new URL("./src", import.meta.url)),
    },
  },
}));
