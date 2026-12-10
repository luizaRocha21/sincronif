import AgendaFlipShowcase from "../components/AgendaFlipShowcase.jsx";
import PublicNavbar from "../components/PublicNavbar.jsx";
import { TopographicBackdrop } from "../components/SertaoTechArt.jsx";

/**
 * Landing Page pública do SincronIF (IFBA Campus Irecê — ADS & MIND).
 * Apresenta a Grande Agenda Interativa como protagonista sobre fundo topográfico
 * adaptado automaticamente aos temas Claro, Escuro e Alto Contraste.
 */
export default function LandingPage({ onIrEntrar, onIrAgenda }) {
  function tratarIrInicio() {
    if (typeof window !== "undefined") {
      window.scrollTo({ top: 0, behavior: "smooth" });
    }
  }

  function tratarIrEntrar() {
    if (typeof onIrEntrar === "function") {
      onIrEntrar();
    }
  }

  function tratarIrAgenda() {
    if (typeof onIrAgenda === "function") {
      onIrAgenda();
    }
  }

  return (
    <div className="flex min-h-screen flex-col bg-[var(--bg-canvas)] text-[var(--text-primary)]">
      <PublicNavbar
        paginaAtual="inicio"
        onIrInicio={tratarIrInicio}
        onIrAgenda={tratarIrAgenda}
        onIrEntrar={tratarIrEntrar}
      />

      <main className="relative flex flex-1 flex-col justify-center overflow-x-clip">
        <TopographicBackdrop className="pointer-events-none absolute inset-0 h-full w-full opacity-90" />

        <div className="relative z-10 mx-auto w-full max-w-7xl px-4 py-8 sm:px-6 sm:py-12 lg:px-8 lg:py-14">
          <AgendaFlipShowcase
            onEntrar={tratarIrEntrar}
            onVerAgendaPublica={tratarIrAgenda}
          />
        </div>
      </main>

      <footer className="relative z-10 border-t border-[var(--border-subtle)] bg-[var(--bg-surface)]/90 py-5">
        <div className="mx-auto max-w-7xl px-4 text-center sm:px-6 lg:px-8">
          <p className="text-xs font-medium tracking-[0.02em] text-[var(--text-muted)] sm:text-sm">
            SincronIF · IFBA Campus Irecê · Semiárido Baiano — ADS &amp; MIND
          </p>
        </div>
      </footer>
    </div>
  );
}
