import { createRoot } from "react-dom/client";
import App from "./App.tsx";
import ThemeProvider from "./components/ThemeContext.jsx";
import "./index.css";

function registrarServiceWorkerSincronIf() {
  if (typeof window === "undefined" || !("serviceWorker" in navigator)) {
    return;
  }

  window.addEventListener("load", () => {
    navigator.serviceWorker
      .register("/sw.js", { scope: "/" })
      .catch(() => {
        // Ambiente sem suporte ou bloqueado em iframe de pré-visualização
      });
  });
}

registrarServiceWorkerSincronIf();

createRoot(document.getElementById("root")!).render(
  <ThemeProvider>
    <App />
  </ThemeProvider>
);
