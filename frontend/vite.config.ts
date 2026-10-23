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
    server: env.API_PROXY_TARGET ? {
      proxy: {
        "/api": {
          target: env.API_PROXY_TARGET,
          changeOrigin: true,
          headers: { Origin: new URL(env.API_PROXY_TARGET).origin },
        },
      },
    } : undefined,
  };
});
