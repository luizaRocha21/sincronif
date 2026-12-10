import { LogIn, LogOut } from "lucide-react";

const LINKS_NAVEGACAO_BASE = [
  { id: "docente", rotulo: "Docente" },
  { id: "calendario", rotulo: "Calendário" },
  { id: "mediacao", rotulo: "Mediação" },
  { id: "estudante", rotulo: "Estudante" },
  { id: "rotina", rotulo: "Minha Rotina" },
  { id: "admin", rotulo: "Admin" },
  { id: "usuarios", rotulo: "Usuários" },
];

/**
 * Barra de navegação institucional do SincronIF (IFBA Campus Irecê).
 * Contrato estrito em três zonas: marca, links textuais em linha única e 1 ação principal.
 * Exibe o item "Gestão DA" exclusivamente quando o usuário possui MandatoDA ativo.
 */
export default function NavbarSincronIf({
  abaAtiva = "docente",
  autenticado = false,
  possuiMandatoDaAtivo = false,
  onSelecionarAba,
  onAbrirLogin,
  onSair,
}) {
  const linksVisiveis = possuiMandatoDaAtivo
    ? [
        ...LINKS_NAVEGACAO_BASE.slice(0, 3),
        { id: "gestao-da", rotulo: "Gestão DA" },
        ...LINKS_NAVEGACAO_BASE.slice(3),
      ]
    : LINKS_NAVEGACAO_BASE;
  function handleIrParaInicio(event) {
    event.preventDefault();
    if (onSelecionarAba) {
      onSelecionarAba("docente");
    }
  }

  function handleSelecionarLink(abaId) {
    if (onSelecionarAba) {
      onSelecionarAba(abaId);
    }
  }

  function handleAcaoPrincipal() {
    if (autenticado) {
      if (onSair) {
        onSair();
      }
    } else if (onAbrirLogin) {
      onAbrirLogin();
    } else if (onSelecionarAba) {
      onSelecionarAba("login");
    }
  }

  return (
    <header className="sticky top-0 z-30 bg-[var(--bg-surface)] text-[var(--text-primary)] border-b border-[var(--border-subtle)] shadow-[var(--shadow-surface)]">
      <div className="max-w-6xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-4 sm:gap-8">
        {/* Zona 1: Marca institucional */}
        <a
          href="#docente"
          onClick={handleIrParaInicio}
          className="inline-flex items-center gap-2.5 text-lg font-bold tracking-tight text-[var(--text-primary)] whitespace-nowrap shrink-0 rounded"
          aria-label="SincronIF — Página inicial"
        >
          <svg
            width="24"
            height="24"
            viewBox="0 0 24 24"
            fill="none"
            aria-hidden="true"
            className="shrink-0 text-[var(--color-primary)]"
          >
            <rect x="3" y="3" width="7" height="7" rx="1.5" fill="currentColor" />
            <rect
              x="13"
              y="3"
              width="8"
              height="7"
              rx="1.5"
              fill="currentColor"
              fillOpacity="0.6"
            />
            <rect
              x="3"
              y="13"
              width="7"
              height="8"
              rx="1.5"
              fill="currentColor"
              fillOpacity="0.6"
            />
            <rect x="13" y="13" width="8" height="8" rx="1.5" fill="currentColor" />
          </svg>
          <span>SincronIF</span>
        </a>

        {/* Zona 2: Links de navegação em linha única */}
        <nav
          aria-label="Navegação principal"
          className="flex items-center gap-3 sm:gap-6 text-sm font-medium overflow-x-auto"
        >
          {linksVisiveis.map((link) => {
            const ativo =
              abaAtiva === link.id ||
              (link.id === "usuarios" && abaAtiva === "cadastro");
            return (
              <button
                key={link.id}
                type="button"
                onClick={() => handleSelecionarLink(link.id)}
                aria-current={ativo ? "page" : undefined}
                className={`min-h-[44px] inline-flex items-center border-b-2 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer ${
                  ativo
                    ? "border-[var(--color-primary)] text-[var(--text-primary)] font-semibold"
                    : "border-transparent text-[var(--text-muted)] hover:text-[var(--text-primary)] hover:border-[var(--border-strong)]"
                }`}
              >
                {link.rotulo}
              </button>
            );
          })}
        </nav>

        {/* Zona 3: Ação principal única */}
        <div className="flex items-center shrink-0">
          <button
            type="button"
            onClick={handleAcaoPrincipal}
            className="min-h-[40px] px-3.5 sm:px-4 py-2 rounded-xl bg-[var(--color-primary)] text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center gap-2 hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
          >
            {autenticado ? (
              <>
                <LogOut className="w-4 h-4 shrink-0" aria-hidden="true" />
                <span>Sair</span>
              </>
            ) : (
              <>
                <LogIn className="w-4 h-4 shrink-0" aria-hidden="true" />
                <span>Entrar</span>
              </>
            )}
          </button>
        </div>
      </div>
    </header>
  );
}
