import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertTriangle,
  Calendar,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  Edit3,
  Eye,
  EyeOff,
  Lock,
  MessageSquarePlus,
  Plus,
  RefreshCw,
  Trash2,
  Users,
} from "lucide-react";
import ConfirmDeleteModal from "./ConfirmDeleteModal.jsx";
import {
  excluirProvaDocente,
  listarCalendarioTurmasDocente,
  listarMinhasProvasDocente,
  obterTokenAutenticacao,
  sanitizarMensagemErro,
  verificarSessaoExpiradaResposta,
} from "../services/api.js";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

const DIAS_SEMANA_CABECALHO = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];

const MESES_PT_BR = [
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

const ROTULOS_TIPO_EVENTO = {
  PROVA_PRESENCIAL: "Prova presencial",
  AVALIACAO: "Avaliação",
  ENTREGA_TRABALHO: "Entrega de trabalho",
  SEMINARIO: "Seminário",
  DEFESA_TCC: "Defesa de TCC",
  EVENTO_ESTUDANTIL: "Evento estudantil",
  EVENTO_CURSO: "Evento do curso",
  EVENTO_CAMPUS: "Evento institucional",
  PALESTRA: "Palestra",
  REUNIAO: "Reunião",
  ATIVIDADE_EXTENSAO: "Atividade de extensão",
  OUTRO: "Evento acadêmico",
};

const TIPOS_AVALIACAO_DOCENTE = new Set([
  "PROVA_PRESENCIAL",
  "AVALIACAO",
  "SEMINARIO",
  "ENTREGA_TRABALHO",
  "DEFESA_TCC",
  "AULA_CAMPO",
]);

const ROTULOS_DIA_SEMANA = {
  SEGUNDA: "Segunda-feira",
  TERCA: "Terça-feira",
  QUARTA: "Quarta-feira",
  QUINTA: "Quinta-feira",
  SEXTA: "Sexta-feira",
  SABADO: "Sábado",
  DOMINGO: "Domingo",
};

function formatarTipoEvento(tipo) {
  if (!tipo) {
    return "";
  }
  return ROTULOS_TIPO_EVENTO[tipo] || "Evento acadêmico";
}

function formatarDiaSemana(dia) {
  if (!dia) {
    return "Letivo";
  }
  return ROTULOS_DIA_SEMANA[dia] || "Letivo";
}

function formatarTituloObjetivoOutroDocente({
  ev,
  ehSessaoAula,
  statusNormalizado,
  horario,
  disciplinaRotulo,
}) {
  const disciplinaTexto =
    disciplinaRotulo || ev?.materiaNome || ev?.titulo || "Disciplina";

  if (ehSessaoAula) {
    let prefixoAula = "Aula confirmada";
    if (statusNormalizado === "PENDENTE") {
      prefixoAula = "Aula prevista";
    } else if (
      statusNormalizado === "NEGADA" ||
      statusNormalizado === "CANCELADA_DOCENTE" ||
      statusNormalizado === "CANCELADA_INSTITUCIONAL"
    ) {
      prefixoAula = "Aula cancelada";
    } else if (statusNormalizado === "REPOSICAO") {
      prefixoAula = "Reposição marcada";
    }
    return [prefixoAula, horario, disciplinaTexto].filter(Boolean).join(" · ");
  }

  const tipoNorm = String(ev?.tipoEvento || "").toUpperCase();
  const tituloOriginal = String(ev?.titulo || "");
  const sufixoHorario = horario ? ` (${horario})` : "";

  if (
    tipoNorm === "PROVA_PRESENCIAL" ||
    /\b(prova|provas|exame|avalia[çc][ãa]o escrita)\b/i.test(tituloOriginal)
  ) {
    return `Prova marcada · ${disciplinaTexto}${sufixoHorario}`;
  }

  if (
    tipoNorm === "SEMINARIO" ||
    tipoNorm === "DEFESA_TCC" ||
    tipoNorm === "ENTREGA_TRABALHO" ||
    /\b(apresenta[çc][ãa]o|semin[áa]rio|defesa|banca|entrega|projeto)\b/i.test(
      tituloOriginal
    )
  ) {
    return `Apresentação marcada · ${disciplinaTexto}${sufixoHorario}`;
  }

  const rotuloTipo = formatarTipoEvento(tipoNorm) || "Atividade marcada";
  return `${rotuloTipo} · ${disciplinaTexto}${sufixoHorario}`;
}

function converterHoraParaMinutos(valor) {
  if (!valor) {
    return null;
  }
  const match = String(valor)
    .trim()
    .match(/^(\d{1,2}):(\d{2})/);
  if (!match) {
    return null;
  }
  const horas = Number(match[1]);
  const minutos = Number(match[2]);
  if (Number.isNaN(horas) || Number.isNaN(minutos)) {
    return null;
  }
  return horas * 60 + minutos;
}

function extrairIntervaloHorarioItem(item) {
  let inicioMin = converterHoraParaMinutos(
    item?.horaInicio || item?.hora_inicio
  );
  let fimMin = converterHoraParaMinutos(item?.horaFim || item?.hora_fim);

  if ((inicioMin === null || fimMin === null) && item?.horario) {
    const match = String(item.horario).match(
      /(\d{1,2}:\d{2})\s*[–-]\s*(\d{1,2}:\d{2})/
    );
    if (match) {
      inicioMin = converterHoraParaMinutos(match[1]);
      fimMin = converterHoraParaMinutos(match[2]);
    }
  }

  const faixaId = item?.faixaHorarioId ?? item?.faixa_horario_id ?? null;
  const faixaCodigo = String(
    item?.faixaHorarioCodigo || item?.faixa_horario_codigo || ""
  )
    .trim()
    .toUpperCase();

  return { inicioMin, fimMin, faixaId, faixaCodigo };
}

function horariosSobrepoemDocente(eventoItem, aulaItem) {
  const ev = extrairIntervaloHorarioItem(eventoItem);
  const aula = extrairIntervaloHorarioItem(aulaItem);

  if (
    ev.inicioMin !== null &&
    ev.fimMin !== null &&
    aula.inicioMin !== null &&
    aula.fimMin !== null
  ) {
    return ev.inicioMin < aula.fimMin && aula.inicioMin < ev.fimMin;
  }

  if (ev.faixaId !== null && aula.faixaId !== null) {
    return String(ev.faixaId) === String(aula.faixaId);
  }

  if (ev.faixaCodigo && aula.faixaCodigo) {
    return ev.faixaCodigo === aula.faixaCodigo;
  }

  return false;
}

const CONFIG_CAMADAS = [
  {
    id: "CAMADA_1",
    codigo: "Inst.",
    nome: "Calendário Institucional",
    descricao: "Feriados, recessos, sábados letivos e eventos do campus",
    classeAtiva:
      "border-[var(--border-strong)] bg-[var(--text-primary)] text-[var(--bg-surface)]",
    classeEtiqueta:
      "bg-[var(--bg-surface-muted)] text-[var(--text-primary)] border-[var(--border-subtle)]",
  },
  {
    id: "CAMADA_2A",
    codigo: "Aula",
    nome: "Aulas",
    descricao: "Aulas diárias, confirmações, assíncronas e reposições",
    classeAtiva:
      "border-[var(--agenda-cat-aula-confirmada)] bg-[var(--agenda-cat-aula-confirmada)] text-white",
    classeEtiqueta:
      "bg-[var(--agenda-cat-aula-confirmada-soft)] text-[var(--agenda-cat-aula-confirmada-text)] border-[var(--agenda-cat-aula-confirmada)]",
  },
  {
    id: "CAMADA_2B",
    codigo: "Curso",
    nome: "Eventos do Curso",
    descricao: "Eventos do curso, do Diretório Acadêmico e avaliações em destaque",
    classeAtiva:
      "border-[var(--color-secondary)] bg-[var(--color-secondary)] text-[var(--text-on-primary)]",
    classeEtiqueta:
      "bg-[var(--color-sage-soft)] text-[var(--text-primary)] border-[var(--border-strong)]",
  },
  {
    id: "CAMADA_3",
    codigo: "Prova",
    nome: "Provas / Entregas",
    descricao: "Provas presenciais, entregas, seminários e defesas",
    classeAtiva:
      "border-[var(--agenda-cat-alerta)] bg-[var(--agenda-cat-alerta-soft)] text-[var(--agenda-cat-alerta-text)]",
    classeEtiqueta:
      "bg-[var(--agenda-cat-alerta-soft)] text-[var(--agenda-cat-alerta-text)] border-[var(--agenda-cat-alerta)]",
  },
  {
    id: "CAMADA_4",
    codigo: "Pessoal",
    nome: "Agenda Pessoal",
    descricao: "Compromissos pessoais",
    classeAtiva:
      "border-[var(--color-primary)] bg-[var(--color-sage-soft)] text-[var(--text-primary)]",
    classeEtiqueta:
      "bg-[var(--bg-surface-muted)] text-[var(--text-primary)] border-[var(--border-strong)]",
  },
];

const BADGES_STATUS = {
  // StatusEventoAcademicoEnum
  PREVISTO: {
    texto: "Previsto",
    classe:
      "bg-[var(--bg-surface-muted)] text-[var(--text-secondary)] border-[var(--border-subtle)]",
  },
  EM_ALINHAMENTO: {
    texto: "Em alinhamento",
    classe:
      "bg-[var(--color-warning-soft)] text-[var(--text-primary)] border-[var(--color-warning)]",
  },
  CONFIRMADO: {
    texto: "Confirmado",
    classe:
      "bg-[var(--color-success-soft)] text-[var(--text-primary)] border-[var(--color-success)]",
  },
  REMARCADO: {
    texto: "Remarcado",
    classe:
      "bg-[var(--color-warning-soft)] text-[var(--text-primary)] border-[var(--color-warning)]",
  },
  CANCELADO: {
    texto: "Cancelado",
    classe:
      "bg-[var(--color-danger-soft)] text-[var(--text-primary)] border-[var(--color-danger)]",
  },
  // StatusSessaoAulaEnum
  PENDENTE: {
    texto: "Aula · Aguardando confirmação",
    iconeRelogio: true,
    classe:
      "bg-[var(--agenda-cat-aula-pendente-soft)] text-[var(--agenda-cat-aula-pendente-text)] border-[var(--agenda-cat-aula-pendente)]",
  },
  CONFIRMADA: {
    texto: "Aula · Confirmada",
    classe:
      "bg-[var(--agenda-cat-aula-confirmada-soft)] text-[var(--agenda-cat-aula-confirmada-text)] border-[var(--agenda-cat-aula-confirmada)]",
  },
  NEGADA: {
    texto: "Aula · Cancelada",
    indicadorVermelho: true,
    classe:
      "bg-[var(--agenda-cat-aula-cancelada-soft)] text-[var(--agenda-cat-aula-cancelada-text)] border-[var(--agenda-cat-aula-cancelada-border)]",
  },
  ASSINCRONA: {
    texto: "Aula · Assíncrona",
    classe:
      "bg-[var(--agenda-cat-aula-assincrona-soft)] text-[var(--agenda-cat-aula-assincrona-text)] border-[var(--agenda-cat-aula-assincrona)]",
  },
  REPOSICAO: {
    texto: "Aula · Reposição",
    classe:
      "bg-[var(--agenda-cat-aula-confirmada-soft)] text-[var(--agenda-cat-aula-confirmada-text)] border-[var(--agenda-cat-aula-confirmada)]",
  },
  ANTECIPACAO: {
    texto: "Aula · Antecipação",
    classe:
      "bg-[var(--agenda-cat-aula-confirmada-soft)] text-[var(--agenda-cat-aula-confirmada-text)] border-[var(--agenda-cat-aula-confirmada)]",
  },
  LIBERADA_ACORDO: {
    texto: "Aula · Liberada por acordo",
    classe:
      "bg-[var(--agenda-cat-aula-pendente-soft)] text-[var(--agenda-cat-aula-pendente-text)] border-[var(--agenda-cat-aula-pendente)]",
  },
  CANCELADA: {
    texto: "Aula · Cancelada",
    indicadorVermelho: true,
    classe:
      "bg-[var(--agenda-cat-aula-cancelada-soft)] text-[var(--agenda-cat-aula-cancelada-text)] border-[var(--agenda-cat-aula-cancelada-border)]",
  },
  CANCELADA_DOCENTE: {
    texto: "Aula · Cancelada",
    indicadorVermelho: true,
    classe:
      "bg-[var(--agenda-cat-aula-cancelada-soft)] text-[var(--agenda-cat-aula-cancelada-text)] border-[var(--agenda-cat-aula-cancelada-border)]",
  },
  CANCELADA_INSTITUCIONAL: {
    texto: "Aula · Cancelada",
    indicadorVermelho: true,
    classe:
      "bg-[var(--agenda-cat-aula-cancelada-soft)] text-[var(--agenda-cat-aula-cancelada-text)] border-[var(--agenda-cat-aula-cancelada-border)]",
  },
  // Camada 1 / Camada 4
  FERIADO: {
    texto: "Feriado",
    classe:
      "bg-[var(--color-danger-soft)] text-[var(--text-primary)] border-[var(--color-danger)]",
  },
  RECESSO: {
    texto: "Recesso",
    classe:
      "bg-[var(--bg-surface-muted)] text-[var(--text-secondary)] border-[var(--border-subtle)]",
  },
  SABADO_REFERENCIA: {
    texto: "Sábado letivo",
    classe:
      "bg-[var(--color-sage-soft)] text-[var(--text-primary)] border-[var(--border-strong)]",
  },
  INSTITUCIONAL: {
    texto: "Institucional",
    classe:
      "bg-[var(--bg-surface-muted)] text-[var(--text-secondary)] border-[var(--border-subtle)]",
  },
  PRIVADO: {
    texto: "Privado",
    classe:
      "bg-[var(--color-sage-soft)] text-[var(--text-primary)] border-[var(--border-strong)]",
  },
};

function ehStatusAulaCancelada(status) {
  const s = String(status || "").toUpperCase();
  return s === "NEGADA" || s.startsWith("CANCELADA");
}

function ehAulaCanceladaItem(item) {
  return (
    Boolean(item?.ehSessaoAula || item?.camadaId === "CAMADA_2A") &&
    ehStatusAulaCancelada(item?.status)
  );
}

function formatarDataIso(ano, mesZeroBase, dia) {
  const mes = String(mesZeroBase + 1).padStart(2, "0");
  const diaPad = String(dia).padStart(2, "0");
  return `${ano}-${mes}-${diaPad}`;
}

function obterHojeIso() {
  const agora = new Date();
  return formatarDataIso(agora.getFullYear(), agora.getMonth(), agora.getDate());
}

function ehSabadoLetivoPassado(ev, hojeIso) {
  if (!ev || !hojeIso) {
    return false;
  }
  const dataIso = String(ev.dataEvento || ev.data || "").slice(0, 10);
  if (!dataIso || dataIso >= hojeIso) {
    return false;
  }
  const tipo = String(ev.tipoEvento || ev.tipoDia || ev.status || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .trim()
    .toUpperCase();
  const tituloNorm = String(ev.titulo || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .trim()
    .toUpperCase();
  const idStr = String(ev.id || "").toLowerCase();
  return (
    tipo === "SABADO_LETIVO" ||
    tipo === "SABADO_REFERENCIA" ||
    tituloNorm.includes("SABADO LETIVO") ||
    idStr.startsWith("sabado-")
  );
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

function construirGradeMensal(ano, mesZeroBase) {
  const primeiroDia = new Date(ano, mesZeroBase, 1);
  const ultimoDia = new Date(ano, mesZeroBase + 1, 0);
  const deslocamentoInicial = primeiroDia.getDay();
  const totalDiasMes = ultimoDia.getDate();

  const celulas = [];
  for (let i = 0; i < deslocamentoInicial; i += 1) {
    celulas.push(null);
  }
  for (let dia = 1; dia <= totalDiasMes; dia += 1) {
    celulas.push({
      dia,
      dataIso: formatarDataIso(ano, mesZeroBase, dia),
    });
  }
  while (celulas.length % 7 !== 0) {
    celulas.push(null);
  }
  return celulas;
}

async function buscarListaPaginada(endpoint, token) {
  const headers = { Accept: "application/json" };
  const jwt = token || obterTokenAutenticacao();
  if (jwt) {
    headers.Authorization = `Bearer ${jwt}`;
  }
  const resposta = await fetch(`${API_BASE_URL}${endpoint}`, {
    method: "GET",
    headers,
  });
  if (!resposta.ok) {
    verificarSessaoExpiradaResposta(resposta);
    const corpo = await resposta.json().catch(() => null);
    throw new Error(
      sanitizarMensagemErro(corpo?.error || corpo?.message, resposta.status)
    );
  }
  const data = await resposta.json();
  return Array.isArray(data?.content) ? data.content : Array.isArray(data) ? data : [];
}

function extrairRotuloDisciplinaCalendario(origem, eventoCompleto = null) {
  const codigo = String(
    origem?.disciplinaCodigo ||
      origem?.disciplina_codigo ||
      eventoCompleto?.disciplina_codigo ||
      eventoCompleto?.disciplinaCodigo ||
      ""
  ).trim();
  const nome = String(
    origem?.disciplinaNome ||
      origem?.disciplina_nome ||
      eventoCompleto?.disciplina_nome ||
      eventoCompleto?.disciplinaNome ||
      origem?.materiaNome ||
      origem?.materia_nome ||
      ""
  ).trim();

  if (codigo && nome) {
    if (nome.toUpperCase().startsWith(codigo.toUpperCase())) {
      return nome;
    }
    return `${codigo} · ${nome}`;
  }
  return nome || codigo || "";
}

/**
 * Calendário acadêmico unificado em quatro camadas do SincronIF:
 * Camada 1 (Institucional), Camada 2A (Sessões de Aula), Camada 2B (Geral do Curso +
 * provas propagadas), Camada 3 (Disciplina) e Camada 4 (Compromissos Pessoais privados),
 * com toggles individuais por camada e badges de status.
 */
export default function CalendarioQuatroCamadas({
  cursoIdInicial = "",
  token = null,
  modoDocente = false,
  compromissosPessoaisIniciais = [],
  onSelecionarEvento,
  onNovoEvento,
  onAbrirVisibilidadeCruzada,
  onEditarProvaDocente,
  onExcluirProvaConcluida,
  onSolicitarMediacaoDocente,
}) {
  const hojeIso = useMemo(() => obterHojeIso(), []);
  const dataAtual = useMemo(() => new Date(), []);

  const [anoVisivel, setAnoVisivel] = useState(dataAtual.getFullYear());
  const [mesVisivel, setMesVisivel] = useState(dataAtual.getMonth());
  const [dataSelecionada, setDataSelecionada] = useState(hojeIso);
  const [cursoSelecionadoId, setCursoSelecionadoId] = useState(
    cursoIdInicial ? String(cursoIdInicial) : ""
  );
  const [modoVisualizacao, setModoVisualizacao] = useState("GRADE");
  const [filtroStatus, setFiltroStatus] = useState("TODOS");

  const [camadasAtivas, setCamadasAtivas] = useState({
    CAMADA_1: true,
    CAMADA_2A: true,
    CAMADA_2B: true,
    CAMADA_3: true,
    CAMADA_4: !modoDocente,
  });

  const [cursos, setCursos] = useState([]);
  const [faixas, setFaixas] = useState([]);
  const [diasBase, setDiasBase] = useState([]);
  const [sabadosReferencia, setSabadosReferencia] = useState([]);
  const [eventosCampus, setEventosCampus] = useState([]);
  const [sessoesAula, setSessoesAula] = useState([]);
  const [eventosCamada2B, setEventosCamada2B] = useState([]);
  const [eventosCamada3, setEventosCamada3] = useState([]);
  const [itensDocenteApi, setItensDocenteApi] = useState([]);
  const [mapaEventosAcademicosDocente, setMapaEventosAcademicosDocente] = useState({});
  const [mapaMinhasProvasDocente, setMapaMinhasProvasDocente] = useState({});
  const [provaParaExcluir, setProvaParaExcluir] = useState(null);
  const [excluindoProva, setExcluindoProva] = useState(false);
  const [erroExclusaoProva, setErroExclusaoProva] = useState("");
  const [compromissosPessoais, setCompromissosPessoais] = useState(
    Array.isArray(compromissosPessoaisIniciais) ? compromissosPessoaisIniciais : []
  );

  const [carregando, setCarregando] = useState(true);
  const [erroCarga, setErroCarga] = useState("");

  const camadasVisiveisConfig = useMemo(
    () =>
      modoDocente
        ? CONFIG_CAMADAS.filter((camada) => camada.id !== "CAMADA_4")
        : CONFIG_CAMADAS,
    [modoDocente]
  );

  // Formulário rápido local para registrar compromisso privado na Camada 4
  const [exibirFormPessoal, setExibirFormPessoal] = useState(false);
  const [tituloPessoal, setTituloPessoal] = useState("");
  const [horaInicioPessoal, setHoraInicioPessoal] = useState("18:00");
  const [horaFimPessoal, setHoraFimPessoal] = useState("19:00");

  const janelaMes = useMemo(() => {
    const ultimoDiaMes = new Date(anoVisivel, mesVisivel + 1, 0).getDate();
    return {
      dataInicio: formatarDataIso(anoVisivel, mesVisivel, 1),
      dataFim: formatarDataIso(anoVisivel, mesVisivel, ultimoDiaMes),
    };
  }, [anoVisivel, mesVisivel]);

  const carregarDadosCalendario = useCallback(async () => {
    setCarregando(true);
    setErroCarga("");

    if (modoDocente) {
      const resultadosDocente = await Promise.allSettled([
        buscarListaPaginada("/cursos/findall?size=50", token),
        listarCalendarioTurmasDocente({
          ano: anoVisivel,
          mes: mesVisivel + 1,
          cursoId: cursoSelecionadoId || undefined,
        }),
        buscarListaPaginada("/eventos-academicos/findall?size=200", token),
        listarMinhasProvasDocente(),
      ]);

      const cursosLista =
        resultadosDocente[0].status === "fulfilled"
          ? resultadosDocente[0].value
          : [];
      setCursos(cursosLista);

      if (cursosLista.length === 1 && !cursoSelecionadoId) {
        setCursoSelecionadoId(String(cursosLista[0].id));
      }

      if (resultadosDocente[1].status === "fulfilled") {
        const payload = resultadosDocente[1].value;
        setItensDocenteApi(
          Array.isArray(payload?.eventos) ? payload.eventos : []
        );
      } else {
        setItensDocenteApi([]);
        setErroCarga(
          sanitizarMensagemErro(resultadosDocente[1].reason?.message) ||
            "Não foi possível carregar o calendário das turmas agora."
        );
      }

      if (resultadosDocente[2].status === "fulfilled") {
        const mapa = {};
        resultadosDocente[2].value.forEach((ev) => {
          if (ev?.id != null) {
            mapa[String(ev.id)] = ev;
          }
        });
        setMapaEventosAcademicosDocente(mapa);
      } else {
        setMapaEventosAcademicosDocente({});
      }

      if (resultadosDocente[3].status === "fulfilled") {
        const listaProvas = Array.isArray(resultadosDocente[3].value)
          ? resultadosDocente[3].value
          : Array.isArray(resultadosDocente[3].value?.content)
          ? resultadosDocente[3].value.content
          : [];
        const mapaProvas = {};
        listaProvas.forEach((p) => {
          if (p?.id != null) {
            mapaProvas[String(p.id)] = p;
          }
        });
        setMapaMinhasProvasDocente(mapaProvas);
      } else {
        setMapaMinhasProvasDocente({});
      }

      setCarregando(false);
      return;
    }

    const qsCurso = cursoSelecionadoId
      ? `&cursoId=${encodeURIComponent(cursoSelecionadoId)}`
      : "";
    const qsJanela = `&dataInicio=${encodeURIComponent(
      janelaMes.dataInicio
    )}&dataFim=${encodeURIComponent(janelaMes.dataFim)}`;

    const endpoint2B = cursoSelecionadoId
      ? `/eventos-academicos/camada-2b/${encodeURIComponent(
          cursoSelecionadoId
        )}?size=200${qsJanela}`
      : `/eventos-academicos/findall?camada=GERAL_CURSO&size=200${qsJanela}`;

    const resultados = await Promise.allSettled([
      buscarListaPaginada("/cursos/findall?size=50", token),
      buscarListaPaginada("/faixas-horario/findall?size=50", token),
      buscarListaPaginada("/dias-calendario-base/findall?size=200", token),
      buscarListaPaginada("/sabados-referencia/findall?size=100", token),
      buscarListaPaginada(
        "/eventos-academicos/findall?camada=GERAL_CAMPUS&size=200",
        token
      ),
      buscarListaPaginada(`/sessoes-aula/findall?size=200${qsCurso}`, token),
      buscarListaPaginada(endpoint2B, token),
      buscarListaPaginada(
        `/eventos-academicos/findall?camada=DISCIPLINA&size=200${qsCurso}`,
        token
      ),
    ]);

    const falhas = [];
    const extrair = (idx, fallback = []) => {
      const res = resultados[idx];
      if (res.status === "fulfilled") {
        return res.value;
      }
      falhas.push(sanitizarMensagemErro(res.reason?.message));
      return fallback;
    };

    setCursos(extrair(0));
    setFaixas(extrair(1));
    setDiasBase(extrair(2));
    setSabadosReferencia(extrair(3));
    setEventosCampus(extrair(4));
    setSessoesAula(extrair(5));
    setEventosCamada2B(extrair(6));
    setEventosCamada3(extrair(7));

    if (falhas.length === resultados.length) {
      setErroCarga(
        "Não foi possível carregar o calendário agora. O servidor pode estar iniciando — tente novamente em alguns instantes."
      );
    } else if (falhas.length > 0) {
      setErroCarga(
        "Algumas informações do calendário não puderam ser carregadas agora. Exibindo os dados disponíveis."
      );
    }

    setCarregando(false);
  }, [
    anoVisivel,
    cursoSelecionadoId,
    janelaMes.dataFim,
    janelaMes.dataInicio,
    mesVisivel,
    modoDocente,
    token,
  ]);

  useEffect(() => {
    carregarDadosCalendario();
  }, [carregarDadosCalendario]);

  const mapaFaixas = useMemo(() => {
    const mapa = new Map();
    faixas.forEach((faixa) => mapa.set(faixa.id, faixa));
    return mapa;
  }, [faixas]);

  const itensUnificados = useMemo(() => {
    const lista = [];

    if (modoDocente) {
      const vistos = new Set();
      const minhasAulasPorData = new Map();

      itensDocenteApi.forEach((ev) => {
        const dataIso = ev?.dataEvento;
        const idStr = String(ev?.id || "");
        const ehSessao =
          ev?.origem === "AULA" ||
          ev?.tipoEvento === "AULA" ||
          ev?.camada === "CAMADA_2A" ||
          idStr.startsWith("sessao-");
        const statusUpper = String(ev?.status || "").toUpperCase();
        const cancelada =
          statusUpper === "NEGADA" ||
          statusUpper === "CANCELADA_DOCENTE" ||
          statusUpper === "CANCELADA_INSTITUCIONAL";
        if (dataIso && Boolean(ev?.ehMinhaDisciplina) && ehSessao && !cancelada) {
          if (!minhasAulasPorData.has(dataIso)) {
            minhasAulasPorData.set(dataIso, []);
          }
          minhasAulasPorData.get(dataIso).push(ev);
        }
      });

      itensDocenteApi.forEach((ev, idx) => {
        const dataIso = ev?.dataEvento;
        const camadaId = ev?.camada || "CAMADA_1";
        if (!dataIso || camadaId === "CAMADA_4" || !camadasAtivas[camadaId]) {
          return;
        }
        if (String(dataIso).slice(0, 10) < hojeIso || ehSabadoLetivoPassado(ev, hojeIso)) {
          return;
        }

        const chave = ev?.id || `doc-${camadaId}-${dataIso}-${idx}`;
        if (vistos.has(chave)) {
          return;
        }
        vistos.add(chave);

        const cfgCamada =
          CONFIG_CAMADAS.find((c) => c.id === camadaId) || CONFIG_CAMADAS[0];
        const idStr = String(ev?.id || "");
        const ehEventoAcademico =
          ev?.origem === "ACADEMICO" || idStr.startsWith("evento-");
        const idNumericoEvento = idStr.startsWith("evento-")
          ? idStr.replace("evento-", "")
          : null;
        const eventoCompleto = idNumericoEvento
          ? mapaEventosAcademicosDocente[idNumericoEvento]
          : null;

        const horario =
          ev?.horaInicio && ev?.horaFim
            ? `${formatarHoraCurta(ev.horaInicio)}–${formatarHoraCurta(ev.horaFim)}`
            : ev?.horaInicio
            ? formatarHoraCurta(ev.horaInicio)
            : ev?.faixaHorarioCodigo || "";

        const ehSessaoAula =
          ev?.origem === "AULA" ||
          ev?.tipoEvento === "AULA" ||
          camadaId === "CAMADA_2A" ||
          idStr.startsWith("sessao-");
        const ehInstitucional = camadaId === "CAMADA_1" && !ehEventoAcademico;
        const ehEventoDa = Boolean(ev?.origemEstudantilDa);
        const ehMinhaDisciplina = Boolean(
          ev?.ehMinhaDisciplina ?? ev?.eh_minha_disciplina
        );

        const docenteNome =
          ev?.docenteNome ||
          ev?.docente_nome ||
          eventoCompleto?.docente_nome ||
          eventoCompleto?.docenteNome ||
          "";
        const disciplinaRotulo = extrairRotuloDisciplinaCalendario(
          ev,
          eventoCompleto
        );

        const abrangenciaImpacto =
          ev?.abrangenciaImpacto ||
          ev?.abrangencia_impacto ||
          eventoCompleto?.abrangencia_impacto ||
          eventoCompleto?.abrangenciaImpacto ||
          "";
        const todosAlunosImpactados = Boolean(
          ev?.todosAlunosImpactados ??
            ev?.todos_alunos_impactados ??
            eventoCompleto?.todos_alunos_impactados ??
            eventoCompleto?.todosAlunosImpactados ??
            (abrangenciaImpacto === "CAMPUS" || Boolean(ev?.eventoDaConjunto))
        );
        const qtdAlunosImpactadosRaw =
          ev?.qtdAlunosImpactados ??
          ev?.qtd_alunos_impactados ??
          eventoCompleto?.qtd_alunos_impactados ??
          eventoCompleto?.qtdAlunosImpactados ??
          null;
        const qtdAlunosImpactados =
          typeof qtdAlunosImpactadosRaw === "number"
            ? qtdAlunosImpactadosRaw
            : null;
        const aulaImpactadaRaw = ev?.aulaImpactada ?? ev?.aula_impactada;
        const aulaImpactada =
          typeof aulaImpactadaRaw === "boolean" ? aulaImpactadaRaw : null;
        const motivoImpacto = ev?.motivoImpacto || ev?.motivo_impacto || "";

        const ehEventoDeOutroDocente =
          !ehInstitucional &&
          !ehEventoDa &&
          camadaId !== "CAMADA_1" &&
          !todosAlunosImpactados &&
          !ehMinhaDisciplina;

        let etiquetaDocente = null;
        if (ehEventoDa) {
          etiquetaDocente = {
            texto: ev?.eventoDaConjunto
              ? "DA Conjunto"
              : ev?.cursoSigla
              ? `DA de ${ev.cursoSigla}`
              : "Evento DA",
            ehMinha: false,
          };
        } else if (!ehInstitucional && camadaId !== "CAMADA_1" && !todosAlunosImpactados) {
          if (ehMinhaDisciplina) {
            etiquetaDocente = { texto: "Minha turma", ehMinha: true };
          } else {
            const rotuloProf = docenteNome || "Outro docente";
            etiquetaDocente = {
              texto: ev?.cursoSigla
                ? `${rotuloProf} · ${ev.cursoSigla}`
                : rotuloProf,
              ehMinha: false,
            };
          }
        }

        const statusNormalizado =
          ev?.tipoEvento === "SABADO_LETIVO"
            ? "SABADO_REFERENCIA"
            : ev?.status || "PREVISTO";

        const ehCanceladaSessao =
          ehSessaoAula && ehStatusAulaCancelada(statusNormalizado);

        const comentarioDocente = String(
          ev?.comentarioDocente ||
            ev?.comentario_docente ||
            (ehCanceladaSessao ? ev?.descricao : "") ||
            ""
        ).trim();

        const tituloExibicao = ehEventoDeOutroDocente
          ? formatarTituloObjetivoOutroDocente({
              ev,
              ehSessaoAula,
              statusNormalizado,
              horario,
              disciplinaRotulo,
            })
          : ev.titulo || "Evento acadêmico";

        const subtituloBruto = ehEventoDeOutroDocente
          ? ""
          : ev?.descricao ||
            disciplinaRotulo ||
            (ev?.tipoEvento ? formatarTipoEvento(ev.tipoEvento) : "") ||
            (ev?.cursoNome || "");

        const subtitulo =
          ehCanceladaSessao &&
          comentarioDocente &&
          subtituloBruto.trim() === comentarioDocente
            ? disciplinaRotulo || ""
            : subtituloBruto;

        const origemBase =
          eventoCompleto ||
          (ehEventoAcademico && idNumericoEvento
            ? {
                id: Number(idNumericoEvento),
                titulo: ev.titulo,
                data_evento: ev.dataEvento,
                tipo_evento: ev.tipoEvento,
                status: ev.status,
                descricao: ev.descricao,
                oferta_disciplina_id: ev.ofertaDisciplinaId,
              }
            : ev);

        const horaInicioEfetiva =
          ev?.horaInicio || eventoCompleto?.hora_inicio || null;
        const horaFimEfetiva =
          ev?.horaFim || eventoCompleto?.hora_fim || null;
        const aulasDoDiaDocente = minhasAulasPorData.get(dataIso) || [];
        const coincideComMinhaAula = aulasDoDiaDocente.some((aula) =>
          horariosSobrepoemDocente(
            {
              horaInicio: horaInicioEfetiva,
              horaFim: horaFimEfetiva,
              faixaHorarioId:
                ev?.faixaHorarioId ?? eventoCompleto?.faixa_horario_id ?? null,
              faixaHorarioCodigo:
                ev?.faixaHorarioCodigo ||
                eventoCompleto?.faixa_horario_codigo ||
                "",
              horario,
            },
            aula
          )
        );
        const eventoImpactaMinhaAula = Boolean(
          aulaImpactada === true || coincideComMinhaAula
        );

        const dadosProvaCompleta =
          idNumericoEvento && mapaMinhasProvasDocente[idNumericoEvento]
            ? mapaMinhasProvasDocente[idNumericoEvento]
            : null;
        const tipoEventoNorm = String(
          dadosProvaCompleta?.tipoEvento ||
            ev?.tipoEvento ||
            eventoCompleto?.tipo_evento ||
            ""
        ).toUpperCase();
        const ehAvaliacaoEditavel =
          ehEventoAcademico &&
          ehMinhaDisciplina &&
          (Boolean(dadosProvaCompleta) ||
            TIPOS_AVALIACAO_DOCENTE.has(tipoEventoNorm));

        const origemCompat =
          origemBase && typeof origemBase === "object"
            ? {
                ...origemBase,
                ehMinhaDisciplina,
                eh_minha_disciplina: ehMinhaDisciplina,
                docenteNome: docenteNome || origemBase.docenteNome || "",
                disciplinaCodigo:
                  ev?.disciplinaCodigo || origemBase.disciplinaCodigo || "",
                ofertaDisciplinaId:
                  ev?.ofertaDisciplinaId ??
                  origemBase.ofertaDisciplinaId ??
                  origemBase.oferta_disciplina_id ??
                  null,
                faixaHorarioCodigo:
                  ev?.faixaHorarioCodigo || origemBase.faixaHorarioCodigo || "",
                qtd_alunos_impactados:
                  qtdAlunosImpactados ??
                  origemBase.qtd_alunos_impactados ??
                  origemBase.qtdAlunosImpactados ??
                  null,
                abrangencia_impacto:
                  origemBase.abrangencia_impacto || abrangenciaImpacto || null,
                todos_alunos_impactados:
                  origemBase.todos_alunos_impactados ?? todosAlunosImpactados,
                aula_impactada: eventoImpactaMinhaAula,
                horario_exibicao: horario || origemBase.horario_exibicao || "",
                hora_inicio: origemBase.hora_inicio || horaInicioEfetiva,
                hora_fim: origemBase.hora_fim || horaFimEfetiva,
              }
            : origemBase;

        lista.push({
          chave,
          camadaId,
          camadaCodigo: cfgCamada.codigo,
          camadaNome: cfgCamada.nome,
          data: dataIso,
          titulo: tituloExibicao,
          disciplinaRotulo,
          subtitulo,
          status: statusNormalizado,
          horario,
          propagado2b: Boolean(
            dadosProvaCompleta?.propagadoCamada2b ??
              eventoCompleto?.propagado_camada_2b
          ),
          possuiConflito: Boolean(
            dadosProvaCompleta?.possuiConflitoDetectado ??
              eventoCompleto?.possui_conflito_detectado
          ),
          minutosExtensao:
            dadosProvaCompleta?.minutosExtensaoProva ??
            eventoCompleto?.minutos_extensao_prova ??
            0,
          origem: origemCompat,
          idEventoNumerico: idNumericoEvento ? Number(idNumericoEvento) : null,
          dadosProvaCompleta,
          ehAvaliacaoEditavel,
          ehEventoAcademico,
          ehSessaoAula,
          ehMinhaDisciplina,
          ehEventoDeOutroDocente,
          etiquetaDocente,
          abrangenciaImpacto,
          todosAlunosImpactados,
          qtdAlunosImpactados,
          aulaImpactada,
          eventoImpactaMinhaAula,
          motivoImpacto,
          comentarioDocente,
        });
      });

      return lista
        .filter((item) => {
          if (filtroStatus === "TODOS") {
            return true;
          }
          if (filtroStatus === "CANCELADO") {
            return item.status === "CANCELADO" || ehStatusAulaCancelada(item.status);
          }
          return item.status === filtroStatus;
        })
        .sort((a, b) => {
          const cmpData = String(a.data).localeCompare(String(b.data));
          if (cmpData !== 0) {
            return cmpData;
          }
          return String(a.horario).localeCompare(String(b.horario));
        });
    }

    if (camadasAtivas.CAMADA_1) {
      diasBase.forEach((dia) => {
        if (!dia?.dataReferencia) {
          return;
        }
        lista.push({
          chave: `c1-dia-${dia.id}`,
          camadaId: "CAMADA_1",
          camadaCodigo: "Inst.",
          camadaNome: "Calendário Institucional",
          data: dia.dataReferencia,
          titulo:
            dia.titulo ||
            BADGES_STATUS[dia.tipoDia]?.texto ||
            "Dia do calendário institucional",
          subtitulo: dia.descricao || (dia.ehDiaLetivo ? "Dia letivo" : "Sem aula letiva"),
          status: dia.tipoDia || "INSTITUCIONAL",
          horario: "",
          propagado2b: false,
          possuiConflito: false,
          minutosExtensao: 0,
          origem: dia,
        });
      });

      sabadosReferencia.forEach((sabado) => {
        if (!sabado?.dataSabado) {
          return;
        }
        lista.push({
          chave: `c1-sabado-${sabado.id}`,
          camadaId: "CAMADA_1",
          camadaCodigo: "Inst.",
          camadaNome: "Calendário Institucional",
          data: sabado.dataSabado,
          titulo: `Sábado letivo (${formatarDiaSemana(sabado.diaSemanaReferencia)})`,
          subtitulo: sabado.observacao || "Sábado letivo institucional",
          status: "SABADO_REFERENCIA",
          horario: "",
          propagado2b: false,
          possuiConflito: false,
          minutosExtensao: 0,
          origem: sabado,
        });
      });

      eventosCampus.forEach((evento) => {
        if (!evento?.data_evento) {
          return;
        }
        const faixa = mapaFaixas.get(evento.faixa_horario_id);
        lista.push({
          chave: `c1-ev-${evento.id}`,
          camadaId: "CAMADA_1",
          camadaCodigo: "Inst.",
          camadaNome: "Calendário Institucional",
          data: evento.data_evento,
          titulo: evento.titulo,
          subtitulo: evento.local_evento || formatarTipoEvento(evento.tipo_evento),
          status: evento.status || "PREVISTO",
          horario: faixa
            ? `${formatarHoraCurta(faixa.horaInicio)}–${formatarHoraCurta(faixa.horaFim)}`
            : "",
          propagado2b: false,
          possuiConflito: Boolean(evento.possui_conflito_detectado),
          minutosExtensao: evento.minutos_extensao_prova || 0,
          origem: evento,
          ehEventoAcademico: true,
        });
      });
    }

    if (camadasAtivas.CAMADA_2A) {
      sessoesAula.forEach((sessao) => {
        if (!sessao?.data_aula) {
          return;
        }
        const faixa = mapaFaixas.get(sessao.faixa_horario_id);
        const comentarioDocente = String(
          sessao?.comentario_docente ||
            sessao?.comentarioDocente ||
            sessao?.motivo_alteracao ||
            ""
        ).trim();
        lista.push({
          chave: `c2a-sessao-${sessao.id}`,
          camadaId: "CAMADA_2A",
          camadaCodigo: "Aula",
          camadaNome: "Aulas",
          data: sessao.data_aula,
          titulo: sessao.conteudo_programatico || "Aula programada",
          subtitulo: sessao.sala_utilizada
            ? `Sala ${sessao.sala_utilizada}`
            : "Aula regular",
          status: sessao.status || "PENDENTE",
          horario: faixa
            ? `${formatarHoraCurta(faixa.horaInicio)}–${formatarHoraCurta(faixa.horaFim)}`
            : "",
          propagado2b: false,
          possuiConflito: false,
          minutosExtensao: 0,
          origem: sessao,
          ehSessaoAula: true,
          comentarioDocente,
        });
      });
    }

    if (camadasAtivas.CAMADA_2B) {
      eventosCamada2B.forEach((evento) => {
        if (!evento?.data_evento) {
          return;
        }
        const faixa = mapaFaixas.get(evento.faixa_horario_id);
        lista.push({
          chave: `c2b-ev-${evento.id}`,
          camadaId: "CAMADA_2B",
          camadaCodigo: "Curso",
          camadaNome: "Eventos do Curso",
          data: evento.data_evento,
          titulo: evento.titulo,
          disciplinaRotulo: extrairRotuloDisciplinaCalendario(evento),
          subtitulo: evento.local_evento || formatarTipoEvento(evento.tipo_evento),
          status: evento.status || "PREVISTO",
          horario: faixa
            ? `${formatarHoraCurta(faixa.horaInicio)}–${formatarHoraCurta(faixa.horaFim)}`
            : "",
          propagado2b: Boolean(evento.propagado_camada_2b),
          possuiConflito: Boolean(evento.possui_conflito_detectado),
          minutosExtensao: evento.minutos_extensao_prova || 0,
          origem: evento,
          ehEventoAcademico: true,
        });
      });
    }

    if (camadasAtivas.CAMADA_3) {
      eventosCamada3.forEach((evento) => {
        if (!evento?.data_evento) {
          return;
        }
        const faixa = mapaFaixas.get(evento.faixa_horario_id);
        lista.push({
          chave: `c3-ev-${evento.id}`,
          camadaId: "CAMADA_3",
          camadaCodigo: "Prova",
          camadaNome: "Provas / Entregas",
          data: evento.data_evento,
          titulo: evento.titulo,
          disciplinaRotulo: extrairRotuloDisciplinaCalendario(evento),
          subtitulo: evento.local_evento || formatarTipoEvento(evento.tipo_evento),
          status: evento.status || "PREVISTO",
          horario: faixa
            ? `${formatarHoraCurta(faixa.horaInicio)}–${formatarHoraCurta(faixa.horaFim)}`
            : "",
          propagado2b: Boolean(evento.propagado_camada_2b),
          possuiConflito: Boolean(evento.possui_conflito_detectado),
          minutosExtensao: evento.minutos_extensao_prova || 0,
          origem: evento,
          ehEventoAcademico: true,
        });
      });
    }

    if (camadasAtivas.CAMADA_4) {
      compromissosPessoais.forEach((item) => {
        if (!item?.data) {
          return;
        }
        lista.push({
          chave: `c4-${item.id}`,
          camadaId: "CAMADA_4",
          camadaCodigo: "Pessoal",
          camadaNome: "Agenda Pessoal",
          data: item.data,
          titulo: item.titulo,
          subtitulo: "Compromisso privado (Agenda Pessoal)",
          status: "PRIVADO",
          horario:
            item.horaInicio && item.horaFim
              ? `${formatarHoraCurta(item.horaInicio)}–${formatarHoraCurta(item.horaFim)}`
              : "",
          propagado2b: false,
          possuiConflito: false,
          minutosExtensao: 0,
          origem: item,
        });
      });
    }

    return lista
      .filter((item) => {
        const dataItem = String(item?.data || "").slice(0, 10);
        if (!dataItem || dataItem < hojeIso) {
          return false;
        }
        if (filtroStatus === "TODOS") {
          return true;
        }
        if (filtroStatus === "CANCELADO") {
          return item.status === "CANCELADO" || ehStatusAulaCancelada(item.status);
        }
        return item.status === filtroStatus;
      })
      .sort((a, b) => {
        const cmpData = String(a.data).localeCompare(String(b.data));
        if (cmpData !== 0) {
          return cmpData;
        }
        return String(a.horario).localeCompare(String(b.horario));
      });
  }, [
    camadasAtivas,
    compromissosPessoais,
    diasBase,
    eventosCamada2B,
    eventosCamada3,
    eventosCampus,
    filtroStatus,
    hojeIso,
    itensDocenteApi,
    mapaEventosAcademicosDocente,
    mapaFaixas,
    mapaMinhasProvasDocente,
    modoDocente,
    sabadosReferencia,
    sessoesAula,
  ]);

  const itensPorData = useMemo(() => {
    const mapa = new Map();
    itensUnificados.forEach((item) => {
      if (!mapa.has(item.data)) {
        mapa.set(item.data, []);
      }
      mapa.get(item.data).push(item);
    });
    return mapa;
  }, [itensUnificados]);

  const itensDoMes = useMemo(() => {
    return itensUnificados.filter(
      (item) =>
        item.data >= janelaMes.dataInicio && item.data <= janelaMes.dataFim
    );
  }, [itensUnificados, janelaMes.dataFim, janelaMes.dataInicio]);

  const celulasMes = useMemo(
    () => construirGradeMensal(anoVisivel, mesVisivel),
    [anoVisivel, mesVisivel]
  );

  const itensDiaSelecionado = useMemo(
    () => itensPorData.get(dataSelecionada) || [],
    [dataSelecionada, itensPorData]
  );

  function handleAlternarCamada(camadaId) {
    setCamadasAtivas((anterior) => ({
      ...anterior,
      [camadaId]: !anterior[camadaId],
    }));
  }

  function handleMesAnterior() {
    if (mesVisivel === 0) {
      setAnoVisivel((ano) => ano - 1);
      setMesVisivel(11);
    } else {
      setMesVisivel((mes) => mes - 1);
    }
  }

  function handleProximoMes() {
    if (mesVisivel === 11) {
      setAnoVisivel((ano) => ano + 1);
      setMesVisivel(0);
    } else {
      setMesVisivel((mes) => mes + 1);
    }
  }

  function handleIrParaHoje() {
    const agora = new Date();
    setAnoVisivel(agora.getFullYear());
    setMesVisivel(agora.getMonth());
    setDataSelecionada(hojeIso);
  }

  function handleAlterarCurso(event) {
    setCursoSelecionadoId(event.target.value);
  }

  function handleAlterarFiltroStatus(event) {
    setFiltroStatus(event.target.value);
  }

  function handleSelecionarDia(dataIso) {
    setDataSelecionada(dataIso);
  }

  function handleAdicionarCompromissoPessoal(event) {
    event.preventDefault();
    const tituloLimpo = tituloPessoal.trim();
    if (!tituloLimpo) {
      return;
    }
    const novoItem = {
      id: Date.now(),
      data: dataSelecionada,
      titulo: tituloLimpo,
      horaInicio: horaInicioPessoal,
      horaFim: horaFimPessoal,
    };
    setCompromissosPessoais((anterior) => [...anterior, novoItem]);
    setTituloPessoal("");
    setExibirFormPessoal(false);
    setCamadasAtivas((anterior) => ({ ...anterior, CAMADA_4: true }));
  }

  function handleCliqueItem(item) {
    if (onSelecionarEvento && item.ehEventoAcademico) {
      onSelecionarEvento(item.origem);
    }
  }

  function handleEditarItemDocente(item) {
    if (!onEditarProvaDocente) {
      return;
    }
    if (item.dadosProvaCompleta) {
      onEditarProvaDocente({ ...item.dadosProvaCompleta });
      return;
    }
    const o = item.origem || {};
    onEditarProvaDocente({
      id: item.idEventoNumerico || o.id,
      ofertaDisciplinaId: o.ofertaDisciplinaId ?? o.oferta_disciplina_id,
      tipoEvento: o.tipoEvento ?? o.tipo_evento ?? "PROVA_PRESENCIAL",
      titulo: o.titulo || item.titulo,
      descricao: o.descricao || "",
      dataEvento: o.dataEvento || o.data_evento || item.data,
      faixaHorarioId: o.faixaHorarioId ?? o.faixa_horario_id,
      localEvento: o.localEvento || o.local_evento || "",
      impactaOutrosHorarios: Boolean(
        o.impactaOutrosHorarios ?? o.impacta_outros_horarios
      ),
      minutosExtensaoProva:
        o.minutosExtensaoProva ??
        o.minutos_extensao_prova ??
        item.minutosExtensao ??
        0,
    });
  }

  function handleSolicitarExclusaoItemDocente(item) {
    const id = item.idEventoNumerico || item.origem?.id;
    if (!id) {
      return;
    }
    setErroExclusaoProva("");
    setProvaParaExcluir({
      id,
      titulo: item.titulo,
      disciplinaRotulo: item.disciplinaRotulo,
    });
  }

  async function handleConfirmarExclusaoProva() {
    if (!provaParaExcluir?.id) {
      return;
    }
    setExcluindoProva(true);
    setErroExclusaoProva("");
    try {
      await excluirProvaDocente(provaParaExcluir.id);
      setProvaParaExcluir(null);
      await carregarDadosCalendario();
      if (onExcluirProvaConcluida) {
        onExcluirProvaConcluida();
      }
    } catch (err) {
      setErroExclusaoProva(
        sanitizarMensagemErro(err?.message, err?.status) ||
          "Não foi possível excluir esta avaliação agora."
      );
      setProvaParaExcluir(null);
    } finally {
      setExcluindoProva(false);
    }
  }

  function handleAcionarMediacaoItem(item) {
    if (!onSolicitarMediacaoDocente) {
      return;
    }
    const origem = item.origem || {};
    const dataBr = formatarDataBr(item.data);
    const discNome =
      item.disciplinaRotulo || origem.disciplinaCodigo || "sua disciplina";
    onSolicitarMediacaoDocente({
      docenteNome: origem.docenteNome || origem.docente_nome || "",
      ofertaConflitanteId:
        origem.ofertaDisciplinaId ?? origem.oferta_disciplina_id ?? "",
      eventoConflitanteId: item.idEventoNumerico || origem.id || "",
      disciplinaConflitoCodigo:
        origem.disciplinaCodigo || origem.disciplina_codigo || "",
      dataProposta: item.data,
      faixaHorarioCodigo:
        origem.faixaHorarioCodigo || origem.faixa_horario_codigo || "",
      tipoSolicitacao: "CONFLITO_MESMO_DIA",
      mensagemInicial: `Olá! Gostaria de alinhar o agendamento referente a "${item.titulo}" (${discNome}) em ${dataBr}${item.horario ? ` (${item.horario})` : ""}. Podemos conversar sobre uma alternativa para evitar sobrecarga aos estudantes?`,
    });
  }

  function renderizarBadgeStatus(status) {
    const config = BADGES_STATUS[status] || {
      texto: "Programado",
      classe:
        "bg-[var(--bg-surface-muted)] text-[var(--text-secondary)] border-[var(--border-subtle)]",
    };
    return (
      <span
        className={`inline-flex items-center gap-1.5 px-2 py-0.5 rounded-md border text-[11px] font-semibold whitespace-nowrap ${config.classe}`}
      >
        {config.indicadorVermelho && (
          <span
            className="h-2 w-2 shrink-0 rounded-full bg-[var(--agenda-cat-aula-cancelada)]"
            aria-hidden="true"
          />
        )}
        {config.iconeRelogio && (
          <Clock className="w-3 h-3 shrink-0" aria-hidden="true" />
        )}
        <span>{config.texto}</span>
      </span>
    );
  }

  return (
    <section
      aria-label="Calendário acadêmico integrado"
      className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 space-y-6 shadow-[var(--shadow-surface)]"
    >
      {/* Cabeçalho e controles principais */}
      <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4 pb-5 border-b border-[var(--border-subtle)]">
        <div>
          <h2 className="text-lg sm:text-xl font-semibold text-[var(--text-primary)] tracking-tight">
            {modoDocente ? "Provas & Calendário do Curso" : "Calendário Acadêmico"}
          </h2>
          <p className="mt-1 text-sm text-[var(--text-secondary)]">
            {modoDocente
              ? "Acompanhe conflitos de provas e eventos do curso com outros docentes, confira estudantes impactados e abra mediações."
              : "Ative ou oculte eventos institucionais, aulas, eventos do curso, avaliações e agenda pessoal."}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <select
            aria-label="Filtrar por curso"
            value={cursoSelecionadoId}
            onChange={handleAlterarCurso}
            className="min-h-[40px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] focus:outline-none focus:border-[var(--color-primary)]"
          >
            {(!modoDocente || cursos.length > 1) && (
              <option value="">
                {modoDocente ? "Todos os meus cursos" : "Todos os cursos"}
              </option>
            )}
            {cursos.map((curso) => (
              <option key={curso.id} value={curso.id}>
                {curso.sigla} — {curso.nome}
              </option>
            ))}
          </select>

          <select
            aria-label="Filtrar por status"
            value={filtroStatus}
            onChange={handleAlterarFiltroStatus}
            className="min-h-[40px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] focus:outline-none focus:border-[var(--color-primary)]"
          >
            <option value="TODOS">Todos os status</option>
            <option value="PREVISTO">Previsto</option>
            <option value="EM_ALINHAMENTO">Em alinhamento</option>
            <option value="CONFIRMADO">Confirmado</option>
            <option value="REMARCADO">Remarcado</option>
            <option value="CANCELADO">Cancelado</option>
            <option value="CONFIRMADA">Aula confirmada</option>
            <option value="REPOSICAO">Reposição</option>
          </select>

          <div
            role="tablist"
            aria-label="Modo de visualização"
            className="inline-flex items-center p-1 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)]"
          >
            <button
              type="button"
              role="tab"
              aria-selected={modoVisualizacao === "GRADE"}
              onClick={() => setModoVisualizacao("GRADE")}
              className={`min-h-[36px] px-3 py-1 rounded-md text-xs font-medium whitespace-nowrap cursor-pointer transition-colors ${
                modoVisualizacao === "GRADE"
                  ? "bg-[var(--bg-surface)] text-[var(--text-primary)] shadow-[var(--shadow-surface)]"
                  : "text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              }`}
            >
              Grade mensal
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={modoVisualizacao === "LISTA"}
              onClick={() => setModoVisualizacao("LISTA")}
              className={`min-h-[36px] px-3 py-1 rounded-md text-xs font-medium whitespace-nowrap cursor-pointer transition-colors ${
                modoVisualizacao === "LISTA"
                  ? "bg-[var(--bg-surface)] text-[var(--text-primary)] shadow-[var(--shadow-surface)]"
                  : "text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              }`}
            >
              Lista do mês
            </button>
          </div>

          <button
            type="button"
            onClick={carregarDadosCalendario}
            disabled={carregando}
            className="min-h-[40px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-60 text-sm font-medium text-[var(--text-primary)] inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer transition-colors"
          >
            <RefreshCw
              className={`w-4 h-4 shrink-0 ${carregando ? "animate-spin" : ""}`}
              aria-hidden="true"
            />
            <span>Atualizar</span>
          </button>

          {onNovoEvento && (
            <button
              type="button"
              onClick={() => onNovoEvento(dataSelecionada)}
              className="min-h-[40px] px-4 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer transition-colors"
            >
              <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
              <span>Novo evento</span>
            </button>
          )}
        </div>
      </div>

      {/* Toggles das Camadas 1, 2A, 2B, 3 e 4 */}
      <div className="space-y-2">
        <div className="flex items-center justify-between gap-2">
          <span className="text-xs font-medium text-[var(--text-secondary)]">
            Categorias visíveis
          </span>
          <span className="text-xs text-[var(--text-muted)] font-mono tabular-nums">
            {itensDoMes.length} registro(s) em {MESES_PT_BR[mesVisivel]}/{anoVisivel}
          </span>
        </div>

        <div
          role="group"
          aria-label="Alternar visibilidade das categorias do calendário"
          className="flex flex-wrap items-center gap-2"
        >
          {camadasVisiveisConfig.map((camada) => {
            const ativa = camadasAtivas[camada.id];
            return (
              <button
                key={camada.id}
                type="button"
                aria-pressed={ativa}
                title={camada.descricao}
                onClick={() => handleAlternarCamada(camada.id)}
                className={`min-h-[40px] px-3.5 py-2 rounded-lg border text-xs sm:text-sm font-medium inline-flex items-center gap-2 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer ${
                  ativa
                    ? camada.classeAtiva
                    : "border-[var(--border-subtle)] bg-[var(--bg-surface)] text-[var(--text-muted)] hover:bg-[var(--bg-surface-hover)] hover:text-[var(--text-primary)]"
                }`}
              >
                {ativa ? (
                  <Eye className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                ) : (
                  <EyeOff className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                )}
                <span>{camada.nome}</span>
              </button>
            );
          })}
        </div>
      </div>

      {erroCarga && (
        <div
          role="alert"
          className="rounded-xl border border-[var(--color-warning)] bg-[var(--color-warning-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center justify-between gap-3"
        >
          <div className="flex items-center gap-2.5">
            <AlertTriangle className="w-4 h-4 shrink-0 text-[var(--color-warning)]" aria-hidden="true" />
            <span>{erroCarga}</span>
          </div>
          <button
            type="button"
            onClick={carregarDadosCalendario}
            className="text-xs font-semibold underline whitespace-nowrap shrink-0 cursor-pointer"
          >
            Tentar novamente
          </button>
        </div>
      )}

      {erroExclusaoProva && (
        <div
          role="alert"
          className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center justify-between gap-3"
        >
          <div className="flex items-center gap-2.5">
            <AlertTriangle className="w-4 h-4 shrink-0 text-[var(--color-danger)]" aria-hidden="true" />
            <span>{erroExclusaoProva}</span>
          </div>
          <button
            type="button"
            onClick={() => setErroExclusaoProva("")}
            className="text-xs font-semibold underline whitespace-nowrap shrink-0 cursor-pointer"
          >
            Fechar
          </button>
        </div>
      )}

      {/* Navegação mensal */}
      <div className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={handleMesAnterior}
            aria-label="Mês anterior"
            className="min-h-[40px] min-w-[40px] rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] inline-flex items-center justify-center text-[var(--text-primary)] cursor-pointer transition-colors"
          >
            <ChevronLeft className="w-4 h-4" aria-hidden="true" />
          </button>
          <button
            type="button"
            onClick={handleIrParaHoje}
            className="min-h-[40px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-semibold text-[var(--text-primary)] whitespace-nowrap cursor-pointer transition-colors"
          >
            Hoje
          </button>
          <button
            type="button"
            onClick={handleProximoMes}
            aria-label="Próximo mês"
            className="min-h-[40px] min-w-[40px] rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] inline-flex items-center justify-center text-[var(--text-primary)] cursor-pointer transition-colors"
          >
            <ChevronRight className="w-4 h-4" aria-hidden="true" />
          </button>
        </div>

        <h3 className="text-base sm:text-lg font-semibold text-[var(--text-primary)] tabular-nums">
          {MESES_PT_BR[mesVisivel]} de {anoVisivel}
        </h3>
      </div>

      {/* Conteúdo principal: Grade Mensal + Painel Lateral do Dia OU Lista Cronológica */}
      {modoVisualizacao === "GRADE" ? (
        <div className="grid grid-cols-1 xl:grid-cols-12 gap-6 items-start">
          {/* Grade 7 colunas */}
          <div className="xl:col-span-8 border border-[var(--border-subtle)] rounded-xl overflow-hidden">
            <div className="grid grid-cols-7 bg-[var(--bg-surface-muted)] border-b border-[var(--border-subtle)]">
              {DIAS_SEMANA_CABECALHO.map((diaSemana) => (
                <div
                  key={diaSemana}
                  className="py-2.5 text-center text-xs font-semibold text-[var(--text-secondary)]"
                >
                  {diaSemana}
                </div>
              ))}
            </div>

            {carregando ? (
              <div className="grid grid-cols-7 divide-x divide-y divide-[var(--border-subtle)] animate-pulse">
                {Array.from({ length: 35 }).map((_, idx) => (
                  <div key={idx} className="min-h-[92px] p-2 bg-[var(--bg-surface)] space-y-2">
                    <div className="h-3.5 w-6 bg-[var(--bg-surface-hover)] rounded" />
                    <div className="h-3 w-full bg-[var(--bg-surface-muted)] rounded" />
                  </div>
                ))}
              </div>
            ) : (
              <div className="grid grid-cols-7 bg-[var(--border-subtle)] gap-px">
                {celulasMes.map((celula, idx) => {
                  if (!celula) {
                    return <div key={`vazio-${idx}`} className="min-h-[96px] bg-[var(--bg-surface-muted)]" />;
                  }
                  const itensDoDia = itensPorData.get(celula.dataIso) || [];
                  const selecionado = celula.dataIso === dataSelecionada;
                  const ehHoje = celula.dataIso === hojeIso;

                  return (
                    <button
                      key={celula.dataIso}
                      type="button"
                      onClick={() => handleSelecionarDia(celula.dataIso)}
                      className={`min-h-[96px] p-2 text-left flex flex-col justify-between transition-colors duration-150 cursor-pointer ${
                        selecionado
                          ? "bg-[var(--color-sage-soft)]"
                          : "bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)]"
                      }`}
                    >
                      <div className="flex items-center justify-between gap-1 w-full">
                        <span
                          className={`text-xs font-mono tabular-nums font-semibold ${
                            ehHoje
                              ? "text-[var(--color-primary)] underline underline-offset-4"
                              : "text-[var(--text-primary)]"
                          }`}
                        >
                          {celula.dia}
                        </span>
                        {itensDoDia.length > 0 && (
                          <span className="text-[11px] font-mono tabular-nums text-[var(--text-muted)]">
                            {itensDoDia.length}
                          </span>
                        )}
                      </div>

                      <div className="mt-1.5 space-y-1 w-full">
                        {itensDoDia.slice(0, 2).map((item) => {
                          const cfgCamada = CONFIG_CAMADAS.find(
                            (c) => c.id === item.camadaId
                          );
                          const cancelada = ehAulaCanceladaItem(item);
                          if (cancelada) {
                            return (
                              <div
                                key={item.chave}
                                className="flex items-center gap-1 px-1.5 py-0.5 rounded border text-[11px] bg-[var(--agenda-cat-aula-cancelada-soft)] border-[var(--agenda-cat-aula-cancelada-border)] text-[var(--agenda-cat-aula-cancelada-text)]"
                                title={`Aula cancelada: ${item.titulo}${
                                  item.comentarioDocente
                                    ? ` — ${item.comentarioDocente}`
                                    : ""
                                }`}
                              >
                                <span
                                  className="h-1.5 w-1.5 shrink-0 rounded-full bg-[var(--agenda-cat-aula-cancelada)]"
                                  aria-hidden="true"
                                />
                                <span className="font-semibold shrink-0">
                                  Cancelada
                                </span>
                                <span className="truncate line-through decoration-[var(--agenda-cat-aula-cancelada)]/70">
                                  {item.titulo}
                                </span>
                              </div>
                            );
                          }
                          return (
                            <div
                              key={item.chave}
                              className={`px-1.5 py-0.5 rounded border text-[11px] truncate ${
                                cfgCamada?.classeEtiqueta ||
                                "bg-[var(--bg-surface-muted)] text-[var(--text-primary)] border-[var(--border-subtle)]"
                              }`}
                            >
                              <span className="font-semibold mr-1">
                                {item.camadaCodigo}
                              </span>
                              {item.titulo}
                            </div>
                          );
                        })}
                        {itensDoDia.length > 2 && (
                          <p className="text-[11px] text-[var(--text-muted)] font-medium">
                            +{itensDoDia.length - 2} mais
                          </p>
                        )}
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </div>

          {/* Painel do dia selecionado */}
          <aside className="xl:col-span-4 border border-[var(--border-subtle)] rounded-xl p-4 bg-[var(--bg-surface-muted)] space-y-4">
            <div className="flex items-start justify-between gap-2 pb-3 border-b border-[var(--border-subtle)]">
              <div>
                <p className="text-xs font-medium text-[var(--text-muted)]">Agenda do dia</p>
                <h4 className="text-base font-semibold text-[var(--text-primary)] font-mono tabular-nums">
                  {formatarDataBr(dataSelecionada)}
                </h4>
              </div>
              {!modoDocente && (
                <button
                  type="button"
                  onClick={() => setExibirFormPessoal((v) => !v)}
                  className="min-h-[36px] px-2.5 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer transition-colors"
                >
                  <Lock className="w-3.5 h-3.5 text-[var(--color-primary)]" aria-hidden="true" />
                  <span>+ Agenda Pessoal</span>
                </button>
              )}
            </div>

            {!modoDocente && exibirFormPessoal && (
              <form
                onSubmit={handleAdicionarCompromissoPessoal}
                className="p-3 rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] space-y-3"
              >
                <p className="text-xs font-semibold text-[var(--color-primary)]">
                  Novo compromisso pessoal
                </p>
                <div>
                  <label
                    htmlFor="c4-titulo"
                    className="block text-xs font-medium text-[var(--text-secondary)] mb-1"
                  >
                    Título
                  </label>
                  <input
                    id="c4-titulo"
                    type="text"
                    required
                    value={tituloPessoal}
                    onChange={(e) => setTituloPessoal(e.target.value)}
                    placeholder="Ex.: Reunião externa / Estudo pessoal"
                    className="w-full min-h-[38px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--color-primary)]"
                  />
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <div>
                    <label
                      htmlFor="c4-inicio"
                      className="block text-xs font-medium text-[var(--text-secondary)] mb-1"
                    >
                      Início
                    </label>
                    <input
                      id="c4-inicio"
                      type="time"
                      value={horaInicioPessoal}
                      onChange={(e) => setHoraInicioPessoal(e.target.value)}
                      className="w-full min-h-[38px] px-2.5 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-xs text-[var(--text-primary)] font-mono tabular-nums focus:outline-none focus:border-[var(--color-primary)]"
                    />
                  </div>
                  <div>
                    <label
                      htmlFor="c4-fim"
                      className="block text-xs font-medium text-[var(--text-secondary)] mb-1"
                    >
                      Fim
                    </label>
                    <input
                      id="c4-fim"
                      type="time"
                      value={horaFimPessoal}
                      onChange={(e) => setHoraFimPessoal(e.target.value)}
                      className="w-full min-h-[38px] px-2.5 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-xs text-[var(--text-primary)] font-mono tabular-nums focus:outline-none focus:border-[var(--color-primary)]"
                    />
                  </div>
                </div>
                <div className="flex items-center justify-end gap-2">
                  <button
                    type="button"
                    onClick={() => setExibirFormPessoal(false)}
                    className="min-h-[36px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] cursor-pointer transition-colors"
                  >
                    Cancelar
                  </button>
                  <button
                    type="submit"
                    className="min-h-[36px] px-3 py-1.5 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] text-[var(--text-on-primary)] text-xs font-semibold cursor-pointer transition-colors"
                  >
                    Salvar privado
                  </button>
                </div>
              </form>
            )}

            {itensDiaSelecionado.length === 0 ? (
              <div className="py-8 text-center space-y-2">
                <Calendar className="w-5 h-5 mx-auto text-[var(--text-muted)]" aria-hidden="true" />
                <p className="text-sm font-medium text-[var(--text-primary)]">
                  Nenhum evento para as categorias selecionadas nesta data.
                </p>
                <p className="text-xs text-[var(--text-muted)]">
                  Ative outras categorias acima ou selecione outro dia no calendário.
                </p>
              </div>
            ) : (
              <ul className="divide-y divide-[var(--border-subtle)] bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-xl overflow-hidden">
                {itensDiaSelecionado.map((item) => {
                  const cancelada = ehAulaCanceladaItem(item);
                  return (
                  <li
                    key={item.chave}
                    className={`p-3.5 space-y-2 ${
                      cancelada
                        ? "border-l-4 border-l-[var(--agenda-cat-aula-cancelada)] bg-[var(--agenda-cat-aula-cancelada-soft)]/45"
                        : ""
                    }`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-center gap-1.5 text-[11px] text-[var(--text-muted)]">
                          <span className="font-semibold text-[var(--text-primary)]">
                            {item.camadaNome}
                          </span>
                          {item.horario && (
                            <>
                              <span aria-hidden="true">·</span>
                              <span className="font-mono tabular-nums inline-flex items-center gap-1">
                                <Clock className="w-3 h-3" aria-hidden="true" />
                                {item.horario}
                              </span>
                            </>
                          )}
                          {item.propagado2b && (
                            <>
                              <span aria-hidden="true">·</span>
                              <span className="text-[var(--color-primary)] font-medium">
                                Visível no curso
                              </span>
                            </>
                          )}
                          {item.etiquetaDocente && (
                            <span
                              className={`inline-flex items-center px-2 py-0.5 rounded-md border text-[10.5px] font-semibold whitespace-nowrap ${
                                item.etiquetaDocente.ehMinha
                                  ? "border-[var(--color-success)] bg-[var(--color-success-soft)] text-[var(--color-primary)]"
                                  : "border-[var(--border-strong)] bg-[var(--bg-surface-muted)] text-[var(--text-secondary)]"
                              }`}
                            >
                              {item.etiquetaDocente.texto}
                            </span>
                          )}
                        </div>

                        <button
                          type="button"
                          onClick={() => handleCliqueItem(item)}
                          className={`mt-1 text-left text-sm font-semibold cursor-pointer transition-colors ${
                            cancelada
                              ? "text-[var(--agenda-cat-aula-cancelada-text)] line-through decoration-[var(--agenda-cat-aula-cancelada)]/65"
                              : "text-[var(--text-primary)] hover:text-[var(--color-primary)]"
                          }`}
                        >
                          {item.titulo}
                        </button>
                        {item.disciplinaRotulo &&
                          !String(item.titulo || "")
                            .toUpperCase()
                            .includes(item.disciplinaRotulo.toUpperCase()) && (
                            <p className="mt-0.5 text-xs font-semibold text-[var(--text-secondary)]">
                              {item.disciplinaRotulo}
                            </p>
                          )}
                        {item.subtitulo &&
                          item.subtitulo !== item.disciplinaRotulo && (
                            <p className="text-xs text-[var(--text-secondary)]">
                              {item.subtitulo}
                            </p>
                          )}
                      </div>

                      {renderizarBadgeStatus(item.status)}
                    </div>

                    {cancelada && item.comentarioDocente && (
                      <p className="rounded-lg border border-[var(--agenda-cat-aula-cancelada-border)] bg-[var(--agenda-cat-aula-cancelada-soft)]/70 px-2.5 py-1.5 text-xs text-[var(--agenda-cat-aula-cancelada-text)]">
                        <span className="font-semibold">Motivo do docente:</span>{" "}
                        {item.comentarioDocente}
                      </p>
                    )}

                    {!cancelada &&
                      modoDocente &&
                      item.ehMinhaDisciplina &&
                      item.ehSessaoAula &&
                      item.aulaImpactada !== null && (
                        <div className="space-y-1">
                          {item.aulaImpactada ? (
                            <>
                              <span className="inline-flex items-center gap-1.5 px-2 py-0.5 rounded-md border border-[var(--color-danger)] bg-[var(--color-danger-soft)] text-[11px] font-semibold text-[var(--text-primary)] whitespace-nowrap">
                                <AlertTriangle
                                  className="w-3 h-3 shrink-0 text-[var(--color-danger)]"
                                  aria-hidden="true"
                                />
                                <span>Aula impactada</span>
                              </span>
                              {item.motivoImpacto && (
                                <p className="text-xs text-[var(--text-secondary)]">
                                  {item.motivoImpacto}
                                </p>
                              )}
                            </>
                          ) : (
                            <span className="inline-flex items-center gap-1.5 px-2 py-0.5 rounded-md border border-[var(--color-success)] bg-[var(--color-success-soft)] text-[11px] font-medium text-[var(--text-primary)] whitespace-nowrap">
                              <CheckCircle2
                                className="w-3 h-3 shrink-0 text-[var(--color-success)]"
                                aria-hidden="true"
                              />
                              <span>Sem impacto previsto</span>
                            </span>
                          )}
                        </div>
                      )}

                    {(item.possuiConflito ||
                      item.minutosExtensao > 0 ||
                      (modoDocente && item.todosAlunosImpactados)) && (
                      <div className="flex flex-wrap items-center gap-2 text-xs">
                        {modoDocente &&
                          item.todosAlunosImpactados &&
                          (item.eventoImpactaMinhaAula ? (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border border-[var(--color-warning)] bg-[var(--color-warning-soft)] text-[var(--text-primary)] font-semibold">
                              <AlertTriangle
                                className="w-3.5 h-3.5 shrink-0 text-[var(--color-warning)]"
                                aria-hidden="true"
                              />
                              Impacta sua aula · Todos os alunos
                              {item.horario ? ` (${item.horario})` : ""}
                            </span>
                          ) : (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border border-[var(--agenda-cat-evento)] bg-[var(--agenda-cat-evento-soft)] text-[var(--agenda-cat-evento-text)] font-medium">
                              <Users
                                className="w-3.5 h-3.5 shrink-0 text-[var(--agenda-cat-evento)]"
                                aria-hidden="true"
                              />
                              Evento aberto ao campus
                              {item.horario ? ` · ${item.horario}` : ""} (sem
                              choque com suas aulas)
                            </span>
                          ))}
                        {item.possuiConflito && (
                          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border border-[var(--color-warning)] bg-[var(--color-warning-soft)] text-[var(--text-primary)] font-medium">
                            <AlertTriangle className="w-3.5 h-3.5 text-[var(--color-warning)]" aria-hidden="true" />
                            Conflito detectado
                          </span>
                        )}
                        {item.minutosExtensao > 0 && (
                          <span className="font-mono tabular-nums text-[var(--color-primary)] font-semibold">
                            Prova estendida (+{item.minutosExtensao} min)
                          </span>
                        )}
                      </div>
                    )}

                    {(item.ehEventoAcademico &&
                      (onAbrirVisibilidadeCruzada ||
                        (modoDocente &&
                          ((item.ehAvaliacaoEditavel && onEditarProvaDocente) ||
                            (!item.ehMinhaDisciplina &&
                              !item.todosAlunosImpactados &&
                              onSolicitarMediacaoDocente))))) && (
                      <div className="pt-1 flex flex-wrap items-center gap-2">
                        {onAbrirVisibilidadeCruzada &&
                          (item.camadaId === "CAMADA_2B" ||
                            item.camadaId === "CAMADA_3" ||
                            (modoDocente && item.todosAlunosImpactados)) && (
                            <>
                              {modoDocente ? (
                                item.ehMinhaDisciplina ? (
                                  <button
                                    type="button"
                                    onClick={() => onAbrirVisibilidadeCruzada(item.origem)}
                                    className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-primary)] bg-[var(--bg-surface-muted)] px-2.5 py-1 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-primary)] hover:text-[var(--text-on-primary)] transition-colors cursor-pointer"
                                  >
                                    <Users className="w-3.5 h-3.5" aria-hidden="true" />
                                    <span>
                                      Ver alunos da turma
                                      {typeof item.qtdAlunosImpactados === "number"
                                        ? ` (${item.qtdAlunosImpactados})`
                                        : ""}
                                    </span>
                                  </button>
                                ) : typeof item.qtdAlunosImpactados === "number" &&
                                  item.qtdAlunosImpactados === 0 ? (
                                  <span className="inline-flex items-center gap-1.5 rounded-md border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] px-2 py-0.5 text-[11px] font-medium text-[var(--text-secondary)]">
                                    <CheckCircle2
                                      className="w-3 h-3 shrink-0 text-[var(--text-muted)]"
                                      aria-hidden="true"
                                    />
                                    <span>Sem choque com suas turmas neste horário</span>
                                  </span>
                                ) : (
                                  <button
                                    type="button"
                                    onClick={() => onAbrirVisibilidadeCruzada(item.origem)}
                                    className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-warning)] bg-[var(--color-warning-soft)] px-2.5 py-1 text-xs font-semibold text-[var(--text-primary)] hover:opacity-90 transition-opacity cursor-pointer"
                                  >
                                    <Users
                                      className="w-3.5 h-3.5 text-[var(--color-warning)]"
                                      aria-hidden="true"
                                    />
                                    <span>
                                      Ver alunos impactados
                                      {typeof item.qtdAlunosImpactados === "number"
                                        ? ` (${item.qtdAlunosImpactados})`
                                        : ""}
                                    </span>
                                  </button>
                                )
                              ) : (
                                <button
                                  type="button"
                                  onClick={() => onAbrirVisibilidadeCruzada(item.origem)}
                                  className="text-xs font-semibold text-[var(--color-primary)] hover:underline inline-flex items-center gap-1.5 cursor-pointer"
                                >
                                  <Users className="w-3.5 h-3.5" aria-hidden="true" />
                                  <span>
                                    Ver alunos impactados
                                    {typeof item.qtdAlunosImpactados === "number" &&
                                    !item.todosAlunosImpactados
                                      ? ` (${item.qtdAlunosImpactados})`
                                      : ""}
                                  </span>
                                </button>
                              )}
                            </>
                          )}

                        {modoDocente &&
                          item.ehAvaliacaoEditavel &&
                          onEditarProvaDocente && (
                            <>
                              <button
                                type="button"
                                onClick={() => handleEditarItemDocente(item)}
                                className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] px-2.5 py-1 text-xs font-semibold text-[var(--text-primary)] transition-colors cursor-pointer"
                              >
                                <Edit3 className="w-3.5 h-3.5 text-[var(--color-primary)]" aria-hidden="true" />
                                <span>Editar</span>
                              </button>
                              <button
                                type="button"
                                onClick={() => handleSolicitarExclusaoItemDocente(item)}
                                className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--color-danger)] bg-[var(--bg-surface)] hover:bg-[var(--color-danger-soft)] px-2.5 py-1 text-xs font-semibold text-[var(--color-danger)] transition-colors cursor-pointer"
                              >
                                <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
                                <span>Excluir</span>
                              </button>
                            </>
                          )}

                        {modoDocente &&
                          !item.ehMinhaDisciplina &&
                          !item.todosAlunosImpactados &&
                          onSolicitarMediacaoDocente && (
                            <button
                              type="button"
                              onClick={() => handleAcionarMediacaoItem(item)}
                              className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface-muted)] hover:bg-[var(--bg-surface-hover)] px-2.5 py-1 text-xs font-semibold text-[var(--color-primary)] transition-colors cursor-pointer"
                            >
                              <MessageSquarePlus className="w-3.5 h-3.5" aria-hidden="true" />
                              <span>Solicitar mediação</span>
                            </button>
                          )}
                      </div>
                    )}
                  </li>
                  );
                })}
              </ul>
            )}
          </aside>
        </div>
      ) : (
        /* Modo Lista Cronológica do Mês */
        <div className="border border-[var(--border-subtle)] rounded-xl overflow-x-auto">
          {itensDoMes.length === 0 ? (
            <div className="p-8 text-center text-sm text-[var(--text-secondary)]">
              Nenhum evento ou aula encontrado neste mês para as categorias selecionadas.
            </div>
          ) : (
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-[var(--bg-surface-muted)] border-b border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-secondary)]">
                  <th className="py-3 px-4">Data</th>
                  <th className="py-3 px-4">Categoria</th>
                  <th className="py-3 px-4">Evento / Aula</th>
                  <th className="py-3 px-4">Horário</th>
                  <th className="py-3 px-4 text-right">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--border-subtle)] text-sm">
                {itensDoMes.map((item) => {
                  const cancelada = ehAulaCanceladaItem(item);
                  return (
                  <tr
                    key={item.chave}
                    className={`transition-colors ${
                      cancelada
                        ? "border-l-4 border-l-[var(--agenda-cat-aula-cancelada)] bg-[var(--agenda-cat-aula-cancelada-soft)]/35 hover:bg-[var(--agenda-cat-aula-cancelada-soft)]/55"
                        : "hover:bg-[var(--bg-surface-hover)]"
                    }`}
                  >
                    <td className="py-3 px-4 font-mono tabular-nums text-xs text-[var(--text-secondary)] whitespace-nowrap">
                      {formatarDataBr(item.data)}
                    </td>
                    <td className="py-3 px-4 text-xs font-semibold text-[var(--text-secondary)] whitespace-nowrap">
                      {item.camadaNome}
                    </td>
                    <td className="py-3 px-4">
                      <div className="flex flex-wrap items-center gap-2">
                        <button
                          type="button"
                          onClick={() => handleCliqueItem(item)}
                          className={`font-medium text-left cursor-pointer transition-colors ${
                            cancelada
                              ? "text-[var(--agenda-cat-aula-cancelada-text)] line-through decoration-[var(--agenda-cat-aula-cancelada)]/65"
                              : "text-[var(--text-primary)] hover:text-[var(--color-primary)]"
                          }`}
                        >
                          {item.titulo}
                        </button>
                        {item.etiquetaDocente && (
                          <span
                            className={`inline-flex items-center px-2 py-0.5 rounded-md border text-[10.5px] font-semibold whitespace-nowrap ${
                              item.etiquetaDocente.ehMinha
                                ? "border-[var(--color-success)] bg-[var(--color-success-soft)] text-[var(--color-primary)]"
                                : "border-[var(--border-strong)] bg-[var(--bg-surface-muted)] text-[var(--text-secondary)]"
                            }`}
                          >
                            {item.etiquetaDocente.texto}
                          </span>
                        )}
                        {modoDocente &&
                          item.todosAlunosImpactados &&
                          (item.eventoImpactaMinhaAula ? (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border border-[var(--color-warning)] bg-[var(--color-warning-soft)] text-[10.5px] font-semibold text-[var(--text-primary)] whitespace-nowrap">
                              <AlertTriangle
                                className="w-3 h-3 shrink-0 text-[var(--color-warning)]"
                                aria-hidden="true"
                              />
                              Impacta sua aula · Todos os alunos
                              {item.horario ? ` (${item.horario})` : ""}
                            </span>
                          ) : (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border border-[var(--agenda-cat-evento)] bg-[var(--agenda-cat-evento-soft)] text-[10.5px] font-medium text-[var(--agenda-cat-evento-text)] whitespace-nowrap">
                              <Users
                                className="w-3 h-3 shrink-0 text-[var(--agenda-cat-evento)]"
                                aria-hidden="true"
                              />
                              Evento aberto ao campus
                              {item.horario ? ` · ${item.horario}` : ""} (sem
                              choque com suas aulas)
                            </span>
                          ))}
                        {!cancelada &&
                          modoDocente &&
                          item.ehMinhaDisciplina &&
                          item.ehSessaoAula &&
                          item.aulaImpactada !== null &&
                          (item.aulaImpactada ? (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border border-[var(--color-danger)] bg-[var(--color-danger-soft)] text-[10.5px] font-semibold text-[var(--text-primary)] whitespace-nowrap">
                              <AlertTriangle className="w-3 h-3 text-[var(--color-danger)]" aria-hidden="true" />
                              Aula impactada
                            </span>
                          ) : (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border border-[var(--color-success)] bg-[var(--color-success-soft)] text-[10.5px] font-medium text-[var(--text-primary)] whitespace-nowrap">
                              <CheckCircle2 className="w-3 h-3 text-[var(--color-success)]" aria-hidden="true" />
                              Sem impacto previsto
                            </span>
                          ))}
                      </div>
                      {item.disciplinaRotulo &&
                        !String(item.titulo || "")
                          .toUpperCase()
                          .includes(item.disciplinaRotulo.toUpperCase()) && (
                          <p className="mt-0.5 text-xs font-semibold text-[var(--text-secondary)]">
                            {item.disciplinaRotulo}
                          </p>
                        )}
                      {item.subtitulo &&
                        item.subtitulo !== item.disciplinaRotulo && (
                          <p className="text-xs text-[var(--text-muted)]">
                            {item.subtitulo}
                          </p>
                        )}
                      {cancelada && item.comentarioDocente && (
                        <p className="mt-1 text-xs text-[var(--agenda-cat-aula-cancelada-text)]">
                          <span className="font-semibold">Motivo do docente:</span>{" "}
                          {item.comentarioDocente}
                        </p>
                      )}
                      {!cancelada &&
                        modoDocente &&
                        item.ehMinhaDisciplina &&
                        item.ehSessaoAula &&
                        item.aulaImpactada &&
                        item.motivoImpacto && (
                          <p className="mt-0.5 text-xs text-[var(--text-secondary)]">
                            {item.motivoImpacto}
                          </p>
                        )}
                    </td>
                    <td className="py-3 px-4 font-mono tabular-nums text-xs text-[var(--text-secondary)] whitespace-nowrap">
                      {item.horario || "—"}
                    </td>
                    <td className="py-3 px-4 text-right whitespace-nowrap">
                      <div className="inline-flex flex-wrap items-center justify-end gap-1.5">
                        {renderizarBadgeStatus(item.status)}
                        {modoDocente &&
                          item.ehEventoAcademico &&
                          item.ehAvaliacaoEditavel &&
                          onEditarProvaDocente && (
                            <>
                              <button
                                type="button"
                                onClick={() => handleEditarItemDocente(item)}
                                title="Editar avaliação"
                                aria-label={`Editar ${item.titulo}`}
                                className="inline-flex items-center gap-1 rounded-md border border-[var(--border-strong)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] px-2 py-1 text-[11px] font-semibold text-[var(--text-primary)] cursor-pointer"
                              >
                                <Edit3 className="w-3 h-3 text-[var(--color-primary)]" aria-hidden="true" />
                                <span>Editar</span>
                              </button>
                              <button
                                type="button"
                                onClick={() => handleSolicitarExclusaoItemDocente(item)}
                                title="Excluir avaliação"
                                aria-label={`Excluir ${item.titulo}`}
                                className="inline-flex items-center gap-1 rounded-md border border-[var(--color-danger)] bg-[var(--bg-surface)] hover:bg-[var(--color-danger-soft)] px-2 py-1 text-[11px] font-semibold text-[var(--color-danger)] cursor-pointer"
                              >
                                <Trash2 className="w-3 h-3" aria-hidden="true" />
                                <span>Excluir</span>
                              </button>
                            </>
                          )}
                        {modoDocente &&
                          item.ehEventoAcademico &&
                          !item.ehMinhaDisciplina &&
                          !item.todosAlunosImpactados &&
                          onSolicitarMediacaoDocente && (
                            <button
                              type="button"
                              onClick={() => handleAcionarMediacaoItem(item)}
                              className="inline-flex items-center gap-1 rounded-md border border-[var(--border-strong)] bg-[var(--bg-surface-muted)] hover:bg-[var(--bg-surface-hover)] px-2 py-1 text-[11px] font-semibold text-[var(--color-primary)] cursor-pointer"
                            >
                              <MessageSquarePlus className="w-3 h-3" aria-hidden="true" />
                              <span>Solicitar mediação</span>
                            </button>
                          )}
                      </div>
                    </td>
                  </tr>
                  );
                })}
              </tbody>
            </table>
          )}
        </div>
      )}

      <ConfirmDeleteModal
        isOpen={Boolean(provaParaExcluir)}
        title="Excluir avaliação do calendário"
        message="Tem certeza de que deseja excluir esta avaliação? Ela será removida do calendário das turmas e dos estudantes."
        itemName={
          provaParaExcluir
            ? [provaParaExcluir.titulo, provaParaExcluir.disciplinaRotulo]
                .filter(Boolean)
                .join(" · ")
            : ""
        }
        confirmLabel="Sim, excluir"
        cancelLabel="Cancelar"
        loading={excluindoProva}
        onConfirm={handleConfirmarExclusaoProva}
        onCancel={() => {
          if (!excluindoProva) {
            setProvaParaExcluir(null);
          }
        }}
      />
    </section>
  );
}
