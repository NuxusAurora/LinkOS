import { defineConfig } from "vite";

export default defineConfig({
  server: {
    // Tauri watches Rust sources itself. Watching its build output locks executables on Windows.
    watch: { ignored: ["**/src-tauri/**"] },
  },
});
