import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  Loader2,
  MessageSquarePlus,
  Send,
  X,
} from "lucide-react";
import {
  abrirMediacaoDocente,
  apiRequest,
  listarColegasDocente,
  listarDisciplinas,
  listarFaixasHorario,
  listarMinhasOfertasDisciplina,
  listarMinhasProvasDocente,
  sanitizarMensagemErro,
} from "../services/api.js";

const TIPOS_SOLICITACAO = [
  { valor: "REMARCAR_PROVA", rotulo: "Remarcar prova / avaliação" },
  { valor: "EXTENSAO_HORARIO", rotulo: "Extensão de horário de avaliação" },
  { valor: "CONFLITO_MESMO_DIA", rotulo: "Conflito de avaliações no mesmo dia" },
  { valor: "ACORDO_LIBERACAO", rotulo: "Acordo de liberação / troca de horário" },
];

const OPCOES_EXTENSAO = [15, 30, 45];

function extrairLista(resp) {
  if (Array.isArray(resp)) {
    return resp;
  }
  if (Array.isArray(resp?.content)) {
    return resp.content;
  }
  return [];
}

function normalizarTexto(valor) {
  return String(valor || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .trim()
    .toLowerCase();
}

function formatarHoraCurta(valor) {
  if (!valor) {
    return "";
  }
  return String(valor).slice(0, 5);
}

function formatarDataBr(dataIso) {
  if (!dataIso) {
    return "";
  }
  const p = String(dataIso).slice(0, 10).split("-");
  return p.length === 3 ? `${p[2]}/${p[1]}/${p[0]}` : String(dataIso);
}

function obterHojeIsoLocal() {
  const agora = new Date();
  const ano = agora.getFullYear();
  const mes = String(agora.getMonth() + 1).padStart(2, "0");
  const dia = String(agora.getDate()).padStart(2, "0");
  return `${ano}-${mes}-${dia}`;
}

/**
 * Modal para abertura manual ou contextualizada de Mediação Professor -> Professor
 * (`POST /negociacoes-conflito`).
 */
export default function ModalNovaMediacaoDocente({
  aberto = false,
  contextoInicial = null,
  onFechar,
  onMediacaoCriada,
}) {
  const [carregando, setCarregando] = useState(false);
  const [colegas, setColegas] = useState([]);
  const [minhasOfertas, setMinhasOfertas] = useState([]);
  const [minhasProvas, setMinhasProvas] = useState([]);
  const [eventosAcademicos, setEventosAcademicos] = useState([]);
  const [disciplinas, setDisciplinas] = useState([]);
  const [faixas, setFaixas] = useState([]);

  const [docenteDestinatarioId, setDocenteDestinatarioId] = useState("");
  const [ofertaSolicitanteId, setOfertaSolicitanteId] = useState("");
  const [eventoOrigemId, setEventoOrigemId] = useState("");
  const [eventoConflitanteId, setEventoConflitanteId] = useState("");
  const [tipoSolicitacao, setTipoSolicitacao] = useState("REMARCAR_PROVA");
  const [dataProposta, setDataProposta] = useState("");
  const [faixaHorarioPropostaId, setFaixaHorarioPropostaId] = useState("");
  const [minutosExtensaoProposto, setMinutosExtensaoProposto] = useState(30);
  const [mensagemInicial, setMensagemInicial] = useState("");

  const [enviando, setEnviando] = useState(false);
  const [errosCampos, setErrosCampos] = useState({});
  const [erroGeral, setErroGeral] = useState("");

  const carregarCatalogos = useCallback(async () => {
    setCarregando(true);
    setErroGeral("");
    try {
      const [colegasRes, ofertasRes, provasRes, discRes, faixasRes, eventosRes] =
        await Promise.allSettled([
          listarColegasDocente(),
          listarMinhasOfertasDisciplina(),
          listarMinhasProvasDocente(),
          listarDisciplinas({ size: 100 }),
          listarFaixasHorario({ size: 50 }),
          apiRequest("/eventos-academicos/findall?size=200", { method: "GET" }),
        ]);

      const listaColegas =
        colegasRes.status === "fulfilled" ? extrairLista(colegasRes.value) : [];
      const listaOfertas =
        ofertasRes.status === "fulfilled" ? extrairLista(ofertasRes.value) : [];
      const listaProvas =
        provasRes.status === "fulfilled" ? extrairLista(provasRes.value) : [];
      const listaDisc =
        discRes.status === "fulfilled" ? extrairLista(discRes.value) : [];
      const listaFaixas =
        faixasRes.status === "fulfilled" ? extrairLista(faixasRes.value) : [];
      const listaEventos =
        eventosRes.status === "fulfilled" ? extrairLista(eventosRes.value) : [];

      setColegas(listaColegas);
      setMinhasOfertas(listaOfertas);
      setMinhasProvas(listaProvas);
      setDisciplinas(listaDisc);
      setFaixas(listaFaixas);
      setEventosAcademicos(listaEventos);

      // Aplicação de contexto inicial (ex.: vindo de "Solicitar mediação" no calendário)
      if (contextoInicial) {
        let colegaEncontrado = null;
        if (contextoInicial.docenteDestinatarioId) {
          colegaEncontrado = listaColegas.find(
            (c) =>
              String(c.perfilDocenteId ?? c.id) ===
              String(contextoInicial.docenteDestinatarioId)
          );
        }
        if (!colegaEncontrado && contextoInicial.ofertaConflitanteId) {
          colegaEncontrado = listaColegas.find(
            (c) =>
              Array.isArray(c.disciplinas) &&
              c.disciplinas.some(
                (d) =>
                  String(d.ofertaDisciplinaId) ===
                  String(contextoInicial.ofertaConflitanteId)
              )
          );
        }
        if (!colegaEncontrado && contextoInicial.docenteNome) {
          const alvoNorm = normalizarTexto(contextoInicial.docenteNome).replace(
            /^prof\.?\s+/,
            ""
          );
          colegaEncontrado = listaColegas.find((c) => {
            const n1 = normalizarTexto(c.nomeCompleto);
            const n2 = normalizarTexto(c.docenteNome).replace(/^prof\.?\s+/, "");
            return (
              n1 === alvoNorm ||
              n2 === alvoNorm ||
              n1.includes(alvoNorm) ||
              alvoNorm.includes(n1)
            );
          });
        }
        if (colegaEncontrado) {
          setDocenteDestinatarioId(
            String(colegaEncontrado.perfilDocenteId ?? colegaEncontrado.id)
          );
        }

        if (contextoInicial.faixaHorarioCodigo && listaFaixas.length > 0) {
          const codNorm = String(contextoInicial.faixaHorarioCodigo)
            .trim()
            .toUpperCase();
          const f = listaFaixas.find(
            (fx) =>
              String(fx.codigoSuap || fx.codigo || "")
                .trim()
                .toUpperCase() === codNorm
          );
          if (f?.id != null) {
            setFaixaHorarioPropostaId(String(f.id));
          }
        }
      }

      if (listaOfertas.length > 0) {
        setOfertaSolicitanteId((atual) =>
          atual || String(contextoInicial?.ofertaSolicitanteId || listaOfertas[0].id)
        );
      }
    } catch (erro) {
      setErroGeral(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível carregar colegas e disciplinas."
        )
      );
    } finally {
      setCarregando(false);
    }
  }, [contextoInicial]);

  useEffect(() => {
    if (!aberto) {
      return;
    }
    setErrosCampos({});
    setErroGeral("");
    setDocenteDestinatarioId(
      contextoInicial?.docenteDestinatarioId
        ? String(contextoInicial.docenteDestinatarioId)
        : ""
    );
    setOfertaSolicitanteId(
      contextoInicial?.ofertaSolicitanteId
        ? String(contextoInicial.ofertaSolicitanteId)
        : ""
    );
    setEventoOrigemId(
      contextoInicial?.eventoOrigemId ? String(contextoInicial.eventoOrigemId) : ""
    );
    setEventoConflitanteId(
      contextoInicial?.eventoConflitanteId
        ? String(contextoInicial.eventoConflitanteId)
        : ""
    );
    setTipoSolicitacao(contextoInicial?.tipoSolicitacao || "REMARCAR_PROVA");
    setDataProposta(
      contextoInicial?.dataProposta
        ? String(contextoInicial.dataProposta).slice(0, 10)
        : ""
    );
    setFaixaHorarioPropostaId(
      contextoInicial?.faixaHorarioPropostaId
        ? String(contextoInicial.faixaHorarioPropostaId)
        : ""
    );
    setMinutosExtensaoProposto(30);
    setMensagemInicial(contextoInicial?.mensagemInicial || "");

    carregarCatalogos();
  }, [aberto, carregarCatalogos, contextoInicial]);

  const mapaDisciplinas = useMemo(() => {
    const mapa = new Map();
    disciplinas.forEach((d) => mapa.set(String(d.id), d));
    return mapa;
  }, [disciplinas]);

  const minhasOfertasEnriquecidas = useMemo(() => {
    return minhasOfertas
      .filter((o) => o?.ativa !== false)
      .map((o) => {
        const disc = mapaDisciplinas.get(String(o.disciplina_id ?? o.disciplinaId));
        const cod =
          disc?.codigo || disc?.sigla || o.codigo_oferta || o.codigoOferta || `Oferta #${o.id}`;
        const nome = disc?.nome || "Disciplina";
        return {
          ...o,
          rotulo: `${cod} — ${nome}`,
        };
      });
  }, [minhasOfertas, mapaDisciplinas]);

  const colegaSelecionado = useMemo(() => {
    return (
      colegas.find(
        (c) => String(c.perfilDocenteId ?? c.id) === String(docenteDestinatarioId)
      ) || null
    );
  }, [colegas, docenteDestinatarioId]);

  const eventosDoColega = useMemo(() => {
    const hoje = obterHojeIsoLocal();
    const ofertasColegaIds = new Set(
      (colegaSelecionado?.disciplinas || []).map((d) => String(d.ofertaDisciplinaId))
    );
    return eventosAcademicos.filter((ev) => {
      if (!ev?.id || ev?.status === "CANCELADO") {
        return false;
      }
      const dataEv = String(ev.data_evento || ev.dataEvento || "").slice(0, 10);
      if (dataEv && dataEv < hoje) {
        return false;
      }
      if (ofertasColegaIds.size > 0) {
        return ofertasColegaIds.has(String(ev.oferta_disciplina_id ?? ev.ofertaDisciplinaId));
      }
      return false;
    });
  }, [colegaSelecionado, eventosAcademicos]);

  const minhasProvasFiltradas = useMemo(() => {
    if (!ofertaSolicitanteId) {
      return minhasProvas;
    }
    const filtradas = minhasProvas.filter(
      (p) => String(p.ofertaDisciplinaId) === String(ofertaSolicitanteId)
    );
    return filtradas.length > 0 ? filtradas : minhasProvas;
  }, [minhasProvas, ofertaSolicitanteId]);

  const faixasOrdenadas = useMemo(() => {
    const noturnas = new Set(["N12", "N34", "N56"]);
    return faixas
      .filter((f) => f?.ativa !== false && (f?.quantidadeTempos ?? 2) <= 2)
      .sort((a, b) => {
        const pA = noturnas.has(String(a.codigoSuap || a.codigo || "").toUpperCase())
          ? 0
          : 1;
        const pB = noturnas.has(String(b.codigoSuap || b.codigo || "").toUpperCase())
          ? 0
          : 1;
        if (pA !== pB) {
          return pA - pB;
        }
        return Number(a.ordem ?? 99) - Number(b.ordem ?? 99);
      });
  }, [faixas]);

  async function handleSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});

    const valid = {};
    if (!docenteDestinatarioId) {
      valid.docenteDestinatarioId = "Selecione o colega docente destinatário.";
    }
    if (!eventoOrigemId && !eventoConflitanteId && !ofertaSolicitanteId) {
      valid.ofertaSolicitanteId =
        "Selecione sua disciplina ou um evento envolvido na mediação.";
    }
    if (!mensagemInicial.trim()) {
      valid.mensagemInicial = "Escreva a mensagem inicial da mediação.";
    }
    if (Object.keys(valid).length > 0) {
      setErrosCampos(valid);
      return;
    }

    setEnviando(true);
    try {
      const payload = {
        docenteDestinatarioId: Number(docenteDestinatarioId),
        destinatarioUsuarioId: colegaSelecionado?.usuarioId ?? null,
        ofertaSolicitanteId: ofertaSolicitanteId
          ? Number(ofertaSolicitanteId)
          : null,
        eventoOrigemId: eventoOrigemId ? Number(eventoOrigemId) : null,
        eventoConflitanteId: eventoConflitanteId
          ? Number(eventoConflitanteId)
          : null,
        tipoSolicitacao,
        dataProposta: dataProposta || null,
        faixaHorarioPropostaId: faixaHorarioPropostaId
          ? Number(faixaHorarioPropostaId)
          : null,
        minutosExtensaoProposto:
          tipoSolicitacao === "EXTENSAO_HORARIO"
            ? Number(minutosExtensaoProposto) || 30
            : null,
        mensagemInicial: mensagemInicial.trim(),
      };

      const criada = await abrirMediacaoDocente(payload);
      if (onMediacaoCriada) {
        onMediacaoCriada(criada);
      }
    } catch (erro) {
      if (erro?.status === 400 && erro?.fields) {
        setErrosCampos(erro.fields);
      }
      setErroGeral(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível abrir a mediação agora."
        )
      );
    } finally {
      setEnviando(false);
    }
  }

  if (!aberto) {
    return null;
  }

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="titulo-modal-nova-mediacao"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-3 sm:p-4 overflow-y-auto"
    >
      <div className="w-full max-w-2xl max-h-[92vh] rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] shadow-[var(--shadow-popover)] flex flex-col overflow-hidden">
        <div className="px-5 py-4 border-b border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] flex items-start justify-between gap-3">
          <div className="flex items-start gap-2.5">
            <MessageSquarePlus
              className="w-5 h-5 shrink-0 mt-0.5 text-[var(--color-primary)]"
              aria-hidden="true"
            />
            <div>
              <h2
                id="titulo-modal-nova-mediacao"
                className="text-base sm:text-lg font-semibold text-[var(--text-primary)]"
              >
                Nova Mediação entre Docentes
              </h2>
              <p className="text-xs text-[var(--text-secondary)]">
                Alinhe datas, extensão de horário ou liberações diretamente com outro professor do curso.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onFechar}
            aria-label="Fechar modal de mediação"
            className="min-h-[36px] min-w-[36px] rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] inline-flex items-center justify-center text-[var(--text-secondary)] hover:text-[var(--text-primary)] cursor-pointer shrink-0"
          >
            <X className="w-4 h-4" aria-hidden="true" />
          </button>
        </div>

        <form
          onSubmit={handleSubmit}
          noValidate
          className="flex-1 overflow-y-auto p-5 space-y-4"
        >
          {erroGeral && (
            <div
              role="alert"
              className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-start gap-2"
            >
              <AlertCircle
                className="w-4 h-4 shrink-0 mt-0.5 text-[var(--color-danger)]"
                aria-hidden="true"
              />
              <span>{erroGeral}</span>
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            {/* Colega destinatário */}
            <div className="sm:col-span-2">
              <label
                htmlFor="med-colega"
                className="block text-xs font-semibold text-[var(--text-secondary)] mb-1"
              >
                Professor destinatário{" "}
                <span className="text-[var(--color-danger)]">*</span>
              </label>
              <select
                id="med-colega"
                value={docenteDestinatarioId}
                onChange={(e) => {
                  setDocenteDestinatarioId(e.target.value);
                  setEventoConflitanteId("");
                  setErrosCampos((a) => ({ ...a, docenteDestinatarioId: undefined }));
                }}
                disabled={carregando || enviando}
                className={`w-full min-h-[42px] rounded-lg border px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] ${
                  errosCampos.docenteDestinatarioId
                    ? "border-[var(--color-danger)]"
                    : "border-[var(--border-subtle)] focus:border-[var(--color-primary)]"
                }`}
              >
                <option value="">
                  {carregando ? "Carregando colegas..." : "Selecione um docente"}
                </option>
                {colegas.map((colega) => {
                  const idVal = colega.perfilDocenteId ?? colega.id;
                  const discs = Array.isArray(colega.disciplinas)
                    ? colega.disciplinas.map((d) => d.disciplinaCodigo).filter(Boolean).join(", ")
                    : "";
                  return (
                    <option key={idVal} value={idVal}>
                      {colega.docenteNome || colega.nomeCompleto}
                      {discs ? ` (${discs})` : ""}
                    </option>
                  );
                })}
              </select>
              {errosCampos.docenteDestinatarioId && (
                <p className="mt-1 text-xs text-[var(--color-danger)]">
                  {errosCampos.docenteDestinatarioId}
                </p>
              )}
            </div>

            {/* Sua disciplina */}
            <div>
              <label
                htmlFor="med-oferta"
                className="block text-xs font-semibold text-[var(--text-secondary)] mb-1"
              >
                Sua disciplina envolvida
              </label>
              <select
                id="med-oferta"
                value={ofertaSolicitanteId}
                onChange={(e) => {
                  setOfertaSolicitanteId(e.target.value);
                  setEventoOrigemId("");
                  setErrosCampos((a) => ({ ...a, ofertaSolicitanteId: undefined }));
                }}
                disabled={carregando || enviando}
                className="w-full min-h-[42px] rounded-lg border border-[var(--border-subtle)] px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)]"
              >
                <option value="">Selecione (opcional)</option>
                {minhasOfertasEnriquecidas.map((oferta) => (
                  <option key={oferta.id} value={oferta.id}>
                    {oferta.rotulo}
                  </option>
                ))}
              </select>
              {errosCampos.ofertaSolicitanteId && (
                <p className="mt-1 text-xs text-[var(--color-danger)]">
                  {errosCampos.ofertaSolicitanteId}
                </p>
              )}
            </div>

            {/* Tipo de solicitação */}
            <div>
              <label
                htmlFor="med-tipo"
                className="block text-xs font-semibold text-[var(--text-secondary)] mb-1"
              >
                Tipo de solicitação
              </label>
              <select
                id="med-tipo"
                value={tipoSolicitacao}
                onChange={(e) => setTipoSolicitacao(e.target.value)}
                disabled={enviando}
                className="w-full min-h-[42px] rounded-lg border border-[var(--border-subtle)] px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)]"
              >
                {TIPOS_SOLICITACAO.map((op) => (
                  <option key={op.valor} value={op.valor}>
                    {op.rotulo}
                  </option>
                ))}
              </select>
            </div>

            {/* Sua prova/avaliação envolvida */}
            {minhasProvasFiltradas.length > 0 && (
              <div>
                <label
                  htmlFor="med-evento-origem"
                  className="block text-xs font-semibold text-[var(--text-secondary)] mb-1"
                >
                  Sua avaliação vinculada (opcional)
                </label>
                <select
                  id="med-evento-origem"
                  value={eventoOrigemId}
                  onChange={(e) => setEventoOrigemId(e.target.value)}
                  disabled={enviando}
                  className="w-full min-h-[42px] rounded-lg border border-[var(--border-subtle)] px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)]"
                >
                  <option value="">Selecionar automaticamente / nenhuma</option>
                  {minhasProvasFiltradas.map((ev) => (
                    <option key={ev.id} value={ev.id}>
                      {ev.titulo} ({formatarDataBr(ev.dataEvento)})
                    </option>
                  ))}
                </select>
              </div>
            )}

            {/* Evento do colega */}
            {eventosDoColega.length > 0 && (
              <div>
                <label
                  htmlFor="med-evento-colega"
                  className="block text-xs font-semibold text-[var(--text-secondary)] mb-1"
                >
                  Avaliação / evento do colega (opcional)
                </label>
                <select
                  id="med-evento-colega"
                  value={eventoConflitanteId}
                  onChange={(e) => setEventoConflitanteId(e.target.value)}
                  disabled={enviando}
                  className="w-full min-h-[42px] rounded-lg border border-[var(--border-subtle)] px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)]"
                >
                  <option value="">Nenhum específico</option>
                  {eventosDoColega.map((ev) => (
                    <option key={ev.id} value={ev.id}>
                      {ev.titulo} ({formatarDataBr(ev.data_evento || ev.dataEvento)})
                    </option>
                  ))}
                </select>
              </div>
            )}

            {/* Data proposta */}
            <div>
              <label
                htmlFor="med-data"
                className="block text-xs font-semibold text-[var(--text-secondary)] mb-1"
              >
                Data proposta (opcional)
              </label>
              <input
                id="med-data"
                type="date"
                min={obterHojeIsoLocal()}
                value={dataProposta}
                onChange={(e) => setDataProposta(e.target.value)}
                disabled={enviando}
                className="w-full min-h-[42px] rounded-lg border border-[var(--border-subtle)] px-3 py-2 text-sm font-mono tabular-nums bg-[var(--bg-surface)] text-[var(--text-primary)]"
              />
            </div>

            {/* Faixa proposta */}
            <div>
              <label
                htmlFor="med-faixa"
                className="block text-xs font-semibold text-[var(--text-secondary)] mb-1"
              >
                Faixa horária proposta (opcional)
              </label>
              <select
                id="med-faixa"
                value={faixaHorarioPropostaId}
                onChange={(e) => setFaixaHorarioPropostaId(e.target.value)}
                disabled={enviando}
                className="w-full min-h-[42px] rounded-lg border border-[var(--border-subtle)] px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)]"
              >
                <option value="">Manter / a combinar</option>
                {faixasOrdenadas.map((f) => {
                  const cod = f.codigoSuap || f.codigo || `Faixa #${f.id}`;
                  const ini = formatarHoraCurta(f.horaInicio);
                  const fim = formatarHoraCurta(f.horaFim);
                  return (
                    <option key={f.id} value={f.id}>
                      {ini && fim ? `${cod} (${ini}–${fim})` : cod}
                    </option>
                  );
                })}
              </select>
            </div>

            {tipoSolicitacao === "EXTENSAO_HORARIO" && (
              <div className="sm:col-span-2">
                <label
                  htmlFor="med-minutos-ext"
                  className="block text-xs font-semibold text-[var(--text-secondary)] mb-1"
                >
                  Tempo adicional solicitado
                </label>
                <select
                  id="med-minutos-ext"
                  value={minutosExtensaoProposto}
                  onChange={(e) => setMinutosExtensaoProposto(Number(e.target.value))}
                  disabled={enviando}
                  className="w-full sm:w-48 min-h-[40px] rounded-lg border border-[var(--border-subtle)] px-3 py-2 text-sm font-mono tabular-nums bg-[var(--bg-surface)] text-[var(--text-primary)]"
                >
                  {OPCOES_EXTENSAO.map((m) => (
                    <option key={m} value={m}>
                      +{m} minutos
                    </option>
                  ))}
                </select>
              </div>
            )}

            {/* Mensagem inicial */}
            <div className="sm:col-span-2">
              <label
                htmlFor="med-mensagem"
                className="block text-xs font-semibold text-[var(--text-secondary)] mb-1"
              >
                Mensagem inicial{" "}
                <span className="text-[var(--color-danger)]">*</span>
              </label>
              <textarea
                id="med-mensagem"
                rows={3}
                value={mensagemInicial}
                onChange={(e) => {
                  setMensagemInicial(e.target.value);
                  setErrosCampos((a) => ({ ...a, mensagemInicial: undefined }));
                }}
                placeholder="Explique o motivo da solicitação, alunos em comum ou proposta de acordo..."
                disabled={enviando}
                className={`w-full rounded-lg border px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] ${
                  errosCampos.mensagemInicial
                    ? "border-[var(--color-danger)]"
                    : "border-[var(--border-subtle)] focus:border-[var(--color-primary)]"
                }`}
              />
              {errosCampos.mensagemInicial && (
                <p className="mt-1 text-xs text-[var(--color-danger)]">
                  {errosCampos.mensagemInicial}
                </p>
              )}
            </div>
          </div>

          <div className="pt-3 border-t border-[var(--border-subtle)] flex items-center justify-end gap-2.5">
            <button
              type="button"
              onClick={onFechar}
              disabled={enviando}
              className="min-h-[40px] px-4 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-sm font-medium text-[var(--text-primary)] cursor-pointer"
            >
              Cancelar
            </button>
            <button
              type="submit"
              disabled={enviando}
              className="min-h-[40px] px-5 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center gap-2 cursor-pointer"
            >
              {enviando ? (
                <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />
              ) : (
                <Send className="w-4 h-4" aria-hidden="true" />
              )}
              <span>Enviar solicitação</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
