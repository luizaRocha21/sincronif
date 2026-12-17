import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertTriangle,
  ArrowRight,
  BookOpen,
  CalendarDays,
  CheckCircle2,
  ClipboardCheck,
  Clock,
  ExternalLink,
  FileText,
  FileUp,
  GraduationCap,
  RefreshCw,
  Scale,
  Settings2,
  Users,
} from "lucide-react";
import { useAuth } from "../components/AuthContext.jsx";
import MonthYearPicker from "../components/MonthYearPicker.jsx";
import {
  ehPerfilEstudantil,
  obterRotuloPapel,
  obterSiglaCursoEstudante,
  resolverChavePapelMenu,
} from "../components/AppShell.jsx";
import {
  apiRequest,
  listarAgendaPublicaMes,
  listarCursos,
  listarMinhaAgendaMes,
} from "../services/api.js";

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
  CAMADA_3: "Disciplina",
  CAMADA_4: "Pessoal",
  CLASSROOM: "Classroom",
};

const ROTULOS_STATUS = {
  CONFIRMADO: "Confirmado",
  CONFIRMADA: "Confirmada",
  CONCLUIDO: "Concluído",
  PREVISTO: "Previsto",
  PENDENTE: "Pendente",
  ENTREGUE: "Entregue",
  EM_ALINHAMENTO: "Em alinhamento",
  REMARCADO: "Remarcado",
  REPOSICAO: "Reposição",
  ANTECIPACAO: "Antecipação",
  LIBERADA_ACORDO: "Liberada em acordo",
  ASSINCRONA: "Assíncrona",
  NEGADA: "Negada",
  CANCELADA: "Cancelada",
  CANCELADO: "Cancelado",
  CANCELADA_DOCENTE: "Cancelada pelo docente",
  CANCELADA_INSTITUCIONAL: "Cancelada institucionalmente",
  PESSOAL: "Agenda privada",
};

function obterUrlExternaSegura(url) {
  if (!url || typeof url !== "string") {
    return null;
  }
  try {
    const parsed = new URL(url.trim());
    if (parsed.protocol === "https:" || parsed.protocol === "http:") {
      return parsed.toString();
    }
    return null;
  } catch {
    return null;
  }
}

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

const TIPOS_ALERTA_PROVA = new Set([
  "PROVA_PRESENCIAL",
  "ENTREGA_TRABALHO",
  "SEMINARIO",
  "DEFESA_TCC",
  "AULA_CAMPO",
]);

const STATUS_ALERTA = new Set(["PENDENTE", "EM_ALINHAMENTO", "REMARCADO"]);

const TIPOS_EVENTO_DA = new Set([
  "EVENTO_ESTUDANTIL",
  "EVENTO_CURSO",
  "EVENTO_DA",
  "PALESTRA",
  "RODA_CONVERSA",
  "CONFRATERNIZACAO",
]);

const TIPOS_CANCELAMENTO = new Set([
  "CANCELADA_DOCENTE",
  "CANCELADA_INSTITUCIONAL",
]);

const PADRAO_TITULO_EVENTO_DA =
  /\b(da\b|diret[óo]rio acad[êe]mico|palestra|roda de conversa|confraterniza[çc][ãa]o|encontro estudantil|acolhimento|calourada)\b/i;

const TIPOS_ESTUDO_PESSOAL = new Set([
  "PESSOAL",
  "SESSAO_ESTUDO",
  "PLANO_ESTUDO_IA",
  "PLANO_ESTUDOS_IA",
  "COMPROMISSO_GERAL",
  "GERAL",
  "MARCO_TCC",
]);

const CURSOS_CONHECIDOS_BASE = new Set(["ADS", "MIND"]);

function normalizarTextoAgenda(valor) {
  return String(valor || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .trim()
    .toUpperCase();
}

function formatarRotuloCompactoClassroom(evento) {
  const titulo = String(evento?.titulo || "Atividade do Classroom").trim();
  const materiaBruta = String(
    evento?.materiaNome || evento?.cursoNome || evento?.cursoCodigo || ""
  ).trim();
  const materiaNorm = normalizarTextoAgenda(materiaBruta);

  let resumo = titulo;
  if (materiaBruta && materiaNorm !== "CLASSROOM" && materiaNorm !== "CAMPUS") {
    const matchCodigo = materiaBruta.match(/\b([A-Z]{2,5}\d{2,3})\b/i);
    const prefixo = matchCodigo
      ? matchCodigo[1].toUpperCase()
      : materiaBruta.split(/\s+[-—–·:]\s+/)[0].trim().slice(0, 14);

    if (
      prefixo &&
      !normalizarTextoAgenda(titulo).startsWith(normalizarTextoAgenda(prefixo))
    ) {
      resumo = `${prefixo} · ${titulo}`;
    }
  }

  if (normalizarTextoAgenda(resumo).startsWith("ATIVIDADE")) {
    return resumo;
  }

  return `Atividade · ${resumo}`;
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

function parseIsoLocal(dataIso) {
  const [anoStr, mesStr, diaStr] = String(dataIso || "").split("-");
  return new Date(Number(anoStr), Number(mesStr) - 1, Number(diaStr));
}

function formatarDataPorExtenso(dataIso) {
  if (!dataIso) {
    return "";
  }
  const data = parseIsoLocal(dataIso);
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

function gerarDiasSemanaDaData(dataIso) {
  const base = parseIsoLocal(dataIso);
  if (Number.isNaN(base.getTime())) {
    return [];
  }
  const diaSemana = base.getDay();
  const inicioSemana = new Date(base);
  inicioSemana.setDate(base.getDate() - diaSemana);

  const dias = [];
  for (let i = 0; i < 7; i += 1) {
    const atual = new Date(inicioSemana);
    atual.setDate(inicioSemana.getDate() + i);
    dias.push({
      dia: atual.getDate(),
      diaSemanaRotulo: DIAS_SEMANA[atual.getDay()],
      iso: formatarIsoLocal(
        atual.getFullYear(),
        atual.getMonth() + 1,
        atual.getDate()
      ),
    });
  }
  return dias;
}

function ehSessaoAulaAgenda(evento) {
  const camada = normalizarTextoAgenda(evento?.camada);
  const origem = normalizarTextoAgenda(evento?.origem);
  const tipo = normalizarTextoAgenda(evento?.tipoEvento);
  const idTexto = String(evento?.id || "").toLowerCase();
  const tituloNorm = normalizarTextoAgenda(evento?.titulo);

  return (
    origem === "AULA" ||
    origem === "AULAS" ||
    camada === "CAMADA_2A" ||
    tipo === "AULA" ||
    idTexto.startsWith("sessao-") ||
    tituloNorm.startsWith("AULA CONFIRMADA")
  );
}

function obterRotuloDisciplinaAgenda(evento) {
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
    if (normalizarTextoAgenda(nome).startsWith(normalizarTextoAgenda(codigo))) {
      return nome;
    }
    return `${codigo} · ${nome}`;
  }
  return nome || codigo || "";
}

function ehEventoInstitucionalAgenda(evento) {
  const camada = normalizarTextoAgenda(evento?.camada);
  const tipo = normalizarTextoAgenda(evento?.tipoEvento);
  const tituloNorm = normalizarTextoAgenda(evento?.titulo);

  return (
    camada === "CAMADA_1" ||
    TIPOS_INSTITUCIONAIS.has(tipo) ||
    tituloNorm.includes("FERIADO") ||
    tituloNorm.includes("RECESSO") ||
    tituloNorm.includes("SABADO LETIVO") ||
    tituloNorm.includes("NATAL") ||
    tituloNorm.includes("CONSELHO DE CLASSE")
  );
}

function ehEventoEstudoOuPessoal(evento) {
  if (!evento) {
    return false;
  }
  const origem = normalizarTextoAgenda(evento.origem);
  const camada = normalizarTextoAgenda(evento.camada);
  const tipo = normalizarTextoAgenda(evento.tipoEvento);
  const categoria = normalizarTextoAgenda(evento.categoria);
  const idTexto = String(evento.id || "").toLowerCase();

  if (
    evento.ehClassroom ||
    origem === "CLASSROOM" ||
    camada === "CLASSROOM" ||
    tipo === "CLASSROOM"
  ) {
    return false;
  }

  return (
    origem === "PESSOAL" ||
    camada === "CAMADA_4" ||
    TIPOS_ESTUDO_PESSOAL.has(tipo) ||
    TIPOS_ESTUDO_PESSOAL.has(categoria) ||
    idTexto.startsWith("pessoal-")
  );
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

function ehItemAtrasadoPendente(evento, hojeIso) {
  if (!evento?.dataEvento || !hojeIso || evento.dataEvento >= hojeIso) {
    return false;
  }
  const statusNorm = normalizarTextoAgenda(evento.status);

  if (
    evento.ehClassroom ||
    normalizarTextoAgenda(evento.origem) === "CLASSROOM" ||
    normalizarTextoAgenda(evento.camada) === "CLASSROOM"
  ) {
    return statusNorm !== "ENTREGUE" && !evento.concluido;
  }

  if (ehEventoEstudoOuPessoal(evento)) {
    return !evento.concluido && statusNorm !== "CONCLUIDO";
  }

  return false;
}

function filtrarEventosPassadosAgenda(lista, ehEstudante, hojeIso) {
  if (!hojeIso) {
    return lista;
  }
  return lista.filter((evento) => {
    const dataIso = String(evento?.dataEvento || "").slice(0, 10);
    if (!dataIso) {
      return false;
    }
    if (dataIso >= hojeIso) {
      return true;
    }
    if (ehEstudante) {
      return ehItemAtrasadoPendente(evento, hojeIso);
    }
    return false;
  });
}

function resolverTagAvaliacaoDocente(tipo, tituloNorm) {
  if (
    tipo === "PROVA_PRESENCIAL" ||
    /\b(PROVA|PROVAS|EXAME|TESTE|AVALIACAO ESCRITA|AVALIACAO PRATICA)\b/.test(
      tituloNorm
    )
  ) {
    return "Prova";
  }
  if (tipo === "SEMINARIO" || tituloNorm.includes("SEMINARIO")) {
    return "Seminário";
  }
  if (
    tipo === "DEFESA_TCC" ||
    tituloNorm.includes("APRESENTACAO") ||
    tituloNorm.includes("DEFESA") ||
    tituloNorm.includes("BANCA")
  ) {
    return "Apresentação";
  }
  if (
    tipo === "ENTREGA_TRABALHO" ||
    tituloNorm.includes("ENTREGA") ||
    tituloNorm.includes("TRABALHO") ||
    tituloNorm.includes("RELATORIO") ||
    tituloNorm.includes("ESTUDO DE CASO") ||
    tituloNorm.includes("SUBMISSAO")
  ) {
    return "Entrega";
  }
  return "Avaliação";
}

function ehProvaOuApresentacaoDocente(evento) {
  if (
    !evento ||
    ehSessaoAulaAgenda(evento) ||
    ehEventoInstitucionalAgenda(evento) ||
    ehEventoEstudoOuPessoal(evento) ||
    ehEventoDaAgenda(evento) ||
    evento.ehClassroom
  ) {
    return false;
  }
  const tipo = normalizarTextoAgenda(evento.tipoEvento);
  const tituloNorm = normalizarTextoAgenda(evento.titulo);
  return (
    TIPOS_ALERTA_PROVA.has(tipo) ||
    tipo === "AVALIACAO" ||
    /\b(PROVA|PROVAS|EXAME|AVALIACAO|APRESENTACAO|SEMINARIO|DEFESA|BANCA|ENTREGA|TRABALHO)\b/.test(
      tituloNorm
    )
  );
}

function ehEventoDaExplicitoAgenda(evento, tipo, tituloNorm) {
  if (
    evento?.origemEstudantilDa === true ||
    evento?.eventoDaConjunto === true ||
    normalizarTextoAgenda(evento?.escopoDa) === "CONJUNTO" ||
    normalizarTextoAgenda(evento?.escopoDa) === "CURSO"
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

function ehEventoDaAgenda(evento) {
  if (!evento) {
    return false;
  }
  const tipo = normalizarTextoAgenda(evento.tipoEvento);
  const camada = normalizarTextoAgenda(evento.camada);
  const titulo = String(evento.titulo || "");
  const tituloNorm = normalizarTextoAgenda(titulo);

  if (
    evento.ehClassroom ||
    ehEventoEstudoOuPessoal(evento) ||
    ehSessaoAulaAgenda(evento) ||
    TIPOS_INSTITUCIONAIS.has(tipo)
  ) {
    return false;
  }

  if (ehEventoDaExplicitoAgenda(evento, tipo, tituloNorm)) {
    return true;
  }

  if (camada === "CAMADA_1") {
    return false;
  }

  return (
    TIPOS_EVENTO_DA.has(tipo) ||
    (camada === "CAMADA_2B" && PADRAO_TITULO_EVENTO_DA.test(titulo))
  );
}

function resolverEscopoDaAgenda(evento) {
  const escopoApi = normalizarTextoAgenda(evento?.escopoDa);
  const siglaRaw = normalizarTextoAgenda(
    evento?.cursoSigla || evento?.cursoCodigo
  );
  const nomeNorm = normalizarTextoAgenda(evento?.cursoNome);
  const tituloNorm = normalizarTextoAgenda(evento?.titulo);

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

function obterMetadadosVisuaisDaAgenda(evento) {
  const escopoDa = resolverEscopoDaAgenda(evento);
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

function classificarEventoAgenda(evento, ehDocente = false) {
  const tipo = normalizarTextoAgenda(evento?.tipoEvento);
  const status = normalizarTextoAgenda(evento?.status);
  const titulo = String(evento?.titulo || "");
  const tituloNorm = normalizarTextoAgenda(titulo);

  // 1. Sessões de aula: NUNCA recebem "Alerta · Avaliação" ou "Alerta · Prova"
  if (ehSessaoAulaAgenda(evento)) {
    if (
      TIPOS_CANCELAMENTO.has(tipo) ||
      status.includes("CANCELAD") ||
      status === "NEGADA"
    ) {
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

  // 2. Cancelamentos de outros eventos
  if (
    TIPOS_CANCELAMENTO.has(tipo) ||
    status.includes("CANCELAD") ||
    status === "NEGADA"
  ) {
    return {
      chave: "cancelamento",
      rotulo: "Cancelamento",
      classeMarcador: "bg-[var(--agenda-cat-cancelado)]",
      classeFundo: "bg-[var(--agenda-cat-cancelado-soft)]",
      classeTexto: "text-[var(--agenda-cat-cancelado-text)]",
    };
  }

  if (
    evento?.ehClassroom ||
    evento?.origem === "CLASSROOM" ||
    evento?.camada === "CLASSROOM" ||
    tipo === "CLASSROOM"
  ) {
    return {
      chave: "classroom",
      rotulo: "Google Classroom",
      classeMarcador: "sincronif-classroom-dot",
      classeFundo: "sincronif-classroom-chip",
      classeTexto: "sincronif-classroom-link",
    };
  }

  if (ehEventoEstudoOuPessoal(evento)) {
    return {
      chave: "pessoal",
      rotulo: "Estudo / Pessoal",
      classeMarcador: "bg-[var(--agenda-cat-pessoal)]",
      classeFundo: "bg-[var(--agenda-cat-pessoal-soft)]",
      classeTexto: "text-[var(--agenda-cat-pessoal-text)]",
    };
  }

  if (ehEventoDaAgenda(evento)) {
    const metaDa = obterMetadadosVisuaisDaAgenda(evento);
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

  if (ehDocente && ehProvaOuApresentacaoDocente(evento)) {
    const tagAvaliacao = resolverTagAvaliacaoDocente(tipo, tituloNorm);
    return {
      chave: "avaliacao_docente",
      rotulo: resolverRotuloAlertaAcademico(tipo, tituloNorm),
      tagAvaliacao,
      ehAvaliacaoDocente: true,
      classeMarcador: "bg-[var(--agenda-cat-alerta)]",
      classeFundo: "bg-[var(--agenda-cat-alerta-soft)]",
      classeTexto: "text-[var(--agenda-cat-alerta-text)]",
    };
  }

  if (
    TIPOS_ALERTA_PROVA.has(tipo) ||
    tipo === "AVALIACAO" ||
    STATUS_ALERTA.has(status)
  ) {
    return {
      chave: "alerta",
      rotulo: resolverRotuloAlertaAcademico(tipo, tituloNorm),
      classeMarcador: "bg-[var(--agenda-cat-alerta)]",
      classeFundo: "bg-[var(--agenda-cat-alerta-soft)]",
      classeTexto: "text-[var(--agenda-cat-alerta-text)]",
    };
  }

  if (ehEventoInstitucionalAgenda(evento)) {
    const ehSabadoLetivo =
      tipo === "SABADO_LETIVO" || tituloNorm.includes("SABADO LETIVO");
    return {
      chave: "institucional",
      rotulo: ehSabadoLetivo
        ? "Institucional · Sábado Letivo"
        : "Institucional",
      classeMarcador: "bg-[var(--agenda-cat-institucional)]",
      classeFundo: "bg-[var(--agenda-cat-institucional-soft)]",
      classeTexto: "text-[var(--agenda-cat-institucional-text)]",
    };
  }

  if (status === "CONFIRMADA" || status === "CONFIRMADO") {
    return {
      chave: "confirmacao",
      rotulo: "Confirmado",
      classeMarcador: "bg-[var(--agenda-cat-confirmacao)]",
      classeFundo: "bg-[var(--agenda-cat-confirmacao-soft)]",
      classeTexto: "text-[var(--agenda-cat-confirmacao-text)]",
    };
  }

  return {
    chave: "institucional",
    rotulo: "Institucional",
    classeMarcador: "bg-[var(--agenda-cat-institucional)]",
    classeFundo: "bg-[var(--agenda-cat-institucional-soft)]",
    classeTexto: "text-[var(--agenda-cat-institucional-text)]",
  };
}

function filtrarEventosSeguroParaEstudante(
  lista,
  ehEstudante,
  siglaCursoEstudante,
  codigosCursosConhecidos
) {
  if (!ehEstudante || !siglaCursoEstudante) {
    return lista;
  }

  const siglaEsperada = normalizarTextoAgenda(siglaCursoEstudante);
  return lista.filter((evento) => {
    if (!evento) {
      return false;
    }
    const origem = normalizarTextoAgenda(evento.origem);
    const camada = normalizarTextoAgenda(evento.camada);
    if (
      evento.ehClassroom ||
      origem === "CLASSROOM" ||
      origem === "PESSOAL" ||
      camada === "CLASSROOM" ||
      camada === "CAMADA_4"
    ) {
      return true;
    }

    // Reforço explícito para eventos do DA: estudante vê apenas o próprio DA + DA Conjunto
    if (ehEventoDaAgenda(evento)) {
      const escopoDa = resolverEscopoDaAgenda(evento);
      if (escopoDa === "CONJUNTO") {
        return true;
      }
      return escopoDa === siglaEsperada;
    }

    const codigoEvento = normalizarTextoAgenda(
      evento.cursoSigla || evento.cursoCodigo
    );
    if (
      !codigoEvento ||
      codigoEvento === "CAMPUS" ||
      codigoEvento === "PESSOAL" ||
      codigoEvento === "TODOS"
    ) {
      return true;
    }
    if (codigoEvento === siglaEsperada) {
      return true;
    }
    if (codigosCursosConhecidos.has(codigoEvento)) {
      return false;
    }
    return true;
  });
}

function obterAtalhosPorPapel(chavePapel) {
  switch (chavePapel) {
    case "DOCENTE":
      return [
        {
          id: "docente-confirmar",
          titulo: "Confirmar aulas de hoje",
          descricao: "Abra o Painel do Dia e valide suas sessões e horários dos alunos.",
          destinoView: "painel-dia",
          icone: ClipboardCheck,
        },
        {
          id: "docente-mediacao",
          titulo: "Mediar conflitos e provas",
          descricao: "Negocie datas avaliativas e estenda provas presenciais.",
          destinoView: "mediacao-provas",
          icone: Scale,
        },
        {
          id: "docente-turmas",
          titulo: "Turmas & Materiais",
          descricao: "Gerencie suas turmas, publique materiais de aula e consulte os horários dos estudantes.",
          destinoView: "turmas-classroom",
          icone: BookOpen,
        },
      ];

    case "MEMBRO_DA":
      return [
        {
          id: "da-propor",
          titulo: "Eventos Estudantis",
          descricao: "Publique atividades e comunicados do Diretório Acadêmico para os cursos.",
          destinoView: "eventos-da",
          icone: Users,
        },
        {
          id: "da-rotina",
          titulo: "Configurar deslocamento / Importar SUAP",
          descricao: "Atualize seu transporte e importe sua grade pelo print do SUAP.",
          destinoView: "rotina-suap",
          icone: GraduationCap,
        },
        {
          id: "da-materiais",
          titulo: "Materiais & IA",
          descricao: "Consulte materiais das disciplinas e gere guias de revisão.",
          destinoView: "materiais-ia",
          icone: BookOpen,
        },
      ];

    case "ADMIN_CURSO":
    case "SUPER_ADMIN":
      return [
        {
          id: "admin-pdf",
          titulo: "Calendário do Campus",
          descricao: "Importe e atualize as datas oficiais do calendário do campus.",
          destinoView: "calendario-ia",
          icone: FileUp,
        },
        {
          id: "admin-gestao",
          titulo: "Gestão Acadêmica",
          descricao: "Gerencie cursos, ofertas, horários SUAP e mandatos do DA.",
          destinoView: "gestao-academica",
          icone: Settings2,
        },
        {
          id: "admin-usuarios",
          titulo: "Usuários & Auditoria",
          descricao: "Administre contas cadastradas e permissões por curso.",
          destinoView: "usuarios-auditoria",
          icone: Users,
        },
      ];

    default:
      return [
        {
          id: "est-rotina",
          titulo: "Configurar deslocamento / Importar SUAP",
          descricao: "Ajuste cidade, horário de saída e importe suas disciplinas do SUAP.",
          destinoView: "rotina-suap",
          icone: GraduationCap,
        },
        {
          id: "est-materiais",
          titulo: "Materiais & Guia de Estudos IA",
          descricao: "Revise conteúdos das disciplinas matriculadas com apoio de IA.",
          destinoView: "materiais-ia",
          icone: BookOpen,
        },
      ];
  }
}

/**
 * Tela inicial padrão de qualquer usuário autenticado no SincronIF.
 * Exibe primeiro a Agenda do IFBA (grade mensal ou semanal + eventos do dia com cores semânticas)
 * filtrada para o curso/perfil do usuário, acompanhada de atalhos rápidos contextuais do papel.
 */
export default function MinhaAgendaPage({ onNavegar }) {
  const { usuario } = useAuth();

  const hoje = useMemo(() => new Date(), []);
  const hojeIso = useMemo(() => obterHojeIso(), []);

  const possuiMandatoDa =
    Array.isArray(usuario?.mandatosDaVigentesCursos) &&
    usuario.mandatosDaVigentesCursos.length > 0;
  const chavePapel = resolverChavePapelMenu(
    usuario?.papelPrincipal,
    possuiMandatoDa
  );
  const rotuloPapel = obterRotuloPapel(
    usuario?.papelPrincipal,
    possuiMandatoDa
  );
  const atalhosRapidos = useMemo(
    () => obterAtalhosPorPapel(chavePapel),
    [chavePapel]
  );

  const ehEstudante = ehPerfilEstudantil(usuario);
  const ehDocente = chavePapel === "DOCENTE";
  const siglaCursoSessao = obterSiglaCursoEstudante(usuario);

  const [ano, setAno] = useState(() => hoje.getFullYear());
  const [mes, setMes] = useState(() => hoje.getMonth() + 1);
  const [modoVisao, setModoVisao] = useState("mensal");
  const [filtroTipoDocente, setFiltroTipoDocente] = useState("TODAS");
  const [diaSelecionado, setDiaSelecionado] = useState(() => obterHojeIso());

  const [cursosPermitidosOpcoes, setCursosPermitidosOpcoes] = useState([]);
  const [codigosCursosConhecidos, setCodigosCursosConhecidos] = useState(
    () => new Set(CURSOS_CONHECIDOS_BASE)
  );
  const [cursoCodigoFiltro, setCursoCodigoFiltro] = useState("");
  const [cursoSiglaAgendaApi, setCursoSiglaAgendaApi] = useState(null);
  const [filtroInicialResolvido, setFiltroInicialResolvido] = useState(false);

  const [eventos, setEventos] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState("");

  const siglaCursoEstudante = useMemo(() => {
    if (!ehEstudante) {
      return null;
    }
    if (siglaCursoSessao) {
      return siglaCursoSessao;
    }
    if (cursoSiglaAgendaApi) {
      return cursoSiglaAgendaApi;
    }
    if (cursosPermitidosOpcoes.length === 1) {
      return cursosPermitidosOpcoes[0].codigo;
    }
    return null;
  }, [
    ehEstudante,
    siglaCursoSessao,
    cursoSiglaAgendaApi,
    cursosPermitidosOpcoes,
  ]);

  // Resolve cursos vinculados ao perfil do usuário para pré-filtrar a agenda
  useEffect(() => {
    let ativo = true;

    async function resolverCursosDoUsuario() {
      const idsPermitidos = Array.isArray(usuario?.cursosPermitidos)
        ? usuario.cursosPermitidos
        : [];
      const ehSuperAdmin = chavePapel === "SUPER_ADMIN";

      try {
        const resposta = await listarCursos({ page: 0, size: 50 });
        const todosCursos = Array.isArray(resposta?.content)
          ? resposta.content
          : Array.isArray(resposta)
          ? resposta
          : [];

        const cursosAtivos = todosCursos.filter((c) => c?.ativo !== false);
        const conjuntoConhecidos = new Set(CURSOS_CONHECIDOS_BASE);
        cursosAtivos.forEach((c) => {
          const cod = String(c?.sigla || c?.codigo || "")
            .trim()
            .toUpperCase();
          if (cod) {
            conjuntoConhecidos.add(cod);
          }
        });

        const filtrados =
          ehSuperAdmin || idsPermitidos.length === 0
            ? cursosAtivos
            : cursosAtivos.filter((c) => idsPermitidos.includes(c.id));

        const opcoes = filtrados
          .map((c) => ({
            codigo: String(c.sigla || c.codigo || "")
              .trim()
              .toUpperCase(),
            rotulo: c.sigla || c.codigo || c.nome,
          }))
          .filter((item) => item.codigo);

        if (!ativo) {
          return;
        }

        setCodigosCursosConhecidos(conjuntoConhecidos);
        setCursosPermitidosOpcoes(opcoes);
        if (ehEstudante) {
          const siglaTravada =
            siglaCursoSessao || (opcoes.length === 1 ? opcoes[0].codigo : "");
          if (siglaTravada) {
            setCursoCodigoFiltro(siglaTravada);
          }
        } else if (!ehSuperAdmin && opcoes.length === 1) {
          setCursoCodigoFiltro(opcoes[0].codigo);
        }
      } catch {
        // Segue com agenda geral do campus caso /cursos não esteja disponível
      } finally {
        if (ativo) {
          setFiltroInicialResolvido(true);
        }
      }
    }

    resolverCursosDoUsuario();
    return () => {
      ativo = false;
    };
  }, [usuario?.cursosPermitidos, chavePapel, ehEstudante, siglaCursoSessao]);

  const carregarMinhaAgenda = useCallback(async () => {
    if (!filtroInicialResolvido) {
      return;
    }

    setCarregando(true);
    setErro("");

    const prefixoMes = `${String(ano).padStart(4, "0")}-${String(mes).padStart(2, "0")}-`;
    const filtroEfetivo = ehEstudante
      ? siglaCursoEstudante || undefined
      : cursoCodigoFiltro || undefined;

    try {
      let listaCombinada = null;
      let siglaRetornadaApi = null;

      // Prioriza o endpoint autenticado /agenda/minha (escopo automático por matrículas/curso no servidor)
      try {
        const respostaAutenticada = await listarMinhaAgendaMes(
          ano,
          mes,
          ehEstudante ? undefined : filtroEfetivo
        );
        if (respostaAutenticada && Array.isArray(respostaAutenticada.eventos)) {
          siglaRetornadaApi = respostaAutenticada.cursoSigla
            ? String(respostaAutenticada.cursoSigla).trim().toUpperCase()
            : null;
          if (siglaRetornadaApi) {
            setCursoSiglaAgendaApi(siglaRetornadaApi);
          }
          if (
            ehDocente &&
            Array.isArray(respostaAutenticada.cursosDisponiveis) &&
            respostaAutenticada.cursosDisponiveis.length > 0
          ) {
            const opcoesDocente = respostaAutenticada.cursosDisponiveis
              .map((c) => ({
                codigo: String(c?.sigla || c?.codigo || "")
                  .trim()
                  .toUpperCase(),
                rotulo: c?.sigla || c?.codigo || c?.nome,
              }))
              .filter((item) => item.codigo);
            if (opcoesDocente.length > 0) {
              setCursosPermitidosOpcoes(opcoesDocente);
              if (opcoesDocente.length === 1 && cursoCodigoFiltro !== opcoesDocente[0].codigo) {
                setCursoCodigoFiltro(opcoesDocente[0].codigo);
              }
            }
          }
          listaCombinada = respostaAutenticada.eventos.map((item) => {
            const ehClassroomItem =
              Boolean(item?.ehClassroom) ||
              String(item?.origem || "").toUpperCase() === "CLASSROOM" ||
              String(item?.tipoEvento || "").toUpperCase() === "CLASSROOM";
            return {
              ...item,
              camada: ehClassroomItem ? "CLASSROOM" : item?.camada,
              ehClassroom: ehClassroomItem,
            };
          });
        }
      } catch (errAgendaAuth) {
        if (errAgendaAuth?.status === 401 || errAgendaAuth?.status === 403) {
          throw errAgendaAuth;
        }
        // Fallback compatível caso o servidor ainda não exponha /agenda/minha
      }

      if (listaCombinada === null) {
        const [resPublica, resPessoal] = await Promise.allSettled([
          listarAgendaPublicaMes(ano, mes, filtroEfetivo),
          apiRequest("/eventos-pessoais/findall?size=100", { method: "GET" }),
        ]);

        listaCombinada = [];

        if (resPublica.status === "fulfilled") {
          const payload = resPublica.value;
          const itensPublicos = Array.isArray(payload)
            ? payload
            : Array.isArray(payload?.eventos)
            ? payload.eventos
            : [];
          listaCombinada.push(...itensPublicos);
        } else {
          throw resPublica.reason;
        }

        if (resPessoal.status === "fulfilled") {
          const listaPessoal = Array.isArray(resPessoal.value?.content)
            ? resPessoal.value.content
            : Array.isArray(resPessoal.value)
            ? resPessoal.value
            : [];

          listaPessoal.forEach((item) => {
            const dataIso = item?.data_evento || item?.dataEvento;
            if (!dataIso || !String(dataIso).startsWith(prefixoMes)) {
              return;
            }
            const horaInicio = item?.hora_inicio || item?.horaInicio || "";
            const ehClassroom =
              String(item?.origem || "").toUpperCase() === "CLASSROOM" ||
              String(item?.categoria || "").toUpperCase() === "CLASSROOM";

            if (ehClassroom) {
              const statusEntrega = String(
                item?.status_entrega ||
                  item?.statusEntrega ||
                  (item?.concluido ? "ENTREGUE" : "PENDENTE")
              ).toUpperCase();
              const materiaNome =
                item?.materia_nome || item?.materiaNome || null;
              const linkClassroom =
                item?.link_classroom || item?.linkClassroom || null;

              listaCombinada.push({
                id: `classroom-${item.id}`,
                titulo: item.titulo || "Atividade do Classroom",
                dataEvento: dataIso,
                tipoEvento: "CLASSROOM",
                camada: "CLASSROOM",
                origem: "CLASSROOM",
                ehClassroom: true,
                status: statusEntrega,
                concluido: statusEntrega === "ENTREGUE",
                cursoCodigo: materiaNome || "Classroom",
                cursoNome: materiaNome,
                materiaNome,
                linkClassroom,
                faixaHorarioCodigo: horaInicio
                  ? String(horaInicio).slice(0, 5)
                  : null,
              });
              return;
            }

            const estaConcluido = Boolean(item?.concluido);
            listaCombinada.push({
              id: `pessoal-${item.id}`,
              titulo: item.titulo || "Compromisso pessoal",
              dataEvento: dataIso,
              tipoEvento: item.categoria || "PESSOAL",
              categoria: item.categoria || "PESSOAL",
              camada: "CAMADA_4",
              origem: "PESSOAL",
              status: estaConcluido ? "CONCLUIDO" : "PENDENTE",
              concluido: estaConcluido,
              cursoCodigo: "Pessoal",
              cursoNome: null,
              faixaHorarioCodigo: horaInicio
                ? String(horaInicio).slice(0, 5)
                : null,
            });
          });
        }
      }

      const siglaProtecao = siglaRetornadaApi || siglaCursoEstudante;
      const listaProtegida = filtrarEventosSeguroParaEstudante(
        listaCombinada,
        ehEstudante,
        siglaProtecao,
        codigosCursosConhecidos
      );
      const listaVisivel = filtrarEventosPassadosAgenda(
        listaProtegida,
        ehEstudante,
        hojeIso
      );

      setEventos(listaVisivel);
    } catch (err) {
      setEventos([]);
      setErro(
        err?.message ||
          "Não foi possível carregar sua agenda acadêmica no momento."
      );
    } finally {
      setCarregando(false);
    }
  }, [
    ano,
    mes,
    cursoCodigoFiltro,
    filtroInicialResolvido,
    ehEstudante,
    ehDocente,
    siglaCursoEstudante,
    codigosCursosConhecidos,
    hojeIso,
  ]);

  useEffect(() => {
    carregarMinhaAgenda();
  }, [carregarMinhaAgenda]);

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

  const celulasMes = useMemo(() => gerarCelulasMes(ano, mes), [ano, mes]);
  const diasSemanaAtual = useMemo(
    () => gerarDiasSemanaDaData(diaSelecionado),
    [diaSelecionado]
  );

  const eventosFiltradosDocente = useMemo(() => {
    if (!ehDocente || filtroTipoDocente === "TODAS") {
      return eventos;
    }
    if (filtroTipoDocente === "AULAS") {
      return eventos.filter((evento) => ehSessaoAulaAgenda(evento));
    }
    if (filtroTipoDocente === "AVALIACOES") {
      return eventos.filter((evento) => ehProvaOuApresentacaoDocente(evento));
    }
    return eventos;
  }, [ehDocente, eventos, filtroTipoDocente]);

  const eventosPorDia = useMemo(() => {
    const mapa = new Map();
    eventosFiltradosDocente.forEach((evento) => {
      const data = evento?.dataEvento;
      if (!data) {
        return;
      }
      const lista = mapa.get(data) || [];
      lista.push(evento);
      mapa.set(data, lista);
    });
    return mapa;
  }, [eventosFiltradosDocente]);

  const eventosDoDia = useMemo(
    () => eventosPorDia.get(diaSelecionado) || [],
    [eventosPorDia, diaSelecionado]
  );

  const exibirLegendaPessoal = useMemo(
    () => !ehDocente || eventos.some((evento) => ehEventoEstudoOuPessoal(evento)),
    [ehDocente, eventos]
  );

  function tratarAlterarMesAno(novoMes, novoAno) {
    setMes(novoMes);
    setAno(novoAno);
  }

  function irParaHoje() {
    const agora = new Date();
    setAno(agora.getFullYear());
    setMes(agora.getMonth() + 1);
    setDiaSelecionado(obterHojeIso());
  }

  function tratarMudarModo(novoModo) {
    setModoVisao(novoModo);
  }

  function tratarSelecionarFiltroTipoDocente(novoFiltro) {
    setFiltroTipoDocente(novoFiltro);
  }

  function tratarSelecionarCursoFiltro(codigo) {
    setCursoCodigoFiltro(codigo);
  }

  function tratarSelecionarDia(dataIso) {
    setDiaSelecionado(dataIso);
  }

  function tratarAbrirAtalho(destinoView) {
    if (typeof onNavegar === "function") {
      onNavegar(destinoView);
    }
  }

  function tratarRecarregar() {
    carregarMinhaAgenda();
  }

  return (
    <div className="space-y-6">
      {/* Cabeçalho contextual da Minha Agenda */}
      <section className="flex flex-col gap-4 border-b border-[var(--border-subtle)] pb-5">
        <div>
          <p className="text-xs font-semibold text-[var(--color-primary)]">
            IFBA Campus Irecê · {rotuloPapel}
            {ehEstudante
              ? siglaCursoEstudante
                ? ` · ${siglaCursoEstudante}`
                : ""
              : cursoCodigoFiltro
              ? ` · ${cursoCodigoFiltro}`
              : ""}
          </p>
          <h1 className="mt-1 font-[var(--font-display)] text-2xl font-bold tracking-tight text-[var(--text-primary)] sm:text-3xl">
            Minha Agenda do IFBA
          </h1>
          <p className="mt-1 text-sm text-[var(--text-secondary)]">
            Visualize seus eventos institucionais, aulas, provas e compromissos
            em um único calendário sincronizado.
          </p>
        </div>

        {/* Legenda semântica padronizada: Aulas vs Provas / Entregas */}
        <div
          aria-label="Legenda de cores da agenda"
          className="flex flex-wrap items-center gap-2 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface)]/90 px-3.5 py-2.5 text-[12.5px] font-medium text-[var(--text-primary)] shadow-[var(--shadow-surface)]"
        >
          <span className="inline-flex items-center gap-2 whitespace-nowrap rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/80 px-2.5 py-1 leading-none">
            <span
              aria-hidden="true"
              className="h-2.5 w-2.5 shrink-0 rounded-full bg-[var(--agenda-cat-aula-confirmada)]"
            />
            <span>Aulas · Confirmadas</span>
          </span>
          <span className="inline-flex items-center gap-1.5 whitespace-nowrap rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/80 px-2.5 py-1 leading-none">
            <Clock
              aria-hidden="true"
              className="h-3 w-3 shrink-0 text-[var(--agenda-cat-aula-pendente)]"
            />
            <span>Aulas · Aguardando</span>
          </span>
          <span className="inline-flex items-center gap-2 whitespace-nowrap rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/80 px-2.5 py-1 leading-none">
            <span
              aria-hidden="true"
              className="h-2.5 w-2.5 shrink-0 rounded-full bg-[var(--agenda-cat-aula-assincrona)]"
            />
            <span>Aulas · Assíncronas</span>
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
          {exibirLegendaPessoal && (
            <span className="inline-flex items-center gap-2 whitespace-nowrap rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/80 px-2.5 py-1 leading-none">
              <span
                aria-hidden="true"
                className="h-2.5 w-2.5 shrink-0 rounded-full bg-[var(--agenda-cat-pessoal)]"
              />
              <span>Estudo / Pessoal</span>
            </span>
          )}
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
            <span>Aulas canceladas</span>
          </span>
          {ehEstudante && (
            <span className="sincronif-classroom-chip inline-flex items-center gap-1.5 whitespace-nowrap rounded-full px-2.5 py-1 leading-none">
              <BookOpen aria-hidden="true" className="h-3 w-3 shrink-0" />
              <span>Classroom</span>
            </span>
          )}
        </div>
      </section>

      {/* Controles da agenda (Mês, Visão Mensal/Semanal e Filtro de curso) */}
      <section className="flex flex-col gap-3 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4 shadow-[var(--shadow-surface)] md:flex-row md:items-center md:justify-between">
        <MonthYearPicker
          mes={mes}
          ano={ano}
          onChange={tratarAlterarMesAno}
          onHoje={irParaHoje}
        />

        <div className="flex flex-wrap items-center gap-2.5">
          {/* Alternador Mensal / Semanal */}
          <div
            role="group"
            aria-label="Modo de visualização do calendário"
            className="inline-flex items-center gap-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] p-1"
          >
            <button
              type="button"
              onClick={() => tratarMudarModo("mensal")}
              aria-pressed={modoVisao === "mensal"}
              className={`min-h-[34px] whitespace-nowrap rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors duration-150 ${
                modoVisao === "mensal"
                  ? "bg-[var(--color-primary)] text-[var(--text-on-primary)]"
                  : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
              }`}
            >
              Mensal
            </button>
            <button
              type="button"
              onClick={() => tratarMudarModo("semanal")}
              aria-pressed={modoVisao === "semanal"}
              className={`min-h-[34px] whitespace-nowrap rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors duration-150 ${
                modoVisao === "semanal"
                  ? "bg-[var(--color-primary)] text-[var(--text-on-primary)]"
                  : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
              }`}
            >
              Semanal
            </button>
          </div>

          {/* Seletor segmentado exclusivo do DOCENTE: Todas / Apenas Aulas / Provas e Apresentações */}
          {ehDocente && (
            <div
              role="group"
              aria-label="Filtrar agenda docente por tipo"
              className="inline-flex items-center gap-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] p-1"
            >
              {[
                { id: "TODAS", rotulo: "Todas" },
                { id: "AULAS", rotulo: "Apenas Aulas" },
                { id: "AVALIACOES", rotulo: "Provas e Apresentações" },
              ].map((opcao) => (
                <button
                  key={opcao.id}
                  type="button"
                  onClick={() => tratarSelecionarFiltroTipoDocente(opcao.id)}
                  aria-pressed={filtroTipoDocente === opcao.id}
                  className={`min-h-[34px] whitespace-nowrap rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors duration-150 cursor-pointer ${
                    filtroTipoDocente === opcao.id
                      ? "bg-[var(--color-primary)] text-[var(--text-on-primary)]"
                      : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
                  }`}
                >
                  {opcao.rotulo}
                </button>
              ))}
            </div>
          )}

          {/* Estudante: exibe selo discreto do curso; Docente/Coordenação/Admin: seletor de cursos */}
          {ehEstudante ? (
            siglaCursoEstudante && (
              <span
                aria-label={`Curso vinculado: ${siglaCursoEstudante}`}
                className="sincronif-student-course-chip inline-flex min-h-[38px] items-center gap-1.5 whitespace-nowrap rounded-xl border px-3 py-1.5 text-xs font-semibold"
              >
                <GraduationCap aria-hidden="true" className="h-3.5 w-3.5 shrink-0" />
                <span>{siglaCursoEstudante}</span>
              </span>
            )
          ) : (
            cursosPermitidosOpcoes.length > 1 && (
              <div
                role="group"
                aria-label="Filtrar agenda por curso"
                className="inline-flex items-center gap-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] p-1"
              >
                <button
                  type="button"
                  onClick={() => tratarSelecionarCursoFiltro("")}
                  aria-pressed={cursoCodigoFiltro === ""}
                  className={`min-h-[34px] whitespace-nowrap rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors duration-150 ${
                    cursoCodigoFiltro === ""
                      ? "bg-[var(--color-primary)] text-[var(--text-on-primary)]"
                      : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
                  }`}
                >
                  Todos
                </button>
                {cursosPermitidosOpcoes.map((curso) => (
                  <button
                    key={curso.codigo}
                    type="button"
                    onClick={() => tratarSelecionarCursoFiltro(curso.codigo)}
                    aria-pressed={cursoCodigoFiltro === curso.codigo}
                    className={`min-h-[34px] whitespace-nowrap rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors duration-150 ${
                      cursoCodigoFiltro === curso.codigo
                        ? "bg-[var(--color-primary)] text-[var(--text-on-primary)]"
                        : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
                    }`}
                  >
                    {curso.rotulo}
                  </button>
                ))}
              </div>
            )
          )}

          <button
            type="button"
            onClick={tratarRecarregar}
            disabled={carregando}
            aria-label="Atualizar minha agenda"
            className="inline-flex min-h-[40px] items-center gap-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-2 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-alt)] disabled:opacity-60"
          >
            <RefreshCw
              aria-hidden="true"
              className={`h-3.5 w-3.5 ${carregando ? "animate-spin" : ""}`}
            />
            <span className="hidden sm:inline">Atualizar</span>
          </button>
        </div>
      </section>

      {erro && (
        <div
          role="alert"
          className="flex flex-col items-start justify-between gap-3 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] p-4 text-sm text-[var(--text-primary)] sm:flex-row sm:items-center"
        >
          <div className="flex items-start gap-2.5">
            <AlertTriangle
              aria-hidden="true"
              className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-danger)]"
            />
            <span>{erro}</span>
          </div>
          <button
            type="button"
            onClick={tratarRecarregar}
            className="inline-flex min-h-[36px] shrink-0 items-center rounded-lg border border-[var(--color-danger)] bg-[var(--bg-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--text-primary)]"
          >
            Tentar novamente
          </button>
        </div>
      )}

      {/* Grade do calendário + Eventos do dia */}
      <section className="grid grid-cols-1 items-start gap-6 lg:grid-cols-12">
        <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4 shadow-[var(--shadow-surface)] sm:p-5 lg:col-span-8">
          {modoVisao === "mensal" ? (
            <>
              <div className="sincronif-calendar-grid text-center text-xs font-semibold text-[var(--text-muted)]">
                {DIAS_SEMANA.map((diaNome) => (
                  <div key={diaNome} className="py-1.5">
                    {diaNome}
                  </div>
                ))}
              </div>

              {carregando ? (
                <div className="sincronif-calendar-grid mt-1">
                  {Array.from({ length: 35 }).map((_, indice) => (
                    <div
                      key={indice}
                      className="h-20 animate-pulse rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] sm:h-24"
                    />
                  ))}
                </div>
              ) : (
                <div className="sincronif-calendar-grid mt-1">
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
                    const selecionado = celula.iso === diaSelecionado;
                    const ehHoje = celula.iso === hojeIso;

                    return (
                      <button
                        key={celula.iso}
                        type="button"
                        onClick={() => tratarSelecionarDia(celula.iso)}
                        aria-pressed={selecionado}
                        aria-label={`${celula.dia} de ${MESES_PT_BR[mes - 1]}, ${listaDia.length} eventos`}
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

                        <div className="flex flex-col gap-1 overflow-hidden">
                          <div className="flex flex-wrap items-center gap-1 sm:hidden">
                            {listaDia.slice(0, 4).map((evento) => {
                              const cat = classificarEventoAgenda(
                                evento,
                                ehDocente
                              );
                              return (
                                <span
                                  key={evento.id}
                                  aria-hidden="true"
                                  className={`h-2 w-2 rounded-xs ${cat.classeMarcador}`}
                                />
                              );
                            })}
                          </div>

                          <div className="hidden sm:flex sm:flex-col sm:gap-1">
                            {listaDia.slice(0, 2).map((evento) => {
                              const cat = classificarEventoAgenda(
                                evento,
                                ehDocente
                              );
                              const atrasada = ehItemAtrasadoPendente(
                                evento,
                                hojeIso
                              );
                              if (evento.ehClassroom) {
                                return (
                                  <span
                                    key={evento.id}
                                    title={`${atrasada ? "[Atrasada] " : ""}Atividade · ${evento.materiaNome ? `${evento.materiaNome} — ` : ""}${evento.titulo}`}
                                    className="sincronif-classroom-chip flex items-center gap-1 truncate rounded px-1.5 py-0.5 text-[11px] font-medium"
                                  >
                                    <BookOpen
                                      aria-hidden="true"
                                      className="h-3 w-3 shrink-0"
                                    />
                                    <span className="truncate">
                                      {formatarRotuloCompactoClassroom(evento)}
                                    </span>
                                    {atrasada && (
                                      <span
                                        aria-label="Atrasada"
                                        className="ml-auto h-1.5 w-1.5 shrink-0 rounded-full bg-[#DC2626]"
                                      />
                                    )}
                                  </span>
                                );
                              }
                              const ehDaConjunto =
                                cat.chave === "evento_da" &&
                                cat.escopoDa === "CONJUNTO";
                              const ehAvaliacaoDocente = Boolean(
                                cat.ehAvaliacaoDocente
                              );
                              const ehAulaCancelada =
                                cat.chave === "aula_cancelada";
                              return (
                                <span
                                  key={evento.id}
                                  title={`${atrasada ? "[Atrasada] " : ""}${cat.rotulo} — ${evento.titulo}`}
                                  className={`flex items-center gap-1.5 truncate rounded px-1 py-0.5 text-[11px] font-medium ${
                                    ehAulaCancelada
                                      ? `${cat.classeTexto} border border-[var(--agenda-cat-aula-cancelada-border)]`
                                      : `text-[var(--text-primary)] ${
                                          ehDaConjunto
                                            ? "border-[1.5px] border-[var(--da-conjunto-borda-grade)]"
                                            : ehAvaliacaoDocente
                                            ? "border border-[var(--agenda-cat-alerta)]"
                                            : ""
                                        }`
                                  } ${cat.classeFundo}`}
                                >
                                  {ehAvaliacaoDocente ? (
                                    <FileText
                                      aria-hidden="true"
                                      className={`h-3 w-3 shrink-0 ${cat.classeTexto}`}
                                    />
                                  ) : cat.iconeRelogio ? (
                                    <Clock
                                      aria-hidden="true"
                                      className={`h-3 w-3 shrink-0 ${cat.classeTexto}`}
                                    />
                                  ) : (
                                    <span
                                      aria-hidden="true"
                                      className={`h-2 w-2 shrink-0 rounded-xs ${cat.classeMarcador}`}
                                    />
                                  )}
                                  {ehAulaCancelada && (
                                    <span className="shrink-0 text-[9.5px] font-bold">
                                      Cancelada
                                    </span>
                                  )}
                                  {ehAvaliacaoDocente && cat.tagAvaliacao && (
                                    <span
                                      className={`shrink-0 text-[9.5px] font-bold ${cat.classeTexto}`}
                                    >
                                      {cat.tagAvaliacao}
                                    </span>
                                  )}
                                  {cat.chave === "evento_da" &&
                                    cat.rotuloBloquinho && (
                                      <span
                                        className={`shrink-0 text-[9.5px] font-bold ${cat.classeTexto}`}
                                      >
                                        {cat.rotuloBloquinho}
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
                                  {atrasada && (
                                    <span
                                      aria-label="Atrasada"
                                      className="ml-auto h-1.5 w-1.5 shrink-0 rounded-full bg-[#DC2626]"
                                    />
                                  )}
                                </span>
                              );
                            })}
                            {listaDia.length > 2 && (
                              <span className="px-1 text-[10px] font-medium text-[var(--text-muted)]">
                                +{listaDia.length - 2} mais
                              </span>
                            )}
                          </div>
                        </div>
                      </button>
                    );
                  })}
                </div>
              )}
            </>
          ) : (
            /* Visão Semanal */
            <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-7">
              {diasSemanaAtual.map((dia) => {
                const listaDia = eventosPorDia.get(dia.iso) || [];
                const selecionado = dia.iso === diaSelecionado;
                const ehHoje = dia.iso === hojeIso;

                return (
                  <button
                    key={dia.iso}
                    type="button"
                    onClick={() => tratarSelecionarDia(dia.iso)}
                    aria-pressed={selecionado}
                    className={`flex min-h-[140px] flex-col rounded-xl border p-2.5 text-left transition-colors duration-150 ${
                      selecionado
                        ? "border-[var(--color-primary)] bg-[var(--color-sage-soft)]"
                        : "border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-alt)]"
                    }`}
                  >
                    <div className="flex items-center justify-between border-b border-[var(--border-subtle)] pb-2">
                      <span className="text-xs font-semibold text-[var(--text-muted)]">
                        {dia.diaSemanaRotulo}
                      </span>
                      <span
                        className={`inline-flex h-6 w-6 items-center justify-center rounded-md text-xs font-bold tabular-nums ${
                          ehHoje
                            ? "bg-[var(--color-primary)] text-[var(--text-on-primary)]"
                            : "text-[var(--text-primary)]"
                        }`}
                      >
                        {dia.dia}
                      </span>
                    </div>

                    <div className="mt-2 flex flex-1 flex-col gap-1.5">
                      {listaDia.length === 0 ? (
                        <span className="text-[11px] text-[var(--text-muted)]">
                          Livre
                        </span>
                      ) : (
                        listaDia.slice(0, 3).map((evento) => {
                          const cat = classificarEventoAgenda(
                            evento,
                            ehDocente
                          );
                          const atrasada = ehItemAtrasadoPendente(
                            evento,
                            hojeIso
                          );
                          if (evento.ehClassroom) {
                            return (
                              <span
                                key={evento.id}
                                title={`${atrasada ? "[Atrasada] " : ""}Atividade · ${evento.materiaNome ? `${evento.materiaNome} — ` : ""}${evento.titulo}`}
                                className="sincronif-classroom-chip flex items-center gap-1 truncate rounded px-1.5 py-1 text-[11px] font-medium"
                              >
                                <BookOpen
                                  aria-hidden="true"
                                  className="h-3 w-3 shrink-0"
                                />
                                <span className="truncate">
                                  {formatarRotuloCompactoClassroom(evento)}
                                </span>
                                {atrasada && (
                                  <span
                                    aria-label="Atrasada"
                                    className="ml-auto h-1.5 w-1.5 shrink-0 rounded-full bg-[#DC2626]"
                                  />
                                )}
                              </span>
                            );
                          }
                          const ehDaConjunto =
                            cat.chave === "evento_da" &&
                            cat.escopoDa === "CONJUNTO";
                          const ehAvaliacaoDocente = Boolean(
                            cat.ehAvaliacaoDocente
                          );
                          const ehAulaCancelada =
                            cat.chave === "aula_cancelada";
                          return (
                            <span
                              key={evento.id}
                              title={`${atrasada ? "[Atrasada] " : ""}${cat.rotulo} — ${evento.titulo}`}
                              className={`flex items-center gap-1.5 truncate rounded px-1.5 py-1 text-[11px] font-medium ${
                                ehAulaCancelada
                                  ? `${cat.classeTexto} border border-[var(--agenda-cat-aula-cancelada-border)]`
                                  : `text-[var(--text-primary)] ${
                                      ehDaConjunto
                                        ? "border-[1.5px] border-[var(--da-conjunto-borda-grade)]"
                                        : ehAvaliacaoDocente
                                        ? "border border-[var(--agenda-cat-alerta)]"
                                        : ""
                                    }`
                              } ${cat.classeFundo}`}
                            >
                              {ehAvaliacaoDocente ? (
                                <FileText
                                  aria-hidden="true"
                                  className={`h-3 w-3 shrink-0 ${cat.classeTexto}`}
                                />
                              ) : cat.iconeRelogio ? (
                                <Clock
                                  aria-hidden="true"
                                  className={`h-3 w-3 shrink-0 ${cat.classeTexto}`}
                                />
                              ) : (
                                <span
                                  aria-hidden="true"
                                  className={`h-2 w-2 shrink-0 rounded-xs ${cat.classeMarcador}`}
                                />
                              )}
                              {ehAulaCancelada && (
                                <span className="shrink-0 text-[9.5px] font-bold">
                                  Cancelada
                                </span>
                              )}
                              {ehAvaliacaoDocente && cat.tagAvaliacao && (
                                <span
                                  className={`shrink-0 text-[9.5px] font-bold ${cat.classeTexto}`}
                                >
                                  {cat.tagAvaliacao}
                                </span>
                              )}
                              {cat.chave === "evento_da" &&
                                cat.rotuloBloquinho && (
                                  <span
                                    className={`shrink-0 text-[9.5px] font-bold ${cat.classeTexto}`}
                                  >
                                    {cat.rotuloBloquinho}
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
                              {atrasada && (
                                <span
                                  aria-label="Atrasada"
                                  className="ml-auto h-1.5 w-1.5 shrink-0 rounded-full bg-[#DC2626]"
                                />
                              )}
                            </span>
                          );
                        })
                      )}
                      {listaDia.length > 3 && (
                        <span className="text-[10px] font-medium text-[var(--text-muted)]">
                          +{listaDia.length - 3} mais
                        </span>
                      )}
                    </div>
                  </button>
                );
              })}
            </div>
          )}
        </div>

        {/* Painel de eventos do dia selecionado */}
        <aside
          aria-label="Eventos do dia selecionado"
          className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)] lg:col-span-4"
        >
          <div className="border-b border-[var(--border-subtle)] pb-3.5">
            <div className="flex items-center gap-2 text-xs font-semibold text-[var(--color-primary)]">
              <CalendarDays aria-hidden="true" className="h-4 w-4" />
              <span>Eventos do dia</span>
            </div>
            <h2 className="mt-1 font-[var(--font-display)] text-lg font-bold capitalize text-[var(--text-primary)]">
              {formatarDataPorExtenso(diaSelecionado)}
            </h2>
            <p className="mt-0.5 text-xs tabular-nums text-[var(--text-muted)]">
              {eventosDoDia.length}{" "}
              {eventosDoDia.length === 1
                ? "evento programado"
                : "eventos programados"}
            </p>
          </div>

          {carregando ? (
            <div className="mt-4 space-y-3">
              {[1, 2, 3].map((item) => (
                <div
                  key={item}
                  className="h-18 animate-pulse rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]"
                />
              ))}
            </div>
          ) : eventosDoDia.length === 0 ? (
            <p className="mt-5 text-sm text-[var(--text-secondary)]">
              Nenhum evento registrado nesta data para o filtro atual.
            </p>
          ) : (
            <ul className="mt-4 space-y-3">
              {eventosDoDia.map((evento) => {
                const cat = classificarEventoAgenda(evento, ehDocente);
                const atrasada = ehItemAtrasadoPendente(evento, hojeIso);
                const rotuloOrigem =
                  ROTULOS_ORIGEM[evento.camada] || "Agenda";
                const statusNorm = normalizarTextoAgenda(evento.status);
                const rotuloStatus =
                  ROTULOS_STATUS[evento.status] || "Confirmado";
                const linkClassroomSeguro = evento.ehClassroom
                  ? obterUrlExternaSegura(evento.linkClassroom)
                  : null;

                if (evento.ehClassroom) {
                  const ehEntregue = statusNorm === "ENTREGUE";
                  return (
                    <li
                      key={evento.id}
                      className="sincronif-classroom-detail-card rounded-xl p-3.5 transition-colors duration-150"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                        <div className="flex flex-wrap items-center gap-1.5">
                          <span className="sincronif-classroom-badge inline-flex items-center gap-1 rounded-md px-2 py-0.5 text-[11px] font-semibold leading-none">
                            <BookOpen
                              aria-hidden="true"
                              className="h-3 w-3 shrink-0"
                            />
                            <span>Google Classroom</span>
                          </span>
                          <span className="sincronif-classroom-atividade-badge inline-flex items-center rounded-full px-2 py-0.5 text-[11px] font-semibold leading-none">
                            Atividade
                          </span>
                          <span
                            className={`inline-flex items-center rounded-full px-2 py-0.5 text-[11px] font-semibold leading-none ${
                              ehEntregue
                                ? "sincronif-classroom-status-entregue"
                                : "sincronif-classroom-status-pendente"
                            }`}
                          >
                            {ehEntregue ? "Entregue" : "Pendente"}
                          </span>
                          {atrasada && (
                            <span className="sincronif-badge-atrasada inline-flex items-center rounded-full px-2 py-0.5 text-[11px] font-semibold leading-none">
                              Atrasada
                            </span>
                          )}
                        </div>

                        {evento.faixaHorarioCodigo && (
                          <span className="inline-flex items-center gap-1 font-[var(--font-mono)] text-[11px] font-medium tabular-nums text-[var(--text-muted)]">
                            <Clock aria-hidden="true" className="h-3.5 w-3.5" />
                            <span>{evento.faixaHorarioCodigo}</span>
                          </span>
                        )}
                      </div>

                      <h3 className="mt-2 font-[var(--font-display)] text-sm font-bold text-[var(--text-primary)]">
                        {evento.titulo}
                      </h3>

                      {(evento.materiaNome || evento.cursoCodigo) && (
                        <p className="mt-1 text-xs font-medium text-[var(--text-secondary)]">
                          {evento.materiaNome || evento.cursoCodigo}
                        </p>
                      )}

                      {linkClassroomSeguro && (
                        <div className="mt-2.5">
                          <a
                            href={linkClassroomSeguro}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="sincronif-classroom-link inline-flex items-center gap-1.5 text-xs font-semibold hover:underline"
                          >
                            <span>Abrir no Classroom</span>
                            <ExternalLink
                              aria-hidden="true"
                              className="h-3.5 w-3.5 shrink-0"
                            />
                          </a>
                        </div>
                      )}
                    </li>
                  );
                }

                const ehEventoDa = cat.chave === "evento_da";
                const ehDaConjunto = ehEventoDa && cat.escopoDa === "CONJUNTO";
                const ehAvaliacaoDocente = Boolean(cat.ehAvaliacaoDocente);
                const ehAvaliacaoOuAlerta =
                  ehAvaliacaoDocente || cat.chave === "alerta";
                const disciplinaRotulo = obterRotuloDisciplinaAgenda(evento);
                const rotuloOrigemCard = ehAvaliacaoOuAlerta
                  ? "Avaliação"
                  : rotuloOrigem;
                const ehAulaCancelada = cat.chave === "aula_cancelada";
                const comentarioDocenteCancelamento = ehAulaCancelada
                  ? String(
                      evento.comentarioDocente ||
                        evento.comentario_docente ||
                        evento.descricao ||
                        ""
                    ).trim()
                  : "";
                const ehAulaDocente = ehDocente && ehSessaoAulaAgenda(evento);
                const aulaImpactadaRaw =
                  evento.aulaImpactada ?? evento.aula_impactada;
                const aulaImpactadaDocente =
                  ehAulaDocente &&
                  !ehAulaCancelada &&
                  typeof aulaImpactadaRaw === "boolean"
                    ? aulaImpactadaRaw
                    : null;
                const motivoImpactoDocente =
                  evento.motivoImpacto || evento.motivo_impacto || "";

                return (
                  <li
                    key={evento.id}
                    className={`rounded-xl p-3.5 transition-colors duration-150 ${
                      ehAulaCancelada
                        ? "border border-[var(--agenda-cat-aula-cancelada-border)] border-l-4 border-l-[var(--agenda-cat-aula-cancelada)] bg-[var(--agenda-cat-aula-cancelada-soft)]/45"
                        : ehDaConjunto
                        ? "bg-[var(--bg-surface)] border-[1.5px] border-[var(--da-conjunto-borda-suave)] border-l-4 border-l-[var(--da-conjunto-borda-forte)]"
                        : ehAvaliacaoOuAlerta
                        ? "border border-[var(--agenda-cat-alerta)] bg-[var(--agenda-cat-alerta-soft)]/55"
                        : "bg-[var(--bg-surface)] border border-[var(--border-subtle)]"
                    }`}
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                      <div className="flex flex-wrap items-center gap-1.5">
                        <span
                          className={`inline-flex items-center gap-1.5 font-semibold ${
                            cat.classeTexto || "text-[var(--text-primary)]"
                          }`}
                        >
                          {ehAvaliacaoDocente ? (
                            <FileText
                              aria-hidden="true"
                              className={`h-3.5 w-3.5 shrink-0 ${cat.classeTexto}`}
                            />
                          ) : cat.iconeRelogio ? (
                            <Clock
                              aria-hidden="true"
                              className={`h-3.5 w-3.5 shrink-0 ${cat.classeTexto}`}
                            />
                          ) : (
                            <span
                              aria-hidden="true"
                              className={`h-2.5 w-2.5 shrink-0 rounded-xs ${cat.classeMarcador}`}
                            />
                          )}
                          <span>{cat.rotulo}</span>
                        </span>
                        {atrasada && (
                          <span className="sincronif-badge-atrasada inline-flex items-center rounded-full px-2 py-0.5 text-[11px] font-semibold leading-none">
                            Atrasada
                          </span>
                        )}
                      </div>

                      {evento.faixaHorarioCodigo && (
                        <span className="inline-flex items-center gap-1 font-[var(--font-mono)] text-[11px] font-medium tabular-nums text-[var(--text-muted)]">
                          <Clock aria-hidden="true" className="h-3.5 w-3.5" />
                          <span>{evento.faixaHorarioCodigo}</span>
                        </span>
                      )}
                    </div>

                    <h3 className="mt-1.5 font-[var(--font-display)] text-sm font-bold text-[var(--text-primary)]">
                      {evento.titulo}
                    </h3>

                    {disciplinaRotulo && (
                      <p className="mt-1 text-xs font-semibold text-[var(--text-secondary)]">
                        {disciplinaRotulo}
                      </p>
                    )}

                    <div className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs text-[var(--text-muted)]">
                      {ehEventoDa ? (
                        <>
                          <span>{cat.subtituloPrefixo}</span>
                          <span aria-hidden="true">·</span>
                          <span>{rotuloStatus}</span>
                        </>
                      ) : (
                        <>
                          <span>{rotuloOrigemCard}</span>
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

                    {comentarioDocenteCancelamento && (
                      <p className="mt-2 rounded-lg border border-[var(--agenda-cat-aula-cancelada-border)] bg-[var(--agenda-cat-aula-cancelada-soft)]/70 px-2.5 py-1.5 text-xs text-[var(--agenda-cat-aula-cancelada-text)]">
                        <span className="font-semibold">Motivo do docente:</span>{" "}
                        {comentarioDocenteCancelamento}
                      </p>
                    )}

                    {aulaImpactadaDocente !== null && (
                      <div className="mt-2 space-y-1">
                        {aulaImpactadaDocente ? (
                          <>
                            <span className="inline-flex items-center gap-1.5 rounded-md border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-2 py-0.5 text-[11px] font-semibold text-[var(--text-primary)]">
                              <AlertTriangle
                                aria-hidden="true"
                                className="h-3 w-3 shrink-0 text-[var(--color-danger)]"
                              />
                              <span>Aula impactada</span>
                            </span>
                            {motivoImpactoDocente && (
                              <p className="text-xs text-[var(--text-secondary)]">
                                {motivoImpactoDocente}
                              </p>
                            )}
                          </>
                        ) : (
                          <span className="inline-flex items-center gap-1.5 rounded-md border border-[var(--color-success)] bg-[var(--color-success-soft)] px-2 py-0.5 text-[11px] font-medium text-[var(--text-primary)]">
                            <CheckCircle2
                              aria-hidden="true"
                              className="h-3 w-3 shrink-0 text-[var(--color-success)]"
                            />
                            <span>Sem impacto previsto</span>
                          </span>
                        )}
                      </div>
                    )}
                  </li>
                );
              })}
            </ul>
          )}
        </aside>
      </section>

      {/* Atalhos rápidos contextuais do papel */}
      <section aria-labelledby="titulo-atalhos-papel" className="pt-2">
        <div className="mb-3 flex items-center justify-between gap-2">
          <h2
            id="titulo-atalhos-papel"
            className="font-[var(--font-display)] text-base font-bold text-[var(--text-primary)]"
          >
            Atalhos rápidos para {rotuloPapel}
          </h2>
        </div>

        <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
          {atalhosRapidos.map((atalho) => {
            const Icone = atalho.icone;
            return (
              <button
                key={atalho.id}
                type="button"
                onClick={() => tratarAbrirAtalho(atalho.destinoView)}
                className="group flex flex-col justify-between rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 text-left shadow-[var(--shadow-surface)] transition-colors duration-150 hover:border-[var(--color-primary)] hover:bg-[var(--bg-surface-alt)]"
              >
                <div>
                  <span
                    aria-hidden="true"
                    className="inline-flex h-10 w-10 items-center justify-center rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] text-[var(--color-primary)]"
                  >
                    <Icone className="h-5 w-5" />
                  </span>
                  <h3 className="mt-4 font-[var(--font-display)] text-base font-bold text-[var(--text-primary)]">
                    {atalho.titulo}
                  </h3>
                  <p className="mt-1.5 text-sm text-[var(--text-secondary)]">
                    {atalho.descricao}
                  </p>
                </div>

                <span className="mt-4 inline-flex items-center gap-1.5 text-xs font-semibold text-[var(--color-primary)]">
                  <span>Acessar</span>
                  <ArrowRight
                    aria-hidden="true"
                    className="h-3.5 w-3.5 transition-transform duration-150 group-hover:translate-x-0.5"
                  />
                </span>
              </button>
            );
          })}
        </div>
      </section>
    </div>
  );
}
