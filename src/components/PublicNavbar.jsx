import SincronIFLogo from "./SincronIFLogo.jsx";
import ThemeSwitcher from "./ThemeSwitcher.jsx";

/**
 * Barra de navegação pública do SincronIF (Landing Page e Agenda Pública do Mês).
 * Utiliza exclusivamente os tokens do Design System com suporte aos 3 temas.
 */
export default function PublicNavbar({
  paginaAtual = "inicio",
  onIrInicio,
  onIrAgenda,
  onIrEntrar,
}) {
  function tratarIrInicio() {
    if (typeof onIrInicio === "function") {
      onIrInicio();
    }
  }

  function tratarIrAgenda() {
    if (typeof onIrAgenda === "function") {
      onIrAgenda();
    }
  }

  function tratarIrEntrar() {
    if (typeof onIrEntrar === "function") {
      onIrEntrar();
    }
  }

  const agendaAtiva = paginaAtual === "agenda";

  return (
    <header className="sticky top-0 z-40 border-b border-[var(--border-subtle)] bg-[var(--bg-surface)]/95 backdrop-blur">
      <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-3.5 sm:px-6 lg:px-8">
        <button
          type="button"
          onClick={tratarIrInicio}
          aria-label="SincronIF - IFBA Campus Irecê — voltar ao início"
          className="inline-flex min-h-[40px] shrink-0 items-center rounded-lg px-1 text-left transition-opacity duration-150 hover:opacity-90 cursor-pointer"
        >
          <SincronIFLogo size="sm" />
        </button>

        <nav
          aria-label="Navegação pública principal"
          className="flex items-center gap-2 sm:gap-3 shrink-0"
        >
          <ThemeSwitcher />

          <button
            type="button"
            onClick={tratarIrAgenda}
            aria-current={agendaAtiva ? "page" : undefined}
            className={`inline-flex min-h-[40px] items-center whitespace-nowrap rounded-lg border px-3.5 py-2 text-sm font-medium transition-colors duration-150 ${
              agendaAtiva
                ? "border-[var(--color-primary)] bg-[var(--color-sage-soft)] font-semibold text-[var(--text-primary)]"
                : "border-[var(--border-subtle)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:bg-[var(--bg-surface-alt)]"
            }`}
          >
            Agenda do Mês
          </button>

          <button
            type="button"
            onClick={tratarIrEntrar}
            className="inline-flex min-h-[40px] items-center whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-4 py-2 text-sm font-semibold text-[var(--text-on-primary)] transition-colors duration-150 hover:bg-[var(--color-primary-hover)]"
          >
            Entrar
          </button>
        </nav>
      </div>
    </header>
  );
}
