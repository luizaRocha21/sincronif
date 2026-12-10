import { useEffect, useId, useRef, useState } from "react";
import { Check, ChevronDown } from "lucide-react";
import { useTheme } from "./ThemeContext.jsx";

/**
 * Alternador acessível de temas do SincronIF (Claro, Escuro e Alto Contraste WCAG AAA)
 * projetado para uso no cabeçalho de todas as telas.
 */
export default function ThemeSwitcher({ compacto = false }) {
  const { tema, definirTema, temasDisponiveis } = useTheme();
  const [aberto, setAberto] = useState(false);
  const containerRef = useRef(null);
  const botaoRef = useRef(null);
  const menuId = useId();

  const temaAtual =
    temasDisponiveis.find((item) => item.id === tema) || temasDisponiveis[0];

  useEffect(() => {
    if (!aberto) {
      return undefined;
    }

    function tratarCliqueExterno(evento) {
      if (containerRef.current && !containerRef.current.contains(evento.target)) {
        setAberto(false);
      }
    }

    function tratarTeclaGlobal(evento) {
      if (evento.key === "Escape") {
        setAberto(false);
        botaoRef.current?.focus();
      }
    }

    document.addEventListener("mousedown", tratarCliqueExterno);
    document.addEventListener("keydown", tratarTeclaGlobal);

    return () => {
      document.removeEventListener("mousedown", tratarCliqueExterno);
      document.removeEventListener("keydown", tratarTeclaGlobal);
    };
  }, [aberto]);

  function alternarMenu() {
    setAberto((estadoAnterior) => !estadoAnterior);
  }

  function selecionarTema(idTema) {
    definirTema(idTema);
    setAberto(false);
    botaoRef.current?.focus();
  }

  function tratarTeclaBotao(evento) {
    if (evento.key === "ArrowDown" || evento.key === "Enter" || evento.key === " ") {
      if (!aberto && evento.key === "ArrowDown") {
        evento.preventDefault();
        setAberto(true);
      }
    }
  }

  return (
    <div ref={containerRef} className="relative inline-block text-left shrink-0">
      <button
        ref={botaoRef}
        type="button"
        onClick={alternarMenu}
        onKeyDown={tratarTeclaBotao}
        aria-haspopup="menu"
        aria-expanded={aberto}
        aria-controls={menuId}
        aria-label={`Alternar tema visual. Tema atual: ${temaAtual.rotulo}`}
        title={`Tema: ${temaAtual.rotulo}`}
        className="inline-flex min-h-[40px] items-center gap-2 whitespace-nowrap rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-2 text-sm font-medium text-[var(--text-primary)] shadow-[var(--shadow-surface)] transition-colors duration-150 hover:bg-[var(--bg-surface-alt)]"
      >
        <span aria-hidden="true" className="text-base leading-none">
          {temaAtual.emoji}
        </span>
        {!compacto && (
          <span className="hidden sm:inline">{temaAtual.rotulo}</span>
        )}
        <ChevronDown
          aria-hidden="true"
          className={`h-4 w-4 text-[var(--text-muted)] transition-transform duration-150 ${
            aberto ? "rotate-180" : ""
          }`}
        />
      </button>

      {aberto && (
        <div
          id={menuId}
          role="menu"
          aria-label="Selecionar tema de exibição"
          className="absolute right-0 z-50 mt-2 w-56 origin-top-right rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-1.5 shadow-[var(--shadow-popover)]"
        >
          {temasDisponiveis.map((opcao) => {
            const ativo = opcao.id === tema;
            return (
              <button
                key={opcao.id}
                type="button"
                role="menuitemradio"
                aria-checked={ativo}
                onClick={() => selecionarTema(opcao.id)}
                className={`flex w-full min-h-[40px] items-center justify-between gap-2 rounded-lg px-3 py-2 text-left text-sm transition-colors duration-150 ${
                  ativo
                    ? "bg-[var(--color-sage-soft)] font-semibold text-[var(--text-primary)]"
                    : "text-[var(--text-primary)] hover:bg-[var(--bg-surface-alt)]"
                }`}
              >
                <span className="flex items-center gap-2.5 whitespace-nowrap">
                  <span aria-hidden="true" className="text-base leading-none">
                    {opcao.emoji}
                  </span>
                  <span>{opcao.rotulo}</span>
                </span>
                {ativo && (
                  <Check
                    aria-hidden="true"
                    className="h-4 w-4 shrink-0 text-[var(--color-primary)]"
                  />
                )}
              </button>
            );
          })}
        </div>
      )}
    </div>
  );
}
