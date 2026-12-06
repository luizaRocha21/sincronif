import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  CalendarClock,
  Check,
  CheckCircle2,
  Loader2,
  MessageSquare,
  RefreshCw,
  Send,
  Sparkles,
  X,
  XCircle,
} from "lucide-react";
import { obterTokenAutenticacao } from "../services/api.js";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

const BADGES_NEGOCIACAO = {
  ABERTA: {
    texto: "Aberta",
    classe: "bg-amber-50 text-amber-800 border-amber-200",
  },
  EM_DIALOGO: {
    texto: "Em diálogo",
    classe: "bg-sky-50 text-sky-800 border-sky-200",
  },
  ESCALADA_COORDENACAO: {
    texto: "Escalada coordenação",
    classe: "bg-red-50 text-red-700 border-red-200",
  },
  ACORDO_ESTABELECIDO: {
    texto: "Acordo estabelecido",
    classe: "bg-[#EEF5F1] text-[#14482C] border-[#1B5E3A]/25",
  },
  RESOLVIDA: {
    texto: "Resolvida",
    classe: "bg-[#EEF5F1] text-[#14482C] border-[#1B5E3A]/25",
  },
  ENCERRADA_SEM_ACORDO: {
    texto: "Encerrada sem acordo",
    classe: "bg-slate-100 text-slate-700 border-slate-200",
  },
};

const BADGES_FLUXO = {
  PENDENTE_TURMA: {
    texto: "Pendente turma",
    classe: "bg-amber-50 text-amber-800 border-amber-200",
  },
  PENDENTE_DOCENTE: {
    texto: "Pendente docente",
    classe: "bg-amber-50 text-amber-800 border-amber-200",
  },
  PENDENTE_COORDENACAO: {
    texto: "Pendente coordenação",
    classe: "bg-sky-50 text-sky-800 border-sky-200",
  },
  APROVADA: {
    texto: "Aprovada",
    classe: "bg-[#EEF5F1] text-[#14482C] border-[#1B5E3A]/25",
  },
  REJEITADA: {
    texto: "Recusada",
    classe: "bg-red-50 text-red-700 border-red-200",
  },
  CANCELADA: {
    texto: "Cancelada",
    classe: "bg-slate-100 text-slate-600 border-slate-200",
  },
};

const STATUS_NEGOCIACAO_ABERTOS = new Set([
  "ABERTA",
  "EM_DIALOGO",
  "ESCALADA_COORDENACAO",
]);

const STATUS_ACORDO_FINAIS = new Set(["APROVADA", "REJEITADA", "CANCELADA"]);

function montarHeaders(token, comJson = true) {
  const headers = { Accept: "application/json" };
  if (comJson) {
    headers["Content-Type"] = "application/json";
  }
  const jwt = token || obterTokenAutenticacao();
  if (jwt) {
    headers.Authorization = `Bearer ${jwt}`;
  }
  return headers;
}

function formatarDataBr(dataIso) {
  if (!dataIso) {
    return "--/--/----";
  }
  const partes = String(dataIso).split("-");
  if (partes.length !== 3) {
    return String(dataIso);
  }
  return `${partes[2]}/${partes[1]}/${partes[0]}`;
}

function formatarHoraCurta(valor) {
  if (!valor) {
    return "";
  }
  return String(valor).slice(0, 5);
}

function formatarDataHoraBr(valorIso) {
  if (!valorIso) {
    return "";
  }
  try {
    const data = new Date(valorIso);
    if (Number.isNaN(data.getTime())) {
      return String(valorIso);
    }
    return data.toLocaleString("pt-BR", {
      day: "2-digit",
      month: "2-digit",
      hour: "2-digit",
      minute: "2-digit",
    });
  } catch {
    return String(valorIso);
  }
}

/**
 * Central de Mediação Docente com duas abas:
 * 1. "Negociações de Conflito": lista threads contextualizadas, exibe histórico de mensagens,
 *    envia contrapropostas e conclui transacionalmente a negociação atualizando eventos.
 * 2. "Reposições & Acordos": calcula ranking VERDE/AMARELO de slots para reposição,
 *    permite abrir solicitação nível AMARELO e aceitar/recusar acordos de liberação.
 */
export default function CentralMediacaoDocente({ token = null }) {
  const [abaInterna, setAbaInterna] = useState("NEGOCIACOES");

  // --- Estado Aba 1: Negociações de Conflito ---
  const [negociacoes, setNegociacoes] = useState([]);
  const [filtroStatusNegociacao, setFiltroStatusNegociacao] = useState("TODOS");
  const [negociacaoSelecionadaId, setNegociacaoSelecionadaId] = useState(null);
  const [mensagens, setMensagens] = useState([]);
  const [carregandoNegociacoes, setCarregandoNegociacoes] = useState(true);
  const [carregandoMensagens, setCarregandoMensagens] = useState(false);
  const [erroNegociacoes, setErroNegociacoes] = useState("");
  const [avisoNegociacoes, setAvisoNegociacoes] = useState("");

  // Form nova mensagem
  const [conteudoMensagem, setConteudoMensagem] = useState("");
  const [dataPropostaAlternativa, setDataPropostaAlternativa] = useState("");
  const [ehPropostaOficial, setEhPropostaOficial] = useState(false);
  const [errosCamposMensagem, setErrosCamposMensagem] = useState({});
  const [enviandoMensagem, setEnviandoMensagem] = useState(false);

  // Form concluir negociação
  const [mostrarConclusao, setMostrarConclusao] = useState(false);
  const [statusFinalNegociacao, setStatusFinalNegociacao] = useState(
    "ACORDO_ESTABELECIDO"
  );
  const [statusEventoPrincipal, setStatusEventoPrincipal] = useState("CONFIRMADO");
  const [novaDataEventoPrincipal, setNovaDataEventoPrincipal] = useState("");
  const [parecerConclusao, setParecerConclusao] = useState("");
  const [concluindoNegociacao, setConcluindoNegociacao] = useState(false);

  // --- Estado Aba 2: Reposições & Acordos ---
  const [sessoesOrigem, setSessoesOrigem] = useState([]);
  const [sessaoOrigemId, setSessaoOrigemId] = useState("");
  const [calculandoOpcoes, setCalculandoOpcoes] = useState(false);
  const [opcoesReposicao, setOpcoesReposicao] = useState(null);
  const [erroOpcoes, setErroOpcoes] = useState("");

  const [solicitacoes, setSolicitacoes] = useState([]);
  const [acordos, setAcordos] = useState([]);
  const [carregandoReposicoes, setCarregandoReposicoes] = useState(false);
  const [erroReposicoes, setErroReposicoes] = useState("");
  const [avisoReposicoes, setAvisoReposicoes] = useState("");

  // Aceitar / Recusar acordo inline
  const [acordoEmAceite, setAcordoEmAceite] = useState(null);
  const [salaAceite, setSalaAceite] = useState("");
  const [conteudoAceite, setConteudoAceite] = useState("");
  const [observacaoAceite, setObservacaoAceite] = useState("");
  const [parecerAceite, setParecerAceite] = useState("");
  const [acordoEmRecusaId, setAcordoEmRecusaId] = useState(null);
  const [processandoAcordoId, setProcessandoAcordoId] = useState(null);

  const negociacaoSelecionada = useMemo(() => {
    return (
      negociacoes.find((item) => item.id === negociacaoSelecionadaId) || null
    );
  }, [negociacaoSelecionadaId, negociacoes]);

  const carregarNegociacoes = useCallback(async () => {
    setCarregandoNegociacoes(true);
    setErroNegociacoes("");
    try {
      const qsStatus =
        filtroStatusNegociacao !== "TODOS"
          ? `&status=${encodeURIComponent(filtroStatusNegociacao)}`
          : "";
      const resposta = await fetch(
        `${API_BASE_URL}/negociacoes-conflito/findall?size=50${qsStatus}`,
        {
          method: "GET",
          headers: montarHeaders(token, false),
        }
      );
      const data = await resposta.json().catch(() => null);
      if (!resposta.ok) {
        throw new Error(
          data?.error ||
            data?.message ||
            `Não foi possível carregar negociações (HTTP ${resposta.status}).`
        );
      }
      const lista = Array.isArray(data?.content) ? data.content : [];
      setNegociacoes(lista);
      setNegociacaoSelecionadaId((atual) => {
        if (atual && lista.some((n) => n.id === atual)) {
          return atual;
        }
        return lista.length > 0 ? lista[0].id : null;
      });
    } catch (erro) {
      setErroNegociacoes(
        erro?.message || "Erro ao consultar threads de negociação de conflito."
      );
    } finally {
      setCarregandoNegociacoes(false);
    }
  }, [filtroStatusNegociacao, token]);

  const carregarMensagensThread = useCallback(
    async (negociacaoId) => {
      if (!negociacaoId) {
        setMensagens([]);
        return;
      }
      setCarregandoMensagens(true);
      try {
        const resposta = await fetch(
          `${API_BASE_URL}/negociacoes-conflito/${encodeURIComponent(
            negociacaoId
          )}/mensagens?size=100`,
          {
            method: "GET",
            headers: montarHeaders(token, false),
          }
        );
        const data = await resposta.json().catch(() => null);
        if (!resposta.ok) {
          throw new Error(
            data?.error ||
              data?.message ||
              `Erro ao listar mensagens (HTTP ${resposta.status}).`
          );
        }
        setMensagens(Array.isArray(data?.content) ? data.content : []);
      } catch (erro) {
        setErroNegociacoes(
          erro?.message || "Não foi possível carregar as mensagens desta thread."
        );
        setMensagens([]);
      } finally {
        setCarregandoMensagens(false);
      }
    },
    [token]
  );

  const carregarDadosReposicoes = useCallback(async () => {
    setCarregandoReposicoes(true);
    setErroReposicoes("");
    const headers = montarHeaders(token, false);

    const [sessoesRes, solicitacoesRes, acordosRes] = await Promise.allSettled([
      fetch(`${API_BASE_URL}/sessoes-aula/findall?size=100`, { headers }).then(
        async (r) => {
          const d = await r.json().catch(() => null);
          if (!r.ok) {
            throw new Error(d?.error || `HTTP ${r.status}`);
          }
          return Array.isArray(d?.content) ? d.content : [];
        }
      ),
      fetch(`${API_BASE_URL}/solicitacoes-reposicao/findall?size=50`, {
        headers,
      }).then(async (r) => {
        const d = await r.json().catch(() => null);
        if (!r.ok) {
          throw new Error(d?.error || `HTTP ${r.status}`);
        }
        return Array.isArray(d?.content) ? d.content : [];
      }),
      fetch(`${API_BASE_URL}/acordos-liberacao/findall?size=50`, {
        headers,
      }).then(async (r) => {
        const d = await r.json().catch(() => null);
        if (!r.ok) {
          throw new Error(d?.error || `HTTP ${r.status}`);
        }
        return Array.isArray(d?.content) ? d.content : [];
      }),
    ]);

    if (sessoesRes.status === "fulfilled") {
      setSessoesOrigem(sessoesRes.value);
      setSessaoOrigemId((atual) =>
        atual
          ? atual
          : sessoesRes.value.length > 0
          ? String(sessoesRes.value[0].id)
          : ""
      );
    }
    if (solicitacoesRes.status === "fulfilled") {
      setSolicitacoes(solicitacoesRes.value);
    }
    if (acordosRes.status === "fulfilled") {
      setAcordos(acordosRes.value);
    }

    if (
      sessoesRes.status === "rejected" &&
      solicitacoesRes.status === "rejected" &&
      acordosRes.status === "rejected"
    ) {
      setErroReposicoes(
        `Não foi possível consultar sessões e acordos de liberação em ${API_BASE_URL}.`
      );
    }
    setCarregandoReposicoes(false);
  }, [token]);

  useEffect(() => {
    if (abaInterna === "NEGOCIACOES") {
      carregarNegociacoes();
    } else {
      carregarDadosReposicoes();
    }
  }, [abaInterna, carregarDadosReposicoes, carregarNegociacoes]);

  useEffect(() => {
    if (abaInterna === "NEGOCIACOES" && negociacaoSelecionadaId) {
      carregarMensagensThread(negociacaoSelecionadaId);
    }
  }, [abaInterna, carregarMensagensThread, negociacaoSelecionadaId]);

  function handleSelecionarAbaInterna(novaAba) {
    setAbaInterna(novaAba);
  }

  function handleAlterarFiltroStatusNegociacao(event) {
    setFiltroStatusNegociacao(event.target.value);
  }

  function handleSelecionarNegociacao(id) {
    setNegociacaoSelecionadaId(id);
    setMostrarConclusao(false);
    setErroNegociacoes("");
    setAvisoNegociacoes("");
    setErrosCamposMensagem({});
  }

  async function handleEnviarMensagem(event) {
    event.preventDefault();
    if (!negociacaoSelecionada) {
      return;
    }
    setErroNegociacoes("");
    setAvisoNegociacoes("");
    setErrosCamposMensagem({});

    if (!conteudoMensagem.trim()) {
      setErrosCamposMensagem({
        conteudo: "Digite o conteúdo da mensagem antes de enviar.",
      });
      return;
    }

    setEnviandoMensagem(true);
    try {
      const resposta = await fetch(
        `${API_BASE_URL}/negociacoes-conflito/${encodeURIComponent(
          negociacaoSelecionada.id
        )}/mensagens`,
        {
          method: "POST",
          headers: montarHeaders(token, true),
          body: JSON.stringify({
            conteudo: conteudoMensagem.trim(),
            data_proposta_alternativa: dataPropostaAlternativa || null,
            eh_proposta_oficial: Boolean(ehPropostaOficial),
          }),
        }
      );
      const data = await resposta.json().catch(() => null);
      if (resposta.status === 400) {
        if (data?.fields) {
          setErrosCamposMensagem(data.fields);
        }
        throw new Error(
          data?.error || data?.message || "Revise os dados da mensagem."
        );
      }
      if (!resposta.ok) {
        throw new Error(
          data?.error ||
            data?.message ||
            `Não foi possível enviar mensagem (HTTP ${resposta.status}).`
        );
      }

      setMensagens((anterior) => [...anterior, data]);
      setConteudoMensagem("");
      setDataPropostaAlternativa("");
      setEhPropostaOficial(false);
      setAvisoNegociacoes("Mensagem registrada na thread de negociação.");
      carregarNegociacoes();
    } catch (erro) {
      setErroNegociacoes(
        erro?.message || "Falha ao enviar mensagem na negociação."
      );
    } finally {
      setEnviandoMensagem(false);
    }
  }

  async function handleConcluirNegociacao(event) {
    event.preventDefault();
    if (!negociacaoSelecionada) {
      return;
    }
    setConcluindoNegociacao(true);
    setErroNegociacoes("");
    setAvisoNegociacoes("");

    try {
      const resposta = await fetch(
        `${API_BASE_URL}/negociacoes-conflito/${encodeURIComponent(
          negociacaoSelecionada.id
        )}/concluir`,
        {
          method: "POST",
          headers: montarHeaders(token, true),
          body: JSON.stringify({
            status_final_negociacao: statusFinalNegociacao,
            status_evento_principal: statusEventoPrincipal,
            nova_data_evento_principal: novaDataEventoPrincipal || null,
            parecer_conclusao: parecerConclusao.trim() || null,
          }),
        }
      );
      const data = await resposta.json().catch(() => null);
      if (!resposta.ok) {
        throw new Error(
          data?.error ||
            data?.message ||
            `Não foi possível concluir a negociação (HTTP ${resposta.status}).`
        );
      }

      setMostrarConclusao(false);
      setParecerConclusao("");
      setNovaDataEventoPrincipal("");
      setAvisoNegociacoes(
        `Negociação #${negociacaoSelecionada.id} concluída. Evento #${data.evento_principal_id} atualizado para ${data.status_evento_principal}.`
      );
      await carregarNegociacoes();
      await carregarMensagensThread(negociacaoSelecionada.id);
    } catch (erro) {
      setErroNegociacoes(
        erro?.message || "Erro ao concluir a negociação de conflito."
      );
    } finally {
      setConcluindoNegociacao(false);
    }
  }

  async function handleCalcularOpcoesReposicao(event) {
    event.preventDefault();
    setErroOpcoes("");
    setOpcoesReposicao(null);

    if (!sessaoOrigemId) {
      setErroOpcoes("Selecione uma sessão de aula de origem para calcular o ranking.");
      return;
    }

    setCalculandoOpcoes(true);
    try {
      const resposta = await fetch(
        `${API_BASE_URL}/motor-conflito/sessoes/${encodeURIComponent(
          sessaoOrigemId
        )}/opcoes-reposicao?limite=12`,
        {
          method: "GET",
          headers: montarHeaders(token, false),
        }
      );
      const data = await resposta.json().catch(() => null);
      if (!resposta.ok) {
        throw new Error(
          data?.error ||
            data?.message ||
            `Não foi possível calcular opções de reposição (HTTP ${resposta.status}).`
        );
      }
      setOpcoesReposicao(data);
    } catch (erro) {
      setErroOpcoes(
        erro?.message || "Erro ao consultar o motor de reposições."
      );
    } finally {
      setCalculandoOpcoes(false);
    }
  }

  function handleAbrirConfirmacaoAceite(acordo) {
    setAcordoEmRecusaId(null);
    setAcordoEmAceite(acordo);
    setSalaAceite("");
    setConteudoAceite("");
    setObservacaoAceite(acordo.atividade_compensatoria || "");
    setParecerAceite("");
    setErroReposicoes("");
    setAvisoReposicoes("");
  }

  async function handleConfirmarAceiteAcordo(event) {
    event.preventDefault();
    if (!acordoEmAceite) {
      return;
    }
    setProcessandoAcordoId(acordoEmAceite.id);
    setErroReposicoes("");
    setAvisoReposicoes("");

    try {
      const resposta = await fetch(
        `${API_BASE_URL}/acordos-liberacao/${encodeURIComponent(
          acordoEmAceite.id
        )}/aceitar`,
        {
          method: "POST",
          headers: montarHeaders(token, true),
          body: JSON.stringify({
            sala_utilizada: salaAceite.trim() || null,
            conteudo_programatico: conteudoAceite.trim() || null,
            observacao_estudantes: observacaoAceite.trim() || null,
            parecer_final: parecerAceite.trim() || null,
          }),
        }
      );
      const data = await resposta.json().catch(() => null);
      if (!resposta.ok) {
        throw new Error(
          data?.error ||
            data?.message ||
            `Não foi possível aceitar o acordo (HTTP ${resposta.status}).`
        );
      }

      const sessaoGeradaId = data?.sessao_gerada?.id;
      const totalNotificados = data?.total_usuarios_notificados ?? 0;
      const totalPush = data?.total_push_enviados ?? 0;

      setAvisoReposicoes(
        `Acordo #${acordoEmAceite.id} aceito! Sessão REPOSICAO #${
          sessaoGeradaId ?? "—"
        } criada automaticamente (${totalNotificados} envolvido(s), ${totalPush} push enviado(s)).`
      );
      setAcordoEmAceite(null);
      await carregarDadosReposicoes();
    } catch (erro) {
      setErroReposicoes(
        erro?.message || "Erro ao aceitar o acordo de liberação."
      );
    } finally {
      setProcessandoAcordoId(null);
    }
  }

  async function handleConfirmarRecusaAcordo(acordo) {
    setProcessandoAcordoId(acordo.id);
    setErroReposicoes("");
    setAvisoReposicoes("");

    try {
      const resposta = await fetch(`${API_BASE_URL}/acordos-liberacao/update`, {
        method: "PUT",
        headers: montarHeaders(token, true),
        body: JSON.stringify({
          id: acordo.id,
          curso_id: acordo.curso_id,
          solicitacao_reposicao_id: acordo.solicitacao_reposicao_id ?? null,
          sessao_aula_id: acordo.sessao_aula_id,
          docente_cedente_id: acordo.docente_cedente_id,
          docente_receptor_id: acordo.docente_receptor_id ?? null,
          representante_turma_id: acordo.representante_turma_id ?? null,
          data_acordo: acordo.data_acordo,
          faixa_horario_reposicao_id: acordo.faixa_horario_reposicao_id ?? null,
          tipo_acordo: acordo.tipo_acordo || "LIBERACAO_HORARIO",
          atividade_compensatoria: acordo.atividade_compensatoria || null,
          status: "REJEITADA",
        }),
      });

      if (resposta.status !== 204 && !resposta.ok) {
        const data = await resposta.json().catch(() => null);
        throw new Error(
          data?.error ||
            data?.message ||
            `Não foi possível recusar o acordo (HTTP ${resposta.status}).`
        );
      }

      setAcordoEmRecusaId(null);
      setAvisoReposicoes(
        `Acordo de liberação #${acordo.id} recusado e marcado como REJEITADA.`
      );
      await carregarDadosReposicoes();
    } catch (erro) {
      setErroReposicoes(
        erro?.message || "Erro ao recusar o acordo de liberação."
      );
    } finally {
      setProcessandoAcordoId(null);
    }
  }

  function renderizarBadge(mapa, valor) {
    const cfg = mapa[valor] || {
      texto: valor || "Indefinido",
      classe: "bg-slate-100 text-slate-700 border-slate-200",
    };
    return (
      <span
        className={`inline-flex items-center px-2 py-0.5 rounded-md border text-[11px] font-medium whitespace-nowrap ${cfg.classe}`}
      >
        {cfg.texto}
      </span>
    );
  }

  return (
    <section
      aria-label="Central de Mediação Docente"
      className="bg-white border border-slate-200 rounded-xl p-5 sm:p-6 space-y-6"
    >
      {/* Cabeçalho e abas principais */}
      <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4 pb-5 border-b border-slate-200">
        <div>
          <h2 className="text-lg sm:text-xl font-semibold text-slate-900 tracking-tight">
            Central de Mediação Docente
          </h2>
          <p className="mt-1 text-sm text-slate-600">
            Resolva conflitos de datas em diálogo contextualizado e gerencie reposições e acordos de liberação.
          </p>
        </div>

        <div
          role="tablist"
          aria-label="Abas da Central de Mediação Docente"
          className="inline-flex items-center p-1 rounded-lg bg-slate-100 self-start"
        >
          <button
            type="button"
            role="tab"
            aria-selected={abaInterna === "NEGOCIACOES"}
            onClick={() => handleSelecionarAbaInterna("NEGOCIACOES")}
            className={`min-h-[40px] px-4 py-1.5 rounded-md text-sm font-medium inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer ${
              abaInterna === "NEGOCIACOES"
                ? "bg-white text-slate-900 shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            <MessageSquare className="w-4 h-4 shrink-0" aria-hidden="true" />
            <span>Negociações de Conflito</span>
          </button>

          <button
            type="button"
            role="tab"
            aria-selected={abaInterna === "REPOSICOES"}
            onClick={() => handleSelecionarAbaInterna("REPOSICOES")}
            className={`min-h-[40px] px-4 py-1.5 rounded-md text-sm font-medium inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer ${
              abaInterna === "REPOSICOES"
                ? "bg-white text-slate-900 shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            <CalendarClock className="w-4 h-4 shrink-0" aria-hidden="true" />
            <span>Reposições &amp; Acordos</span>
          </button>
        </div>
      </div>

      {/* ===================== ABA 1: NEGOCIAÇÕES DE CONFLITO ===================== */}
      {abaInterna === "NEGOCIACOES" && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2">
              <label
                htmlFor="filtro-status-negociacao"
                className="text-xs font-medium text-slate-600"
              >
                Status
              </label>
              <select
                id="filtro-status-negociacao"
                value={filtroStatusNegociacao}
                onChange={handleAlterarFiltroStatusNegociacao}
                className="min-h-[40px] px-3 py-1.5 rounded-lg border border-slate-300 bg-white text-sm text-slate-800"
              >
                <option value="TODOS">Todos os status</option>
                <option value="ABERTA">Abertas</option>
                <option value="EM_DIALOGO">Em diálogo</option>
                <option value="ESCALADA_COORDENACAO">Escaladas à coordenação</option>
                <option value="ACORDO_ESTABELECIDO">Acordo estabelecido</option>
                <option value="RESOLVIDA">Resolvidas</option>
                <option value="ENCERRADA_SEM_ACORDO">Encerradas sem acordo</option>
              </select>
            </div>

            <button
              type="button"
              onClick={carregarNegociacoes}
              disabled={carregandoNegociacoes}
              className="min-h-[40px] px-3.5 py-2 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 text-xs font-medium text-slate-700 inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
            >
              <RefreshCw
                className={`w-3.5 h-3.5 ${
                  carregandoNegociacoes ? "animate-spin" : ""
                }`}
                aria-hidden="true"
              />
              <span>Atualizar threads</span>
            </button>
          </div>

          {avisoNegociacoes && (
            <div
              role="status"
              className="rounded-lg border border-[#1B5E3A]/30 bg-[#EEF5F1] px-4 py-3 text-sm text-[#14482C] flex items-center gap-2"
            >
              <CheckCircle2 className="w-4 h-4 shrink-0 text-[#1B5E3A]" aria-hidden="true" />
              <span>{avisoNegociacoes}</span>
            </div>
          )}

          {erroNegociacoes && (
            <div
              role="alert"
              className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800 flex items-center gap-2"
            >
              <AlertCircle className="w-4 h-4 shrink-0 text-red-600" aria-hidden="true" />
              <span>{erroNegociacoes}</span>
            </div>
          )}

          <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
            {/* Lista lateral de threads */}
            <div className="lg:col-span-5 border border-slate-200 rounded-lg overflow-hidden">
              <div className="px-4 py-3 bg-[#F7F9F8] border-b border-slate-200 flex items-center justify-between text-xs font-semibold text-slate-600">
                <span>Threads de conflito</span>
                <span className="font-mono tabular-nums">{negociacoes.length}</span>
              </div>

              {carregandoNegociacoes ? (
                <div className="p-4 space-y-3 animate-pulse">
                  {[1, 2, 3].map((idx) => (
                    <div key={idx} className="h-16 bg-slate-100 rounded-lg" />
                  ))}
                </div>
              ) : negociacoes.length === 0 ? (
                <div className="p-6 text-center text-sm text-slate-600">
                  Nenhuma negociação de conflito encontrada para o filtro atual.
                </div>
              ) : (
                <ul className="divide-y divide-slate-200 max-h-[540px] overflow-y-auto">
                  {negociacoes.map((neg) => {
                    const selecionada = neg.id === negociacaoSelecionadaId;
                    return (
                      <li key={neg.id}>
                        <button
                          type="button"
                          onClick={() => handleSelecionarNegociacao(neg.id)}
                          className={`w-full p-4 text-left transition-colors cursor-pointer space-y-1.5 ${
                            selecionada
                              ? "bg-[#EEF5F1]"
                              : "bg-white hover:bg-slate-50"
                          }`}
                        >
                          <div className="flex items-center justify-between gap-2">
                            <span className="text-xs font-mono tabular-nums font-semibold text-slate-700">
                              Thread #{neg.id} · Evento #{neg.evento_principal_id}
                            </span>
                            {renderizarBadge(BADGES_NEGOCIACAO, neg.status)}
                          </div>
                          <p className="text-sm font-medium text-slate-900 line-clamp-2">
                            {neg.motivo_conflito}
                          </p>
                          <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500 font-mono tabular-nums">
                            <span>Conflito: {formatarDataBr(neg.data_conflito)}</span>
                            {neg.nova_data_proposta && (
                              <>
                                <span aria-hidden="true">·</span>
                                <span className="text-[#1B5E3A] font-medium">
                                  Proposta: {formatarDataBr(neg.nova_data_proposta)}
                                </span>
                              </>
                            )}
                          </div>
                        </button>
                      </li>
                    );
                  })}
                </ul>
              )}
            </div>

            {/* Thread de mensagens + Conclusão transacional */}
            <div className="lg:col-span-7 border border-slate-200 rounded-lg bg-[#F7F9F8] flex flex-col">
              {!negociacaoSelecionada ? (
                <div className="p-10 text-center text-sm text-slate-600">
                  Selecione uma negociação ao lado para visualizar o diálogo e registrar propostas.
                </div>
              ) : (
                <>
                  <div className="p-4 bg-white border-b border-slate-200 flex flex-wrap items-start justify-between gap-3">
                    <div className="space-y-1">
                      <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500 font-mono tabular-nums">
                        <span className="font-semibold text-slate-800">
                          Negociação #{negociacaoSelecionada.id}
                        </span>
                        <span aria-hidden="true">·</span>
                        <span>Curso #{negociacaoSelecionada.curso_id}</span>
                        <span aria-hidden="true">·</span>
                        <span>
                          Evento #{negociacaoSelecionada.evento_principal_id}
                          {negociacaoSelecionada.evento_conflitante_id
                            ? ` × #${negociacaoSelecionada.evento_conflitante_id}`
                            : ""}
                        </span>
                      </div>
                      <h3 className="text-sm font-semibold text-slate-900">
                        {negociacaoSelecionada.motivo_conflito}
                      </h3>
                    </div>

                    <div className="flex items-center gap-2">
                      {renderizarBadge(
                        BADGES_NEGOCIACAO,
                        negociacaoSelecionada.status
                      )}
                      {STATUS_NEGOCIACAO_ABERTOS.has(
                        negociacaoSelecionada.status
                      ) && (
                        <button
                          type="button"
                          onClick={() => setMostrarConclusao((v) => !v)}
                          className="min-h-[36px] px-3 py-1.5 rounded-lg border border-[#1B5E3A] bg-[#EEF5F1] hover:bg-[#DFECE4] text-[#14482C] text-xs font-semibold whitespace-nowrap cursor-pointer"
                        >
                          {mostrarConclusao ? "Fechar conclusão" : "Concluir negociação"}
                        </button>
                      )}
                    </div>
                  </div>

                  {/* Painel de conclusão transacional */}
                  {mostrarConclusao && (
                    <form
                      onSubmit={handleConcluirNegociacao}
                      className="p-4 bg-white border-b border-slate-200 space-y-3"
                    >
                      <p className="text-xs font-semibold text-slate-900">
                        Encerramento transacional (atualiza status dos eventos em EM_ALINHAMENTO)
                      </p>
                      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                        <div>
                          <label
                            htmlFor="concluir-status-neg"
                            className="block text-xs font-medium text-slate-700 mb-1"
                          >
                            Resultado da negociação
                          </label>
                          <select
                            id="concluir-status-neg"
                            value={statusFinalNegociacao}
                            onChange={(e) => setStatusFinalNegociacao(e.target.value)}
                            className="w-full min-h-[38px] px-2.5 py-1.5 rounded-lg border border-slate-300 text-xs"
                          >
                            <option value="ACORDO_ESTABELECIDO">Acordo estabelecido</option>
                            <option value="RESOLVIDA">Resolvida</option>
                            <option value="ENCERRADA_SEM_ACORDO">Encerrada sem acordo</option>
                          </select>
                        </div>

                        <div>
                          <label
                            htmlFor="concluir-status-ev"
                            className="block text-xs font-medium text-slate-700 mb-1"
                          >
                            Novo status do evento
                          </label>
                          <select
                            id="concluir-status-ev"
                            value={statusEventoPrincipal}
                            onChange={(e) => setStatusEventoPrincipal(e.target.value)}
                            className="w-full min-h-[38px] px-2.5 py-1.5 rounded-lg border border-slate-300 text-xs"
                          >
                            <option value="CONFIRMADO">Confirmado</option>
                            <option value="REMARCADO">Remarcado</option>
                            <option value="CANCELADO">Cancelado</option>
                          </select>
                        </div>

                        <div>
                          <label
                            htmlFor="concluir-nova-data"
                            className="block text-xs font-medium text-slate-700 mb-1"
                          >
                            Nova data (se remarcado)
                          </label>
                          <input
                            id="concluir-nova-data"
                            type="date"
                            value={novaDataEventoPrincipal}
                            onChange={(e) =>
                              setNovaDataEventoPrincipal(e.target.value)
                            }
                            className="w-full min-h-[38px] px-2.5 py-1.5 rounded-lg border border-slate-300 text-xs font-mono tabular-nums"
                          />
                        </div>
                      </div>

                      <div>
                        <label
                          htmlFor="concluir-parecer"
                          className="block text-xs font-medium text-slate-700 mb-1"
                        >
                          Parecer oficial de encerramento (opcional)
                        </label>
                        <input
                          id="concluir-parecer"
                          type="text"
                          value={parecerConclusao}
                          onChange={(e) => setParecerConclusao(e.target.value)}
                          placeholder="Resumo do consenso firmado entre os docentes"
                          className="w-full min-h-[38px] px-3 py-1.5 rounded-lg border border-slate-300 text-xs"
                        />
                      </div>

                      <div className="flex items-center justify-end gap-2">
                        <button
                          type="button"
                          onClick={() => setMostrarConclusao(false)}
                          className="min-h-[36px] px-3 py-1.5 rounded-lg border border-slate-300 text-xs font-medium text-slate-700 cursor-pointer"
                        >
                          Cancelar
                        </button>
                        <button
                          type="submit"
                          disabled={concluindoNegociacao}
                          className="min-h-[36px] px-4 py-1.5 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] disabled:opacity-60 text-white text-xs font-semibold inline-flex items-center gap-1.5 cursor-pointer"
                        >
                          {concluindoNegociacao ? (
                            <Loader2 className="w-3.5 h-3.5 animate-spin" aria-hidden="true" />
                          ) : (
                            <Check className="w-3.5 h-3.5" aria-hidden="true" />
                          )}
                          <span>Confirmar conclusão</span>
                        </button>
                      </div>
                    </form>
                  )}

                  {/* Histórico de mensagens */}
                  <div className="p-4 space-y-3 max-h-[340px] overflow-y-auto">
                    {carregandoMensagens ? (
                      <div className="space-y-2 animate-pulse">
                        <div className="h-14 bg-white rounded-lg" />
                        <div className="h-14 bg-white rounded-lg" />
                      </div>
                    ) : mensagens.length === 0 ? (
                      <p className="text-xs text-slate-500 text-center py-6">
                        Nenhuma mensagem registrada ainda nesta negociação.
                      </p>
                    ) : (
                      mensagens.map((msg) => (
                        <div
                          key={msg.id}
                          className={`p-3.5 rounded-lg border space-y-1 ${
                            msg.eh_proposta_oficial
                              ? "border-[#1B5E3A]/30 bg-[#EEF5F1]"
                              : "border-slate-200 bg-white"
                          }`}
                        >
                          <div className="flex items-center justify-between gap-2 text-[11px] text-slate-500">
                            <span className="font-mono font-semibold text-slate-700">
                              Usuário #{msg.autor_usuario_id}
                              {msg.eh_proposta_oficial
                                ? " · Proposta oficial"
                                : ""}
                            </span>
                            <span className="font-mono tabular-nums">
                              {formatarDataHoraBr(msg.criado_em)}
                            </span>
                          </div>
                          <p className="text-sm text-slate-900">{msg.conteudo}</p>
                          {msg.data_proposta_alternativa && (
                            <p className="text-xs font-mono tabular-nums text-[#14482C] font-medium">
                              Data alternativa proposta:{" "}
                              {formatarDataBr(msg.data_proposta_alternativa)}
                            </p>
                          )}
                        </div>
                      ))
                    )}
                  </div>

                  {/* Envio de nova mensagem na thread */}
                  {STATUS_NEGOCIACAO_ABERTOS.has(negociacaoSelecionada.status) && (
                    <form
                      onSubmit={handleEnviarMensagem}
                      noValidate
                      className="p-4 bg-white border-t border-slate-200 space-y-3"
                    >
                      <div>
                        <label
                          htmlFor="nova-mensagem-thread"
                          className="block text-xs font-medium text-slate-700 mb-1"
                        >
                          Nova mensagem ou contraproposta
                        </label>
                        <textarea
                          id="nova-mensagem-thread"
                          rows={2}
                          value={conteudoMensagem}
                          onChange={(e) => {
                            setConteudoMensagem(e.target.value);
                            if (errosCamposMensagem.conteudo) {
                              setErrosCamposMensagem({});
                            }
                          }}
                          placeholder="Escreva sua proposta de ajuste de data ou horário..."
                          className={`w-full rounded-lg border px-3 py-2 text-sm text-slate-900 focus:outline-none ${
                            errosCamposMensagem.conteudo
                              ? "border-red-500"
                              : "border-slate-300 focus:border-[#1B5E3A]"
                          }`}
                        />
                        {errosCamposMensagem.conteudo && (
                          <p className="mt-1 text-xs font-medium text-red-700">
                            {errosCamposMensagem.conteudo}
                          </p>
                        )}
                      </div>

                      <div className="flex flex-wrap items-center justify-between gap-3">
                        <div className="flex flex-wrap items-center gap-3">
                          <input
                            type="date"
                            aria-label="Data alternativa proposta"
                            value={dataPropostaAlternativa}
                            onChange={(e) =>
                              setDataPropostaAlternativa(e.target.value)
                            }
                            className="min-h-[38px] px-2.5 py-1.5 rounded-lg border border-slate-300 text-xs font-mono tabular-nums"
                          />
                          <label className="inline-flex items-center gap-2 text-xs text-slate-700 cursor-pointer">
                            <input
                              type="checkbox"
                              checked={ehPropostaOficial}
                              onChange={(e) =>
                                setEhPropostaOficial(e.target.checked)
                              }
                              className="h-4 w-4 rounded border-slate-300 accent-[#1B5E3A]"
                            />
                            <span>Marcar como proposta oficial</span>
                          </label>
                        </div>

                        <button
                          type="submit"
                          disabled={enviandoMensagem}
                          className="min-h-[40px] px-4 py-2 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] disabled:opacity-60 text-white text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
                        >
                          {enviandoMensagem ? (
                            <Loader2 className="w-3.5 h-3.5 animate-spin" aria-hidden="true" />
                          ) : (
                            <Send className="w-3.5 h-3.5" aria-hidden="true" />
                          )}
                          <span>Enviar</span>
                        </button>
                      </div>
                    </form>
                  )}
                </>
              )}
            </div>
          </div>
        </div>
      )}

      {/* ===================== ABA 2: REPOSIÇÕES & ACORDOS ===================== */}
      {abaInterna === "REPOSICOES" && (
        <div className="space-y-6">
          {avisoReposicoes && (
            <div
              role="status"
              className="rounded-lg border border-[#1B5E3A]/30 bg-[#EEF5F1] px-4 py-3 text-sm text-[#14482C] flex items-center gap-2"
            >
              <CheckCircle2 className="w-4 h-4 shrink-0 text-[#1B5E3A]" aria-hidden="true" />
              <span>{avisoReposicoes}</span>
            </div>
          )}

          {erroReposicoes && (
            <div
              role="alert"
              className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800 flex items-center gap-2"
            >
              <AlertCircle className="w-4 h-4 shrink-0 text-red-600" aria-hidden="true" />
              <span>{erroReposicoes}</span>
            </div>
          )}

          {/* Bloco 1: Ranking determinístico VERDE / AMARELO */}
          <div className="border border-slate-200 rounded-lg p-4 bg-[#F7F9F8] space-y-4">
            <form
              onSubmit={handleCalcularOpcoesReposicao}
              className="flex flex-col md:flex-row md:items-end gap-3"
            >
              <div className="flex-1">
                <label
                  htmlFor="sessao-origem-reposicao"
                  className="block text-xs font-semibold text-slate-700 mb-1"
                >
                  Ranking de slots para reposição (VERDE / AMARELO)
                </label>
                <select
                  id="sessao-origem-reposicao"
                  value={sessaoOrigemId}
                  onChange={(e) => setSessaoOrigemId(e.target.value)}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 bg-white text-sm text-slate-900"
                >
                  <option value="">Selecione a sessão de aula a repor</option>
                  {sessoesOrigem.map((sessao) => (
                    <option key={sessao.id} value={sessao.id}>
                      Sessão #{sessao.id} · {formatarDataBr(sessao.data_aula)} · Oferta #
                      {sessao.oferta_disciplina_id} ({sessao.status})
                    </option>
                  ))}
                </select>
              </div>

              <button
                type="submit"
                disabled={calculandoOpcoes || !sessaoOrigemId}
                className="min-h-[42px] px-4 py-2 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] disabled:opacity-50 text-white text-sm font-semibold inline-flex items-center justify-center gap-2 whitespace-nowrap shrink-0 cursor-pointer"
              >
                {calculandoOpcoes ? (
                  <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />
                ) : (
                  <Sparkles className="w-4 h-4" aria-hidden="true" />
                )}
                <span>Calcular ranking VERDE/AMARELO</span>
              </button>
            </form>

            {erroOpcoes && (
              <p className="text-xs font-medium text-red-700">{erroOpcoes}</p>
            )}

            {opcoesReposicao && (
              <div className="space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-600">
                  <span>
                    Janela:{" "}
                    <strong className="font-mono tabular-nums text-slate-800">
                      {formatarDataBr(opcoesReposicao.data_inicio_janela)} –{" "}
                      {formatarDataBr(opcoesReposicao.data_fim_janela)}
                    </strong>
                  </span>
                  <span className="font-mono tabular-nums">
                    VERDE: {opcoesReposicao.total_opcoes_verde ?? 0} · AMARELO:{" "}
                    {opcoesReposicao.total_opcoes_amarelo ?? 0}
                  </span>
                </div>

                {Array.isArray(opcoesReposicao.opcoes) &&
                opcoesReposicao.opcoes.length > 0 ? (
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                    {opcoesReposicao.opcoes.map((opcao, idx) => (
                      <div
                        key={`${opcao.data}-${opcao.faixa_horario_id}-${idx}`}
                        className="p-3.5 rounded-lg border border-slate-200 bg-white space-y-1.5"
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="text-xs font-mono tabular-nums font-semibold text-slate-900">
                            {formatarDataBr(opcao.data)} ({opcao.dia_semana})
                          </span>
                          <span
                            className={`px-2 py-0.5 rounded-md border text-[11px] font-semibold font-mono tabular-nums ${
                              opcao.classificacao === "VERDE"
                                ? "bg-[#EEF5F1] text-[#14482C] border-[#1B5E3A]/25"
                                : "bg-amber-50 text-amber-800 border-amber-200"
                            }`}
                          >
                            {opcao.classificacao} · {opcao.score}/100
                          </span>
                        </div>

                        <p className="text-xs text-slate-700 font-mono tabular-nums">
                          {opcao.faixa_horario_codigo}{" "}
                          {opcao.hora_inicio
                            ? `(${formatarHoraCurta(opcao.hora_inicio)}–${formatarHoraCurta(
                                opcao.hora_fim
                              )})`
                            : ""}
                          {opcao.eh_sabado_referencia
                            ? " · Sábado de referência"
                            : ""}
                        </p>

                        {Array.isArray(opcao.motivos) &&
                          opcao.motivos.length > 0 && (
                            <p className="text-xs text-slate-500">
                              {opcao.motivos.join(" · ")}
                            </p>
                          )}
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="text-xs text-slate-600">
                    Nenhuma opção VERDE ou AMARELO disponível nesta janela.
                  </p>
                )}
              </div>
            )}
          </div>

          {/* Bloco 2: Acordos de Liberação (Aceitar / Recusar) */}
          <div className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div>
                <h3 className="text-base font-semibold text-slate-900">
                  Acordos de Liberação (nível AMARELO)
                </h3>
                <p className="text-xs text-slate-600">
                  Ao aceitar a liberação, o sistema cria automaticamente a sessão REPOSICAO e notifica os envolvidos.
                </p>
              </div>
              <button
                type="button"
                onClick={carregarDadosReposicoes}
                disabled={carregandoReposicoes}
                className="min-h-[38px] px-3 py-1.5 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 text-xs font-medium text-slate-700 inline-flex items-center gap-1.5 cursor-pointer"
              >
                <RefreshCw
                  className={`w-3.5 h-3.5 ${
                    carregandoReposicoes ? "animate-spin" : ""
                  }`}
                  aria-hidden="true"
                />
                <span>Atualizar</span>
              </button>
            </div>

            {carregandoReposicoes ? (
              <div className="space-y-3 animate-pulse">
                <div className="h-24 bg-slate-100 rounded-lg" />
                <div className="h-24 bg-slate-100 rounded-lg" />
              </div>
            ) : acordos.length === 0 ? (
              <div className="border border-slate-200 rounded-lg p-6 text-center text-sm text-slate-600">
                Nenhum acordo de liberação registrado no momento.
              </div>
            ) : (
              <div className="space-y-3">
                {acordos.map((acordo) => {
                  const finalizado =
                    STATUS_ACORDO_FINAIS.has(acordo.status) ||
                    Boolean(acordo.sessao_gerada_id);
                  const processando = processandoAcordoId === acordo.id;
                  const confirmandoAceite = acordoEmAceite?.id === acordo.id;
                  const confirmandoRecusa = acordoEmRecusaId === acordo.id;

                  return (
                    <article
                      key={acordo.id}
                      className="border border-slate-200 rounded-lg p-4 bg-white space-y-3"
                    >
                      <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-2">
                        <div className="space-y-1">
                          <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500 font-mono tabular-nums">
                            <span className="font-semibold text-slate-900">
                              Acordo #{acordo.id}
                            </span>
                            <span aria-hidden="true">·</span>
                            <span>{acordo.tipo_acordo || "LIBERACAO_HORARIO"}</span>
                            <span aria-hidden="true">·</span>
                            <span>Data: {formatarDataBr(acordo.data_acordo)}</span>
                            <span aria-hidden="true">·</span>
                            <span>Sessão ref. #{acordo.sessao_aula_id}</span>
                          </div>
                          {acordo.atividade_compensatoria && (
                            <p className="text-sm text-slate-700">
                              {acordo.atividade_compensatoria}
                            </p>
                          )}
                          {acordo.sessao_gerada_id && (
                            <p className="text-xs font-mono tabular-nums font-semibold text-[#1B5E3A]">
                              Sessão REPOSICAO gerada: #{acordo.sessao_gerada_id}
                            </p>
                          )}
                        </div>

                        {renderizarBadge(BADGES_FLUXO, acordo.status)}
                      </div>

                      {!finalizado && (
                        <div className="flex flex-wrap items-center gap-2 pt-1">
                          <button
                            type="button"
                            disabled={processando}
                            onClick={() => handleAbrirConfirmacaoAceite(acordo)}
                            className="min-h-[40px] px-4 py-2 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] disabled:opacity-60 text-white text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
                          >
                            <Check className="w-4 h-4" aria-hidden="true" />
                            <span>Aceitar liberação</span>
                          </button>

                          <button
                            type="button"
                            disabled={processando}
                            onClick={() => {
                              setAcordoEmAceite(null);
                              setAcordoEmRecusaId(acordo.id);
                            }}
                            className="min-h-[40px] px-4 py-2 rounded-lg border border-red-300 bg-white hover:bg-red-50 disabled:opacity-60 text-red-700 text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
                          >
                            <XCircle className="w-4 h-4" aria-hidden="true" />
                            <span>Recusar liberação</span>
                          </button>
                        </div>
                      )}

                      {/* Confirmação inline de Aceite */}
                      {confirmandoAceite && (
                        <form
                          onSubmit={handleConfirmarAceiteAcordo}
                          className="rounded-lg border border-[#1B5E3A]/30 bg-[#EEF5F1] p-3.5 space-y-3"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <p className="text-xs font-semibold text-[#14482C]">
                              Confirmar aceite do Acordo #{acordo.id} e gerar sessão REPOSICAO
                            </p>
                            <button
                              type="button"
                              onClick={() => setAcordoEmAceite(null)}
                              aria-label="Cancelar aceite"
                              className="p-1 text-slate-600 hover:text-slate-900 cursor-pointer"
                            >
                              <X className="w-4 h-4" aria-hidden="true" />
                            </button>
                          </div>

                          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                            <input
                              type="text"
                              value={salaAceite}
                              onChange={(e) => setSalaAceite(e.target.value)}
                              placeholder="Sala utilizada (opcional)"
                              maxLength={80}
                              className="min-h-[38px] px-3 py-1.5 rounded-lg border border-slate-300 bg-white text-xs"
                            />
                            <input
                              type="text"
                              value={conteudoAceite}
                              onChange={(e) => setConteudoAceite(e.target.value)}
                              placeholder="Conteúdo programático (opcional)"
                              maxLength={255}
                              className="min-h-[38px] px-3 py-1.5 rounded-lg border border-slate-300 bg-white text-xs"
                            />
                            <input
                              type="text"
                              value={observacaoAceite}
                              onChange={(e) => setObservacaoAceite(e.target.value)}
                              placeholder="Observação aos estudantes (opcional)"
                              maxLength={1000}
                              className="min-h-[38px] px-3 py-1.5 rounded-lg border border-slate-300 bg-white text-xs"
                            />
                            <input
                              type="text"
                              value={parecerAceite}
                              onChange={(e) => setParecerAceite(e.target.value)}
                              placeholder="Parecer final (opcional)"
                              maxLength={2000}
                              className="min-h-[38px] px-3 py-1.5 rounded-lg border border-slate-300 bg-white text-xs"
                            />
                          </div>

                          <div className="flex items-center justify-end gap-2">
                            <button
                              type="button"
                              onClick={() => setAcordoEmAceite(null)}
                              className="min-h-[36px] px-3 py-1.5 rounded-lg border border-slate-300 bg-white text-xs font-medium text-slate-700 cursor-pointer"
                            >
                              Cancelar
                            </button>
                            <button
                              type="submit"
                              disabled={processando}
                              className="min-h-[36px] px-4 py-1.5 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] disabled:opacity-60 text-white text-xs font-semibold inline-flex items-center gap-1.5 cursor-pointer"
                            >
                              {processando && (
                                <Loader2 className="w-3.5 h-3.5 animate-spin" aria-hidden="true" />
                              )}
                              <span>Confirmar aceite e notificar</span>
                            </button>
                          </div>
                        </form>
                      )}

                      {/* Confirmação inline de Recusa */}
                      {confirmandoRecusa && (
                        <div className="rounded-lg border border-red-200 bg-red-50 p-3 flex flex-wrap items-center justify-between gap-3">
                          <span className="text-xs font-medium text-red-900">
                            Confirmar recusa do Acordo de Liberação #{acordo.id}?
                          </span>
                          <div className="flex items-center gap-2">
                            <button
                              type="button"
                              onClick={() => setAcordoEmRecusaId(null)}
                              className="min-h-[34px] px-3 py-1 rounded-lg border border-slate-300 bg-white text-xs font-medium text-slate-700 cursor-pointer"
                            >
                              Voltar
                            </button>
                            <button
                              type="button"
                              disabled={processando}
                              onClick={() => handleConfirmarRecusaAcordo(acordo)}
                              className="min-h-[34px] px-3 py-1 rounded-lg bg-red-700 hover:bg-red-800 text-white text-xs font-semibold cursor-pointer"
                            >
                              {processando ? "Recusando..." : "Sim, recusar"}
                            </button>
                          </div>
                        </div>
                      )}
                    </article>
                  );
                })}
              </div>
            )}
          </div>

          {/* Resumo de solicitações AMARELO */}
          {solicitacoes.length > 0 && (
            <div className="space-y-2.5 pt-2 border-t border-slate-200">
              <h3 className="text-sm font-semibold text-slate-900">
                Solicitações de Reposição (nível AMARELO)
              </h3>
              <div className="border border-slate-200 rounded-lg overflow-x-auto">
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="bg-[#F7F9F8] border-b border-slate-200 text-xs font-semibold text-slate-600">
                      <th className="py-2.5 px-4">ID</th>
                      <th className="py-2.5 px-4">Data sugerida</th>
                      <th className="py-2.5 px-4">Oferta</th>
                      <th className="py-2.5 px-4">Justificativa</th>
                      <th className="py-2.5 px-4 text-right">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-200 text-xs">
                    {solicitacoes.map((sol) => (
                      <tr key={sol.id} className="hover:bg-slate-50">
                        <td className="py-2.5 px-4 font-mono tabular-nums font-semibold text-slate-800">
                          #{sol.id}
                        </td>
                        <td className="py-2.5 px-4 font-mono tabular-nums text-slate-700">
                          {formatarDataBr(sol.data_sugerida)}
                        </td>
                        <td className="py-2.5 px-4 font-mono tabular-nums text-slate-700">
                          Oferta #{sol.oferta_disciplina_id}
                        </td>
                        <td className="py-2.5 px-4 text-slate-700 max-w-xs truncate">
                          {sol.justificativa}
                        </td>
                        <td className="py-2.5 px-4 text-right">
                          {renderizarBadge(BADGES_FLUXO, sol.status)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      )}
    </section>
  );
}
