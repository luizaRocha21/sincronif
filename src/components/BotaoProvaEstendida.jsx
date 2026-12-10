import { useState } from "react";
import {
  AlertCircle,
  BellRing,
  CheckCircle2,
  Clock,
  Loader2,
  X,
} from "lucide-react";
import {
  obterTokenAutenticacao,
  sanitizarMensagemErro,
} from "../services/api.js";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

const OPCOES_EXTENSAO = [20, 30];

/**
 * Controle de extensão de prova (+20 / +30 minutos) integrado ao endpoint
 * POST /eventos-academicos/{id}/estender-prova, exibindo o retorno de docentes
 * do horário seguinte notificados via Web Push.
 */
export default function BotaoProvaEstendida({
  eventoId,
  minutosAtuais = 0,
  eventoTitulo = "",
  desabilitado = false,
  token = null,
  onProvaEstendida,
}) {
  const [minutosSelecionados, setMinutosSelecionados] = useState(null);
  const [justificativa, setJustificativa] = useState("");
  const [minutosAcumulados, setMinutosAcumulados] = useState(
    Number(minutosAtuais) || 0
  );
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState("");
  const [erroCampo, setErroCampo] = useState("");
  const [resultadoExtensao, setResultadoExtensao] = useState(null);

  function handleSelecionarMinutos(minutos) {
    setErro("");
    setErroCampo("");
    setMinutosSelecionados((atual) => (atual === minutos ? null : minutos));
  }

  function handleCancelarConfirmacao() {
    setMinutosSelecionados(null);
    setJustificativa("");
    setErro("");
    setErroCampo("");
  }

  function handleAlterarJustificativa(event) {
    setJustificativa(event.target.value);
    if (erroCampo) {
      setErroCampo("");
    }
  }

  async function handleConfirmarExtensao(event) {
    event.preventDefault();
    if (!eventoId || !minutosSelecionados) {
      return;
    }

    setEnviando(true);
    setErro("");
    setErroCampo("");

    const headers = {
      Accept: "application/json",
      "Content-Type": "application/json",
    };
    const jwt = token || obterTokenAutenticacao();
    if (jwt) {
      headers.Authorization = `Bearer ${jwt}`;
    }

    try {
      const resposta = await fetch(
        `${API_BASE_URL}/eventos-academicos/${encodeURIComponent(
          eventoId
        )}/estender-prova`,
        {
          method: "POST",
          headers,
          body: JSON.stringify({
            minutos_extensao: minutosSelecionados,
            justificativa: justificativa.trim() || null,
          }),
        }
      );

      const data = await resposta.json().catch(() => null);

      if (resposta.status === 400) {
        if (data?.fields) {
          setErroCampo(
            data.fields.minutosExtensao ||
              data.fields.minutos_extensao ||
              data.fields.justificativa ||
              ""
          );
        }
        throw new Error(
          data?.error || data?.message || "Dados inválidos para estender a prova."
        );
      }

      if (!resposta.ok) {
        throw new Error(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
      }

      setResultadoExtensao(data);
      setMinutosAcumulados(
        data?.minutos_extensao_total ?? minutosAcumulados + minutosSelecionados
      );
      setMinutosSelecionados(null);
      setJustificativa("");

      if (onProvaEstendida) {
        onProvaEstendida(data);
      }
    } catch (err) {
      setErro(
        sanitizarMensagemErro(
          err?.message || "Não foi possível registrar a extensão da prova."
        )
      );
    } finally {
      setEnviando(false);
    }
  }

  return (
    <div className="space-y-2.5">
      {/* Linha principal de botões +20 / +30 min */}
      <div className="flex flex-wrap items-center gap-2">
        <span className="text-xs font-medium text-[var(--text-muted)] inline-flex items-center gap-1.5">
          <Clock className="w-3.5 h-3.5 text-[var(--text-muted)]" aria-hidden="true" />
          <span>Estender prova:</span>
        </span>

        {OPCOES_EXTENSAO.map((minutos) => {
          const ativo = minutosSelecionados === minutos;
          return (
            <button
              key={minutos}
              type="button"
              disabled={desabilitado || enviando || !eventoId}
              aria-pressed={ativo}
              onClick={() => handleSelecionarMinutos(minutos)}
              className={`min-h-[40px] px-3.5 py-2 rounded-lg border text-xs font-semibold font-mono tabular-nums transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer disabled:opacity-50 ${
                ativo
                  ? "border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--text-on-primary)]"
                  : "border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] hover:border-[var(--color-primary)] text-[var(--text-primary)]"
              }`}
            >
              +{minutos} min
            </button>
          );
        })}

        {minutosAcumulados > 0 && (
          <span className="text-xs font-mono tabular-nums font-semibold text-[var(--color-primary)]">
            Total estendido: +{minutosAcumulados} min
          </span>
        )}
      </div>

      {/* Painel inline de confirmação e justificativa */}
      {minutosSelecionados !== null && (
        <form
          onSubmit={handleConfirmarExtensao}
          className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] p-3.5 space-y-3"
        >
          <div className="flex items-start justify-between gap-2">
            <div className="text-xs text-[var(--text-secondary)]">
              <p className="font-semibold text-[var(--text-primary)]">
                Confirmar extensão de +{minutosSelecionados} minutos
                {eventoTitulo ? ` — ${eventoTitulo}` : ""}
              </p>
              <p className="mt-0.5 text-[var(--text-muted)]">
                Docentes do horário seguinte com alunos em comum receberão uma notificação automaticamente.
              </p>
            </div>
            <button
              type="button"
              onClick={handleCancelarConfirmacao}
              aria-label="Cancelar extensão de prova"
              className="p-1 text-[var(--text-muted)] hover:text-[var(--text-primary)] cursor-pointer"
            >
              <X className="w-4 h-4" aria-hidden="true" />
            </button>
          </div>

          <div>
            <label
              htmlFor={`extensao-justificativa-${eventoId}`}
              className="block text-xs font-medium text-[var(--text-secondary)] mb-1"
            >
              Justificativa breve (opcional)
            </label>
            <input
              id={`extensao-justificativa-${eventoId}`}
              type="text"
              maxLength={500}
              value={justificativa}
              onChange={handleAlterarJustificativa}
              disabled={enviando}
              placeholder="Ex.: Início atrasado em 15 minutos por ajuste de laboratório"
              className="w-full min-h-[40px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)]"
            />
            {erroCampo && (
              <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">{erroCampo}</p>
            )}
          </div>

          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              onClick={handleCancelarConfirmacao}
              disabled={enviando}
              className="min-h-[38px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] cursor-pointer"
            >
              Cancelar
            </button>
            <button
              type="submit"
              disabled={enviando}
              className="min-h-[38px] px-4 py-1.5 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
            >
              {enviando ? (
                <>
                  <Loader2 className="w-3.5 h-3.5 animate-spin" aria-hidden="true" />
                  <span>Notificando...</span>
                </>
              ) : (
                <>
                  <BellRing className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>Aplicar +{minutosSelecionados} min e notificar</span>
                </>
              )}
            </button>
          </div>
        </form>
      )}

      {erro && (
        <div
          role="alert"
          className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-3.5 py-2.5 text-xs text-[var(--text-primary)] flex items-center gap-2"
        >
          <AlertCircle className="w-4 h-4 shrink-0 text-[var(--color-danger)]" aria-hidden="true" />
          <span>{erro}</span>
        </div>
      )}

      {resultadoExtensao && (
        <div
          role="status"
          className="rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-3.5 py-2.5 text-xs text-[var(--text-primary)] space-y-1"
        >
          <div className="flex items-center gap-2 font-semibold">
            <CheckCircle2 className="w-4 h-4 shrink-0 text-[var(--color-success)]" aria-hidden="true" />
            <span>
              Prova estendida em +{resultadoExtensao.minutos_adicionados} min (total:{" "}
              <span className="font-mono tabular-nums">
                +{resultadoExtensao.minutos_extensao_total} min
              </span>
              ).
            </span>
          </div>
          <p className="text-[var(--text-secondary)]">
            Docentes do horário seguinte notificados:{" "}
            <strong className="font-mono tabular-nums text-[var(--text-primary)]">
              {resultadoExtensao.total_docentes_notificados ?? 0}
            </strong>{" "}
            · Notificações enviadas:{" "}
            <strong className="font-mono tabular-nums text-[var(--text-primary)]">
              {resultadoExtensao.total_notificacoes_push_enviadas ?? 0}
            </strong>
            {resultadoExtensao.faixa_horario_seguinte_codigo
              ? ` · Próxima faixa: ${resultadoExtensao.faixa_horario_seguinte_codigo}`
              : ""}
            .
          </p>
        </div>
      )}
    </div>
  );
}
