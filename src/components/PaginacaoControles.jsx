import { ChevronLeft, ChevronRight } from "lucide-react";

/**
 * Controles de paginação compatíveis com Spring Data Page (indexação base 0).
 */
export default function PaginacaoControles({
  paginaAtual = 0,
  totalPaginas = 0,
  totalElementos = 0,
  tamanhoPagina = 10,
  carregando = false,
  onMudarPagina,
  onMudarTamanho,
}) {
  const totalPaginasSeguro = Math.max(totalPaginas, 0);
  const primeiraPagina = paginaAtual <= 0;
  const ultimaPagina = totalPaginasSeguro === 0 || paginaAtual >= totalPaginasSeguro - 1;

  const inicioIntervalo =
    totalElementos === 0 ? 0 : paginaAtual * tamanhoPagina + 1;
  const fimIntervalo = Math.min(
    (paginaAtual + 1) * tamanhoPagina,
    totalElementos
  );

  function handlePaginaAnterior() {
    if (!primeiraPagina && !carregando && onMudarPagina) {
      onMudarPagina(paginaAtual - 1);
    }
  }

  function handleProximaPagina() {
    if (!ultimaPagina && !carregando && onMudarPagina) {
      onMudarPagina(paginaAtual + 1);
    }
  }

  function handleCliquePagina(event) {
    const indicePagina = Number(event.currentTarget.dataset.pagina);
    if (
      !Number.isNaN(indicePagina) &&
      !carregando &&
      indicePagina !== paginaAtual &&
      indicePagina >= 0 &&
      indicePagina < totalPaginasSeguro &&
      onMudarPagina
    ) {
      onMudarPagina(indicePagina);
    }
  }

  function handleAlterarTamanho(event) {
    const novoTamanho = Number(event.target.value);
    if (!Number.isNaN(novoTamanho) && onMudarTamanho) {
      onMudarTamanho(novoTamanho);
    }
  }

  function calcularPaginasVisiveis() {
    if (totalPaginasSeguro <= 1) {
      return [];
    }

    const maxBotoes = 5;
    let inicio = Math.max(0, paginaAtual - Math.floor(maxBotoes / 2));
    let fim = Math.min(totalPaginasSeguro - 1, inicio + maxBotoes - 1);

    if (fim - inicio + 1 < maxBotoes) {
      inicio = Math.max(0, fim - maxBotoes + 1);
    }

    const paginas = [];
    for (let i = inicio; i <= fim; i += 1) {
      paginas.push(i);
    }
    return paginas;
  }

  const paginasVisiveis = calcularPaginasVisiveis();

  return (
    <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 pt-4 border-t border-[var(--border-subtle)]">
      {/* Resumo quantitativo e seletor de itens por página */}
      <div className="flex flex-wrap items-center justify-between sm:justify-start gap-x-4 gap-y-2 text-sm text-[var(--text-muted)]">
        <span className="tabular-nums">
          {totalElementos > 0 ? (
            <>
              Exibindo <strong className="font-semibold text-[var(--text-primary)]">{inicioIntervalo}</strong>
              {"–"}
              <strong className="font-semibold text-[var(--text-primary)]">{fimIntervalo}</strong> de{" "}
              <strong className="font-semibold text-[var(--text-primary)]">{totalElementos}</strong>{" "}
              {totalElementos === 1 ? "registro" : "registros"}
            </>
          ) : (
            "Nenhum registro encontrado"
          )}
        </span>

        {onMudarTamanho && (
          <label className="inline-flex items-center gap-2 text-sm text-[var(--text-muted)]">
            <span className="whitespace-nowrap">Por página:</span>
            <select
              value={tamanhoPagina}
              onChange={handleAlterarTamanho}
              disabled={carregando}
              aria-label="Quantidade de registros por página"
              className="min-h-[40px] rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 py-1.5 text-sm text-[var(--text-primary)] tabular-nums focus:border-[var(--color-primary)] disabled:opacity-50"
            >
              <option value={5}>5</option>
              <option value={10}>10</option>
              <option value={20}>20</option>
            </select>
          </label>
        )}
      </div>

      {/* Controles de navegação entre páginas */}
      <nav
        aria-label="Paginação de usuários"
        className="flex items-center justify-between sm:justify-end gap-1.5"
      >
        <button
          type="button"
          onClick={handlePaginaAnterior}
          disabled={primeiraPagina || carregando}
          className="min-h-[44px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm font-medium text-[var(--text-primary)] inline-flex items-center gap-1 hover:bg-[var(--bg-surface-hover)] disabled:opacity-40 disabled:cursor-not-allowed transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
        >
          <ChevronLeft className="w-4 h-4" aria-hidden="true" />
          <span>Anterior</span>
        </button>

        {paginasVisiveis.length > 0 && (
          <div className="hidden sm:flex items-center gap-1">
            {paginasVisiveis.map((indice) => {
              const ativo = indice === paginaAtual;
              return (
                <button
                  key={indice}
                  type="button"
                  data-pagina={indice}
                  onClick={handleCliquePagina}
                  disabled={carregando}
                  aria-current={ativo ? "page" : undefined}
                  aria-label={`Ir para página ${indice + 1}`}
                  className={`min-h-[44px] min-w-[40px] px-2.5 py-2 rounded-lg text-sm font-medium tabular-nums transition-colors duration-150 cursor-pointer ${
                    ativo
                      ? "bg-[var(--color-primary)] text-[var(--text-on-primary)] font-semibold"
                      : "border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)]"
                  }`}
                >
                  {indice + 1}
                </button>
              );
            })}
          </div>
        )}

        <span className="sm:hidden text-xs font-medium text-[var(--text-muted)] tabular-nums px-2 whitespace-nowrap">
          Página {totalPaginasSeguro === 0 ? 0 : paginaAtual + 1} de {totalPaginasSeguro}
        </span>

        <button
          type="button"
          onClick={handleProximaPagina}
          disabled={ultimaPagina || carregando}
          className="min-h-[44px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm font-medium text-[var(--text-primary)] inline-flex items-center gap-1 hover:bg-[var(--bg-surface-hover)] disabled:opacity-40 disabled:cursor-not-allowed transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
        >
          <span>Próxima</span>
          <ChevronRight className="w-4 h-4" aria-hidden="true" />
        </button>
      </nav>
    </div>
  );
}
