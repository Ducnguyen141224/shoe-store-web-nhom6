import { fileURLToPath, URL } from "node:url";

import react from "@vitejs/plugin-react";
import { defineConfig, loadEnv } from "vite";

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), "");
  return {
    plugins: [react()],
    resolve: {
      alias: {
        "@": fileURLToPath(new URL("./src", import.meta.url)),
      },
    },
    server: {
      proxy: {
        "/api": {
          target: env.API_PROXY_TARGET || env.BACKEND_PROXY_URL || "http://localhost:8080",
          // Giữ Host/Origin của trang khi proxy local để Spring nhận đúng same-origin.
          changeOrigin: false,
        },
      },
    },
  };
});
