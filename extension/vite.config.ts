import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { defineConfig } from "vite";

const rootDir = path.dirname(fileURLToPath(import.meta.url));

export default defineConfig({
  base: "./",
  build: {
    outDir: "dist",
    emptyOutDir: true,
    sourcemap: false,
    rollupOptions: {
      input: {
        popup: path.resolve(rootDir, "popup.html"),
        contentScript: path.resolve(rootDir, "contentScript.ts"),
      },
      output: {
        entryFileNames: (chunkInfo) =>
          chunkInfo.name === "contentScript"
            ? "contentScript.js"
            : "assets/[name].js",
        chunkFileNames: "assets/[name].js",
        assetFileNames: "assets/[name][extname]",
      },
    },
  },
  plugins: [
    {
      name: "copy-mv3-manifest",
      closeBundle() {
        const origem = path.resolve(rootDir, "manifest.json");
        const destino = path.resolve(rootDir, "dist/manifest.json");
        if (fs.existsSync(origem)) {
          fs.mkdirSync(path.dirname(destino), { recursive: true });
          fs.copyFileSync(origem, destino);
        }
      },
    },
  ],
});
