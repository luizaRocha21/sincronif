import { useEffect, useMemo, useRef, useState } from "react";
import { ChevronDown, ChevronLeft, ChevronRight } from "lucide-react";

const MESES_EXTENSO = [
  "Janeiro",
  "Fevereiro",
  "Março",
  "Abril",
  "Maio",
  "Junho",
  "Julho",
  "Agosto",
  "Setembro",
  "Outubro",
  "Novembro",
  "Dezembro",
];

/**
 * Controle de navegação de período com 2 seletores próprios e independentes
 * (Mês e Ano), harmonizado com os temas Claro, Escuro e Alto Contraste.
 */
export default function MonthYearPicker({
  mes,
  ano,
  onChange,
  onHoje,
  anoMinimo = 2024,
  anoMaximo = 2036,
}) {
  const hoje = useMemo(() => new Date(), []);
  const mesAtualReal = hoje.getMonth() + 1;
  const anoAtualReal = hoje.getFullYear();

  // "mes" | "ano" | null — garante exclusão mútua entre os dois menus
  const [menuAberto, setMenuAberto] = useState(null);

  const containerRef = useRef(null);
  const triggerMesRef = useRef(null);
  const triggerAnoRef = useRef(null);

  const listaAnos = useMemo(() => {
    const inicio = Math.min(anoMinimo, anoMaximo);
    const fim = Math.max(anoMinimo, anoMaximo);
    const anos = [];
    for (let valor = inicio; valor <= fim; valor += 1) {
      anos.push(valor);
    }
    return anos;
  }, [anoMinimo, anoMaximo]);

  // Fecha ambos os menus ao clicar fora ou pressionar Escape
  useEffect(() => {
    if (!menuAberto) {
      return undefined;
    }

    function tratarCliqueFora(evento) {
      if (
        containerRef.current &&
        !containerRef.current.contains(evento.target)
      ) {
        setMenuAberto(null);
      }
    }

    function tratarTecla(evento) {
      if (evento.key === "Escape") {
        const origem = menuAberto;
        setMenuAberto(null);
        if (origem === "mes") {
          triggerMesRef.current?.focus();
        } else if (origem === "ano") {
          triggerAnoRef.current?.focus();
        }
      }
    }

    document.addEventListener("mousedown", tratarCliqueFora);
    document.addEventListener("touchstart", tratarCliqueFora);
    document.addEventListener("keydown", tratarTecla);

    return () => {
      document.removeEventListener("mousedown", tratarCliqueFora);
      document.removeEventListener("touchstart", tratarCliqueFora);
      document.removeEventListener("keydown", tratarTecla);
    };
  }, [menuAberto]);

  const noLimiteInferior = ano <= anoMinimo && mes <= 1;
  const noLimiteSuperior = ano >= anoMaximo && mes >= 12;

  function emitirAlteracao(novoMes, novoAno) {
    if (typeof onChange === "function") {
      onChange(novoMes, novoAno);
    }
  }

  function tratarMesAnterior() {
    setMenuAberto(null);
    if (noLimiteInferior) {
      return;
    }
    if (mes === 1) {
      emitirAlteracao(12, ano - 1);
    } else {
      emitirAlteracao(mes - 1, ano);
    }
  }

  function tratarProximoMes() {
    setMenuAberto(null);
    if (noLimiteSuperior) {
      return;
    }
    if (mes === 12) {
      emitirAlteracao(1, ano + 1);
    } else {
      emitirAlteracao(mes + 1, ano);
    }
  }

  function tratarIrParaHoje() {
    setMenuAberto(null);
    if (typeof onHoje === "function") {
      onHoje();
      return;
    }
    const agora = new Date();
    const anoDestino = Math.min(
      Math.max(agora.getFullYear(), anoMinimo),
      anoMaximo
    );
    emitirAlteracao(agora.getMonth() + 1, anoDestino);
  }

  function tratarAlternarMenuMes() {
    setMenuAberto((atual) => (atual === "mes" ? null : "mes"));
  }

  function tratarAlternarMenuAno() {
    setMenuAberto((atual) => (atual === "ano" ? null : "ano"));
  }

  function tratarSelecionarMes(novoMes) {
    emitirAlteracao(novoMes, ano);
    setMenuAberto(null);
    triggerMesRef.current?.focus();
  }

  function tratarSelecionarAno(novoAno) {
    emitirAlteracao(mes, novoAno);
    setMenuAberto(null);
    triggerAnoRef.current?.focus();
  }

  const nomeMesAtual = MESES_EXTENSO[mes - 1] || MESES_EXTENSO[0];
  const mesAberto = menuAberto === "mes";
  const anoAberto = menuAberto === "ano";

  return (
    <div ref={containerRef} className="flex flex-wrap items-center gap-2">
      <div className="inline-flex items-center gap-1.5">
        {/* Botão mês anterior */}
        <button
          type="button"
          onClick={tratarMesAnterior}
          disabled={noLimiteInferior}
          aria-label="Mês anterior"
          className="inline-flex h-10 w-10 shrink-0 cursor-pointer items-center justify-center rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-[var(--text-primary)] transition-colors duration-150 hover:bg-[var(--bg-surface-alt)] disabled:cursor-not-allowed disabled:opacity-45"
        >
          <ChevronLeft aria-hidden="true" className="h-4 w-4" />
        </button>

        {/* Seletor independente de Mês */}
        <div className="relative">
          <button
            ref={triggerMesRef}
            type="button"
            onClick={tratarAlternarMenuMes}
            aria-haspopup="listbox"
            aria-expanded={mesAberto}
            aria-label={`Selecionar mês, atualmente ${nomeMesAtual}`}
            className={`inline-flex min-h-[40px] min-w-[126px] cursor-pointer items-center justify-between gap-2 rounded-lg border px-3 py-2 text-sm font-semibold transition-colors duration-150 sm:min-w-[138px] ${
              mesAberto
                ? "border-[var(--color-primary)] bg-[var(--bg-surface-alt)] text-[var(--text-primary)]"
                : "border-[var(--border-subtle)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:border-[var(--border-strong)] hover:bg-[var(--bg-surface-alt)]"
            }`}
          >
            <span className="truncate">{nomeMesAtual}</span>
            <ChevronDown
              aria-hidden="true"
              className={`h-4 w-4 shrink-0 text-[var(--text-muted)] transition-transform duration-150 ${
                mesAberto ? "rotate-180 text-[var(--color-primary)]" : ""
              }`}
            />
          </button>

          {mesAberto && (
            <div
              role="listbox"
              aria-label="Meses do ano"
              className="absolute top-full left-0 z-50 mt-2 w-64 max-w-[calc(100vw-2rem)] rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] p-2.5 shadow-[var(--shadow-popover)]"
            >
              <div className="grid grid-cols-2 gap-1.5">
                {MESES_EXTENSO.map((nomeMes, indice) => {
                  const numeroMes = indice + 1;
                  const selecionado = numeroMes === mes;
                  const ehMesAtual =
                    numeroMes === mesAtualReal && ano === anoAtualReal;

                  return (
                    <button
                      key={nomeMes}
                      type="button"
                      role="option"
                      aria-selected={selecionado}
                      onClick={() => tratarSelecionarMes(numeroMes)}
                      className={`min-h-[36px] cursor-pointer rounded-lg border px-2.5 py-1.5 text-left text-xs font-medium antialiased transition-colors duration-150 sm:text-sm ${
                        selecionado
                          ? "border-[var(--color-primary)] bg-[var(--color-primary)] font-semibold text-[var(--text-on-primary)]"
                          : ehMesAtual
                          ? "border-[var(--color-primary)] bg-[var(--bg-surface)] font-semibold text-[var(--color-primary)] hover:bg-[var(--bg-surface-alt)]"
                          : "border-transparent bg-[var(--bg-surface)] text-[var(--text-primary)] hover:border-[var(--border-subtle)] hover:bg-[var(--bg-surface-hover)]"
                      }`}
                    >
                      {nomeMes}
                    </button>
                  );
                })}
              </div>
            </div>
          )}
        </div>

        {/* Seletor independente de Ano */}
        <div className="relative">
          <button
            ref={triggerAnoRef}
            type="button"
            onClick={tratarAlternarMenuAno}
            aria-haspopup="listbox"
            aria-expanded={anoAberto}
            aria-label={`Selecionar ano, atualmente ${ano}`}
            className={`inline-flex min-h-[40px] min-w-[88px] cursor-pointer items-center justify-between gap-2 rounded-lg border px-3 py-2 text-sm font-semibold tabular-nums transition-colors duration-150 ${
              anoAberto
                ? "border-[var(--color-primary)] bg-[var(--bg-surface-alt)] text-[var(--text-primary)]"
                : "border-[var(--border-subtle)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:border-[var(--border-strong)] hover:bg-[var(--bg-surface-alt)]"
            }`}
          >
            <span>{ano}</span>
            <ChevronDown
              aria-hidden="true"
              className={`h-4 w-4 shrink-0 text-[var(--text-muted)] transition-transform duration-150 ${
                anoAberto ? "rotate-180 text-[var(--color-primary)]" : ""
              }`}
            />
          </button>

          {anoAberto && (
            <div
              role="listbox"
              aria-label={`Anos disponíveis de ${anoMinimo} a ${anoMaximo}`}
              className="absolute top-full right-0 z-50 mt-2 w-56 max-w-[calc(100vw-2rem)] rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] p-2.5 shadow-[var(--shadow-popover)] sm:right-auto sm:left-0"
            >
              <div className="grid grid-cols-3 gap-1.5">
                {listaAnos.map((anoItem) => {
                  const selecionado = anoItem === ano;
                  const ehAnoAtual = anoItem === anoAtualReal;

                  return (
                    <button
                      key={anoItem}
                      type="button"
                      role="option"
                      aria-selected={selecionado}
                      onClick={() => tratarSelecionarAno(anoItem)}
                      className={`min-h-[36px] cursor-pointer rounded-lg border px-2 py-1.5 text-center text-sm tabular-nums antialiased transition-colors duration-150 ${
                        selecionado
                          ? "border-[var(--color-primary)] bg-[var(--color-primary)] font-semibold text-[var(--text-on-primary)]"
                          : ehAnoAtual
                          ? "border-[var(--color-primary)] bg-[var(--bg-surface)] font-semibold text-[var(--color-primary)] hover:bg-[var(--bg-surface-alt)]"
                          : "border-transparent bg-[var(--bg-surface)] font-medium text-[var(--text-primary)] hover:border-[var(--border-subtle)] hover:bg-[var(--bg-surface-hover)]"
                      }`}
                    >
                      {anoItem}
                    </button>
                  );
                })}
              </div>
            </div>
          )}
        </div>

        {/* Botão próximo mês */}
        <button
          type="button"
          onClick={tratarProximoMes}
          disabled={noLimiteSuperior}
          aria-label="Próximo mês"
          className="inline-flex h-10 w-10 shrink-0 cursor-pointer items-center justify-center rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-[var(--text-primary)] transition-colors duration-150 hover:bg-[var(--bg-surface-alt)] disabled:cursor-not-allowed disabled:opacity-45"
        >
          <ChevronRight aria-hidden="true" className="h-4 w-4" />
        </button>
      </div>

      {/* Botão Hoje */}
      <button
        type="button"
        onClick={tratarIrParaHoje}
        className="inline-flex min-h-[40px] cursor-pointer items-center whitespace-nowrap rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-3 py-2 text-xs font-semibold text-[var(--text-primary)] transition-colors duration-150 hover:bg-[var(--bg-surface-hover)] sm:text-sm"
      >
        Hoje
      </button>
    </div>
  );
}
