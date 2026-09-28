import { defineConfig } from "vite";

export default defineConfig({
  build:{rollupOptions:{input:{main:"index.html",floating:"floating.html"}}},
  server: {
    // Tauri watches Rust sources itself. Watching its build output locks executables on Windows.
    watch: { ignored: ["**/src-tauri/**"] },
  },
});
