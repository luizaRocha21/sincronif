import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  AlertTriangle,
  CalendarDays,
  Clock,
  RefreshCw,
} from "lucide-react";
import MonthYearPicker from "../components/MonthYearPicker.jsx";
import PublicNavbar from "../components/PublicNavbar.jsx";
import { listarAgendaPublicaMes } from "../services/api.js";

const DIAS_SEMANA = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];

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

const ROTULOS_ORIGEM = {
  CAMADA_1: "Institucional",
  CAMADA_2A: "Aulas",
  CAMADA_2B: "Curso e DA",
};

const ROTULOS_STATUS = {
  CONFIRMADO: "Confirmado",
  CONFIRMADA: "Confirmada",
  PREVISTO: "Previsto",
  PENDENTE: "Pendente",
  EM_ALINHAMENTO: "Em alinhamento",
  REMARCADO: "Remarcado",
  REPOSICAO: "Reposição",
  ANTECIPACAO: "Antecipação",
  LIBERADA_ACORDO: "Liberada em acordo",
  ASSINCRONA: "Assíncrona",
  CANCELADO: "Cancelado",
  CANCELADA: "Cancelada",
  CANCELADA_DOCENTE: "Cancelada pelo docente",
  CANCELADA_INSTITUCIONAL: "Cancelada institucionalmente",
  NEGADA: "Negada",
};

const TIPOS_ALERTA_PROVA = new Set([
  "PROVA_PRESENCIAL",
  "ENTREGA_TRABALHO",
  "SEMINARIO",
  "DEFESA_TCC",
  "AULA_CAMPO",
]);

const STATUS_ALERTA = new Set(["PENDENTE", "EM_ALINHAMENTO", "REMARCADO"]);

const STATUS_CANCELAMENTO = new Set([
  "CANCELADO",
  "CANCELADA",
  "CANCELADA_DOCENTE",
  "CANCELADA_INSTITUCIONAL",
  "NEGADA",
]);

const TIPOS_INSTITUCIONAIS = new Set([
  "SABADO_LETIVO",
  "FERIADO_NACIONAL",
  "FERIADO_ESTADUAL",
  "FERIADO_MUNICIPAL",
  "PONTO_FACULTATIVO",
  "RECESSO_ACADEMICO",
  "CONSELHO_CLASSE",
  "EVENTO_INSTITUCIONAL",
  "LETIVO",
]);

const TIPOS_EVENTOS_DA = new Set([
  "EVENTO_ESTUDANTIL",
  "EVENTO_CURSO",
  "EVENTO_DA",
  "PALESTRA",
  "RODA_CONVERSA",
  "CONFRATERNIZACAO",
]);

function normalizarTexto(valor) {
  return String(valor || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .trim()
    .toUpperCase();
}

function formatarIsoLocal(ano, mes, dia) {
  return `${String(ano).padStart(4, "0")}-${String(mes).padStart(2, "0")}-${String(dia).padStart(2, "0")}`;
}

function obterHojeIso() {
  const agora = new Date();
  return formatarIsoLocal(
    agora.getFullYear(),
    agora.getMonth() + 1,
    agora.getDate()
  );
}

function ehSessaoAulaIndividual(evento) {
  const camada = normalizarTexto(evento?.camada);
  const origem = normalizarTexto(evento?.origem);
  const tipo = normalizarTexto(evento?.tipoEvento);
  const idTexto = String(evento?.id || "").toLowerCase();
  const tituloNorm = normalizarTexto(evento?.titulo);

  return (
    origem === "AULA" ||
    origem === "AULAS" ||
    camada === "CAMADA_2A" ||
    tipo === "AULA" ||
    idTexto.startsWith("sessao-") ||
    tituloNorm.startsWith("AULA CONFIRMADA")
  );
}

function obterRotuloDisciplinaPublico(evento) {
  const codigo = String(
    evento?.disciplinaCodigo || evento?.disciplina_codigo || ""
  ).trim();
  const nome = String(
    evento?.disciplinaNome ||
      evento?.disciplina_nome ||
      evento?.materiaNome ||
      evento?.materia_nome ||
      ""
  ).trim();

  if (codigo && nome) {
    if (normalizarTexto(nome).startsWith(normalizarTexto(codigo))) {
      return nome;
    }
    return `${codigo} · ${nome}`;
  }
  return nome || codigo || "";
}

function ehEventoDaExplicito(evento, tipo, tituloNorm) {
  if (
    evento?.origemEstudantilDa === true ||
    evento?.eventoDaConjunto === true ||
    normalizarTexto(evento?.escopoDa) === "CONJUNTO" ||
    normalizarTexto(evento?.escopoDa) === "CURSO"
  ) {
    return true;
  }

  if (
    tipo === "EVENTO_ESTUDANTIL" ||
    tipo === "EVENTO_DA" ||
    tipo === "CONFRATERNIZACAO"
  ) {
    return true;
  }

  return (
    tituloNorm.includes("(DA)") ||
    tituloNorm.includes("DIRETORIO ACADEMICO") ||
    tituloNorm.includes("EVENTO DO DA") ||
    tituloNorm.includes("EVENTO ESTUDANTIL") ||
    tituloNorm.includes("CONFRATERNIZA") ||
    /\bDA\s+(DE\s+)?(ADS|MIND|CONJUNTO)\b/.test(tituloNorm)
  );
}

function ehEventoDaOuEstudantil(evento, tipo, tituloNorm) {
  if (ehEventoDaExplicito(evento, tipo, tituloNorm)) {
    return true;
  }

  if (TIPOS_EVENTOS_DA.has(tipo)) {
    return true;
  }

  return (
    tituloNorm.includes("PALESTRA") ||
    tituloNorm.includes("RODA DE CONVERSA") ||
    tituloNorm.includes("ENCONTRO ESTUDANTIL") ||
    tituloNorm.includes("ACOLHIMENTO") ||
    tituloNorm.includes("CALOURADA")
  );
}

function resolverEscopoDa(evento) {
  const escopoApi = normalizarTexto(evento?.escopoDa);
  const siglaRaw = normalizarTexto(evento?.cursoSigla || evento?.cursoCodigo);
  const nomeNorm = normalizarTexto(evento?.cursoNome);
  const tituloNorm = normalizarTexto(evento?.titulo);

  if (
    evento?.eventoDaConjunto === true ||
    escopoApi === "CONJUNTO" ||
    tituloNorm.includes("CURSOS SUPERIORES") ||
    tituloNorm.includes("CONJUNTO") ||
    (tituloNorm.includes("ADS") && tituloNorm.includes("MIND"))
  ) {
    return "CONJUNTO";
  }

  if (
    siglaRaw === "ADS" ||
    siglaRaw.includes("ADS") ||
    nomeNorm.includes("ANALISE E DESENVOLVIMENTO")
  ) {
    return "ADS";
  }

  if (
    siglaRaw === "MIND" ||
    siglaRaw.includes("MIND") ||
    nomeNorm.includes("MANUTENCAO INDUSTRIAL")
  ) {
    return "MIND";
  }

  if (
    !siglaRaw ||
    siglaRaw === "CAMPUS" ||
    siglaRaw === "TODOS" ||
    siglaRaw === "GERAL"
  ) {
    return "CONJUNTO";
  }

  return siglaRaw;
}

function obterMetadadosVisuaisDa(evento) {
  const escopoDa = resolverEscopoDa(evento);
  if (escopoDa === "ADS") {
    return {
      escopoDa: "ADS",
      rotulo: "Evento · DA de ADS",
      rotuloBloquinho: "DA ADS",
      subtituloPrefixo: "DA de ADS",
    };
  }
  if (escopoDa === "MIND") {
    return {
      escopoDa: "MIND",
      rotulo: "Evento · DA de MIND",
      rotuloBloquinho: "DA MIND",
      subtituloPrefixo: "DA de MIND",
    };
  }
  return {
    escopoDa: "CONJUNTO",
    rotulo: "Evento · DA Conjunto (ADS + MIND)",
    rotuloBloquinho: "DA ADS+MIND",
    subtituloPrefixo: "Chapas DA ADS & MIND · Evento Integrado",
  };
}

function filtrarEventosPorCursoPublico(lista, cursoSelecionado) {
  const filtroNorm = normalizarTexto(cursoSelecionado);
  if (!filtroNorm) {
    return lista;
  }

  return lista.filter((evento) => {
    if (!evento) {
      return false;
    }
    const categoria = classificarCategoriaVisual(evento);
    if (categoria.chave === "evento_da") {
      return (
        categoria.escopoDa === "CONJUNTO" || categoria.escopoDa === filtroNorm
      );
    }

    const siglaEvento = normalizarTexto(
      evento?.cursoSigla || evento?.cursoCodigo
    );
    if (
      !siglaEvento ||
      siglaEvento === "CAMPUS" ||
      siglaEvento === "TODOS"
    ) {
      return true;
    }
    return siglaEvento === filtroNorm;
  });
}

function resolverRotuloAlertaAcademico(tipo, tituloNorm) {
  if (
    tipo === "PROVA_PRESENCIAL" ||
    /\b(PROVA|PROVAS|EXAME|TESTE|AVALIACAO ESCRITA|AVALIACAO PRATICA)\b/.test(
      tituloNorm
    )
  ) {
    return "Alerta · Prova";
  }

  if (tipo === "SEMINARIO" || tituloNorm.includes("SEMINARIO")) {
    return "Alerta · Seminário";
  }

  if (
    tipo === "DEFESA_TCC" ||
    tituloNorm.includes("APRESENTACAO") ||
    tituloNorm.includes("DEFESA") ||
    tituloNorm.includes("BANCA")
  ) {
    return "Alerta · Apresentação";
  }

  if (
    tipo === "ENTREGA_TRABALHO" ||
    tituloNorm.includes("ENTREGA") ||
    tituloNorm.includes("TRABALHO") ||
    tituloNorm.includes("RELATORIO") ||
    tituloNorm.includes("ESTUDO DE CASO") ||
    tituloNorm.includes("SUBMISSAO") ||
    tituloNorm.includes("ATIVIDADE")
  ) {
    return "Alerta · Entrega";
  }

  return "Alerta · Avaliação";
}

function classificarBordaCurso(evento, categoria = null) {
  const cat = categoria || classificarCategoriaVisual(evento);
  if (cat?.chave === "aula_cancelada") {
    return {
      chave: "AULA_CANCELADA",
      classeCard:
        "border border-[var(--agenda-cat-aula-cancelada-border)] border-l-4 border-l-[var(--agenda-cat-aula-cancelada)] bg-[var(--agenda-cat-aula-cancelada-soft)]/45",
      classeBloquinho:
        "border border-[var(--agenda-cat-aula-cancelada-border)]",
    };
  }
  if (cat?.chave === "evento_da" && cat.escopoDa === "CONJUNTO") {
    return {
      chave: "DA_CONJUNTO",
      classeCard:
        "border-[1.5px] border-[var(--da-conjunto-borda-suave)] border-l-4 border-l-[var(--da-conjunto-borda-forte)] bg-[var(--bg-surface)]",
      classeBloquinho:
        "border-[1.5px] border-[var(--da-conjunto-borda-grade)]",
    };
  }

  const codigo = normalizarTexto(evento?.cursoSigla || evento?.cursoCodigo);
  const nome = normalizarTexto(evento?.cursoNome);

  if (
    codigo === "ADS" ||
    codigo.includes("ADS") ||
    nome.includes("ANALISE E DESENVOLVIMENTO")
  ) {
    return {
      chave: "ADS",
      classeCard:
        "border-[1.5px] border-[var(--curso-ads-borda-suave)] border-l-4 border-l-[var(--curso-ads-borda-forte)] bg-[var(--bg-surface)]",
      classeBloquinho: "border-[1.5px] border-[var(--curso-ads-borda-grade)]",
    };
  }

  if (
    codigo === "MIND" ||
    codigo.includes("MIND") ||
    nome.includes("MANUTENCAO INDUSTRIAL")
  ) {
    return {
      chave: "MIND",
      classeCard:
        "border-[1.5px] border-[var(--curso-mind-borda-suave)] border-l-4 border-l-[var(--curso-mind-borda-forte)] bg-[var(--bg-surface)]",
      classeBloquinho: "border-[1.5px] border-[var(--curso-mind-borda-grade)]",
    };
  }

  return {
    chave: "CAMPUS",
    classeCard: "border border-[var(--border-subtle)] bg-[var(--bg-surface)]",
    classeBloquinho: "border border-transparent",
  };
}

function classificarCategoriaVisual(evento) {
  const camada = normalizarTexto(evento?.camada);
  const tipo = normalizarTexto(evento?.tipoEvento);
  const status = normalizarTexto(evento?.status);
  const tituloNorm = normalizarTexto(evento?.titulo);

  // 1. Sessões de aula individuais (nunca recebem rótulo de "Alerta · Prova/Avaliação")
  if (ehSessaoAulaIndividual(evento)) {
    if (STATUS_CANCELAMENTO.has(status) || status.startsWith("CANCELAD")) {
      return {
        chave: "aula_cancelada",
        rotulo: "Aula · Cancelada",
        classeMarcador: "bg-[var(--agenda-cat-aula-cancelada)]",
        classeFundo: "bg-[var(--agenda-cat-aula-cancelada-soft)]",
        classeTexto: "text-[var(--agenda-cat-aula-cancelada-text)]",
      };
    }
    if (status === "ASSINCRONA") {
      return {
        chave: "aula_assincrona",
        rotulo: "Aula · Assíncrona",
        classeMarcador: "bg-[var(--agenda-cat-aula-assincrona)]",
        classeFundo: "bg-[var(--agenda-cat-aula-assincrona-soft)]",
        classeTexto: "text-[var(--agenda-cat-aula-assincrona-text)]",
      };
    }
    if (
      status === "PENDENTE" ||
      status === "PREVISTO" ||
      status === "LIBERADA_ACORDO" ||
      STATUS_ALERTA.has(status)
    ) {
      return {
        chave: "aula_pendente",
        rotulo: "Aula · Aguardando confirmação",
        iconeRelogio: true,
        classeMarcador: "bg-[var(--agenda-cat-aula-pendente)]",
        classeFundo: "bg-[var(--agenda-cat-aula-pendente-soft)]",
        classeTexto: "text-[var(--agenda-cat-aula-pendente-text)]",
      };
    }
    return {
      chave: "aula_confirmada",
      rotulo: "Aula · Confirmada",
      classeMarcador: "bg-[var(--agenda-cat-aula-confirmada)]",
      classeFundo: "bg-[var(--agenda-cat-aula-confirmada-soft)]",
      classeTexto: "text-[var(--agenda-cat-aula-confirmada-text)]",
    };
  }

  // 2. Cancelamentos de eventos gerais (vermelho)
  if (STATUS_CANCELAMENTO.has(status) || status.startsWith("CANCELAD")) {
    return {
      chave: "cancelamento",
      rotulo: "Cancelamento",
      classeMarcador: "bg-[var(--agenda-cat-cancelado)]",
      classeFundo: "bg-[var(--agenda-cat-cancelado-soft)]",
      classeTexto: "text-[var(--agenda-cat-cancelado-text)]",
    };
  }

  // 3. Eventos explícitos do DA / estudantis (fúcsia — inclusive quando conjuntos / sem curso)
  if (
    !TIPOS_INSTITUCIONAIS.has(tipo) &&
    ehEventoDaExplicito(evento, tipo, tituloNorm)
  ) {
    const metaDa = obterMetadadosVisuaisDa(evento);
    return {
      chave: "evento_da",
      rotulo: metaDa.rotulo,
      rotuloBloquinho: metaDa.rotuloBloquinho,
      escopoDa: metaDa.escopoDa,
      subtituloPrefixo: metaDa.subtituloPrefixo,
      classeMarcador: "bg-[var(--agenda-cat-evento)]",
      classeFundo: "bg-[var(--agenda-cat-evento-soft)]",
      classeTexto: "text-[var(--agenda-cat-evento-text)]",
    };
  }

  // 4. Sábado Letivo, Feriados, Recessos e Marcos Institucionais (cinza-azulado / grafite)
  if (tipo === "SABADO_LETIVO" || tituloNorm.includes("SABADO LETIVO")) {
    return {
      chave: "institucional",
      rotulo: "Institucional · Sábado Letivo",
      classeMarcador: "bg-[var(--agenda-cat-institucional)]",
      classeFundo: "bg-[var(--agenda-cat-institucional-soft)]",
      classeTexto: "text-[var(--agenda-cat-institucional-text)]",
    };
  }

  if (
    camada === "CAMADA_1" ||
    TIPOS_INSTITUCIONAIS.has(tipo) ||
    tituloNorm.includes("FERIADO") ||
    tituloNorm.includes("RECESSO") ||
    tituloNorm.includes("NATAL")
  ) {
    return {
      chave: "institucional",
      rotulo: "Institucional",
      classeMarcador: "bg-[var(--agenda-cat-institucional)]",
      classeFundo: "bg-[var(--agenda-cat-institucional-soft)]",
      classeTexto: "text-[var(--agenda-cat-institucional-text)]",
    };
  }

  // 5. Alertas Acadêmicos (âmbar / alaranjado)
  if (TIPOS_ALERTA_PROVA.has(tipo) || STATUS_ALERTA.has(status)) {
    return {
      chave: "alerta",
      rotulo: resolverRotuloAlertaAcademico(tipo, tituloNorm),
      classeMarcador: "bg-[var(--agenda-cat-alerta)]",
      classeFundo: "bg-[var(--agenda-cat-alerta-soft)]",
      classeTexto: "text-[var(--agenda-cat-alerta-text)]",
    };
  }

  // 6. Eventos do DA, estudantis, palestras, rodas de conversa e confraternizações (fúcsia)
  if (ehEventoDaOuEstudantil(evento, tipo, tituloNorm)) {
    const metaDa = obterMetadadosVisuaisDa(evento);
    return {
      chave: "evento_da",
      rotulo: metaDa.rotulo,
      rotuloBloquinho: metaDa.rotuloBloquinho,
      escopoDa: metaDa.escopoDa,
      subtituloPrefixo: metaDa.subtituloPrefixo,
      classeMarcador: "bg-[var(--agenda-cat-evento)]",
      classeFundo: "bg-[var(--agenda-cat-evento-soft)]",
      classeTexto: "text-[var(--agenda-cat-evento-text)]",
    };
  }

  // 7. Padrão institucional (cinza-azulado / grafite)
  return {
    chave: "institucional",
    rotulo: "Institucional",
    classeMarcador: "bg-[var(--agenda-cat-institucional)]",
    classeFundo: "bg-[var(--agenda-cat-institucional-soft)]",
    classeTexto: "text-[var(--agenda-cat-institucional-text)]",
  };
}

function formatarDataPorExtenso(dataIso) {
  if (!dataIso) {
    return "";
  }
  const [anoStr, mesStr, diaStr] = dataIso.split("-");
  const data = new Date(Number(anoStr), Number(mesStr) - 1, Number(diaStr));
  if (Number.isNaN(data.getTime())) {
    return dataIso;
  }
  return new Intl.DateTimeFormat("pt-BR", {
    weekday: "long",
    day: "numeric",
    month: "long",
    year: "numeric",
  }).format(data);
}

function gerarCelulasMes(ano, mes) {
  const primeiroDiaSemana = new Date(ano, mes - 1, 1).getDay();
  const totalDiasMes = new Date(ano, mes, 0).getDate();
  const celulas = [];

  for (let i = 0; i < primeiroDiaSemana; i += 1) {
    celulas.push(null);
  }

  for (let dia = 1; dia <= totalDiasMes; dia += 1) {
    celulas.push({
      dia,
      iso: formatarIsoLocal(ano, mes, dia),
    });
  }

  while (celulas.length % 7 !== 0) {
    celulas.push(null);
  }

  return celulas;
}

/**
 * Agenda Mensal Pública do IFBA Campus Irecê (somente leitura, sem autenticação).
 * Consome exclusivamente GET /public/agenda-mes com filtros de mês/ano e curso (Todos / ADS / MIND).
 */
export default function AgendaPublicaPage({ onIrInicio, onIrEntrar }) {
  const hoje = useMemo(() => new Date(), []);
  const hojeIso = useMemo(() => obterHojeIso(), []);

  const [ano, setAno] = useState(() => hoje.getFullYear());
  const [mes, setMes] = useState(() => hoje.getMonth() + 1);
  const [cursoCodigo, setCursoCodigo] = useState("");
  const [diaSelecionado, setDiaSelecionado] = useState(() => obterHojeIso());

  const [eventos, setEventos] = useState([]);
  const eventosDaConjuntoCacheRef = useRef({});
  const [cursosApi, setCursosApi] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState("");

  const carregarAgenda = useCallback(async () => {
    setCarregando(true);
    setErro("");
    const chaveMes = `${ano}-${mes}`;
    try {
      const resposta = await listarAgendaPublicaMes(
        ano,
        mes,
        cursoCodigo || undefined
      );
      const listaBruta = Array.isArray(resposta)
        ? resposta
        : Array.isArray(resposta?.eventos)
        ? resposta.eventos
        : [];

      if (!Array.isArray(resposta) && Array.isArray(resposta?.cursos)) {
        setCursosApi(resposta.cursos);
      }

      const conjuntosDaResposta = listaBruta.filter((ev) => {
        const cat = classificarCategoriaVisual(ev);
        return cat.chave === "evento_da" && cat.escopoDa === "CONJUNTO";
      });

      if (!cursoCodigo) {
        eventosDaConjuntoCacheRef.current = {
          ...eventosDaConjuntoCacheRef.current,
          [chaveMes]: conjuntosDaResposta,
        };
        setEventos(listaBruta);
      } else {
        const conjuntosEmCache =
          eventosDaConjuntoCacheRef.current[chaveMes] || [];
        const idsPresentes = new Set(listaBruta.map((ev) => ev?.id));
        const combinados = [
          ...listaBruta,
          ...conjuntosEmCache.filter((ev) => ev?.id && !idsPresentes.has(ev.id)),
        ];
        setEventos(filtrarEventosPorCursoPublico(combinados, cursoCodigo));
      }
    } catch (err) {
      setEventos([]);
      setErro(
        err?.message ||
          "Não foi possível carregar a agenda pública do mês no momento."
      );
    } finally {
      setCarregando(false);
    }
  }, [ano, mes, cursoCodigo]);

  useEffect(() => {
    carregarAgenda();
  }, [carregarAgenda]);

  // Mantém o dia selecionado dentro do mês visualizado
  useEffect(() => {
    const prefixoMes = `${String(ano).padStart(4, "0")}-${String(mes).padStart(2, "0")}-`;
    if (diaSelecionado.startsWith(prefixoMes)) {
      return;
    }
    if (hojeIso.startsWith(prefixoMes)) {
      setDiaSelecionado(hojeIso);
      return;
    }
    setDiaSelecionado(`${prefixoMes}01`);
  }, [ano, mes, diaSelecionado, hojeIso]);

  const opcoesCursos = useMemo(() => {
    const mapa = new Map();
    mapa.set("ADS", { codigo: "ADS", rotulo: "ADS" });
    mapa.set("MIND", { codigo: "MIND", rotulo: "MIND" });

    cursosApi.forEach((curso) => {
      const codigo = String(curso?.codigo || curso?.sigla || "")
        .trim()
        .toUpperCase();
      if (codigo) {
        mapa.set(codigo, {
          codigo,
          rotulo: curso?.sigla || codigo,
        });
      }
    });

    return [
      { codigo: "", rotulo: "Todos" },
      ...Array.from(mapa.values()),
    ];
  }, [cursosApi]);

  const celulasMes = useMemo(() => gerarCelulasMes(ano, mes), [ano, mes]);

  const eventosVisiveis = useMemo(() => {
    return eventos.filter((evento) => {
      const dataIso = String(evento?.dataEvento || "").slice(0, 10);
      if (!dataIso) {
        return false;
      }
      return dataIso >= hojeIso;
    });
  }, [eventos, hojeIso]);

  const eventosPorDia = useMemo(() => {
    const mapa = new Map();
    eventosVisiveis.forEach((evento) => {
      const data = evento?.dataEvento;
      if (!data) {
        return;
      }
      const lista = mapa.get(data) || [];
      lista.push(evento);
      mapa.set(data, lista);
    });
    return mapa;
  }, [eventosVisiveis]);

  const eventosDoDia = useMemo(
    () => eventosPorDia.get(diaSelecionado) || [],
    [eventosPorDia, diaSelecionado]
  );

  const diasComEventosNoMes = useMemo(() => {
    return Array.from(eventosPorDia.entries())
      .sort(([dataA], [dataB]) => dataA.localeCompare(dataB))
      .slice(0, 6);
  }, [eventosPorDia]);

  function tratarAlterarMesAno(novoMes, novoAno) {
    setMes(novoMes);
    setAno(novoAno);
  }

  function voltarParaHoje() {
    const agora = new Date();
    setAno(agora.getFullYear());
    setMes(agora.getMonth() + 1);
    setDiaSelecionado(obterHojeIso());
  }

  function tratarSelecionarCurso(codigo) {
    setCursoCodigo(codigo);
  }

  function tratarSelecionarDia(dataIso) {
    setDiaSelecionado(dataIso);
  }

  function tratarRecarregar() {
    carregarAgenda();
  }

  function tratarIrAgendaTopo() {
    if (typeof window !== "undefined") {
      window.scrollTo({ top: 0, behavior: "smooth" });
    }
  }

  return (
    <div className="app-canvas-bg min-h-screen text-[var(--text-primary)]">
      <PublicNavbar
        paginaAtual="agenda"
        onIrInicio={onIrInicio}
        onIrAgenda={tratarIrAgendaTopo}
        onIrEntrar={onIrEntrar}
      />

      <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8 lg:py-10">
        {/* Cabeçalho da página */}
        <section className="flex flex-col gap-5 border-b border-[var(--border-subtle)] pb-6">
          <div>
            <p className="text-sm font-semibold text-[var(--color-primary)]">
              IFBA Campus Irecê · Calendário Aberto
            </p>
            <h1 className="mt-1 font-[var(--font-display)] text-2xl font-bold tracking-tight text-[var(--text-primary)] sm:text-3xl">
              Agenda Pública do Mês
            </h1>
            <p className="mt-1.5 max-w-2xl text-sm text-[var(--text-secondary)]">
              Acompanhe o calendário institucional, aulas e eventos públicos dos cursos
              ativos do IFBA Campus Irecê.
            </p>
          </div>

          {/* Barra compacta de legenda: Categorias + Cursos */}
          <div
            aria-label="Legenda da agenda pública"
            className="flex flex-col gap-3 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface)]/90 px-4 py-3 shadow-[var(--shadow-surface)] backdrop-blur-xs lg:flex-row lg:flex-wrap lg:items-center lg:gap-4"
          >
            {/* Grupo 1 — Categorias */}
            <div
              aria-label="Legenda de categorias de eventos"
              className="flex flex-wrap items-center gap-2 text-[12.5px] font-medium text-[var(--text-primary)]"
            >
              <span className="inline-flex items-center gap-2 whitespace-nowrap rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/80 px-2.5 py-1 leading-none">
                <span
                  aria-hidden="true"
                  className="h-2.5 w-2.5 shrink-0 rounded-full bg-[var(--agenda-cat-aula-confirmada)]"
                />
                <span>Aulas</span>
              </span>
              <span className="inline-flex items-center gap-1.5 whitespace-nowrap rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/80 px-2.5 py-1 leading-none">
                <Clock
                  aria-hidden="true"
                  className="h-3 w-3 shrink-0 text-[var(--agenda-cat-aula-pendente)]"
                />
                <span>Aguardando confirmação</span>
              </span>
              <span className="inline-flex items-center gap-2 whitespace-nowrap rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/80 px-2.5 py-1 leading-none">
                <span
                  aria-hidden="true"
                  className="h-2.5 w-2.5 shrink-0 rounded-full bg-[var(--agenda-cat-aula-assincrona)]"
                />
                <span>Assíncrona</span>
              </span>
              <span className="inline-flex items-center gap-2 whitespace-nowrap rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/80 px-2.5 py-1 leading-none">
                <span
                  aria-hidden="true"
                  className="h-2.5 w-2.5 shrink-0 rounded-full bg-[var(--agenda-cat-alerta)]"
                />
                <span>Provas / Entregas</span>
              </span>
              <span className="inline-flex items-center gap-2 whitespace-nowrap rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/80 px-2.5 py-1 leading-none">
                <span
                  aria-hidden="true"
                  className="h-2.5 w-2.5 shrink-0 rounded-full bg-[var(--agenda-cat-institucional)]"
                />
                <span>Institucional</span>
              </span>
              <span className="inline-flex items-center gap-2 whitespace-nowrap rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/80 px-2.5 py-1 leading-none">
                <span
                  aria-hidden="true"
                  className="h-2.5 w-2.5 shrink-0 rounded-full bg-[var(--agenda-cat-evento)]"
                />
                <span>Eventos / DA</span>
              </span>
              <span className="inline-flex items-center gap-2 whitespace-nowrap rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/80 px-2.5 py-1 leading-none">
                <span
                  aria-hidden="true"
                  className="h-2.5 w-2.5 shrink-0 rounded-full bg-[var(--agenda-cat-cancelado)]"
                />
                <span>Cancelamentos</span>
              </span>
            </div>

            {/* Divisor vertical discreto no desktop */}
            <span
              aria-hidden="true"
              className="hidden h-5 w-px shrink-0 bg-[var(--border-subtle)] lg:inline-block"
            />

            {/* Grupo 2 — Cursos */}
            <div
              aria-label="Legenda de identificação visual por curso"
              className="flex flex-wrap items-center gap-2 border-t border-[var(--border-subtle)] pt-2.5 text-[12.5px] font-medium text-[var(--text-secondary)] lg:border-t-0 lg:pt-0"
            >
              <span className="text-[12px] font-semibold text-[var(--text-muted)]">
                Cursos:
              </span>
              <span className="inline-flex items-center whitespace-nowrap rounded-md border-[1.5px] border-[var(--curso-ads-borda-suave)] border-l-4 border-l-[var(--curso-ads-borda-forte)] bg-[var(--bg-surface)] px-2.5 py-1 text-[12px] font-semibold leading-none text-[var(--text-primary)]">
                ADS
              </span>
              <span className="inline-flex items-center whitespace-nowrap rounded-md border-[1.5px] border-[var(--curso-mind-borda-suave)] border-l-4 border-l-[var(--curso-mind-borda-forte)] bg-[var(--bg-surface)] px-2.5 py-1 text-[12px] font-semibold leading-none text-[var(--text-primary)]">
                MIND
              </span>
            </div>
          </div>
        </section>

        {/* Barra de filtros: Mês/Ano + Curso */}
        <section
          aria-label="Controles de período e filtro por curso"
          className="mt-6 flex flex-col gap-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4 shadow-[var(--shadow-surface)] md:flex-row md:items-center md:justify-between"
        >
          {/* Navegação e seletor próprio de mês e ano */}
          <MonthYearPicker
            mes={mes}
            ano={ano}
            onChange={tratarAlterarMesAno}
            onHoje={voltarParaHoje}
          />

          {/* Filtro rápido de curso (Todos / ADS / MIND) + atualizar */}
          <div className="flex flex-wrap items-center gap-2.5">
            <div
              role="group"
              aria-label="Filtrar eventos por curso"
              className="inline-flex items-center gap-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] p-1"
            >
              {opcoesCursos.map((opcao) => {
                const selecionado = cursoCodigo === opcao.codigo;
                return (
                  <button
                    key={opcao.codigo || "TODOS"}
                    type="button"
                    onClick={() => tratarSelecionarCurso(opcao.codigo)}
                    aria-pressed={selecionado}
                    className={`min-h-[34px] whitespace-nowrap rounded-lg px-3.5 py-1.5 text-sm font-medium transition-colors duration-150 ${
                      selecionado
                        ? "bg-[var(--color-primary)] font-semibold text-[var(--text-on-primary)]"
                        : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
                    }`}
                  >
                    {opcao.rotulo}
                  </button>
                );
              })}
            </div>

            <button
              type="button"
              onClick={tratarRecarregar}
              disabled={carregando}
              aria-label="Atualizar agenda do mês"
              className="inline-flex min-h-[40px] items-center gap-2 whitespace-nowrap rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3.5 py-2 text-sm font-medium text-[var(--text-primary)] transition-colors duration-150 hover:bg-[var(--bg-surface-alt)] disabled:opacity-60"
            >
              <RefreshCw
                aria-hidden="true"
                className={`h-4 w-4 ${carregando ? "animate-spin" : ""}`}
              />
              <span className="hidden sm:inline">Atualizar</span>
            </button>
          </div>
        </section>

        {/* Aviso de erro de rede/API */}
        {erro && (
          <div
            role="alert"
            className="mt-6 flex flex-col items-start justify-between gap-3 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] p-4 text-sm text-[var(--text-primary)] sm:flex-row sm:items-center"
          >
            <div className="flex items-start gap-2.5">
              <AlertTriangle
                aria-hidden="true"
                className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-danger)]"
              />
              <p>{erro}</p>
            </div>
            <button
              type="button"
              onClick={tratarRecarregar}
              className="inline-flex min-h-[36px] shrink-0 items-center rounded-lg border border-[var(--color-danger)] bg-[var(--bg-surface)] px-3.5 py-1.5 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-alt)]"
            >
              Tentar novamente
            </button>
          </div>
        )}

        {/* Grade Mensal + Lista detalhada do dia selecionado */}
        <section className="mt-6 grid grid-cols-1 items-start gap-6 lg:grid-cols-12">
          {/* Grade mensal (8 colunas) */}
          <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4 shadow-[var(--shadow-surface)] sm:p-5 lg:col-span-8">
            <div className="mb-4 flex items-center justify-between gap-2">
              <h2 className="font-[var(--font-display)] text-lg font-bold text-[var(--text-primary)]">
                {MESES_PT_BR[mes - 1]} de {ano}
              </h2>
              <span className="text-xs font-medium tabular-nums text-[var(--text-muted)]">
                {carregando
                  ? "Carregando eventos..."
                  : `${eventosVisiveis.length} ${
                      eventosVisiveis.length === 1
                        ? "evento no mês"
                        : "eventos no mês"
                    }`}
              </span>
            </div>

            {/* Cabeçalho dos dias da semana */}
            <div className="grid grid-cols-7 gap-1.5 text-center text-xs font-semibold text-[var(--text-muted)]">
              {DIAS_SEMANA.map((diaNome) => (
                <div key={diaNome} className="py-1.5">
                  {diaNome}
                </div>
              ))}
            </div>

            {/* Células do calendário */}
            {carregando ? (
              <div
                aria-busy="true"
                className="mt-1 grid grid-cols-7 gap-1.5"
              >
                {Array.from({ length: 35 }).map((_, indice) => (
                  <div
                    key={indice}
                    className="h-20 animate-pulse rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] sm:h-24"
                  />
                ))}
              </div>
            ) : (
              <div className="mt-1 grid grid-cols-7 gap-1.5">
                {celulasMes.map((celula, indice) => {
                  if (!celula) {
                    return (
                      <div
                        key={`vazio-${indice}`}
                        aria-hidden="true"
                        className="h-20 rounded-xl bg-[var(--bg-surface-alt)]/40 sm:h-24"
                      />
                    );
                  }

                  const listaDia = eventosPorDia.get(celula.iso) || [];
                  const listaDiaGrade = listaDia.filter((evento) => {
                    if (!ehSessaoAulaIndividual(evento)) {
                      return true;
                    }
                    const catSessao = classificarCategoriaVisual(evento);
                    return catSessao.chave === "aula_cancelada";
                  });
                  const selecionado = celula.iso === diaSelecionado;
                  const ehHoje = celula.iso === hojeIso;

                  return (
                    <button
                      key={celula.iso}
                      type="button"
                      onClick={() => tratarSelecionarDia(celula.iso)}
                      aria-pressed={selecionado}
                      aria-label={`${celula.dia} de ${MESES_PT_BR[mes - 1]} de ${ano}, ${listaDia.length} ${
                        listaDia.length === 1 ? "item" : "itens"
                      }`}
                      className={`flex h-20 flex-col items-stretch justify-between rounded-xl border p-1.5 text-left transition-colors duration-150 sm:h-24 sm:p-2 ${
                        selecionado
                          ? "border-[var(--color-primary)] bg-[var(--color-sage-soft)]"
                          : "border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-alt)]"
                      }`}
                    >
                      <div className="flex items-center justify-between gap-1">
                        <span
                          className={`inline-flex h-6 w-6 items-center justify-center rounded-md text-xs font-semibold tabular-nums ${
                            ehHoje
                              ? "bg-[var(--color-primary)] text-[var(--text-on-primary)]"
                              : "text-[var(--text-primary)]"
                          }`}
                        >
                          {celula.dia}
                        </span>
                        {listaDia.length > 0 && (
                          <span className="text-[11px] font-medium tabular-nums text-[var(--text-muted)]">
                            {listaDia.length}
                          </span>
                        )}
                      </div>

                      {/* Marcadores coloridos apenas para eventos maiores/gerais (sem sessões de aula individuais) */}
                      <div className="flex flex-col gap-1 overflow-hidden">
                        {/* Mobile: marcadores compactos */}
                        <div className="flex flex-wrap items-center gap-1 sm:hidden">
                          {listaDiaGrade.slice(0, 4).map((evento) => {
                            const categoria = classificarCategoriaVisual(evento);
                            return (
                              <span
                                key={evento.id}
                                aria-hidden="true"
                                className={`h-2 w-2 rounded-sm ${categoria.classeMarcador}`}
                              />
                            );
                          })}
                        </div>

                        {/* Desktop: faixas legíveis com marcador de cor e borda sutil por curso */}
                        <div className="hidden sm:flex sm:flex-col sm:gap-1">
                          {listaDiaGrade.slice(0, 2).map((evento) => {
                            const categoria = classificarCategoriaVisual(evento);
                            const bordaCurso = classificarBordaCurso(
                              evento,
                              categoria
                            );
                            const ehAulaCancelada =
                              categoria.chave === "aula_cancelada";
                            return (
                              <span
                                key={evento.id}
                                title={`${categoria.rotulo} — ${evento.titulo}`}
                                className={`flex items-center gap-1.5 truncate rounded px-1 py-0.5 text-[11px] font-medium ${
                                  ehAulaCancelada
                                    ? `${categoria.classeTexto}`
                                    : "text-[var(--text-primary)]"
                                } ${categoria.classeFundo} ${bordaCurso.classeBloquinho}`}
                              >
                                <span
                                  aria-hidden="true"
                                  className={`h-2 w-2 shrink-0 rounded-xs ${categoria.classeMarcador}`}
                                />
                                {ehAulaCancelada && (
                                  <span className="shrink-0 text-[9.5px] font-bold">
                                    Cancelada
                                  </span>
                                )}
                                {categoria.chave === "evento_da" &&
                                  categoria.rotuloBloquinho && (
                                    <span
                                      className={`shrink-0 text-[9.5px] font-bold ${categoria.classeTexto}`}
                                    >
                                      {categoria.rotuloBloquinho}
                                    </span>
                                  )}
                                <span
                                  className={`truncate ${
                                    ehAulaCancelada
                                      ? "line-through decoration-[var(--agenda-cat-aula-cancelada)]/65"
                                      : ""
                                  }`}
                                >
                                  {evento.titulo}
                                </span>
                              </span>
                            );
                          })}
                          {listaDiaGrade.length > 2 && (
                            <span className="px-1 text-[10px] font-medium text-[var(--text-muted)]">
                              +{listaDiaGrade.length - 2} mais
                            </span>
                          )}
                        </div>
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </div>

          {/* Lista detalhada do dia selecionado (4 colunas) */}
          <aside
            aria-label="Detalhes dos eventos do dia selecionado"
            className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)] lg:col-span-4"
          >
            <div className="border-b border-[var(--border-subtle)] pb-4">
              <div className="flex items-center gap-2 text-xs font-semibold text-[var(--color-primary)]">
                <CalendarDays aria-hidden="true" className="h-4 w-4" />
                <span>Dia selecionado</span>
              </div>
              <h3 className="mt-1.5 font-[var(--font-display)] text-lg font-bold capitalize text-[var(--text-primary)]">
                {formatarDataPorExtenso(diaSelecionado)}
              </h3>
              <p className="mt-1 text-xs tabular-nums text-[var(--text-muted)]">
                {eventosDoDia.length}{" "}
                {eventosDoDia.length === 1
                  ? "evento nesta data"
                  : "eventos nesta data"}
              </p>
            </div>

            {carregando ? (
              <div className="mt-4 space-y-3">
                {[1, 2, 3].map((item) => (
                  <div
                    key={item}
                    className="h-20 animate-pulse rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]"
                  />
                ))}
              </div>
            ) : eventosDoDia.length === 0 ? (
              <div className="mt-5">
                <p className="text-sm text-[var(--text-secondary)]">
                  Nenhum evento programado para esta data com o filtro atual.
                </p>

                {diasComEventosNoMes.length > 0 && (
                  <div className="mt-6 border-t border-[var(--border-subtle)] pt-4">
                    <p className="text-xs font-semibold text-[var(--text-muted)]">
                      Datas com eventos em {MESES_PT_BR[mes - 1]}
                    </p>
                    <ul className="mt-2.5 space-y-1.5">
                      {diasComEventosNoMes.map(([dataIso, lista]) => (
                        <li key={dataIso}>
                          <button
                            type="button"
                            onClick={() => tratarSelecionarDia(dataIso)}
                            className="flex w-full items-center justify-between rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-3 py-2 text-left text-xs font-medium text-[var(--text-primary)] transition-colors duration-150 hover:bg-[var(--bg-surface-hover)]"
                          >
                            <span className="capitalize">
                              {formatarDataPorExtenso(dataIso)}
                            </span>
                            <span className="shrink-0 font-semibold tabular-nums text-[var(--color-primary)]">
                              {lista.length}
                            </span>
                          </button>
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            ) : (
              <ul className="mt-4 space-y-3">
                {eventosDoDia.map((evento) => {
                  const categoria = classificarCategoriaVisual(evento);
                  const bordaCurso = classificarBordaCurso(evento, categoria);
                  const disciplinaRotulo = obterRotuloDisciplinaPublico(evento);
                  const ehAlertaAvaliacao = categoria.chave === "alerta";
                  const rotuloOrigem = ehAlertaAvaliacao
                    ? "Avaliação"
                    : ROTULOS_ORIGEM[evento.camada] || "Calendário do Campus";
                  const rotuloStatus =
                    ROTULOS_STATUS[evento.status] || "Confirmado";
                  const ehEventoDa = categoria.chave === "evento_da";
                  const exibirCursoNome =
                    Boolean(evento.cursoNome) &&
                    (!ehEventoDa || categoria.escopoDa !== "CONJUNTO");

                  return (
                    <li
                      key={evento.id}
                      className={`rounded-xl p-3.5 transition-colors duration-150 ${bordaCurso.classeCard}`}
                    >
                      <div className="flex items-center justify-between gap-2 text-xs">
                        <span
                          className={`inline-flex items-center gap-1.5 font-semibold ${categoria.classeTexto}`}
                        >
                          {categoria.iconeRelogio ? (
                            <Clock
                              aria-hidden="true"
                              className="h-3.5 w-3.5 shrink-0"
                            />
                          ) : (
                            <span
                              aria-hidden="true"
                              className={`h-2.5 w-2.5 shrink-0 rounded-xs ${categoria.classeMarcador}`}
                            />
                          )}
                          <span>{categoria.rotulo}</span>
                        </span>

                        {evento.faixaHorarioCodigo && (
                          <span className="inline-flex items-center gap-1 font-[var(--font-mono)] text-[11px] font-medium tabular-nums text-[var(--text-muted)]">
                            <Clock aria-hidden="true" className="h-3.5 w-3.5" />
                            <span>{evento.faixaHorarioCodigo}</span>
                          </span>
                        )}
                      </div>

                      <h4 className="mt-1.5 font-[var(--font-display)] text-sm font-bold text-[var(--text-primary)]">
                        {evento.titulo}
                      </h4>

                      {disciplinaRotulo && (
                        <p className="mt-1 text-xs font-semibold text-[var(--text-secondary)]">
                          {disciplinaRotulo}
                        </p>
                      )}

                      <div className="mt-1.5 flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs text-[var(--text-muted)]">
                        {ehEventoDa ? (
                          <>
                            <span>{categoria.subtituloPrefixo}</span>
                            <span aria-hidden="true">·</span>
                            <span>{rotuloStatus}</span>
                          </>
                        ) : (
                          <>
                            <span>{rotuloOrigem}</span>
                            <span aria-hidden="true">·</span>
                            <span>
                              {evento.cursoSigla ||
                                evento.cursoCodigo ||
                                (disciplinaRotulo ? "Disciplina" : "Campus")}
                            </span>
                            <span aria-hidden="true">·</span>
                            <span>{rotuloStatus}</span>
                          </>
                        )}
                      </div>

                      {exibirCursoNome && (
                        <p className="mt-1 text-xs text-[var(--text-secondary)]">
                          {evento.cursoNome}
                        </p>
                      )}

                      {categoria.chave === "aula_cancelada" &&
                        (evento.comentarioDocente ||
                          evento.comentario_docente ||
                          evento.descricao) && (
                          <p className="mt-2 rounded-lg border border-[var(--agenda-cat-aula-cancelada-border)] bg-[var(--agenda-cat-aula-cancelada-soft)]/70 px-2.5 py-1.5 text-xs text-[var(--agenda-cat-aula-cancelada-text)]">
                            <span className="font-semibold">Motivo:</span>{" "}
                            {evento.comentarioDocente ||
                              evento.comentario_docente ||
                              evento.descricao}
                          </p>
                        )}
                    </li>
                  );
                })}
              </ul>
            )}
          </aside>
        </section>
      </main>
    </div>
  );
}
