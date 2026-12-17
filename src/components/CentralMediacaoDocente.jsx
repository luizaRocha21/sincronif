import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  AlertTriangle,
  Bus,
  CalendarClock,
  Check,
  CheckCircle2,
  Clock,
  Loader2,
  MessageSquare,
  MessageSquarePlus,
  Plus,
  RefreshCw,
  Send,
  Sparkles,
  Users,
  X,
  XCircle,
} from "lucide-react";
import { useAuth } from "./AuthContext.jsx";
import ConfirmDeleteModal from "./ConfirmDeleteModal.jsx";
import ModalNovaMediacaoDocente from "./ModalNovaMediacaoDocente.jsx";
import {
  enviarMensagemMediacao,
  listarFaixasHorario,
  listarMediacoesDocente,
  obterTokenAutenticacao,
  responderMediacaoDocente,
  sanitizarMensagemErro,
  verificarSessaoExpiradaResposta,
} from "../services/api.js";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

const BADGES_NEGOCIACAO = {
  ABERTA: {
    texto: "Aberta",
    classe: "bg-[var(--color-warning-soft)] text-[var(--text-primary)] border-[var(--color-warning)]",
  },
  EM_DIALOGO: {
    texto: "Em negociação",
    classe: "bg-[var(--bg-surface-muted)] text-[var(--text-primary)] border-[var(--border-strong)]",
  },
  ESCALADA_COORDENACAO: {
    texto: "Escalada coordenação",
    classe: "bg-[var(--color-danger-soft)] text-[var(--text-primary)] border-[var(--color-danger)]",
  },
  ACORDO_ESTABELECIDO: {
    texto: "Aceita",
    classe: "bg-[var(--color-success-soft)] text-[var(--text-primary)] border-[var(--color-success)]",
  },
  RESOLVIDA: {
    texto: "Aceita",
    classe: "bg-[var(--color-success-soft)] text-[var(--text-primary)] border-[var(--color-success)]",
  },
  ENCERRADA_SEM_ACORDO: {
    texto: "Recusada",
    classe: "bg-[var(--color-danger-soft)] text-[var(--text-primary)] border-[var(--color-danger)]",
  },
};

const ROTULOS_TIPO_SOLICITACAO = {
  REMARCAR_PROVA: "Remarcar prova",
  EXTENSAO_HORARIO: "Extensão de horário",
  CONFLITO_MESMO_DIA: "Conflito no mesmo dia",
  ACORDO_LIBERACAO: "Acordo de liberação",
};

const BADGES_FLUXO = {
  PENDENTE_TURMA: {
    texto: "Pendente turma",
    classe: "bg-[var(--color-warning-soft)] text-[var(--text-primary)] border-[var(--color-warning)]",
  },
  PENDENTE_DOCENTE: {
    texto: "Pendente docente",
    classe: "bg-[var(--color-warning-soft)] text-[var(--text-primary)] border-[var(--color-warning)]",
  },
  PENDENTE_COORDENACAO: {
    texto: "Pendente coordenação",
    classe: "bg-[var(--bg-surface-muted)] text-[var(--text-primary)] border-[var(--border-strong)]",
  },
  APROVADA: {
    texto: "Aprovada",
    classe: "bg-[var(--color-success-soft)] text-[var(--text-primary)] border-[var(--color-success)]",
  },
  REJEITADA: {
    texto: "Recusada",
    classe: "bg-[var(--color-danger-soft)] text-[var(--text-primary)] border-[var(--color-danger)]",
  },
  CANCELADA: {
    texto: "Cancelada",
    classe: "bg-[var(--bg-surface-muted)] text-[var(--text-muted)] border-[var(--border-subtle)]",
  },
};

const STATUS_NEGOCIACAO_ABERTOS = new Set([
  "ABERTA",
  "EM_DIALOGO",
  "ESCALADA_COORDENACAO",
]);

const STATUS_ACORDO_FINAIS = new Set(["APROVADA", "REJEITADA", "CANCELADA"]);

const ROTULOS_STATUS_EVENTO = {
  PREVISTO: "Previsto",
  EM_ALINHAMENTO: "Em alinhamento",
  CONFIRMADO: "Confirmado",
  REMARCADO: "Remarcado",
  CANCELADO: "Cancelado",
};

const ROTULOS_STATUS_SESSAO = {
  PENDENTE: "Pendente",
  CONFIRMADA: "Confirmada",
  NEGADA: "Negada",
  ASSINCRONA: "Assíncrona",
  REPOSICAO: "Reposição",
  ANTECIPACAO: "Antecipação",
  LIBERADA_ACORDO: "Liberada por acordo",
  CANCELADA: "Cancelada",
  CANCELADA_DOCENTE: "Cancelada pelo docente",
  CANCELADA_INSTITUCIONAL: "Cancelada pelo campus",
};

const ROTULOS_TIPO_ACORDO = {
  LIBERACAO_HORARIO: "Liberação de horário",
  TROCA_HORARIO: "Troca de horário",
  REPOSICAO_ACORDADA: "Reposição acordada",
};

const ROTULOS_DIA_SEMANA = {
  SEGUNDA: "Seg",
  TERCA: "Ter",
  QUARTA: "Qua",
  QUINTA: "Qui",
  SEXTA: "Sex",
  SABADO: "Sáb",
  DOMINGO: "Dom",
};

const ROTULOS_CLASSIFICACAO = {
  VERDE: "Livre",
  AMARELO: "Com atenção",
};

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

function obterHojeIsoLocal() {
  const agora = new Date();
  const ano = agora.getFullYear();
  const mes = String(agora.getMonth() + 1).padStart(2, "0");
  const dia = String(agora.getDate()).padStart(2, "0");
  return `${ano}-${mes}-${dia}`;
}

function ehSessaoCanceladaReposicao(status) {
  const s = String(status || "").toUpperCase();
  return s === "NEGADA" || s.startsWith("CANCELADA");
}

function ehSessaoElegivelReposicao(sessao, hojeIso) {
  const dataAula = String(sessao?.data_aula || sessao?.dataAula || "").slice(
    0,
    10
  );
  if (!dataAula) {
    return false;
  }
  const status = String(sessao?.status || "").toUpperCase();
  if (dataAula < hojeIso) {
    return ehSessaoCanceladaReposicao(status);
  }
  return status !== "ASSINCRONA";
}

function formatarRotuloSessaoReposicao(sessao) {
  const codigoDisc = String(
    sessao?.disciplina_codigo || sessao?.disciplinaCodigo || ""
  ).trim();
  const nomeDisc = String(
    sessao?.disciplina_nome || sessao?.disciplinaNome || ""
  ).trim();
  const disciplina =
    codigoDisc ||
    nomeDisc ||
    (sessao?.oferta_disciplina_id
      ? `Oferta #${sessao.oferta_disciplina_id}`
      : "Aula");

  const dataBr = formatarDataBr(sessao?.data_aula || sessao?.dataAula);
  const faixa = String(
    sessao?.faixa_horario_codigo ||
      sessao?.faixaHorarioCodigo ||
      sessao?.faixa_horario ||
      sessao?.faixaHorario ||
      ""
  ).trim();
  const statusTexto = ROTULOS_STATUS_SESSAO[sessao?.status] || "Agendada";

  return `${[disciplina, dataBr, faixa].filter(Boolean).join(" · ")} (${statusTexto})`;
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

function obterNomeColegaMediacao(neg) {
  if (!neg) {
    return "Docente";
  }
  if (neg.ehSolicitante) {
    return neg.destinatarioNome || "Docente destinatário";
  }
  if (neg.ehDestinatario) {
    return neg.solicitanteNome || "Docente solicitante";
  }
  return neg.destinatarioNome || neg.solicitanteNome || `Negociação #${neg.id}`;
}

function obterDisciplinasMediacao(neg) {
  const origem = String(neg?.disciplinaOrigemCodigo || "").trim();
  const conflito = String(neg?.disciplinaConflitoCodigo || "").trim();
  if (origem && conflito && origem !== conflito) {
    return `${origem} ↔ ${conflito}`;
  }
  return origem || conflito || "";
}

function resolverConfigBadgeNegociacao(neg) {
  const status = neg?.status;
  if (status === "ENCERRADA_SEM_ACORDO") {
    const msgs = Array.isArray(neg?.mensagens) ? neg.mensagens : [];
    const ultima = msgs[msgs.length - 1];
    if (ultima && /cancelad[oa]/i.test(String(ultima.conteudo || ""))) {
      return {
        texto: "Cancelada",
        classe:
          "bg-[var(--bg-surface-muted)] text-[var(--text-muted)] border-[var(--border-subtle)]",
      };
    }
  }
  return (
    BADGES_NEGOCIACAO[status] || {
      texto: "Em andamento",
      classe:
        "bg-[var(--bg-surface-muted)] text-[var(--text-secondary)] border-[var(--border-subtle)]",
    }
  );
}

/**
 * Central de Mediação Docente com duas abas:
 * 1. "Negociações de Conflito": lista threads contextualizadas professor -> professor, exibe histórico
 *    de mensagens, envia contrapropostas de data/faixa e permite Aceitar / Recusar / Cancelar acordo.
 * 2. "Reposições & Acordos": calcula ranking VERDE/AMARELO de slots para reposição,
 *    permite abrir solicitação nível AMARELO e aceitar/recusar acordos de liberação.
 */
export default function CentralMediacaoDocente({
  token = null,
  negociacaoInicialId,
  contextoNovaMediacao,
  onContextoMediacaoConsumido,
  onMediacaoAlterada,
}) {
  const { usuario } = useAuth();
  const [abaInterna, setAbaInterna] = useState("NEGOCIACOES");

  // --- Estado Aba 1: Negociações de Conflito ---
  const [negociacoes, setNegociacoes] = useState([]);
  const [filtroStatusNegociacao, setFiltroStatusNegociacao] = useState("TODOS");
  const [negociacaoSelecionadaId, setNegociacaoSelecionadaId] = useState(null);
  const [mensagens, setMensagens] = useState([]);
  const [faixasHorarias, setFaixasHorarias] = useState([]);
  const [carregandoNegociacoes, setCarregandoNegociacoes] = useState(true);
  const [carregandoMensagens, setCarregandoMensagens] = useState(false);
  const [erroNegociacoes, setErroNegociacoes] = useState("");
  const [avisoNegociacoes, setAvisoNegociacoes] = useState("");

  // Modal + Nova Mediação
  const [modalNovaMediacaoAberto, setModalNovaMediacaoAberto] = useState(false);
  const [contextoModalMediacao, setContextoModalMediacao] = useState(null);

  // Modal de confirmação de cancelamento
  const [modalCancelarMediacaoAberto, setModalCancelarMediacaoAberto] = useState(false);
  const [respondendoDecisao, setRespondendoDecisao] = useState("");

  // Form nova mensagem / contraproposta
  const [conteudoMensagem, setConteudoMensagem] = useState("");
  const [dataPropostaAlternativa, setDataPropostaAlternativa] = useState("");
  const [faixaHorarioPropostaId, setFaixaHorarioPropostaId] = useState("");
  const [ehPropostaOficial, setEhPropostaOficial] = useState(false);
  const [errosCamposMensagem, setErrosCamposMensagem] = useState({});
  const [enviandoMensagem, setEnviandoMensagem] = useState(false);

  // Form concluir negociação (legado admin/coordenação se necessário)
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

  const hojeIso = useMemo(() => obterHojeIsoLocal(), []);

  const sessoesOrigemElegiveis = useMemo(() => {
    return sessoesOrigem
      .filter((sessao) => ehSessaoElegivelReposicao(sessao, hojeIso))
      .sort((a, b) => {
        const canceladaA = ehSessaoCanceladaReposicao(a?.status) ? 0 : 1;
        const canceladaB = ehSessaoCanceladaReposicao(b?.status) ? 0 : 1;
        if (canceladaA !== canceladaB) {
          return canceladaA - canceladaB;
        }
        const dataA = String(a?.data_aula || a?.dataAula || "");
        const dataB = String(b?.data_aula || b?.dataAula || "");
        const cmpData = dataA.localeCompare(dataB);
        if (cmpData !== 0) {
          return cmpData;
        }
        const faixaA = String(
          a?.faixa_horario_codigo || a?.faixaHorarioCodigo || ""
        );
        const faixaB = String(
          b?.faixa_horario_codigo || b?.faixaHorarioCodigo || ""
        );
        return faixaA.localeCompare(faixaB);
      });
  }, [hojeIso, sessoesOrigem]);

  const faixasNoturnasOrdenadas = useMemo(() => {
    const noturnas = new Set(["N12", "N34", "N56"]);
    return faixasHorarias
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
  }, [faixasHorarias]);

  const negociacoesVisiveis = useMemo(() => {
    if (filtroStatusNegociacao === "ACEITAS") {
      return negociacoes.filter(
        (n) =>
          n.status === "ACORDO_ESTABELECIDO" || n.status === "RESOLVIDA"
      );
    }
    return negociacoes;
  }, [filtroStatusNegociacao, negociacoes]);

  const negociacaoSelecionada = useMemo(() => {
    return (
      negociacoesVisiveis.find((item) => item.id === negociacaoSelecionadaId) ||
      null
    );
  }, [negociacaoSelecionadaId, negociacoesVisiveis]);

  const carregarNegociacoes = useCallback(async () => {
    setCarregandoNegociacoes(true);
    setErroNegociacoes("");
    try {
      const statusParam =
        filtroStatusNegociacao !== "TODOS" && filtroStatusNegociacao !== "ACEITAS"
          ? filtroStatusNegociacao
          : undefined;
      const lista = await listarMediacoesDocente(statusParam);
      const listaSegura = Array.isArray(lista)
        ? lista
        : Array.isArray(lista?.content)
        ? lista.content
        : [];
      setNegociacoes(listaSegura);
      const filtradas =
        filtroStatusNegociacao === "ACEITAS"
          ? listaSegura.filter(
              (n) => n.status === "ACORDO_ESTABELECIDO" || n.status === "RESOLVIDA"
            )
          : listaSegura;
      setNegociacaoSelecionadaId((atual) => {
        if (atual && filtradas.some((n) => n.id === atual)) {
          return atual;
        }
        return filtradas.length > 0 ? filtradas[0].id : null;
      });
    } catch (erro) {
      setErroNegociacoes(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível carregar as negociações de conflito."
        )
      );
    } finally {
      setCarregandoNegociacoes(false);
    }
  }, [filtroStatusNegociacao]);

  useEffect(() => {
    listarFaixasHorario({ size: 50 })
      .then((res) => {
        const lista = Array.isArray(res?.content)
          ? res.content
          : Array.isArray(res)
          ? res
          : [];
        setFaixasHorarias(lista);
      })
      .catch(() => setFaixasHorarias([]));
  }, []);

  useEffect(() => {
    if (negociacaoInicialId) {
      setAbaInterna("NEGOCIACOES");
      setFiltroStatusNegociacao("TODOS");
      setNegociacaoSelecionadaId(negociacaoInicialId);
      carregarNegociacoes();
    }
  }, [negociacaoInicialId, carregarNegociacoes]);

  useEffect(() => {
    if (contextoNovaMediacao) {
      setAbaInterna("NEGOCIACOES");
      setContextoModalMediacao(contextoNovaMediacao);
      setModalNovaMediacaoAberto(true);
      if (onContextoMediacaoConsumido) {
        onContextoMediacaoConsumido();
      }
    }
  }, [contextoNovaMediacao, onContextoMediacaoConsumido]);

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
          verificarSessaoExpiradaResposta(resposta);
          throw new Error(
            sanitizarMensagemErro(data?.error || data?.message, resposta.status)
          );
        }
        setMensagens(Array.isArray(data?.content) ? data.content : []);
      } catch (erro) {
        setErroNegociacoes(
          sanitizarMensagemErro(
            erro?.message || "Não foi possível carregar as mensagens desta negociação."
          )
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
            verificarSessaoExpiradaResposta(r);
            throw new Error(sanitizarMensagemErro(d?.error, r.status));
          }
          return Array.isArray(d?.content) ? d.content : [];
        }
      ),
      fetch(`${API_BASE_URL}/solicitacoes-reposicao/findall?size=50`, {
        headers,
      }).then(async (r) => {
        const d = await r.json().catch(() => null);
        if (!r.ok) {
          verificarSessaoExpiradaResposta(r);
          throw new Error(sanitizarMensagemErro(d?.error, r.status));
        }
        return Array.isArray(d?.content) ? d.content : [];
      }),
      fetch(`${API_BASE_URL}/acordos-liberacao/findall?size=50`, {
        headers,
      }).then(async (r) => {
        const d = await r.json().catch(() => null);
        if (!r.ok) {
          verificarSessaoExpiradaResposta(r);
          throw new Error(sanitizarMensagemErro(d?.error, r.status));
        }
        return Array.isArray(d?.content) ? d.content : [];
      }),
    ]);

    if (sessoesRes.status === "fulfilled") {
      setSessoesOrigem(sessoesRes.value);
      const hojeAtual = obterHojeIsoLocal();
      const elegiveis = sessoesRes.value.filter((s) =>
        ehSessaoElegivelReposicao(s, hojeAtual)
      );
      setSessaoOrigemId((atual) => {
        if (atual && elegiveis.some((s) => String(s.id) === String(atual))) {
          return atual;
        }
        return elegiveis.length > 0 ? String(elegiveis[0].id) : "";
      });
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
        "Não foi possível carregar as aulas e acordos de liberação agora. Tente novamente em alguns instantes."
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
      const novaMensagem = await enviarMensagemMediacao(negociacaoSelecionada.id, {
        conteudo: conteudoMensagem.trim(),
        data_proposta_alternativa: dataPropostaAlternativa || null,
        faixaHorarioPropostaId: faixaHorarioPropostaId
          ? Number(faixaHorarioPropostaId)
          : null,
        eh_proposta_oficial: Boolean(
          ehPropostaOficial || dataPropostaAlternativa || faixaHorarioPropostaId
        ),
      });

      setMensagens((anterior) => [...anterior, novaMensagem]);
      setConteudoMensagem("");
      setDataPropostaAlternativa("");
      setFaixaHorarioPropostaId("");
      setEhPropostaOficial(false);
      setAvisoNegociacoes("Mensagem / contraproposta enviada na negociação.");
      await carregarNegociacoes();
    } catch (erro) {
      if (erro?.status === 400 && erro?.fields) {
        setErrosCamposMensagem(erro.fields);
      }
      setErroNegociacoes(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível enviar a mensagem na negociação."
        )
      );
    } finally {
      setEnviandoMensagem(false);
    }
  }

  async function handleResponderMediacao(decisao) {
    if (!negociacaoSelecionada) {
      return;
    }
    setRespondendoDecisao(decisao);
    setErroNegociacoes("");
    setAvisoNegociacoes("");
    try {
      await responderMediacaoDocente(negociacaoSelecionada.id, { decisao });
      setModalCancelarMediacaoAberto(false);

      if (decisao === "ACEITAR") {
        setAvisoNegociacoes(
          "Acordo aceito! O calendário acadêmico foi atualizado automaticamente."
        );
        if (onMediacaoAlterada) {
          onMediacaoAlterada();
        }
      } else if (decisao === "RECUSAR") {
        setAvisoNegociacoes("Solicitação de mediação recusada.");
      } else {
        setAvisoNegociacoes("Solicitação de mediação cancelada.");
      }

      await carregarNegociacoes();
      await carregarMensagensThread(negociacaoSelecionada.id);
    } catch (erro) {
      setErroNegociacoes(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível registrar a resposta da mediação."
        )
      );
    } finally {
      setRespondendoDecisao("");
    }
  }

  async function handleMediacaoCriadaPeloModal(criada) {
    setModalNovaMediacaoAberto(false);
    setContextoModalMediacao(null);
    setFiltroStatusNegociacao("TODOS");
    setAvisoNegociacoes(
      `Mediação aberta com ${
        criada?.destinatarioNome || "o colega docente"
      }.`
    );
    await carregarNegociacoes();
    if (criada?.id) {
      setNegociacaoSelecionadaId(criada.id);
      await carregarMensagensThread(criada.id);
    }
    if (onMediacaoAlterada) {
      onMediacaoAlterada();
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
        verificarSessaoExpiradaResposta(resposta);
        throw new Error(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
      }

      setMostrarConclusao(false);
      setParecerConclusao("");
      setNovaDataEventoPrincipal("");
      setAvisoNegociacoes(
        `Negociação concluída. Evento atualizado para "${
          ROTULOS_STATUS_EVENTO[data?.status_evento_principal] || "atualizado"
        }".`
      );
      await carregarNegociacoes();
      await carregarMensagensThread(negociacaoSelecionada.id);
    } catch (erro) {
      setErroNegociacoes(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível concluir a negociação de conflito."
        )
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
      setErroOpcoes("Selecione uma aula de origem para buscar os melhores horários.");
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
        verificarSessaoExpiradaResposta(resposta);
        throw new Error(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
      }
      setOpcoesReposicao(data);
    } catch (erro) {
      setErroOpcoes(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível buscar horários sugeridos para reposição."
        )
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
        verificarSessaoExpiradaResposta(resposta);
        throw new Error(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
      }

      const totalNotificados = data?.total_usuarios_notificados ?? 0;
      const totalPush = data?.total_push_enviados ?? 0;

      setAvisoReposicoes(
        `Acordo aceito! Aula de reposição agendada (${totalNotificados} pessoa(s) envolvida(s), ${totalPush} notificação(ões) enviada(s)).`
      );
      setAcordoEmAceite(null);
      await carregarDadosReposicoes();
    } catch (erro) {
      setErroReposicoes(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível aceitar o acordo de liberação."
        )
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
        verificarSessaoExpiradaResposta(resposta);
        const data = await resposta.json().catch(() => null);
        throw new Error(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
      }

      setAcordoEmRecusaId(null);
      setAvisoReposicoes("Acordo de liberação recusado.");
      await carregarDadosReposicoes();
    } catch (erro) {
      setErroReposicoes(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível recusar o acordo de liberação."
        )
      );
    } finally {
      setProcessandoAcordoId(null);
    }
  }

  function renderizarBadge(mapa, valor) {
    const cfg = mapa[valor] || {
      texto: "Em andamento",
      classe: "bg-[var(--bg-surface-muted)] text-[var(--text-secondary)] border-[var(--border-subtle)]",
    };
    return (
      <span
        className={`inline-flex items-center px-2.5 py-0.5 rounded-md border text-[11px] font-semibold whitespace-nowrap ${cfg.classe}`}
      >
        {cfg.texto}
      </span>
    );
  }

  return (
    <section
      aria-label="Central de Mediação Docente"
      className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 space-y-6 shadow-[var(--shadow-surface)]"
    >
      {/* Cabeçalho e abas principais */}
      <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4 pb-5 border-b border-[var(--border-subtle)]">
        <div>
          <h2 className="text-lg sm:text-xl font-semibold text-[var(--text-primary)] tracking-tight">
            Central de Mediação Docente
          </h2>
          <p className="mt-1 text-sm text-[var(--text-muted)]">
            Resolva conflitos de datas em diálogo contextualizado e gerencie reposições e acordos de liberação.
          </p>
        </div>

        <div
          role="tablist"
          aria-label="Abas da Central de Mediação Docente"
          className="inline-flex items-center p-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] self-start"
        >
          <button
            type="button"
            role="tab"
            aria-selected={abaInterna === "NEGOCIACOES"}
            onClick={() => handleSelecionarAbaInterna("NEGOCIACOES")}
            className={`min-h-[40px] px-4 py-1.5 rounded-lg text-sm font-medium inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer transition-colors ${
              abaInterna === "NEGOCIACOES"
                ? "bg-[var(--color-primary)] text-[var(--text-on-primary)] font-semibold"
                : "text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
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
            className={`min-h-[40px] px-4 py-1.5 rounded-lg text-sm font-medium inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer transition-colors ${
              abaInterna === "REPOSICOES"
                ? "bg-[var(--color-primary)] text-[var(--text-on-primary)] font-semibold"
                : "text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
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
                className="text-xs font-medium text-[var(--text-muted)]"
              >
                Status
              </label>
              <select
                id="filtro-status-negociacao"
                value={filtroStatusNegociacao}
                onChange={handleAlterarFiltroStatusNegociacao}
                className="min-h-[40px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)]"
              >
                <option value="TODOS">Todos os status</option>
                <option value="ABERTA">Abertas</option>
                <option value="EM_DIALOGO">Em negociação</option>
                <option value="ACEITAS">Aceitas</option>
                <option value="ENCERRADA_SEM_ACORDO">Recusadas / Canceladas</option>
                <option value="ESCALADA_COORDENACAO">Escaladas à coordenação</option>
              </select>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                onClick={carregarNegociacoes}
                disabled={carregandoNegociacoes}
                className="min-h-[40px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
              >
                <RefreshCw
                  className={`w-3.5 h-3.5 ${
                    carregandoNegociacoes ? "animate-spin" : ""
                  }`}
                  aria-hidden="true"
                />
                <span>Atualizar negociações</span>
              </button>

              <button
                type="button"
                onClick={() => {
                  setContextoModalMediacao(null);
                  setModalNovaMediacaoAberto(true);
                }}
                className="min-h-[40px] px-4 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] text-[var(--text-on-primary)] text-xs sm:text-sm font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
              >
                <Plus className="w-4 h-4" aria-hidden="true" />
                <span>Nova Mediação</span>
              </button>
            </div>
          </div>

          {avisoNegociacoes && (
            <div
              role="status"
              className="rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center gap-2"
            >
              <CheckCircle2 className="w-4 h-4 shrink-0 text-[var(--color-success)]" aria-hidden="true" />
              <span>{avisoNegociacoes}</span>
            </div>
          )}

          {erroNegociacoes && (
            <div
              role="alert"
              className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center gap-2"
            >
              <AlertCircle className="w-4 h-4 shrink-0 text-[var(--color-danger)]" aria-hidden="true" />
              <span>{erroNegociacoes}</span>
            </div>
          )}

          <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
            {/* Lista lateral de negociações */}
            <div className="lg:col-span-5 border border-[var(--border-subtle)] rounded-xl overflow-hidden bg-[var(--bg-surface)]">
              <div className="px-4 py-3 bg-[var(--bg-surface-muted)] border-b border-[var(--border-subtle)] flex items-center justify-between text-xs font-semibold text-[var(--text-secondary)]">
                <span>Negociações de conflito ({negociacoesVisiveis.length})</span>
                <span className="font-mono tabular-nums">{negociacoesVisiveis.length}</span>
              </div>

              {carregandoNegociacoes ? (
                <div className="p-4 space-y-3 animate-pulse">
                  {[1, 2, 3].map((idx) => (
                    <div key={idx} className="h-20 bg-[var(--bg-surface-muted)] rounded-lg" />
                  ))}
                </div>
              ) : negociacoesVisiveis.length === 0 ? (
                <div className="p-6 text-center space-y-3">
                  <p className="text-sm text-[var(--text-muted)]">
                    Nenhuma negociação de conflito encontrada para o filtro atual.
                  </p>
                  <button
                    type="button"
                    onClick={() => {
                      setContextoModalMediacao(null);
                      setModalNovaMediacaoAberto(true);
                    }}
                    className="min-h-[38px] px-3.5 py-1.5 rounded-lg border border-[var(--color-primary)] bg-[var(--color-sage-soft)] hover:bg-[var(--bg-surface-hover)] text-xs font-semibold text-[var(--text-primary)] inline-flex items-center gap-1.5 cursor-pointer"
                  >
                    <MessageSquarePlus className="w-3.5 h-3.5 text-[var(--color-primary)]" aria-hidden="true" />
                    <span>Iniciar mediação com colega</span>
                  </button>
                </div>
              ) : (
                <ul className="divide-y divide-[var(--border-subtle)] max-h-[580px] overflow-y-auto">
                  {negociacoesVisiveis.map((neg) => {
                    const selecionada = neg.id === negociacaoSelecionadaId;
                    const colegaNome = obterNomeColegaMediacao(neg);
                    const disciplinasTexto = obterDisciplinasMediacao(neg);
                    const tipoTexto =
                      ROTULOS_TIPO_SOLICITACAO[neg.tipoSolicitacao] ||
                      "Alinhamento docente";
                    const cfgBadge = resolverConfigBadgeNegociacao(neg);
                    const dataPropostaEfetiva =
                      neg.dataProposta || neg.nova_data_proposta;

                    return (
                      <li key={neg.id}>
                        <button
                          type="button"
                          onClick={() => handleSelecionarNegociacao(neg.id)}
                          className={`w-full p-4 text-left transition-colors cursor-pointer space-y-2 ${
                            selecionada
                              ? "bg-[var(--color-sage-soft)]"
                              : "bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)]"
                          }`}
                        >
                          <div className="flex items-start justify-between gap-2">
                            <div className="min-w-0">
                              <p className="text-sm font-semibold text-[var(--text-primary)] truncate">
                                {colegaNome}
                              </p>
                              <p className="text-[11px] font-medium text-[var(--text-muted)]">
                                {neg.ehSolicitante
                                  ? "Enviada por você"
                                  : "Recebida de colega"}{" "}
                                · {tipoTexto}
                              </p>
                            </div>
                            <span
                              className={`inline-flex items-center px-2.5 py-0.5 rounded-md border text-[11px] font-semibold whitespace-nowrap shrink-0 ${cfgBadge.classe}`}
                            >
                              {cfgBadge.texto}
                            </span>
                          </div>

                          <div className="flex flex-wrap items-center gap-2 text-xs">
                            {disciplinasTexto && (
                              <span className="px-2 py-0.5 rounded-md border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] font-mono font-semibold text-[var(--text-primary)]">
                                {disciplinasTexto}
                              </span>
                            )}
                            {typeof neg.qtdAlunosEmComum === "number" && (
                              <span className="inline-flex items-center gap-1 text-[var(--text-secondary)] font-mono tabular-nums">
                                <Users className="w-3.5 h-3.5 text-[var(--text-muted)]" aria-hidden="true" />
                                {neg.qtdAlunosEmComum} aluno(s) em comum
                              </span>
                            )}
                          </div>

                          <p className="text-xs text-[var(--text-secondary)] line-clamp-2">
                            {neg.motivo_conflito}
                          </p>

                          <div className="flex flex-wrap items-center gap-2 text-[11px] text-[var(--text-muted)] font-mono tabular-nums">
                            <span>Conflito: {formatarDataBr(neg.data_conflito)}</span>
                            {dataPropostaEfetiva && (
                              <>
                                <span aria-hidden="true">·</span>
                                <span className="text-[var(--color-primary)] font-semibold">
                                  Proposta: {formatarDataBr(dataPropostaEfetiva)}
                                  {neg.faixaHorarioPropostaCodigo
                                    ? ` (${neg.faixaHorarioPropostaCodigo})`
                                    : ""}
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

            {/* Thread de mensagens + Decisão (Aceitar / Recusar / Cancelar) */}
            <div className="lg:col-span-7 border border-[var(--border-subtle)] rounded-xl bg-[var(--bg-surface-muted)] flex flex-col overflow-hidden">
              {!negociacaoSelecionada ? (
                <div className="p-10 text-center text-sm text-[var(--text-muted)]">
                  Selecione uma negociação ao lado para visualizar o diálogo, propor datas ou responder ao acordo.
                </div>
              ) : (
                <>
                  {(() => {
                    const neg = negociacaoSelecionada;
                    const colegaNome = obterNomeColegaMediacao(neg);
                    const disciplinasTexto = obterDisciplinasMediacao(neg);
                    const cfgBadge = resolverConfigBadgeNegociacao(neg);
                    const tipoTexto =
                      ROTULOS_TIPO_SOLICITACAO[neg.tipoSolicitacao] ||
                      "Alinhamento docente";
                    const dataPropostaEfetiva =
                      neg.dataProposta || neg.nova_data_proposta;
                    const negAberta = STATUS_NEGOCIACAO_ABERTOS.has(neg.status);
                    const listaMensagens =
                      mensagens.length > 0
                        ? mensagens
                        : Array.isArray(neg.mensagens)
                        ? neg.mensagens
                        : [];

                    return (
                      <>
                        {/* Cabeçalho contextualizado */}
                        <div className="p-4 bg-[var(--bg-surface)] border-b border-[var(--border-subtle)] space-y-3">
                          <div className="flex flex-wrap items-start justify-between gap-3">
                            <div className="space-y-1 min-w-0">
                              <div className="flex flex-wrap items-center gap-2">
                                <h3 className="text-base font-semibold text-[var(--text-primary)]">
                                  {colegaNome}
                                </h3>
                                <span
                                  className={`inline-flex items-center px-2.5 py-0.5 rounded-md border text-[11px] font-semibold whitespace-nowrap ${cfgBadge.classe}`}
                                >
                                  {cfgBadge.texto}
                                </span>
                                <span className="text-xs font-medium text-[var(--text-muted)]">
                                  · {tipoTexto}
                                </span>
                              </div>

                              <div className="flex flex-wrap items-center gap-2 text-xs text-[var(--text-secondary)]">
                                {disciplinasTexto && (
                                  <span className="font-mono font-semibold text-[var(--text-primary)]">
                                    {disciplinasTexto}
                                  </span>
                                )}
                                {neg.eventoPrincipalTitulo && (
                                  <>
                                    <span aria-hidden="true">·</span>
                                    <span>{neg.eventoPrincipalTitulo}</span>
                                  </>
                                )}
                                {neg.eventoConflitanteTitulo && (
                                  <>
                                    <span aria-hidden="true">×</span>
                                    <span>{neg.eventoConflitanteTitulo}</span>
                                  </>
                                )}
                              </div>
                            </div>

                            {/* Botões de Decisão / Cancelamento */}
                            {negAberta && (
                              <div className="flex flex-wrap items-center gap-2">
                                {neg.podeResponder && (
                                  <>
                                    <button
                                      type="button"
                                      onClick={() => handleResponderMediacao("ACEITAR")}
                                      disabled={Boolean(respondendoDecisao)}
                                      className="min-h-[38px] px-3.5 py-1.5 rounded-lg bg-[var(--color-success)] hover:opacity-90 disabled:opacity-60 text-[var(--text-on-primary)] text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
                                    >
                                      {respondendoDecisao === "ACEITAR" ? (
                                        <Loader2 className="w-3.5 h-3.5 animate-spin" aria-hidden="true" />
                                      ) : (
                                        <Check className="w-3.5 h-3.5" aria-hidden="true" />
                                      )}
                                      <span>Aceitar acordo</span>
                                    </button>

                                    <button
                                      type="button"
                                      onClick={() => handleResponderMediacao("RECUSAR")}
                                      disabled={Boolean(respondendoDecisao)}
                                      className="min-h-[38px] px-3.5 py-1.5 rounded-lg border border-[var(--color-danger)] bg-[var(--color-danger-soft)] hover:opacity-90 disabled:opacity-60 text-[var(--color-danger)] text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
                                    >
                                      {respondendoDecisao === "RECUSAR" ? (
                                        <Loader2 className="w-3.5 h-3.5 animate-spin" aria-hidden="true" />
                                      ) : (
                                        <XCircle className="w-3.5 h-3.5" aria-hidden="true" />
                                      )}
                                      <span>Recusar</span>
                                    </button>
                                  </>
                                )}

                                {neg.ehSolicitante && (
                                  <button
                                    type="button"
                                    onClick={() => setModalCancelarMediacaoAberto(true)}
                                    disabled={Boolean(respondendoDecisao)}
                                    className="min-h-[38px] px-3 py-1.5 rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-60 text-[var(--text-secondary)] text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
                                  >
                                    <X className="w-3.5 h-3.5" aria-hidden="true" />
                                    <span>Cancelar solicitação</span>
                                  </button>
                                )}
                              </div>
                            )}
                          </div>

                          {/* Resumo objetivo do conflito e proposta */}
                          <div className="flex flex-wrap items-center gap-2 text-xs">
                            <span className="px-2.5 py-1 rounded-md border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] font-mono tabular-nums text-[var(--text-secondary)]">
                              Data atual: <strong className="text-[var(--text-primary)]">{formatarDataBr(neg.data_conflito)}</strong>
                            </span>
                            {dataPropostaEfetiva && (
                              <span className="px-2.5 py-1 rounded-md border border-[var(--color-primary)] bg-[var(--color-sage-soft)] font-mono tabular-nums text-[var(--text-primary)] font-semibold">
                                Proposta: {formatarDataBr(dataPropostaEfetiva)}
                                {neg.faixaHorarioPropostaCodigo
                                  ? ` · ${neg.faixaHorarioPropostaCodigo}`
                                  : ""}
                              </span>
                            )}
                            {neg.minutosExtensaoProposto > 0 && (
                              <span className="px-2.5 py-1 rounded-md border border-[var(--color-warning)] bg-[var(--color-warning-soft)] font-mono tabular-nums text-[var(--text-primary)] font-semibold">
                                Extensão: +{neg.minutosExtensaoProposto} min
                              </span>
                            )}
                            {typeof neg.qtdAlunosEmComum === "number" && (
                              <span className="px-2.5 py-1 rounded-md border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] font-mono tabular-nums text-[var(--text-primary)] inline-flex items-center gap-1">
                                <Users className="w-3.5 h-3.5 text-[var(--color-primary)]" aria-hidden="true" />
                                {neg.qtdAlunosEmComum} aluno(s) em comum
                              </span>
                            )}
                          </div>
                        </div>

                        {/* Histórico de mensagens */}
                        <div className="p-4 space-y-3 max-h-[360px] overflow-y-auto">
                          {carregandoMensagens && listaMensagens.length === 0 ? (
                            <div className="space-y-2 animate-pulse">
                              <div className="h-14 bg-[var(--bg-surface)] rounded-lg" />
                              <div className="h-14 bg-[var(--bg-surface)] rounded-lg" />
                            </div>
                          ) : listaMensagens.length === 0 ? (
                            <p className="text-xs text-[var(--text-muted)] text-center py-6">
                              Nenhuma mensagem registrada ainda nesta negociação.
                            </p>
                          ) : (
                            listaMensagens.map((msg) => {
                              const ehMinhaMsg =
                                usuario?.usuarioId != null &&
                                Number(msg.autor_usuario_id) ===
                                  Number(usuario.usuarioId);
                              const autorRotulo = ehMinhaMsg
                                ? `Você (${msg.autorNome || "Docente"})`
                                : msg.autorNome || colegaNome;

                              return (
                                <div
                                  key={msg.id}
                                  className={`max-w-[92%] p-3.5 rounded-xl border space-y-1.5 ${
                                    ehMinhaMsg ? "ml-auto" : "mr-auto"
                                  } ${
                                    msg.eh_proposta_oficial
                                      ? "border-[var(--color-primary)] bg-[var(--color-sage-soft)]"
                                      : ehMinhaMsg
                                      ? "border-[var(--border-strong)] bg-[var(--bg-surface)]"
                                      : "border-[var(--border-subtle)] bg-[var(--bg-surface)]"
                                  }`}
                                >
                                  <div className="flex items-center justify-between gap-3 text-[11px] text-[var(--text-muted)]">
                                    <span className="font-semibold text-[var(--text-primary)]">
                                      {autorRotulo}
                                      {msg.eh_proposta_oficial && (
                                        <span className="ml-1.5 px-1.5 py-0.5 rounded bg-[var(--bg-surface)] border border-[var(--color-primary)] text-[10px] font-semibold text-[var(--color-primary)]">
                                          Proposta oficial
                                        </span>
                                      )}
                                    </span>
                                    <span className="font-mono tabular-nums shrink-0">
                                      {formatarDataHoraBr(msg.criado_em)}
                                    </span>
                                  </div>
                                  <p className="text-sm text-[var(--text-primary)] whitespace-pre-line">
                                    {msg.conteudo}
                                  </p>
                                  {(msg.data_proposta_alternativa ||
                                    msg.faixaHorarioPropostaCodigo) && (
                                    <p className="text-xs font-mono tabular-nums text-[var(--color-primary)] font-semibold">
                                      Contraproposta:{" "}
                                      {msg.data_proposta_alternativa
                                        ? formatarDataBr(msg.data_proposta_alternativa)
                                        : ""}
                                      {msg.faixaHorarioPropostaCodigo
                                        ? ` · ${msg.faixaHorarioPropostaCodigo}`
                                        : ""}
                                    </p>
                                  )}
                                </div>
                              );
                            })
                          )}
                        </div>

                        {/* Envio de nova mensagem / contraproposta */}
                        {negAberta && (
                          <form
                            onSubmit={handleEnviarMensagem}
                            noValidate
                            className="p-4 bg-[var(--bg-surface)] border-t border-[var(--border-subtle)] space-y-3"
                          >
                            <div>
                              <label
                                htmlFor="nova-mensagem-thread"
                                className="block text-xs font-medium text-[var(--text-secondary)] mb-1"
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
                                placeholder="Escreva sua mensagem ou contraproposta de data/faixa..."
                                className={`w-full rounded-lg border px-3 py-2 text-sm text-[var(--text-primary)] bg-[var(--bg-surface)] placeholder:text-[var(--text-muted)] ${
                                  errosCamposMensagem.conteudo
                                    ? "border-[var(--color-danger)]"
                                    : "border-[var(--border-subtle)] focus:border-[var(--color-primary)]"
                                }`}
                              />
                              {errosCamposMensagem.conteudo && (
                                <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                                  {errosCamposMensagem.conteudo}
                                </p>
                              )}
                            </div>

                            <div className="flex flex-wrap items-center justify-between gap-3">
                              <div className="flex flex-wrap items-center gap-2.5">
                                <input
                                  type="date"
                                  min={hojeIso}
                                  aria-label="Data alternativa proposta"
                                  value={dataPropostaAlternativa}
                                  onChange={(e) =>
                                    setDataPropostaAlternativa(e.target.value)
                                  }
                                  className="min-h-[38px] px-2.5 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-xs font-mono tabular-nums text-[var(--text-primary)]"
                                />
                                <select
                                  aria-label="Faixa horária proposta na contraproposta"
                                  value={faixaHorarioPropostaId}
                                  onChange={(e) =>
                                    setFaixaHorarioPropostaId(e.target.value)
                                  }
                                  className="min-h-[38px] px-2.5 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-xs text-[var(--text-primary)]"
                                >
                                  <option value="">Faixa (opcional)</option>
                                  {faixasNoturnasOrdenadas.map((f) => {
                                    const cod =
                                      f.codigoSuap || f.codigo || `Faixa #${f.id}`;
                                    const ini = formatarHoraCurta(f.horaInicio);
                                    const fim = formatarHoraCurta(f.horaFim);
                                    return (
                                      <option key={f.id} value={f.id}>
                                        {ini && fim ? `${cod} (${ini}–${fim})` : cod}
                                      </option>
                                    );
                                  })}
                                </select>
                                <label className="inline-flex items-center gap-2 text-xs text-[var(--text-secondary)] cursor-pointer">
                                  <input
                                    type="checkbox"
                                    checked={ehPropostaOficial}
                                    onChange={(e) =>
                                      setEhPropostaOficial(e.target.checked)
                                    }
                                    className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                                  />
                                  <span>Proposta oficial</span>
                                </label>
                              </div>

                              <button
                                type="submit"
                                disabled={enviandoMensagem}
                                className="min-h-[40px] px-4 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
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
                    );
                  })()}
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
              className="rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center gap-2"
            >
              <CheckCircle2 className="w-4 h-4 shrink-0 text-[var(--color-success)]" aria-hidden="true" />
              <span>{avisoReposicoes}</span>
            </div>
          )}

          {erroReposicoes && (
            <div
              role="alert"
              className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center gap-2"
            >
              <AlertCircle className="w-4 h-4 shrink-0 text-[var(--color-danger)]" aria-hidden="true" />
              <span>{erroReposicoes}</span>
            </div>
          )}

          {/* Bloco 1: Ranking determinístico VERDE / AMARELO */}
          <div className="border border-[var(--border-subtle)] rounded-xl p-4 bg-[var(--bg-surface-muted)] space-y-4">
            <form
              onSubmit={handleCalcularOpcoesReposicao}
              className="flex flex-col md:flex-row md:items-end gap-3"
            >
              <div className="flex-1">
                <label
                  htmlFor="sessao-origem-reposicao"
                  className="block text-xs font-semibold text-[var(--text-secondary)] mb-1"
                >
                  Sugestões de horários para reposição
                </label>
                <select
                  id="sessao-origem-reposicao"
                  value={sessaoOrigemId}
                  onChange={(e) => setSessaoOrigemId(e.target.value)}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)]"
                >
                  <option value="">Selecione a aula a repor</option>
                  {sessoesOrigemElegiveis.map((sessao) => (
                    <option key={sessao.id} value={sessao.id}>
                      {formatarRotuloSessaoReposicao(sessao)}
                    </option>
                  ))}
                </select>
              </div>

              <button
                type="submit"
                disabled={calculandoOpcoes || !sessaoOrigemId}
                className="min-h-[42px] px-4 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-50 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center justify-center gap-2 whitespace-nowrap shrink-0 cursor-pointer"
              >
                {calculandoOpcoes ? (
                  <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />
                ) : (
                  <Sparkles className="w-4 h-4" aria-hidden="true" />
                )}
                <span>Sugerir horários de reposição</span>
              </button>
            </form>

            {erroOpcoes && (
              <p className="text-xs font-medium text-[var(--color-danger)]">{erroOpcoes}</p>
            )}

            {opcoesReposicao && (
              <div className="space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-[var(--text-muted)]">
                  <span>
                    Janela:{" "}
                    <strong className="font-mono tabular-nums text-[var(--text-primary)]">
                      {formatarDataBr(opcoesReposicao.data_inicio_janela)} –{" "}
                      {formatarDataBr(opcoesReposicao.data_fim_janela)}
                    </strong>
                  </span>
                  <span className="font-mono tabular-nums">
                    Horários livres: {opcoesReposicao.total_opcoes_verde ?? 0} · Com atenção:{" "}
                    {opcoesReposicao.total_opcoes_amarelo ?? 0}
                  </span>
                </div>

                {Array.isArray(opcoesReposicao.opcoes) &&
                opcoesReposicao.opcoes.length > 0 ? (
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                    {opcoesReposicao.opcoes.map((opcao, idx) => {
                      const qtdLivresRaw =
                        opcao.qtd_alunos_livres ?? opcao.qtdAlunosLivres;
                      const qtdLivres =
                        typeof qtdLivresRaw === "number" ? qtdLivresRaw : null;
                      const qtdConflito = Number(
                        opcao.qtd_alunos_com_conflito ??
                          opcao.qtdAlunosComConflito ??
                          opcao.qtd_alunos_conflito_horario ??
                          0
                      );
                      const totalAlunos =
                        qtdLivres !== null ? qtdLivres + qtdConflito : null;
                      const disciplinasConflitantes = Array.isArray(
                        opcao.disciplinas_conflitantes
                      )
                        ? opcao.disciplinas_conflitantes
                        : Array.isArray(opcao.disciplinasConflitantes)
                        ? opcao.disciplinasConflitantes
                        : [];
                      const qtdProvasDia = Number(
                        opcao.qtd_provas_no_mesmo_dia ??
                          opcao.qtdProvasNoMesmoDia ??
                          0
                      );
                      const qtdInterJaCampus = Number(
                        opcao.qtd_intermunicipais_ja_no_campus ??
                          opcao.qtdIntermunicipaisJaNoCampus ??
                          0
                      );
                      const qtdInterExtra = Number(
                        opcao.qtd_intermunicipais_deslocamento_extra ??
                          opcao.qtdIntermunicipaisDeslocamentoExtra ??
                          0
                      );
                      const menorSaida = formatarHoraCurta(
                        opcao.menor_horario_saida || opcao.menorHorarioSaida
                      );
                      const excedeLimiteHoras = Boolean(
                        opcao.excede_limite_horas_dia ??
                          opcao.excedeLimiteHorasDia
                      );
                      const bordaLateral =
                        qtdConflito > 0
                          ? "border-l-4 border-l-[var(--agenda-cat-aula-cancelada)]"
                          : qtdProvasDia > 0 ||
                            qtdInterExtra > 0 ||
                            opcao.classificacao !== "VERDE"
                          ? "border-l-4 border-l-[var(--color-warning)]"
                          : "border-l-4 border-l-[var(--color-success)]";

                      return (
                        <div
                          key={`${opcao.data}-${opcao.faixa_horario_id}-${idx}`}
                          className={`p-3.5 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] space-y-2.5 ${bordaLateral}`}
                        >
                          <div className="flex items-start justify-between gap-2">
                            <div className="space-y-0.5">
                              <p className="text-xs font-mono tabular-nums font-semibold text-[var(--text-primary)]">
                                {formatarDataBr(opcao.data)} (
                                {ROTULOS_DIA_SEMANA[opcao.dia_semana] ||
                                  opcao.dia_semana}
                                )
                              </p>
                              <p className="text-xs text-[var(--text-secondary)] font-mono tabular-nums">
                                {opcao.faixa_horario_codigo}{" "}
                                {opcao.hora_inicio
                                  ? `(${formatarHoraCurta(
                                      opcao.hora_inicio
                                    )}–${formatarHoraCurta(opcao.hora_fim)})`
                                  : ""}
                                {opcao.eh_sabado_referencia
                                  ? " · Sábado letivo"
                                  : ""}
                              </p>
                            </div>
                            <span
                              className={`px-2 py-0.5 rounded-md border text-[11px] font-semibold font-mono tabular-nums whitespace-nowrap ${
                                qtdConflito > 0
                                  ? "bg-[var(--agenda-cat-aula-cancelada-soft)] border-[var(--agenda-cat-aula-cancelada-border)] text-[var(--agenda-cat-aula-cancelada-text)]"
                                  : opcao.classificacao === "VERDE"
                                  ? "bg-[var(--color-success-soft)] border-[var(--color-success)] text-[var(--text-primary)]"
                                  : "bg-[var(--color-warning-soft)] border-[var(--color-warning)] text-[var(--text-primary)]"
                              }`}
                            >
                              {qtdConflito > 0
                                ? "Com conflito"
                                : ROTULOS_CLASSIFICACAO[opcao.classificacao] ||
                                  "Disponível"}{" "}
                              · {opcao.score}/100
                            </span>
                          </div>

                          <div className="space-y-1.5 text-xs">
                            {totalAlunos !== null ? (
                              qtdConflito > 0 ? (
                                <div className="flex items-start gap-1.5 rounded-lg border border-[var(--agenda-cat-aula-cancelada-border)] bg-[var(--agenda-cat-aula-cancelada-soft)] px-2.5 py-1.5 text-[var(--agenda-cat-aula-cancelada-text)]">
                                  <AlertTriangle
                                    className="w-3.5 h-3.5 shrink-0 mt-0.5"
                                    aria-hidden="true"
                                  />
                                  <span>
                                    <strong className="font-mono tabular-nums">
                                      {qtdLivres}/{totalAlunos}
                                    </strong>{" "}
                                    alunos livres ·{" "}
                                    <strong>
                                      {qtdConflito} com conflito de disciplina
                                    </strong>
                                    {disciplinasConflitantes.length > 0
                                      ? ` (${disciplinasConflitantes.join(", ")})`
                                      : ""}
                                  </span>
                                </div>
                              ) : (
                                <div className="flex items-center gap-1.5 rounded-lg border border-[var(--color-success)] bg-[var(--color-success-soft)] px-2.5 py-1.5 text-[var(--text-primary)]">
                                  <Users
                                    className="w-3.5 h-3.5 shrink-0 text-[var(--color-success)]"
                                    aria-hidden="true"
                                  />
                                  <span>
                                    <strong className="font-mono tabular-nums">
                                      {qtdLivres}/{totalAlunos}
                                    </strong>{" "}
                                    alunos livres · Sem choque de horário
                                  </span>
                                </div>
                              )
                            ) : (
                              qtdConflito > 0 && (
                                <div className="flex items-start gap-1.5 rounded-lg border border-[var(--agenda-cat-aula-cancelada-border)] bg-[var(--agenda-cat-aula-cancelada-soft)] px-2.5 py-1.5 text-[var(--agenda-cat-aula-cancelada-text)]">
                                  <AlertTriangle
                                    className="w-3.5 h-3.5 shrink-0 mt-0.5"
                                    aria-hidden="true"
                                  />
                                  <span>
                                    <strong>
                                      {qtdConflito} aluno(s) com conflito de
                                      disciplina
                                    </strong>
                                    {disciplinasConflitantes.length > 0
                                      ? ` (${disciplinasConflitantes.join(", ")})`
                                      : ""}
                                  </span>
                                </div>
                              )
                            )}

                            {qtdInterExtra > 0 ? (
                              <div className="flex items-start gap-1.5 rounded-lg border border-[var(--color-warning)] bg-[var(--color-warning-soft)] px-2.5 py-1.5 text-[var(--text-primary)]">
                                <Bus
                                  className="w-3.5 h-3.5 shrink-0 mt-0.5 text-[var(--color-warning)]"
                                  aria-hidden="true"
                                />
                                <span>
                                  Cria deslocamento exclusivo para{" "}
                                  <strong className="font-mono tabular-nums">
                                    {qtdInterExtra}
                                  </strong>{" "}
                                  estudante(s) intermunicipal(is)
                                  {menorSaida ? (
                                    <>
                                      {" "}
                                      · saída mais cedo às{" "}
                                      <strong className="font-mono tabular-nums">
                                        {menorSaida}
                                      </strong>
                                    </>
                                  ) : (
                                    ""
                                  )}
                                </span>
                              </div>
                            ) : (
                              qtdInterJaCampus > 0 && (
                                <div className="flex items-start gap-1.5 rounded-lg border border-[var(--color-success)] bg-[var(--color-success-soft)] px-2.5 py-1.5 text-[var(--text-primary)]">
                                  <Bus
                                    className="w-3.5 h-3.5 shrink-0 mt-0.5 text-[var(--color-success)]"
                                    aria-hidden="true"
                                  />
                                  <span>
                                    Aproveita dia no campus:{" "}
                                    <strong className="font-mono tabular-nums">
                                      {qtdInterJaCampus}
                                    </strong>{" "}
                                    intermunicipal(is) já estarão presentes
                                  </span>
                                </div>
                              )
                            )}

                            {qtdProvasDia > 0 && (
                              <div className="flex items-start gap-1.5 rounded-lg border border-[var(--agenda-cat-alerta)] bg-[var(--agenda-cat-alerta-soft)] px-2.5 py-1.5 text-[var(--agenda-cat-alerta-text)]">
                                <AlertTriangle
                                  className="w-3.5 h-3.5 shrink-0 mt-0.5"
                                  aria-hidden="true"
                                />
                                <span>
                                  Atenção:{" "}
                                  <strong className="font-mono tabular-nums">
                                    {qtdProvasDia}
                                  </strong>{" "}
                                  prova(s) de outra disciplina neste mesmo dia
                                </span>
                              </div>
                            )}

                            {excedeLimiteHoras && (
                              <div className="flex items-center gap-1.5 rounded-lg border border-[var(--color-warning)] bg-[var(--color-warning-soft)] px-2.5 py-1.5 text-[var(--text-primary)]">
                                <Clock
                                  className="w-3.5 h-3.5 shrink-0 text-[var(--color-warning)]"
                                  aria-hidden="true"
                                />
                                <span>
                                  Excede o limite diário de horas-aula para
                                  parte da turma
                                </span>
                              </div>
                            )}
                          </div>

                          {Array.isArray(opcao.motivos) &&
                            opcao.motivos.length > 0 && (
                              <p className="text-[11px] text-[var(--text-muted)] leading-relaxed">
                                {opcao.motivos.join(" · ")}
                              </p>
                            )}
                        </div>
                      );
                    })}
                  </div>
                ) : (
                  <p className="text-xs text-[var(--text-muted)]">
                    Nenhum horário disponível nesta janela.
                  </p>
                )}
              </div>
            )}
          </div>

          {/* Bloco 2: Acordos de Liberação (Aceitar / Recusar) */}
          <div className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div>
                <h3 className="text-base font-semibold text-[var(--text-primary)]">
                  Acordos de Liberação de Horário
                </h3>
              </div>
              <button
                type="button"
                onClick={carregarDadosReposicoes}
                disabled={carregandoReposicoes}
                className="min-h-[38px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] inline-flex items-center gap-1.5 cursor-pointer"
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
                <div className="h-24 bg-[var(--bg-surface-muted)] rounded-xl" />
                <div className="h-24 bg-[var(--bg-surface-muted)] rounded-xl" />
              </div>
            ) : acordos.length === 0 ? (
              <div className="border border-[var(--border-subtle)] rounded-xl p-6 text-center text-sm text-[var(--text-muted)]">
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
                      className="border border-[var(--border-subtle)] rounded-xl p-4 bg-[var(--bg-surface)] space-y-3"
                    >
                      <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-2">
                        <div className="space-y-1">
                          <div className="flex flex-wrap items-center gap-2 text-xs text-[var(--text-muted)] font-mono tabular-nums">
                            <span className="font-semibold text-[var(--text-primary)]">
                              Acordo #{acordo.id}
                            </span>
                            <span aria-hidden="true">·</span>
                            <span>
                              {ROTULOS_TIPO_ACORDO[acordo.tipo_acordo] || "Liberação de horário"}
                            </span>
                            <span aria-hidden="true">·</span>
                            <span>Data: {formatarDataBr(acordo.data_acordo)}</span>
                          </div>
                          {acordo.atividade_compensatoria && (
                            <p className="text-sm text-[var(--text-secondary)]">
                              {acordo.atividade_compensatoria}
                            </p>
                          )}
                          {acordo.sessao_gerada_id && (
                            <p className="text-xs font-semibold text-[var(--color-primary)]">
                              Aula de reposição agendada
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
                            className="min-h-[40px] px-4 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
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
                            className="min-h-[40px] px-4 py-2 rounded-lg border border-[var(--color-danger)] bg-[var(--bg-surface)] hover:bg-[var(--color-danger-soft)] disabled:opacity-60 text-[var(--color-danger)] text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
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
                          className="rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] p-3.5 space-y-3"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <p className="text-xs font-semibold text-[var(--text-primary)]">
                              Confirmar aceite do acordo e agendar aula de reposição
                            </p>
                            <button
                              type="button"
                              onClick={() => setAcordoEmAceite(null)}
                              aria-label="Cancelar aceite"
                              className="p-1 text-[var(--text-muted)] hover:text-[var(--text-primary)] cursor-pointer"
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
                              className="min-h-[38px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)]"
                            />
                            <input
                              type="text"
                              value={conteudoAceite}
                              onChange={(e) => setConteudoAceite(e.target.value)}
                              placeholder="Conteúdo programático (opcional)"
                              maxLength={255}
                              className="min-h-[38px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)]"
                            />
                            <input
                              type="text"
                              value={observacaoAceite}
                              onChange={(e) => setObservacaoAceite(e.target.value)}
                              placeholder="Observação aos estudantes (opcional)"
                              maxLength={1000}
                              className="min-h-[38px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)]"
                            />
                            <input
                              type="text"
                              value={parecerAceite}
                              onChange={(e) => setParecerAceite(e.target.value)}
                              placeholder="Parecer final (opcional)"
                              maxLength={2000}
                              className="min-h-[38px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)]"
                            />
                          </div>

                          <div className="flex items-center justify-end gap-2">
                            <button
                              type="button"
                              onClick={() => setAcordoEmAceite(null)}
                              className="min-h-[36px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] cursor-pointer"
                            >
                              Cancelar
                            </button>
                            <button
                              type="submit"
                              disabled={processando}
                              className="min-h-[36px] px-4 py-1.5 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-xs font-semibold inline-flex items-center gap-1.5 cursor-pointer"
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
                        <div className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] p-3 flex flex-wrap items-center justify-between gap-3">
                          <span className="text-xs font-medium text-[var(--text-primary)]">
                            Confirmar recusa do Acordo de Liberação #{acordo.id}?
                          </span>
                          <div className="flex items-center gap-2">
                            <button
                              type="button"
                              onClick={() => setAcordoEmRecusaId(null)}
                              className="min-h-[34px] px-3 py-1 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] cursor-pointer"
                            >
                              Voltar
                            </button>
                            <button
                              type="button"
                              disabled={processando}
                              onClick={() => handleConfirmarRecusaAcordo(acordo)}
                              className="min-h-[34px] px-3 py-1 rounded-lg bg-[var(--color-danger)] hover:opacity-90 text-[var(--text-on-primary)] text-xs font-semibold cursor-pointer"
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
            <div className="space-y-2.5 pt-2 border-t border-[var(--border-subtle)]">
              <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                Solicitações de Reposição
              </h3>
              <div className="border border-[var(--border-subtle)] rounded-xl overflow-x-auto">
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="bg-[var(--bg-surface-muted)] border-b border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-secondary)]">
                      <th className="py-2.5 px-4">ID</th>
                      <th className="py-2.5 px-4">Data sugerida</th>
                      <th className="py-2.5 px-4">Oferta</th>
                      <th className="py-2.5 px-4">Justificativa</th>
                      <th className="py-2.5 px-4 text-right">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--border-subtle)] text-xs">
                    {solicitacoes.map((sol) => (
                      <tr key={sol.id} className="hover:bg-[var(--bg-surface-hover)]">
                        <td className="py-2.5 px-4 font-mono tabular-nums font-semibold text-[var(--text-primary)]">
                          #{sol.id}
                        </td>
                        <td className="py-2.5 px-4 font-mono tabular-nums text-[var(--text-secondary)]">
                          {formatarDataBr(sol.data_sugerida)}
                        </td>
                        <td className="py-2.5 px-4 font-mono tabular-nums text-[var(--text-secondary)]">
                          Oferta #{sol.oferta_disciplina_id}
                        </td>
                        <td className="py-2.5 px-4 text-[var(--text-secondary)] max-w-xs truncate">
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

      <ModalNovaMediacaoDocente
        aberto={modalNovaMediacaoAberto}
        contextoInicial={contextoModalMediacao}
        onFechar={() => {
          setModalNovaMediacaoAberto(false);
          setContextoModalMediacao(null);
        }}
        onMediacaoCriada={handleMediacaoCriadaPeloModal}
      />

      <ConfirmDeleteModal
        isOpen={modalCancelarMediacaoAberto}
        title="Cancelar solicitação de mediação"
        message="Tem certeza de que deseja cancelar esta solicitação de mediação? O colega docente será notificado do encerramento."
        itemName={
          negociacaoSelecionada
            ? `${obterNomeColegaMediacao(negociacaoSelecionada)} (${
                obterDisciplinasMediacao(negociacaoSelecionada) || "Mediação"
              })`
            : ""
        }
        confirmLabel="Sim, cancelar"
        cancelLabel="Voltar"
        loading={respondendoDecisao === "CANCELAR"}
        onConfirm={() => handleResponderMediacao("CANCELAR")}
        onCancel={() => setModalCancelarMediacaoAberto(false)}
      />
    </section>
  );
}
