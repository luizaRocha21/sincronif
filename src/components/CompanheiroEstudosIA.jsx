import { useEffect, useMemo, useRef, useState } from "react";
import {
  AlertCircle,
  Bookmark,
  BookmarkCheck,
  BookOpen,
  CalendarClock,
  CalendarDays,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  ClipboardCheck,
  Clock,
  FileText,
  Loader2,
  Paperclip,
  Printer,
  RotateCcw,
  Save,
  Sparkles,
  Trash2,
  Upload,
  X,
} from "lucide-react";
import { useAuth } from "./AuthContext.jsx";
import ConfirmDeleteModal from "./ConfirmDeleteModal.jsx";
import {
  excluirEstudoIa,
  listarEstudosSalvosIa,
  listarMinhasMatriculas,
  listarMinhasOfertasDisciplina,
  salvarEstudoIa,
  sanitizarMensagemErro,
  uploadMaterialManualIA,
  verificarSessaoExpiradaResposta,
} from "../services/api.js";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

function normalizarListaOfertasEstudante(bruto) {
  const itens = Array.isArray(bruto)
    ? bruto
    : Array.isArray(bruto?.content)
    ? bruto.content
    : [];
  const vistos = new Set();
  const resultado = [];

  itens.forEach((item) => {
    const ofertaDisciplinaId =
      item?.ofertaDisciplinaId ??
      item?.oferta_disciplina_id ??
      item?.ofertaId ??
      item?.id;
    if (ofertaDisciplinaId === undefined || ofertaDisciplinaId === null) {
      return;
    }
    const chave = String(ofertaDisciplinaId);
    if (vistos.has(chave)) {
      return;
    }
    vistos.add(chave);

    const codigoDisciplina = String(
      item?.codigoDisciplina ??
        item?.codigo_disciplina ??
        item?.disciplinaCodigo ??
        item?.disciplina_codigo ??
        item?.disciplinaSigla ??
        item?.disciplina_sigla ??
        item?.sigla ??
        ""
    ).trim();

    const nomeDisciplina = String(
      item?.nomeDisciplina ??
        item?.nome_disciplina ??
        item?.disciplinaNome ??
        item?.disciplina_nome ??
        item?.nome ??
        ""
    ).trim();

    const diarioSuap = String(
      item?.diarioSuap ?? item?.diario_suap ?? item?.codigoDiarioSuap ?? ""
    ).trim();

    const rotulo =
      codigoDisciplina && nomeDisciplina
        ? `${codigoDisciplina} — ${nomeDisciplina}`
        : nomeDisciplina
        ? nomeDisciplina
        : diarioSuap
        ? `Diário ${diarioSuap}`
        : `Disciplina #${ofertaDisciplinaId}`;

    resultado.push({
      ofertaDisciplinaId,
      codigoDisciplina,
      nomeDisciplina,
      diarioSuap,
      rotulo,
    });
  });

  return resultado;
}

function hojeIso() {
  return new Date().toISOString().slice(0, 10);
}

function formatarHoraCurta(hora) {
  return hora ? String(hora).slice(0, 5) : "";
}

function normalizarGabarito(texto) {
  return String(texto || "")
    .trim()
    .toUpperCase()
    .replace(/^([A-E])\s*[\)\.\-:]?.*$/, "$1");
}

function alternativaCorrespondeGabarito(alternativa, gabarito) {
  const alt = String(alternativa || "").trim();
  const gab = String(gabarito || "").trim();
  if (!alt || !gab) {
    return false;
  }
  if (alt.toUpperCase() === gab.toUpperCase()) {
    return true;
  }
  const letraAlt = normalizarGabarito(alt);
  const letraGab = normalizarGabarito(gab);
  return letraAlt.length === 1 && letraAlt === letraGab;
}

const ROTULOS_PRIORIDADE = {
  ALTA: "Alta",
  MEDIA: "Média",
  BAIXA: "Baixa",
};

const ROTULOS_TIPO_MATERIAL = {
  PDF: "PDF",
  SLIDE: "Slide",
  SLIDES: "Slides",
  LISTA_EXERCICIOS: "Lista de exercícios",
  ATIVIDADE: "Atividade",
  PROVA_ANTERIOR: "Prova anterior",
  RESUMO: "Resumo",
  LINK: "Link",
  VIDEO: "Vídeo",
  MATERIAL_MANUAL_ESTUDANTE: "Material da aula",
  TEXTO_MANUAL_ESTUDANTE: "Texto da aula",
  PDF_MANUAL_ESTUDANTE: "PDF da aula",
  PDF_MANUAL_GEMINI_FILE: "PDF da aula",
  OUTRO: "Material",
};

const ROTULOS_TIPO_QUESTAO = {
  OBJETIVA: "Objetiva",
  DISCURSIVA: "Discursiva",
  MULTIPLA_ESCOLHA: "Múltipla escolha",
  VERDADEIRO_FALSO: "Verdadeiro ou Falso",
};

const ROTULOS_DIFICULDADE = {
  FACIL: "Fácil",
  MEDIO: "Médio",
  MEDIA: "Média",
  DIFICIL: "Difícil",
};

function formatarPrioridade(valor) {
  return ROTULOS_PRIORIDADE[valor] || "Média";
}

const LIMITE_BYTES_MATERIAL_MANUAL = 30 * 1024 * 1024;
const EXTENSOES_MATERIAL_MANUAL = [".pdf", ".txt", ".md"];

const TONS_FALLBACK_DISCIPLINA = [
  "royal",
  "emerald",
  "purple",
  "amber",
  "pink",
  "indigo",
  "teal",
];

const DISCIPLINAS_CONHECIDAS_PALAVRAS = [
  { regex: /\bPRG04\b|PROGRAMACAO WEB/i, rotulo: "PRG04 · Programação Web", chave: "PRG04" },
  { regex: /\bSGT04\b/i, rotulo: "SGT04", chave: "SGT04" },
  { regex: /\bSGT05\b/i, rotulo: "SGT05", chave: "SGT05" },
  { regex: /\bDIV06\b/i, rotulo: "DIV06", chave: "DIV06" },
  { regex: /\bECS01\b/i, rotulo: "ECS01", chave: "ECS01" },
  {
    regex: /ENGENHARIA DE SOFTWARE|\bESW\b/i,
    rotulo: "Engenharia de Software",
    chave: "ENGENHARIA DE SOFTWARE",
  },
  {
    regex: /TOPICOS\s+(ESPECIAIS\s+)?EM\s+TI\b/i,
    rotulo: "Tópicos em TI",
    chave: "TOPICOS EM TI",
  },
  {
    regex: /BANCO DE DADOS|\bBD\d*\b/i,
    rotulo: "Banco de Dados",
    chave: "BANCO DE DADOS",
  },
  {
    regex: /REDES DE COMPUTADORES/i,
    rotulo: "Redes de Computadores",
    chave: "REDES DE COMPUTADORES",
  },
  {
    regex: /SISTEMAS OPERACIONAIS/i,
    rotulo: "Sistemas Operacionais",
    chave: "SISTEMAS OPERACIONAIS",
  },
  {
    regex: /ESTRUTURAS? DE DADOS/i,
    rotulo: "Estruturas de Dados",
    chave: "ESTRUTURAS DE DADOS",
  },
  {
    regex: /QUALIDADE DE SOFTWARE/i,
    rotulo: "Qualidade de Software",
    chave: "QUALIDADE DE SOFTWARE",
  },
  {
    regex: /GESTAO DE PROJETOS/i,
    rotulo: "Gestão de Projetos",
    chave: "GESTAO DE PROJETOS",
  },
];

const PREFIXOS_GENERICOS_BLOCO = new Set([
  "REVISAO",
  "ESTUDO",
  "ESTUDAR",
  "ESTUDO GERAL",
  "BLOCO",
  "BLOCO DE ESTUDO",
  "SESSAO",
  "SESSAO DE ESTUDO",
  "LEITURA",
  "PRATICA",
  "SIMULADO",
  "EXERCICIOS",
  "TAREFA",
  "FOCO",
  "SEMANA",
  "ATIVIDADE",
]);

function normalizarChaveDisciplina(texto) {
  return String(texto || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .trim()
    .toUpperCase();
}

function resolverTomCorDisciplina(chaveDisciplina) {
  const norm = normalizarChaveDisciplina(chaveDisciplina);
  if (!norm || norm === "ESTUDO_GERAL" || norm === "ESTUDO GERAL") {
    return "slate";
  }
  if (norm.includes("PRG04") || norm.includes("PROGRAMACAO WEB")) {
    return "royal";
  }
  if (norm.includes("SGT04")) {
    return "emerald";
  }
  if (norm.includes("SGT05")) {
    return "purple";
  }
  if (norm.includes("DIV06")) {
    return "amber";
  }
  if (norm.includes("ECS01")) {
    return "pink";
  }
  if (norm.includes("ENGENHARIA DE SOFTWARE") || norm.includes("ESW")) {
    return "indigo";
  }
  if (norm.includes("TOPICOS EM TI") || norm.includes("TOPICOS ESPECIAIS EM TI")) {
    return "teal";
  }

  let hash = 0;
  for (let i = 0; i < norm.length; i += 1) {
    hash = (hash * 31 + norm.charCodeAt(i)) >>> 0;
  }
  return TONS_FALLBACK_DISCIPLINA[hash % TONS_FALLBACK_DISCIPLINA.length];
}

function formatarDiaSemanaCurtoComData(dataIso) {
  if (!dataIso) {
    return "Data a definir";
  }
  const [anoStr, mesStr, diaStr] = String(dataIso).split("-");
  const data = new Date(Number(anoStr), Number(mesStr) - 1, Number(diaStr));
  if (Number.isNaN(data.getTime())) {
    return dataIso;
  }
  const diaSemana = new Intl.DateTimeFormat("pt-BR", {
    weekday: "long",
  }).format(data);
  const diaSemanaCap = diaSemana
    ? diaSemana.charAt(0).toUpperCase() + diaSemana.slice(1)
    : "";
  const dd = String(data.getDate()).padStart(2, "0");
  const mm = String(data.getMonth() + 1).padStart(2, "0");
  return `${diaSemanaCap} · ${dd}/${mm}`;
}

function extrairPrioridadeDaDescricao(descricao) {
  const match = String(descricao || "").match(/Prioridade:\s*(ALTA|MEDIA|MÉDIA|BAIXA)/i);
  if (!match) {
    return null;
  }
  const val = normalizarChaveDisciplina(match[1]);
  if (val === "ALTA" || val === "MEDIA" || val === "BAIXA") {
    return val;
  }
  return null;
}

function formatarMetaOferta(oferta) {
  const rotulo =
    oferta.codigoDisciplina && oferta.nomeDisciplina
      ? `${oferta.codigoDisciplina} · ${oferta.nomeDisciplina}`
      : oferta.nomeDisciplina || oferta.codigoDisciplina || oferta.rotulo;
  const chaveCor = normalizarChaveDisciplina(
    oferta.codigoDisciplina || oferta.nomeDisciplina || oferta.rotulo
  );
  return { rotulo, chaveCor };
}

function localizarOfertaPorTexto(texto, ofertas) {
  const norm = normalizarChaveDisciplina(texto);
  if (!norm || !Array.isArray(ofertas) || ofertas.length === 0) {
    return null;
  }
  for (const oferta of ofertas) {
    const cod = normalizarChaveDisciplina(oferta.codigoDisciplina);
    const nome = normalizarChaveDisciplina(oferta.nomeDisciplina);
    if (cod && cod.length >= 3 && new RegExp(`\\b${cod.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")}\\b`).test(norm)) {
      return oferta;
    }
    if (nome && nome.length >= 4 && norm.includes(nome)) {
      return oferta;
    }
  }
  return null;
}

function resolverMetadadosDisciplinaBloco(bloco, ofertasPorId, ofertas = []) {
  const ofertaDireta =
    bloco?.oferta_disciplina_id != null
      ? ofertasPorId.get(String(bloco.oferta_disciplina_id))
      : null;

  if (ofertaDireta) {
    return formatarMetaOferta(ofertaDireta);
  }

  const nomeDireto = String(bloco?.disciplina_nome || "").trim();
  const nomeDiretoNorm = normalizarChaveDisciplina(nomeDireto);
  if (nomeDireto && !PREFIXOS_GENERICOS_BLOCO.has(nomeDiretoNorm)) {
    const ofertaCorrespondente = localizarOfertaPorTexto(nomeDireto, ofertas);
    if (ofertaCorrespondente) {
      return formatarMetaOferta(ofertaCorrespondente);
    }
    return { rotulo: nomeDireto, chaveCor: nomeDiretoNorm };
  }

  const titulo = String(bloco?.titulo || "").trim();
  const descricao = String(bloco?.descricao || "").trim();
  const textoCombinado = `${titulo} ${descricao}`;

  const ofertaNoTexto = localizarOfertaPorTexto(textoCombinado, ofertas);
  if (ofertaNoTexto) {
    return formatarMetaOferta(ofertaNoTexto);
  }

  const matchCodigo = textoCombinado.match(/\b([A-Z]{2,5}\d{2,3})\b/i);
  if (matchCodigo) {
    const codigo = matchCodigo[1].toUpperCase();
    const conhecida = DISCIPLINAS_CONHECIDAS_PALAVRAS.find((d) =>
      d.regex.test(codigo)
    );
    return {
      rotulo: conhecida ? conhecida.rotulo : codigo,
      chaveCor: codigo,
    };
  }

  const textoCombinadoNorm = normalizarChaveDisciplina(textoCombinado);
  for (const item of DISCIPLINAS_CONHECIDAS_PALAVRAS) {
    if (item.regex.test(textoCombinadoNorm)) {
      return { rotulo: item.rotulo, chaveCor: item.chave };
    }
  }

  const matchPrefixo = titulo.match(/^([^:—–\-]{2,48})\s*(?::|—|–|\s-\s)/);
  if (matchPrefixo) {
    const candidato = matchPrefixo[1]
      .replace(/^(revis[aã]o|estudo|bloco|sess[aã]o|pr[aá]tica|leitura|exerc[ií]cios)\s+(de|da|do|em|para)\s+/i, "")
      .trim();
    const candidatoNorm = normalizarChaveDisciplina(candidato);
    if (
      candidato.length >= 2 &&
      candidato.length <= 48 &&
      !PREFIXOS_GENERICOS_BLOCO.has(candidatoNorm)
    ) {
      return { rotulo: candidato, chaveCor: candidatoNorm };
    }
  }

  return { rotulo: "Estudo Geral", chaveCor: "ESTUDO_GERAL" };
}

function escaparHtml(valor) {
  return String(valor ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function formatarTamanhoArquivo(bytes) {
  if (!bytes || bytes < 1024) {
    return `${bytes || 0} B`;
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`;
  }
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function formatarDataHoraCurtaPtBr(dataIso) {
  if (!dataIso) {
    return "Agora";
  }
  const data = new Date(dataIso);
  if (Number.isNaN(data.getTime())) {
    return String(dataIso);
  }
  return new Intl.DateTimeFormat("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(data);
}

function obterChaveQuestaoSimulado(questao, index) {
  return String(questao?.numero ?? index + 1);
}

function extrairListaTexto(valor) {
  if (!Array.isArray(valor)) {
    return [];
  }
  return valor
    .map((item) => {
      if (typeof item === "string") {
        return item.trim();
      }
      if (item && typeof item === "object") {
        return String(
          item.texto ||
            item.descricao ||
            item.titulo ||
            item.nome ||
            item.conteudo ||
            ""
        ).trim();
      }
      return String(item ?? "").trim();
    })
    .filter(Boolean);
}

const TAGS_SEMANTICAS_PDF = new Set([
  "H1",
  "H2",
  "H3",
  "H4",
  "H5",
  "H6",
  "P",
  "UL",
  "OL",
  "LI",
  "STRONG",
  "B",
  "EM",
  "I",
  "BR",
  "DIV",
  "SECTION",
  "ARTICLE",
  "SPAN",
]);

function serializarNoSeguroParaPdf(no) {
  if (!no) {
    return "";
  }
  if (no.nodeType === 3) {
    return escaparHtml(no.textContent || "");
  }
  if (no.nodeType !== 1) {
    return "";
  }

  const tag = String(no.tagName || "").toUpperCase();
  if (
    tag === "BUTTON" ||
    tag === "SCRIPT" ||
    tag === "STYLE" ||
    tag === "NOSCRIPT" ||
    tag === "SVG" ||
    tag === "INPUT" ||
    tag === "SELECT" ||
    tag === "TEXTAREA" ||
    tag === "IFRAME" ||
    tag === "OBJECT" ||
    tag === "EMBED" ||
    no.getAttribute?.("data-no-print") === "true"
  ) {
    return "";
  }

  if (tag === "BR") {
    return "<br />";
  }

  const filhosHtml = Array.from(no.childNodes || [])
    .map((filho) => serializarNoSeguroParaPdf(filho))
    .join("");

  if (!filhosHtml.trim()) {
    return "";
  }

  if (!TAGS_SEMANTICAS_PDF.has(tag)) {
    return filhosHtml;
  }

  const mapaTags = {
    H1: "h2",
    H2: "h2",
    H3: "h3",
    H4: "h3",
    H5: "h4",
    H6: "h4",
    B: "strong",
    I: "em",
    SECTION: "section",
    ARTICLE: "article",
    DIV: "div",
    P: "p",
    UL: "ul",
    OL: "ol",
    LI: "li",
    STRONG: "strong",
    EM: "em",
    SPAN: "span",
  };

  const tagFinal = mapaTags[tag] || "div";
  return `<${tagFinal}>${filhosHtml}</${tagFinal}>`;
}

function extrairHtmlFallbackDoDom(containerElement) {
  if (!containerElement || typeof containerElement.cloneNode !== "function") {
    return "";
  }
  try {
    const clone = containerElement.cloneNode(true);
    clone
      .querySelectorAll(
        '[data-no-print="true"], button, script, style, noscript, svg, input, select, textarea, iframe'
      )
      .forEach((el) => el.remove());

    const textoLimpo = String(clone.textContent || "").trim();
    if (!textoLimpo) {
      return "";
    }
    return serializarNoSeguroParaPdf(clone);
  } catch {
    return "";
  }
}

function formatarAlternativaPdf(alternativa, idx) {
  const texto = String(alternativa ?? "").trim();
  if (!texto) {
    return "";
  }
  if (/^[A-E]\s*[\)\.\-:]/i.test(texto)) {
    return texto;
  }
  const letra = String.fromCharCode(65 + idx);
  return `${letra}) ${texto}`;
}

function montarHtmlExportacaoEstudo({
  tipo,
  titulo,
  disciplinaNome,
  disciplinaCodigo,
  docenteNome,
  topicoFoco,
  criadoEm,
  guia,
  fallbackDomHtml,
}) {
  const tipoNorm = String(tipo || "RESUMO").toUpperCase();
  const ehSimulado = tipoNorm === "SIMULADO";
  const rotuloTipo = ehSimulado ? "Simulado Interativo" : "Resumo Ancorado";
  const dataFormatada = formatarDataHoraCurtaPtBr(
    criadoEm || new Date().toISOString()
  );
  const nomeDisciplinaCompleto =
    [disciplinaCodigo, disciplinaNome].filter(Boolean).join(" · ") ||
    "Disciplina";

  const materiaisBrutos = Array.isArray(guia?.materiais_referenciados)
    ? guia.materiais_referenciados
    : Array.isArray(guia?.materiaisReferenciados)
    ? guia.materiaisReferenciados
    : Array.isArray(guia?.referencias)
    ? guia.referencias
    : [];

  const totalMateriaisInformado =
    guia?.total_materiais_rag_utilizados ??
    guia?.totalMateriaisRagUtilizados ??
    (materiaisBrutos.length > 0 ? materiaisBrutos.length : 0);

  let corpoHtml = "";

  if (!ehSimulado) {
    const sinteseGeral = String(
      guia?.resumo_geral ||
        guia?.resumoGeral ||
        guia?.introducao ||
        guia?.resumo ||
        guia?.sintese_geral ||
        ""
    ).trim();

    const topicosBrutos = Array.isArray(guia?.topicos_chave)
      ? guia.topicos_chave
      : Array.isArray(guia?.topicosChave)
      ? guia.topicosChave
      : Array.isArray(guia?.secoes)
      ? guia.secoes
      : Array.isArray(guia?.topicos)
      ? guia.topicos
      : [];

    const conceitosRaiz = extrairListaTexto(
      guia?.conceitos_chave || guia?.conceitosChave
    );
    const exemplosRaiz = extrairListaTexto(guia?.exemplos);
    const conclusaoRaiz = String(
      guia?.conclusao || guia?.conclusoes || ""
    ).trim();
    const dicas = extrairListaTexto(guia?.dicas_estudo || guia?.dicasEstudo);
    const avisos = extrairListaTexto(guia?.avisos);
    const estilo = guia?.estilo_docente || guia?.estiloDocente || null;

    const secoesResumo = [];

    if (sinteseGeral) {
      secoesResumo.push(`
        <section class="section">
          <h2>Síntese Geral</h2>
          <p class="lead">${escaparHtml(sinteseGeral)}</p>
        </section>
      `);
    }

    if (topicosBrutos.length > 0) {
      secoesResumo.push(`
        <section class="section">
          <h2>Tópicos-Chave Ancorados</h2>
          ${topicosBrutos
            .map((t, idx) => {
              const tituloTopico =
                t?.titulo || t?.nome || t?.topico || `Tópico ${idx + 1}`;
              const refMaterial =
                t?.referencia_material ||
                t?.referenciaMaterial ||
                t?.fonte ||
                "";
              const sinteseTopico =
                t?.sintese || t?.conteudo || t?.descricao || t?.explicacao || "";
              const pontos = extrairListaTexto(
                t?.pontos_criticos ||
                  t?.pontosCriticos ||
                  t?.conceitos_chave ||
                  t?.conceitosChave ||
                  t?.pontos
              );
              const exemplosTopico = extrairListaTexto(t?.exemplos);

              return `
                <article class="card">
                  <div class="card-head">
                    <h3>${idx + 1}. ${escaparHtml(tituloTopico)}</h3>
                    ${
                      refMaterial
                        ? `<span class="meta-tag">Fonte: ${escaparHtml(refMaterial)}</span>`
                        : ""
                    }
                  </div>
                  ${
                    sinteseTopico
                      ? `<p class="lead">${escaparHtml(sinteseTopico)}</p>`
                      : ""
                  }
                  ${
                    pontos.length > 0
                      ? `<ul>${pontos
                          .map((p) => `<li>${escaparHtml(p)}</li>`)
                          .join("")}</ul>`
                      : ""
                  }
                  ${
                    exemplosTopico.length > 0
                      ? `<div class="subblock"><strong>Exemplos:</strong><ul>${exemplosTopico
                          .map((ex) => `<li>${escaparHtml(ex)}</li>`)
                          .join("")}</ul></div>`
                      : ""
                  }
                </article>`;
            })
            .join("")}
        </section>
      `);
    }

    if (conceitosRaiz.length > 0) {
      secoesResumo.push(`
        <section class="section">
          <h2>Conceitos-Chave</h2>
          <ul>${conceitosRaiz
            .map((item) => `<li>${escaparHtml(item)}</li>`)
            .join("")}</ul>
        </section>
      `);
    }

    if (exemplosRaiz.length > 0) {
      secoesResumo.push(`
        <section class="section">
          <h2>Exemplos Aplicados</h2>
          <ul>${exemplosRaiz
            .map((item) => `<li>${escaparHtml(item)}</li>`)
            .join("")}</ul>
        </section>
      `);
    }

    if (estilo) {
      const perfilAvaliativo =
        estilo.perfil_avaliativo || estilo.perfilAvaliativo || "";
      const enfase =
        estilo.enfase_teoria_vs_pratica || estilo.enfaseTeoriaVsPratica || "";
      const padroes = extrairListaTexto(
        estilo.padroes_cobranca || estilo.padroesCobranca
      );
      if (perfilAvaliativo || enfase || padroes.length > 0) {
        secoesResumo.push(`
          <section class="section">
            <h2>Perfil Avaliativo e Estilo Docente</h2>
            ${
              perfilAvaliativo
                ? `<p class="lead">${escaparHtml(perfilAvaliativo)}</p>`
                : ""
            }
            ${
              enfase
                ? `<p><strong>Ênfase:</strong> ${escaparHtml(enfase)}</p>`
                : ""
            }
            ${
              padroes.length > 0
                ? `<p class="sublabel"><strong>Padrões de cobrança observados:</strong></p><ul>${padroes
                    .map((p) => `<li>${escaparHtml(p)}</li>`)
                    .join("")}</ul>`
                : ""
            }
          </section>
        `);
      }
    }

    if (dicas.length > 0) {
      secoesResumo.push(`
        <section class="section">
          <h2>Dicas Práticas de Estudo</h2>
          <ul>${dicas.map((d) => `<li>${escaparHtml(d)}</li>`).join("")}</ul>
        </section>
      `);
    }

    if (conclusaoRaiz) {
      secoesResumo.push(`
        <section class="section">
          <h2>Conclusão</h2>
          <p class="lead">${escaparHtml(conclusaoRaiz)}</p>
        </section>
      `);
    }

    if (avisos.length > 0) {
      secoesResumo.push(`
        <section class="section">
          <h2>Observações e Avisos</h2>
          <ul>${avisos.map((a) => `<li>${escaparHtml(a)}</li>`).join("")}</ul>
        </section>
      `);
    }

    if (materiaisBrutos.length > 0) {
      secoesResumo.push(`
        <section class="section">
          <h2>Materiais Consultados (${materiaisBrutos.length})</h2>
          <ul>${materiaisBrutos
            .map((m) => {
              if (typeof m === "string") {
                return `<li>${escaparHtml(m)}</li>`;
              }
              const tituloMat = m?.titulo || m?.nome || "Material";
              const tipoMat = formatarTipoMaterial(
                m?.tipo_material || m?.tipoMaterial || m?.tipo
              );
              return `<li><strong>${escaparHtml(tituloMat)}</strong> — ${escaparHtml(tipoMat)}</li>`;
            })
            .join("")}</ul>
        </section>
      `);
    }

    const temCorpoPrincipalResumo = Boolean(
      sinteseGeral ||
        topicosBrutos.length > 0 ||
        conceitosRaiz.length > 0 ||
        exemplosRaiz.length > 0 ||
        conclusaoRaiz ||
        dicas.length > 0 ||
        (estilo &&
          (estilo.perfil_avaliativo ||
            estilo.perfilAvaliativo ||
            estilo.enfase_teoria_vs_pratica ||
            estilo.enfaseTeoriaVsPratica))
    );

    if (!temCorpoPrincipalResumo && fallbackDomHtml) {
      secoesResumo.unshift(`
        <section class="section fallback-dom">
          <h2>Conteúdo do Resumo</h2>
          ${fallbackDomHtml}
        </section>
      `);
    }

    if (secoesResumo.length > 0) {
      corpoHtml = secoesResumo.join("");
    } else if (guia && typeof guia === "object") {
      const chavesIgnoradas = new Set([
        "oferta_disciplina_id",
        "ofertaDisciplinaId",
        "disciplina_codigo",
        "disciplinaCodigo",
        "disciplina_nome",
        "disciplinaNome",
        "docente_nome",
        "docenteNome",
        "topico_foco",
        "topicoFoco",
        "consulta_semantica_utilizada",
        "total_materiais_rag_utilizados",
        "totalMateriaisRagUtilizados",
        "simulado",
        "questoes",
      ]);
      const blocosExtras = Object.entries(guia)
        .filter(([chave, valor]) => !chavesIgnoradas.has(chave) && valor != null)
        .map(([chave, valor]) => {
          const rotulo = chave.replace(/_/g, " ");
          if (typeof valor === "string" && valor.trim()) {
            return `<section class="section"><h2>${escaparHtml(rotulo)}</h2><p class="lead">${escaparHtml(valor.trim())}</p></section>`;
          }
          if (Array.isArray(valor)) {
            const lista = extrairListaTexto(valor);
            if (lista.length > 0) {
              return `<section class="section"><h2>${escaparHtml(rotulo)}</h2><ul>${lista
                .map((item) => `<li>${escaparHtml(item)}</li>`)
                .join("")}</ul></section>`;
            }
          }
          return "";
        })
        .filter(Boolean);

      corpoHtml =
        blocosExtras.length > 0
          ? blocosExtras.join("")
          : `<section class="section">
              <h2>Conteúdo do Resumo</h2>
              <p class="lead">Nenhum conteúdo detalhado foi encontrado para este resumo.</p>
            </section>`;
    } else {
      corpoHtml = `
        <section class="section">
          <h2>Conteúdo do Resumo</h2>
          <p class="lead">Nenhum conteúdo detalhado foi encontrado para este resumo.</p>
        </section>
      `;
    }
  } else {
    const questoes = Array.isArray(guia?.simulado)
      ? guia.simulado
      : Array.isArray(guia?.questoes)
      ? guia.questoes
      : [];

    corpoHtml = `
      <section class="section">
        <h2>Questões do Simulado (${questoes.length})</h2>
        ${
          questoes.length > 0
            ? questoes
                .map((q, idx) => {
                  const numero = q?.numero ?? idx + 1;
                  const alts = Array.isArray(q?.alternativas)
                    ? q.alternativas
                    : [];
                  const nivel =
                    q?.nivel_dificuldade || q?.nivelDificuldade || "";
                  const topicoRel =
                    q?.topico_relacionado || q?.topicoRelacionado || "";
                  return `
                    <article class="card">
                      <div class="card-head">
                        <h3>Questão ${escaparHtml(numero)}</h3>
                        <span class="meta-tag">${escaparHtml(
                          formatarTipoQuestao(q?.tipo)
                        )} · ${escaparHtml(formatarDificuldade(nivel))}${
                          topicoRel ? ` · ${escaparHtml(topicoRel)}` : ""
                        }</span>
                      </div>
                      <p class="enunciado">${escaparHtml(q?.enunciado || "")}</p>
                      ${
                        alts.length > 0
                          ? `<ol class="alts">${alts
                              .map(
                                (alt, altIdx) =>
                                  `<li>${escaparHtml(
                                    formatarAlternativaPdf(alt, altIdx)
                                  )}</li>`
                              )
                              .join("")}</ol>`
                          : `<div class="answer-lines"><div></div><div></div><div></div><div></div></div>`
                      }
                    </article>`;
                })
                .join("")
            : `<p class="lead">Nenhuma questão encontrada neste simulado.</p>`
        }
      </section>

      ${
        questoes.length > 0
          ? `<section class="section page-break">
              <h2>Gabarito Comentado</h2>
              ${questoes
                .map((q, idx) => {
                  const numero = q?.numero ?? idx + 1;
                  const gabarito =
                    q?.gabarito || q?.resposta_correta || "Autoavaliação";
                  const justificativa =
                    q?.justificativa || q?.comentario || q?.explicacao || "";
                  return `
                    <article class="card gabarito-card">
                      <p class="gabarito-head"><strong>Questão ${escaparHtml(
                        numero
                      )} — Gabarito:</strong> <span class="gabarito-resp">${escaparHtml(
                        gabarito
                      )}</span></p>
                      ${
                        justificativa
                          ? `<p class="justificativa">${escaparHtml(
                              justificativa
                            )}</p>`
                          : ""
                      }
                    </article>`;
                })
                .join("")}
            </section>`
          : ""
      }
    `;
  }

  return `<!DOCTYPE html>
<html lang="pt-BR">
<head>
  <meta charset="UTF-8" />
  <title>${escaparHtml(
    titulo || `${rotuloTipo} — ${nomeDisciplinaCompleto}`
  )} · SincronIF</title>
  <style>
    @page { margin: 16mm; }
    * { box-sizing: border-box; }
    html, body {
      color: #111827 !important;
      background: #ffffff !important;
      font-family: Arial, sans-serif;
      line-height: 1.55;
      font-size: 12.5px;
      margin: 0;
      padding: 0;
      -webkit-print-color-adjust: exact;
      print-color-adjust: exact;
    }
    @media print {
      html, body {
        color: #111827 !important;
        background: #ffffff !important;
      }
    }
    .header {
      border-bottom: 2px solid #2F7D32;
      padding-bottom: 12px;
      margin-bottom: 18px;
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 16px;
    }
    .brand {
      font-size: 11px;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.06em;
      color: #2F7D32;
      margin-bottom: 4px;
    }
    h1 {
      font-size: 19px;
      margin: 0 0 6px 0;
      color: #111827;
    }
    .badge {
      display: inline-block;
      padding: 4px 10px;
      border-radius: 999px;
      font-size: 11px;
      font-weight: 700;
      background: #E6F0E5;
      color: #1F5C24;
      border: 1px solid #B4BE98;
      white-space: nowrap;
    }
    .meta {
      font-size: 11.5px;
      color: #374151;
      margin: 0;
    }
    .section {
      margin-bottom: 18px;
    }
    h2 {
      font-size: 14.5px;
      color: #111827;
      border-bottom: 1px solid #D1D5DB;
      padding-bottom: 4px;
      margin: 0 0 10px 0;
    }
    h3 {
      font-size: 13px;
      color: #111827;
      margin: 0;
    }
    h4 {
      font-size: 12.5px;
      color: #1F2937;
      margin: 8px 0 4px 0;
    }
    p {
      margin: 0 0 8px 0;
      color: #111827;
    }
    .lead {
      margin: 0 0 8px 0;
      white-space: pre-line;
      color: #111827;
    }
    .sublabel {
      margin: 8px 0 4px 0;
    }
    .subblock {
      margin-top: 8px;
    }
    .card {
      border: 1px solid #D1D5DB;
      border-radius: 8px;
      padding: 10px 12px;
      margin-bottom: 10px;
      break-inside: avoid;
      page-break-inside: avoid;
      background: #F9FAFB;
    }
    .card-head {
      display: flex;
      justify-content: space-between;
      align-items: baseline;
      gap: 8px;
      margin-bottom: 6px;
    }
    .meta-tag {
      font-size: 10.5px;
      color: #4B5563;
    }
    .enunciado {
      margin: 0 0 8px 0;
      font-weight: 600;
      white-space: pre-line;
      color: #111827;
    }
    ul, ol {
      margin: 6px 0 6px 0;
      padding-left: 18px;
      color: #111827;
    }
    li {
      margin-bottom: 4px;
      color: #111827;
    }
    .alts {
      list-style: none;
      padding-left: 0;
      margin-top: 6px;
    }
    .alts li {
      padding: 5px 8px;
      border: 1px solid #D1D5DB;
      border-radius: 5px;
      background: #FFFFFF;
      margin-bottom: 5px;
      color: #111827;
    }
    .answer-lines div {
      border-bottom: 1px dashed #9CA3AF;
      height: 22px;
    }
    .page-break {
      break-before: page;
      page-break-before: always;
    }
    .gabarito-card {
      background: #F4F7F2;
      border-color: #B7CEB2;
    }
    .gabarito-head {
      margin: 0 0 4px 0;
    }
    .gabarito-resp {
      color: #1F5C24;
      font-weight: 700;
    }
    .justificativa {
      margin: 4px 0 0 0;
      color: #1F2937;
      white-space: pre-line;
    }
    .fallback-dom article,
    .fallback-dom section,
    .fallback-dom > div > div {
      margin-bottom: 12px;
    }
    .footer {
      margin-top: 22px;
      padding-top: 8px;
      border-top: 1px solid #D1D5DB;
      font-size: 10px;
      color: #4B5563;
      display: flex;
      justify-content: space-between;
    }
  </style>
</head>
<body>
  <header class="header">
    <div>
      <div class="brand">SincronIF · IFBA Campus Irecê</div>
      <h1>${escaparHtml(titulo || nomeDisciplinaCompleto)}</h1>
      <p class="meta">
        <strong>Disciplina:</strong> ${escaparHtml(nomeDisciplinaCompleto)}
        ${
          docenteNome
            ? ` · <strong>Docente:</strong> ${escaparHtml(docenteNome)}`
            : ""
        }
        · <strong>Foco:</strong> ${escaparHtml(topicoFoco || "Ementa completa")}
        · <strong>Data:</strong> ${escaparHtml(dataFormatada)}
        · <strong>Materiais utilizados:</strong> ${escaparHtml(
          totalMateriaisInformado
        )}
      </p>
    </div>
    <span class="badge">${escaparHtml(rotuloTipo)}</span>
  </header>

  ${corpoHtml}

  <footer class="footer">
    <span>SincronIF — Companheiro de Estudos</span>
    <span>Exportado em ${escaparHtml(
      formatarDataHoraCurtaPtBr(new Date().toISOString())
    )}</span>
  </footer>
</body>
</html>`;
}

function exportarEstudoParaPdf(opcoes) {
  if (typeof document === "undefined" || typeof window === "undefined") {
    return false;
  }

  const fallbackDomHtml =
    opcoes?.fallbackDomHtml ||
    (opcoes?.fallbackContainerEl
      ? extrairHtmlFallbackDoDom(opcoes.fallbackContainerEl)
      : "");

  const html = montarHtmlExportacaoEstudo({
    ...opcoes,
    fallbackDomHtml,
  });

  const iframe = document.createElement("iframe");
  iframe.setAttribute("aria-hidden", "true");
  iframe.style.position = "fixed";
  iframe.style.right = "0";
  iframe.style.bottom = "0";
  iframe.style.width = "0";
  iframe.style.height = "0";
  iframe.style.border = "0";

  let removido = false;
  let timerLimpeza = null;

  const limpar = () => {
    if (timerLimpeza !== null) {
      window.clearTimeout(timerLimpeza);
      timerLimpeza = null;
    }
    if (!removido && iframe.parentNode) {
      removido = true;
      iframe.parentNode.removeChild(iframe);
    }
  };

  document.body.appendChild(iframe);

  const win = iframe.contentWindow;
  const doc = iframe.contentDocument || win?.document;

  if (!win || !doc) {
    limpar();
    return false;
  }

  doc.open();
  doc.write(html);
  doc.close();

  win.addEventListener("afterprint", limpar, { once: true });
  timerLimpeza = window.setTimeout(limpar, 60000);

  const dispararImpressao = () => {
    if (removido) {
      return;
    }
    try {
      win.focus();
      win.print();
    } catch {
      limpar();
    }
  };

  window.setTimeout(() => {
    if (typeof win.requestAnimationFrame === "function") {
      win.requestAnimationFrame(() => {
        window.requestAnimationFrame(dispararImpressao);
      });
    } else {
      window.requestAnimationFrame(dispararImpressao);
    }
  }, 300);

  return true;
}

function obterClasseTagPrioridade(prioridade) {
  const norm = normalizarChaveDisciplina(prioridade);
  if (norm === "ALTA") {
    return "sincronif-priority-alta";
  }
  if (norm === "BAIXA") {
    return "sincronif-priority-baixa";
  }
  return "sincronif-priority-media";
}

function formatarTipoMaterial(valor) {
  if (!valor) return "Material";
  if (ROTULOS_TIPO_MATERIAL[valor]) return ROTULOS_TIPO_MATERIAL[valor];
  return String(valor)
    .toLowerCase()
    .split("_")
    .map((p) => (p ? p[0].toUpperCase() + p.slice(1) : ""))
    .join(" ");
}

function formatarTipoQuestao(valor) {
  return ROTULOS_TIPO_QUESTAO[valor] || "Objetiva";
}

function formatarDificuldade(valor) {
  return ROTULOS_DIFICULDADE[valor] || "Médio";
}

async function extrairRespostaErro(response) {
  verificarSessaoExpiradaResposta(response);
  const texto = await response.text();
  let corpo = null;
  try {
    corpo = texto ? JSON.parse(texto) : null;
  } catch {
    corpo = null;
  }

  return {
    status: response.status,
    mensagem: sanitizarMensagemErro(
      corpo?.message || corpo?.error,
      response.status
    ),
    fields:
      corpo?.fields && typeof corpo.fields === "object" ? corpo.fields : {},
  };
}

export default function CompanheiroEstudosIA() {
  const { token } = useAuth();

  const [abaAtiva, setAbaAtiva] = useState("PLANO");
  const [erroGeral, setErroGeral] = useState("");
  const [errosCampos, setErrosCampos] = useState({});
  const [mensagemSucesso, setMensagemSucesso] = useState("");

  // Estado: Plano Semanal (Camada 4)
  const [formPlano, setFormPlano] = useState({
    data_inicio_semana: hojeIso(),
    dias_horizonte: 7,
    horas_meta_semanal: 12,
    janelas_estudo_preferenciais: "",
    foco_adicional: "",
    substituir_blocos_ia_semana: true,
    salvar_na_camada_4: true,
  });
  const [gerandoPlano, setGerandoPlano] = useState(false);
  const [salvandoBlocoKey, setSalvandoBlocoKey] = useState("");
  const [resumoPlano, setResumoPlano] = useState(null);
  const [blocosPlano, setBlocosPlano] = useState([]);

  // Estado: Resumo Ancorado (RAG) & Simulado
  const [ofertas, setOfertas] = useState([]);
  const [carregandoOfertas, setCarregandoOfertas] = useState(true);
  const [ofertaId, setOfertaId] = useState("");
  const [formGuia, setFormGuia] = useState({
    topico_foco: "",
    quantidade_questoes: 5,
    limite_materiais_rag: 8,
  });
  const [gerandoGuia, setGerandoGuia] = useState(false);
  const [etapaGeracaoGuia, setEtapaGeracaoGuia] = useState("");
  const [guiaRevisao, setGuiaRevisao] = useState(null);

  // Estado: Material manual opcional da aula (Resumo Ancorado & Simulado Interativo)
  const [mostrarMaterialManual, setMostrarMaterialManual] = useState(false);
  const [materialManualTexto, setMaterialManualTexto] = useState("");
  const [materialManualArquivo, setMaterialManualArquivo] = useState(null);
  const [erroMaterialManual, setErroMaterialManual] = useState("");
  const inputArquivoMaterialRef = useRef(null);

  // Estado: Estudos Salvos (GET/POST/DELETE /ia/estudos-salvos)
  const [estudosSalvos, setEstudosSalvos] = useState([]);
  const [carregandoEstudosSalvos, setCarregandoEstudosSalvos] = useState(false);
  const [filtroTipoSalvo, setFiltroTipoSalvo] = useState("TODOS");
  const [salvandoEstudoTipo, setSalvandoEstudoTipo] = useState("");
  const [ultimoEstudoSalvoTipo, setUltimoEstudoSalvoTipo] = useState("");
  const [excluindoEstudoId, setExcluindoEstudoId] = useState(null);
  const [itemExclusao, setItemExclusao] = useState(null);
  const [excluindoBloco, setExcluindoBloco] = useState(false);

  // Estado: Simulado Interativo & Refs de exibição/exportação
  const [respostasSimulado, setRespostasSimulado] = useState({});
  const [simuladoCorrigido, setSimuladoCorrigido] = useState(false);
  const [tentativaSimulado, setTentativaSimulado] = useState(0);
  const resumoConteudoRef = useRef(null);
  const simuladoInicioRef = useRef(null);

  function montarHeaders(comJson = false) {
    const headers = { Accept: "application/json" };
    if (comJson) {
      headers["Content-Type"] = "application/json";
    }
    if (token) {
      headers.Authorization = `Bearer ${token}`;
    }
    return headers;
  }

  useEffect(() => {
    let ativo = true;

    async function carregarInicial() {
      setCarregandoOfertas(true);
      try {
        const promessaOfertas = (async () => {
          try {
            const minhasMatriculas = await listarMinhasMatriculas();
            const normalizadas = normalizarListaOfertasEstudante(minhasMatriculas);
            if (normalizadas.length > 0) {
              return normalizadas;
            }
          } catch {
            // Fallback para /ofertas-disciplina/minhas
          }

          try {
            const minhasOfertas = await listarMinhasOfertasDisciplina();
            const normalizadas = normalizarListaOfertasEstudante(minhasOfertas);
            if (normalizadas.length > 0) {
              return normalizadas;
            }
          } catch {
            // Fallback para /ofertas-disciplina/findall
          }

          const respFallback = await fetch(
            `${API_BASE_URL}/ofertas-disciplina/findall?size=50`,
            {
              method: "GET",
              headers: montarHeaders(),
            }
          );
          if (respFallback.ok) {
            const dataFallback = await respFallback.json();
            return normalizarListaOfertasEstudante(dataFallback);
          }
          verificarSessaoExpiradaResposta(respFallback);
          return [];
        })();

        const promessaEstudosSalvos = (async () => {
          try {
            const lista = await listarEstudosSalvosIa();
            return Array.isArray(lista) ? lista : [];
          } catch {
            return [];
          }
        })();

        const [listaOfertas, respBlocosSalvos, listaEstudosSalvos] =
          await Promise.all([
            promessaOfertas,
            fetch(
              `${API_BASE_URL}/eventos-pessoais/findall?categoria=PLANO_ESTUDO_IA&size=50`,
              {
                method: "GET",
                headers: montarHeaders(),
              }
            ),
            promessaEstudosSalvos,
          ]);

        if (ativo) {
          setOfertas(listaOfertas);
          if (listaOfertas.length > 0) {
            setOfertaId(String(listaOfertas[0].ofertaDisciplinaId));
          }
          setEstudosSalvos(listaEstudosSalvos);
        }

        if (!respBlocosSalvos.ok) {
          verificarSessaoExpiradaResposta(respBlocosSalvos);
        } else if (ativo) {
          const dataBlocos = await respBlocosSalvos.json();
          const listaBlocos = Array.isArray(dataBlocos?.content)
            ? dataBlocos.content
            : [];
          if (listaBlocos.length > 0) {
            setBlocosPlano(
              listaBlocos.map((ev) => ({
                localKey: `salvo-${ev.id}`,
                evento_pessoal_id: ev.id,
                oferta_disciplina_id: ev.oferta_disciplina_id || null,
                disciplina_nome: ev.disciplina_nome || "",
                titulo: ev.titulo || "",
                descricao: ev.descricao || "",
                data_evento: ev.data_evento || hojeIso(),
                hora_inicio: formatarHoraCurta(ev.hora_inicio),
                hora_fim: formatarHoraCurta(ev.hora_fim),
                carga_horaria_horas: ev.carga_horaria_horas ?? 1.5,
                prioridade:
                  extrairPrioridadeDaDescricao(ev.descricao) || "MEDIA",
                motivo_agendamento: "",
                lembrete_minutos_antes: ev.lembrete_minutos_antes ?? 30,
                concluido: Boolean(ev.concluido),
                alterado: false,
              }))
            );
          }
        }
      } catch {
        // Silencia erro inicial para permitir uso após login.
      } finally {
        if (ativo) {
          setCarregandoOfertas(false);
        }
      }
    }

    carregarInicial();

    return () => {
      ativo = false;
    };
  }, [token]);

  function handleSelecionarAba(novaAba) {
    setAbaAtiva(novaAba);
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
  }

  function handleFormPlanoChange(event) {
    const { name, value, type, checked } = event.target;
    setFormPlano((prev) => ({
      ...prev,
      [name]: type === "checkbox" ? checked : value,
    }));
    setErrosCampos((prev) => ({ ...prev, [name]: "" }));
  }

  async function handleGerarPlanoSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
    setGerandoPlano(true);

    try {
      const payload = {
        data_inicio_semana: formPlano.data_inicio_semana || null,
        dias_horizonte: Number(formPlano.dias_horizonte || 7),
        horas_meta_semanal: Number(formPlano.horas_meta_semanal || 12),
        janelas_estudo_preferenciais:
          formPlano.janelas_estudo_preferenciais.trim() || null,
        foco_adicional: formPlano.foco_adicional.trim() || null,
        substituir_blocos_ia_semana: Boolean(
          formPlano.substituir_blocos_ia_semana
        ),
        salvar_na_camada_4: Boolean(formPlano.salvar_na_camada_4),
      };

      const response = await fetch(`${API_BASE_URL}/ia/plano-estudos-semanal`, {
        method: "POST",
        headers: montarHeaders(true),
        body: JSON.stringify(payload),
      });

      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }

      const dados = await response.json();
      setResumoPlano(dados);
      const blocos = (Array.isArray(dados.blocos) ? dados.blocos : []).map(
        (bloco, idx) => ({
          localKey: `ia-${bloco.evento_pessoal_id || idx}-${Date.now()}`,
          evento_pessoal_id: bloco.evento_pessoal_id || null,
          oferta_disciplina_id: bloco.oferta_disciplina_id || null,
          disciplina_nome: bloco.disciplina_nome || "",
          titulo: bloco.titulo || "",
          descricao: bloco.descricao || "",
          data_evento: bloco.data_evento || hojeIso(),
          hora_inicio: formatarHoraCurta(bloco.hora_inicio),
          hora_fim: formatarHoraCurta(bloco.hora_fim),
          carga_horaria_horas: bloco.carga_horaria_horas ?? 1.5,
          prioridade: bloco.prioridade || "MEDIA",
          motivo_agendamento: bloco.motivo_agendamento || "",
          lembrete_minutos_antes: bloco.lembrete_minutos_antes ?? 30,
          concluido: Boolean(bloco.concluido),
          alterado: !bloco.evento_pessoal_id,
        })
      );
      setBlocosPlano(blocos);
      setMensagemSucesso(
        dados.salvo_na_camada_4
          ? `Plano gerado e salvo na sua agenda pessoal (${blocos.length} bloco(s) editáveis).`
          : `Prévia gerada com ${blocos.length} bloco(s). Edite e salve os blocos desejados na sua agenda pessoal.`
      );
    } catch {
      setErroGeral(
        "Não foi possível gerar o plano de estudos semanal agora. Tente novamente em alguns instantes."
      );
    } finally {
      setGerandoPlano(false);
    }
  }

  function handleBlocoFieldChange(localKey, campo, valor) {
    setBlocosPlano((prev) =>
      prev.map((bloco) =>
        bloco.localKey === localKey
          ? { ...bloco, [campo]: valor, alterado: true }
          : bloco
      )
    );
  }

  async function handleSalvarBlocoCamada4(bloco) {
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
    setSalvandoBlocoKey(bloco.localKey);

    try {
      const jaExiste = Boolean(bloco.evento_pessoal_id);
      const endpoint = jaExiste
        ? `${API_BASE_URL}/eventos-pessoais/update`
        : `${API_BASE_URL}/eventos-pessoais/save`;

      const payload = {
        ...(jaExiste ? { id: bloco.evento_pessoal_id } : {}),
        oferta_disciplina_id: bloco.oferta_disciplina_id || null,
        categoria: "PLANO_ESTUDO_IA",
        titulo: bloco.titulo.trim(),
        descricao: bloco.descricao?.trim() || null,
        data_evento: bloco.data_evento,
        hora_inicio: bloco.hora_inicio || null,
        hora_fim: bloco.hora_fim || null,
        carga_horaria_horas:
          bloco.carga_horaria_horas !== ""
            ? Number(bloco.carga_horaria_horas)
            : null,
        lembrete_minutos_antes: Number(bloco.lembrete_minutos_antes ?? 30),
        concluido: Boolean(bloco.concluido),
      };

      const response = await fetch(endpoint, {
        method: jaExiste ? "PUT" : "POST",
        headers: montarHeaders(true),
        body: JSON.stringify(payload),
      });

      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }

      let idFinal = bloco.evento_pessoal_id;
      if (!jaExiste) {
        const criado = await response.json();
        idFinal = criado.id;
      }

      setBlocosPlano((prev) =>
        prev.map((item) =>
          item.localKey === bloco.localKey
            ? { ...item, evento_pessoal_id: idFinal, alterado: false }
            : item
        )
      );
      setMensagemSucesso(
        `Bloco "${bloco.titulo}" salvo na sua agenda pessoal.`
      );
    } catch {
      setErroGeral(
        "Não foi possível salvar o bloco na sua agenda pessoal agora. Tente novamente em alguns instantes."
      );
    } finally {
      setSalvandoBlocoKey("");
    }
  }

  async function handleRemoverBloco(bloco) {
    setErroGeral("");
    setExcluindoBloco(true);
    try {
      if (bloco.evento_pessoal_id) {
        const response = await fetch(
          `${API_BASE_URL}/eventos-pessoais/delete/${bloco.evento_pessoal_id}`,
          { method: "DELETE", headers: montarHeaders() }
        );
        if (!response.ok) {
          const erro = await extrairRespostaErro(response);
          setErroGeral(erro.mensagem);
          return;
        }
      }
      setBlocosPlano((prev) =>
        prev.filter((item) => item.localKey !== bloco.localKey)
      );
      setItemExclusao(null);
      setMensagemSucesso("Bloco de estudo removido do plano semanal.");
    } catch {
      setErroGeral(
        "Não foi possível remover o bloco da sua agenda pessoal agora. Tente novamente em alguns instantes."
      );
    } finally {
      setExcluindoBloco(false);
    }
  }

  function handleFormGuiaChange(event) {
    const { name, value } = event.target;
    setFormGuia((prev) => ({ ...prev, [name]: value }));
    setErrosCampos((prev) => ({ ...prev, [name]: "" }));
  }

  function handleAnexarArquivoMaterialManual(event) {
    const arquivo = event.target.files?.[0];
    setErroMaterialManual("");
    if (!arquivo) {
      return;
    }

    const nomeLower = String(arquivo.name || "").toLowerCase();
    const extensaoValida = EXTENSOES_MATERIAL_MANUAL.some((ext) =>
      nomeLower.endsWith(ext)
    );
    if (!extensaoValida) {
      setErroMaterialManual(
        "Formato não suportado. Anexe um arquivo .pdf, .txt ou .md."
      );
      if (inputArquivoMaterialRef.current) {
        inputArquivoMaterialRef.current.value = "";
      }
      return;
    }

    if (arquivo.size > LIMITE_BYTES_MATERIAL_MANUAL) {
      setErroMaterialManual(
        "O arquivo excede o limite máximo de 30 MB. Reduza o tamanho ou cole o conteúdo no campo de texto."
      );
      if (inputArquivoMaterialRef.current) {
        inputArquivoMaterialRef.current.value = "";
      }
      return;
    }

    const ehPdf =
      nomeLower.endsWith(".pdf") || arquivo.type === "application/pdf";
    const mimeType = ehPdf
      ? "application/pdf"
      : nomeLower.endsWith(".md")
      ? "text/markdown"
      : "text/plain";

    setMaterialManualArquivo({
      file: arquivo,
      nome: arquivo.name,
      tamanhoBytes: arquivo.size,
      mimeType,
      enviado: false,
      tipoUpload: null,
      fileUri: null,
      textoExtraido: null,
    });
  }

  function handleRemoverArquivoMaterialManual() {
    setMaterialManualArquivo(null);
    setErroMaterialManual("");
    if (inputArquivoMaterialRef.current) {
      inputArquivoMaterialRef.current.value = "";
    }
  }

  async function recarregarEstudosSalvos() {
    setCarregandoEstudosSalvos(true);
    try {
      const lista = await listarEstudosSalvosIa();
      setEstudosSalvos(Array.isArray(lista) ? lista : []);
    } catch (err) {
      setErroGeral(
        err?.message ||
          "Não foi possível carregar seus estudos salvos no momento."
      );
    } finally {
      setCarregandoEstudosSalvos(false);
    }
  }

  async function handleSalvarEstudoAtual(tipoEstudo) {
    if (!guiaRevisao) {
      return;
    }
    setErroGeral("");
    setMensagemSucesso("");
    setSalvandoEstudoTipo(tipoEstudo);

    try {
      const ofertaSelecionada = ofertaId ? ofertasPorId.get(String(ofertaId)) : null;
      const disciplinaNome =
        guiaRevisao.disciplina_nome ||
        ofertaSelecionada?.nomeDisciplina ||
        ofertaSelecionada?.rotulo ||
        "Disciplina";
      const disciplinaCodigo =
        guiaRevisao.disciplina_codigo || ofertaSelecionada?.codigoDisciplina || "";
      const nomeCompletoDisciplina =
        disciplinaCodigo &&
        !normalizarChaveDisciplina(disciplinaNome).includes(
          normalizarChaveDisciplina(disciplinaCodigo)
        )
          ? `${disciplinaCodigo} · ${disciplinaNome}`
          : disciplinaNome;

      const topico = String(
        guiaRevisao.topico_foco || formGuia.topico_foco || ""
      ).trim();
      const totalQuestoes = Array.isArray(guiaRevisao.simulado)
        ? guiaRevisao.simulado.length
        : 0;
      const tituloBase =
        tipoEstudo === "SIMULADO"
          ? `Simulado (${totalQuestoes}q) — ${nomeCompletoDisciplina}`
          : `Resumo — ${nomeCompletoDisciplina}`;
      const tituloFinal = (topico ? `${tituloBase} · ${topico}` : tituloBase).slice(
        0,
        255
      );

      const ofertaDisciplinaIdNum = Number(
        guiaRevisao.oferta_disciplina_id || ofertaId || 0
      );

      const salvo = await salvarEstudoIa({
        oferta_disciplina_id: ofertaDisciplinaIdNum > 0 ? ofertaDisciplinaIdNum : null,
        disciplina_nome: nomeCompletoDisciplina.slice(0, 180),
        tipo: tipoEstudo,
        topico_foco: topico ? topico.slice(0, 300) : null,
        titulo: tituloFinal,
        conteudo_json: JSON.stringify(guiaRevisao),
      });

      if (salvo && salvo.id) {
        setEstudosSalvos((prev) => [
          salvo,
          ...prev.filter((item) => item.id !== salvo.id),
        ]);
      } else {
        await recarregarEstudosSalvos();
      }

      setUltimoEstudoSalvoTipo(tipoEstudo);
      setMensagemSucesso("Salvo nos seus estudos.");
    } catch (err) {
      setErroGeral(
        err?.message ||
          "Não foi possível salvar este estudo agora. Tente novamente em instantes."
      );
    } finally {
      setSalvandoEstudoTipo("");
    }
  }

  function handleExportarEstudoAtualPdf(tipoEstudo) {
    if (!guiaRevisao) {
      return;
    }
    const disciplinaNome = guiaRevisao.disciplina_nome || "Disciplina";
    const disciplinaCodigo = guiaRevisao.disciplina_codigo || "";
    const topicoFoco = guiaRevisao.topico_foco || formGuia.topico_foco || "";
    const titulo =
      tipoEstudo === "SIMULADO"
        ? `Simulado Interativo · ${disciplinaNome}`
        : `Resumo Ancorado · ${disciplinaNome}`;

    exportarEstudoParaPdf({
      tipo: tipoEstudo,
      titulo,
      disciplinaNome,
      disciplinaCodigo,
      docenteNome: guiaRevisao.docente_nome || "",
      topicoFoco,
      criadoEm: new Date().toISOString(),
      guia: guiaRevisao,
      fallbackContainerEl:
        tipoEstudo === "RESUMO" ? resumoConteudoRef.current : null,
    });
  }

  function handleAbrirEstudoSalvo(estudo) {
    setErroGeral("");
    setMensagemSucesso("");
    try {
      const bruto = estudo.conteudo_json ?? estudo.conteudoJson;
      const conteudo = typeof bruto === "string" ? JSON.parse(bruto) : bruto;
      if (!conteudo || typeof conteudo !== "object") {
        throw new Error("Conteúdo inválido");
      }
      setGuiaRevisao(conteudo);
      setRespostasSimulado({});
      setSimuladoCorrigido(false);
      setTentativaSimulado((prev) => prev + 1);
      setUltimoEstudoSalvoTipo("");
      if (estudo.oferta_disciplina_id) {
        setOfertaId(String(estudo.oferta_disciplina_id));
      }
      const destinoAba =
        String(estudo.tipo || "").toUpperCase() === "SIMULADO"
          ? "SIMULADO"
          : "RESUMO";
      setAbaAtiva(destinoAba);
      setMensagemSucesso(
        `Estudo "${estudo.titulo || estudo.disciplina_nome}" aberto para revisão.`
      );
    } catch {
      setErroGeral(
        "Não foi possível abrir o conteúdo deste estudo salvo. O registro pode estar corrompido."
      );
    }
  }

  function handleExportarEstudoSalvoPdf(estudo) {
    setErroGeral("");
    try {
      const bruto = estudo.conteudo_json ?? estudo.conteudoJson;
      const conteudo = typeof bruto === "string" ? JSON.parse(bruto) : bruto;
      exportarEstudoParaPdf({
        tipo: estudo.tipo,
        titulo: estudo.titulo,
        disciplinaNome:
          estudo.disciplina_nome ||
          conteudo?.disciplina_nome ||
          conteudo?.disciplinaNome ||
          "Disciplina",
        disciplinaCodigo:
          conteudo?.disciplina_codigo || conteudo?.disciplinaCodigo || "",
        docenteNome: conteudo?.docente_nome || conteudo?.docenteNome || "",
        topicoFoco:
          estudo.topico_foco ||
          conteudo?.topico_foco ||
          conteudo?.topicoFoco ||
          "",
        criadoEm: estudo.criado_em || estudo.criadoEm,
        guia: conteudo,
      });
    } catch {
      setErroGeral("Não foi possível exportar este estudo salvo para PDF.");
    }
  }

  async function handleExcluirEstudoSalvo(estudo) {
    setErroGeral("");
    setMensagemSucesso("");
    setExcluindoEstudoId(estudo.id);
    try {
      await excluirEstudoIa(estudo.id);
      setEstudosSalvos((prev) => prev.filter((item) => item.id !== estudo.id));
      setItemExclusao(null);
      setMensagemSucesso("Estudo removido de Meus Estudos Salvos.");
    } catch (err) {
      setErroGeral(
        err?.message ||
          "Não foi possível excluir o estudo salvo no momento."
      );
    } finally {
      setExcluindoEstudoId(null);
    }
  }

  function handleConfirmarExclusaoModal() {
    if (!itemExclusao) {
      return;
    }
    if (itemExclusao.tipo === "BLOCO" && itemExclusao.bloco) {
      handleRemoverBloco(itemExclusao.bloco);
    } else if (itemExclusao.tipo === "ESTUDO" && itemExclusao.estudo) {
      handleExcluirEstudoSalvo(itemExclusao.estudo);
    }
  }

  async function handleGerarGuiaSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
    setErroMaterialManual("");

    if (!ofertaId) {
      setErrosCampos({
        ofertaId: "Selecione uma disciplina para gerar o guia de revisão.",
      });
      return;
    }

    setGerandoGuia(true);
    try {
      let arquivoProcessado = materialManualArquivo;

      if (arquivoProcessado?.file && !arquivoProcessado.enviado) {
        setEtapaGeracaoGuia("ENVIANDO_MATERIAL");
        try {
          const respostaUpload = await uploadMaterialManualIA(
            arquivoProcessado.file
          );
          arquivoProcessado = {
            ...arquivoProcessado,
            nome: respostaUpload?.nome || arquivoProcessado.nome,
            mimeType: respostaUpload?.mimeType || arquivoProcessado.mimeType,
            tamanhoBytes:
              respostaUpload?.tamanhoBytes ?? arquivoProcessado.tamanhoBytes,
            enviado: true,
            tipoUpload:
              respostaUpload?.tipo ||
              (respostaUpload?.fileUri ? "GEMINI_FILE" : "TEXTO"),
            fileUri: respostaUpload?.fileUri || null,
            textoExtraido: respostaUpload?.textoExtraido || null,
          };
          setMaterialManualArquivo(arquivoProcessado);
        } catch (errUpload) {
          const msgUpload =
            errUpload?.message ||
            "Não foi possível enviar o material anexado agora. Tente novamente ou reduza o tamanho do arquivo.";
          setErroMaterialManual(msgUpload);
          setErroGeral(msgUpload);
          return;
        }
      }

      setEtapaGeracaoGuia("GERANDO");

      const partesTextoManual = [];
      if (materialManualTexto.trim()) {
        partesTextoManual.push(materialManualTexto.trim());
      }
      if (
        arquivoProcessado?.textoExtraido &&
        arquivoProcessado.textoExtraido.trim()
      ) {
        partesTextoManual.push(
          `--- Arquivo anexado: ${arquivoProcessado.nome} ---\n${arquivoProcessado.textoExtraido.trim()}`
        );
      }
      const textoManualFinal = partesTextoManual.join("\n\n").slice(0, 50000);

      const payload = {
        topico_foco: formGuia.topico_foco.trim() || null,
        quantidade_questoes: Number(formGuia.quantidade_questoes || 5),
        limite_materiais_rag: Number(formGuia.limite_materiais_rag || 8),
        material_manual_texto: textoManualFinal || null,
        material_manual_nome:
          arquivoProcessado?.nome ||
          (textoManualFinal ? "Anotações manuais da aula" : null),
        material_manual_mime_type:
          arquivoProcessado?.mimeType ||
          (textoManualFinal ? "text/plain" : null),
        material_manual_file_uri: arquivoProcessado?.fileUri || null,
      };

      const response = await fetch(
        `${API_BASE_URL}/ia/guia-revisao/${ofertaId}`,
        {
          method: "POST",
          headers: montarHeaders(true),
          body: JSON.stringify(payload),
        }
      );

      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }

      const dados = await response.json();
      setGuiaRevisao(dados);
      setRespostasSimulado({});
      setSimuladoCorrigido(false);
      setTentativaSimulado((prev) => prev + 1);
      setUltimoEstudoSalvoTipo("");
      setMensagemSucesso(
        abaAtiva === "RESUMO"
          ? `Resumo ancorado gerado com ${dados.total_materiais_rag_utilizados ?? 0} material(is) utilizado(s).`
          : `Simulado interativo gerado com ${
              Array.isArray(dados.simulado) ? dados.simulado.length : 0
            } questão(ões) ancorada(s) nos materiais.`
      );
    } catch {
      setErroGeral(
        abaAtiva === "RESUMO"
          ? "Não foi possível gerar o resumo ancorado agora. Tente novamente em alguns instantes."
          : "Não foi possível gerar o simulado interativo agora. Tente novamente em alguns instantes."
      );
    } finally {
      setGerandoGuia(false);
      setEtapaGeracaoGuia("");
    }
  }

  function handleSelecionarRespostaSimulado(chaveQuestao, valor) {
    if (simuladoCorrigido) {
      return;
    }
    const chave = String(chaveQuestao);
    setRespostasSimulado((prev) => ({
      ...prev,
      [chave]: valor,
    }));
  }

  function handleCorrigirSimuladoSubmit(event) {
    event.preventDefault();
    setSimuladoCorrigido(true);
  }

  function handleReiniciarSimulado(event) {
    if (event) {
      event.preventDefault();
      event.stopPropagation();
    }
    setRespostasSimulado({});
    setSimuladoCorrigido(false);
    setTentativaSimulado((prev) => prev + 1);
    if (typeof window !== "undefined") {
      window.requestAnimationFrame(() => {
        if (simuladoInicioRef.current) {
          simuladoInicioRef.current.scrollIntoView({
            behavior: "smooth",
            block: "start",
          });
        }
      });
    }
  }

  const ofertasPorId = useMemo(() => {
    const mapa = new Map();
    ofertas.forEach((oferta) => {
      if (oferta?.ofertaDisciplinaId !== undefined && oferta?.ofertaDisciplinaId !== null) {
        mapa.set(String(oferta.ofertaDisciplinaId), oferta);
      }
    });
    return mapa;
  }, [ofertas]);

  const estudosSalvosFiltrados = useMemo(() => {
    if (filtroTipoSalvo === "TODOS") {
      return estudosSalvos;
    }
    return estudosSalvos.filter(
      (item) => String(item?.tipo || "").toUpperCase() === filtroTipoSalvo
    );
  }, [estudosSalvos, filtroTipoSalvo]);

  const possuiMaterialManual = Boolean(
    materialManualTexto.trim() || materialManualArquivo
  );

  const questoesSimulado = Array.isArray(guiaRevisao?.simulado)
    ? guiaRevisao.simulado
    : [];
  const questoesObjetivas = questoesSimulado.filter(
    (q) => Array.isArray(q.alternativas) && q.alternativas.length > 0
  );
  const acertosObjetivas = simuladoCorrigido
    ? questoesSimulado.filter((q, idx) => {
        const temAlts = Array.isArray(q.alternativas) && q.alternativas.length > 0;
        if (!temAlts) {
          return false;
        }
        const chave = obterChaveQuestaoSimulado(q, idx);
        return alternativaCorrespondeGabarito(
          respostasSimulado[chave],
          q.gabarito
        );
      }).length
    : 0;

  return (
    <section className="space-y-6">
      <header className="flex flex-col gap-3 border-b border-[var(--border-subtle)] pb-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <div className="flex items-center gap-2 text-xs font-medium uppercase tracking-wider text-[var(--color-primary)]">
            <Sparkles className="h-4 w-4" />
            <span>Companheiro de Estudos · Plano, Revisão e Simulado</span>
          </div>
          <h2 className="mt-1 text-xl font-bold tracking-tight text-[var(--text-primary)]">
            Plano Semanal, Resumo Ancorado e Simulado
          </h2>
        </div>

        <nav
          aria-label="Módulos do Companheiro de Estudos"
          className="sincronif-nav-scroll inline-flex max-w-full rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] p-1"
        >
          {[
            { id: "PLANO", label: "Plano Semanal" },
            { id: "RESUMO", label: "Resumo Ancorado" },
            { id: "SIMULADO", label: "Simulado Interativo" },
            {
              id: "SALVOS",
              label:
                estudosSalvos.length > 0
                  ? `Meus Estudos Salvos (${estudosSalvos.length})`
                  : "Meus Estudos Salvos",
            },
          ].map((aba) => (
            <button
              key={aba.id}
              type="button"
              onClick={() => handleSelecionarAba(aba.id)}
              className={`min-h-[38px] shrink-0 whitespace-nowrap rounded-lg px-3 text-xs font-semibold transition-colors cursor-pointer ${
                abaAtiva === aba.id
                  ? "bg-[var(--bg-surface)] text-[var(--color-primary)] shadow-[var(--shadow-surface)]"
                  : "text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              }`}
            >
              {aba.label}
            </button>
          ))}
        </nav>
      </header>

      {erroGeral && (
        <div
          role="alert"
          className="flex items-start gap-3 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)]"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-danger)]" />
          <div className="space-y-1">
            <p className="font-medium">{erroGeral}</p>
            {Object.keys(errosCampos).length > 0 && (
              <ul className="list-disc pl-4 text-xs text-[var(--text-secondary)]">
                {Object.entries(errosCampos).map(([campo, detalhe]) =>
                  detalhe ? (
                    <li key={campo}>
                      <span className="font-mono font-semibold">{campo}:</span>{" "}
                      {detalhe}
                    </li>
                  ) : null
                )}
              </ul>
            )}
          </div>
        </div>
      )}

      {mensagemSucesso && (
        <div
          role="status"
          className="flex items-start gap-3 rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)]"
        >
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-success)]" />
          <p className="font-medium">{mensagemSucesso}</p>
        </div>
      )}

      {abaAtiva === "PLANO" && (
        <div className="space-y-6">
          <form
            onSubmit={handleGerarPlanoSubmit}
            className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]"
          >
            <div className="flex items-center gap-2 text-[var(--color-primary)]">
              <CalendarClock className="h-5 w-5" />
              <h3 className="text-base font-semibold text-[var(--text-primary)]">
                Gerar Plano de Estudos Semanal
              </h3>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label
                  htmlFor="plano-inicio"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Início da Semana
                </label>
                <input
                  id="plano-inicio"
                  name="data_inicio_semana"
                  type="date"
                  value={formPlano.data_inicio_semana}
                  onChange={handleFormPlanoChange}
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="plano-dias"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Horizonte (dias)
                </label>
                <input
                  id="plano-dias"
                  name="dias_horizonte"
                  type="number"
                  min={1}
                  max={14}
                  value={formPlano.dias_horizonte}
                  onChange={handleFormPlanoChange}
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="plano-meta"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Meta Semanal (horas)
                </label>
                <input
                  id="plano-meta"
                  name="horas_meta_semanal"
                  type="number"
                  min={1}
                  max={70}
                  value={formPlano.horas_meta_semanal}
                  onChange={handleFormPlanoChange}
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>
            </div>

            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div>
                <label
                  htmlFor="plano-janelas"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Janelas de Estudo Preferenciais (opcional)
                </label>
                <input
                  id="plano-janelas"
                  name="janelas_estudo_preferenciais"
                  type="text"
                  value={formPlano.janelas_estudo_preferenciais}
                  onChange={handleFormPlanoChange}
                  placeholder="Ex.: Terça e quinta 14h–16h, sábado manhã"
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="plano-foco"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Foco Adicional (opcional)
                </label>
                <input
                  id="plano-foco"
                  name="foco_adicional"
                  type="text"
                  value={formPlano.foco_adicional}
                  onChange={handleFormPlanoChange}
                  placeholder="Ex.: Priorizar prova de Engenharia de Software"
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-4 border-t border-[var(--border-subtle)] pt-4">
              <div className="flex flex-wrap gap-4 text-xs text-[var(--text-secondary)]">
                <label className="inline-flex items-center gap-2 cursor-pointer">
                  <input
                    type="checkbox"
                    name="salvar_na_camada_4"
                    checked={formPlano.salvar_na_camada_4}
                    onChange={handleFormPlanoChange}
                    className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                  />
                  <span>Salvar na agenda pessoal</span>
                </label>
                <label className="inline-flex items-center gap-2 cursor-pointer">
                  <input
                    type="checkbox"
                    name="substituir_blocos_ia_semana"
                    checked={formPlano.substituir_blocos_ia_semana}
                    onChange={handleFormPlanoChange}
                    className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                  />
                  <span>Substituir blocos de IA anteriores desta semana</span>
                </label>
              </div>

              <button
                type="submit"
                disabled={gerandoPlano}
                className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-5 text-sm font-semibold text-[var(--text-on-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 cursor-pointer transition-colors"
              >
                {gerandoPlano ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Montando plano...</span>
                  </>
                ) : (
                  <>
                    <Sparkles className="h-4 w-4" />
                    <span>Gerar Plano Semanal</span>
                  </>
                )}
              </button>
            </div>
          </form>

          {resumoPlano && (
            <div className="space-y-2 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)]">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h4 className="text-sm font-semibold text-[var(--text-primary)]">
                  Estratégia da Semana
                </h4>
                <span className="font-mono text-xs tabular-nums text-[var(--text-secondary)]">
                  {resumoPlano.data_inicio_semana} a{" "}
                  {resumoPlano.data_fim_semana} ·{" "}
                  {resumoPlano.total_horas_planejadas}h planejadas ·{" "}
                  {resumoPlano.provas_e_prazos_considerados} provas/prazos
                </span>
              </div>
              {resumoPlano.resumo_estrategia && (
                <p className="text-sm leading-relaxed text-[var(--text-secondary)]">
                  {resumoPlano.resumo_estrategia}
                </p>
              )}
              {Array.isArray(resumoPlano.alertas_logistica) &&
                resumoPlano.alertas_logistica.length > 0 && (
                  <ul className="rounded-lg border border-[var(--color-warning)] bg-[var(--color-warning-soft)] list-disc pl-7 pr-3 py-2 text-xs text-[var(--text-primary)]">
                    {resumoPlano.alertas_logistica.map((alerta, idx) => (
                      <li key={`alerta-log-${idx}`}>{alerta}</li>
                    ))}
                  </ul>
                )}
            </div>
          )}

          <div className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)]">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[var(--border-subtle)] pb-3">
              <h3 className="text-base font-semibold text-[var(--text-primary)]">
                Blocos de Estudo Editáveis
              </h3>
              <span className="font-mono text-xs tabular-nums text-[var(--text-muted)]">
                {blocosPlano.length} bloco(s)
              </span>
            </div>

            {blocosPlano.length === 0 ? (
              <p className="rounded-xl border border-dashed border-[var(--border-subtle)] py-8 text-center text-sm text-[var(--text-muted)]">
                Gere um plano semanal acima para criar blocos editáveis na sua
                agenda pessoal.
              </p>
            ) : (
              <div className="space-y-4">
                {blocosPlano.map((bloco) => {
                  const metaDisciplina = resolverMetadadosDisciplinaBloco(
                    bloco,
                    ofertasPorId,
                    ofertas
                  );
                  const tomDisciplina = resolverTomCorDisciplina(
                    metaDisciplina.chaveCor
                  );
                  const rotuloDiaData = formatarDiaSemanaCurtoComData(
                    bloco.data_evento
                  );
                  const faixaHora =
                    bloco.hora_inicio && bloco.hora_fim
                      ? `${bloco.hora_inicio} – ${bloco.hora_fim}`
                      : bloco.hora_inicio || "";
                  const classePrioridade = obterClasseTagPrioridade(
                    bloco.prioridade
                  );

                  return (
                    <article
                      key={bloco.localKey}
                      data-study-tone={tomDisciplina}
                      className={`sincronif-study-card overflow-hidden rounded-xl transition-colors ${
                        bloco.concluido ? "opacity-80" : ""
                      }`}
                    >
                      {/* Cabeçalho tintado do card com Dia da Semana + Data + Horário, Disciplina e Prioridade */}
                      <div className="sincronif-study-card-header flex flex-wrap items-center justify-between gap-2.5 px-4 py-2.5">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 py-1 text-xs font-bold text-[var(--text-primary)] shadow-2xs">
                            <CalendarDays
                              aria-hidden="true"
                              className="h-3.5 w-3.5 shrink-0 text-[var(--color-primary)]"
                            />
                            <span>{rotuloDiaData}</span>
                          </span>

                          {faixaHora && (
                            <span className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)]/85 px-2 py-1 font-mono text-xs font-semibold tabular-nums text-[var(--text-secondary)]">
                              <Clock
                                aria-hidden="true"
                                className="h-3.5 w-3.5 shrink-0 text-[var(--text-muted)]"
                              />
                              <span>{faixaHora}</span>
                            </span>
                          )}

                          <span className="sincronif-study-discipline-pill inline-flex max-w-full items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-bold leading-none">
                            <BookOpen
                              aria-hidden="true"
                              className="h-3.5 w-3.5 shrink-0"
                            />
                            <span className="truncate">
                              {metaDisciplina.rotulo}
                            </span>
                          </span>
                        </div>

                        <span
                          className={`inline-flex shrink-0 items-center whitespace-nowrap rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${classePrioridade}`}
                        >
                          Prioridade {formatarPrioridade(bloco.prioridade)}
                        </span>
                      </div>

                      {/* Corpo editável do bloco */}
                      <div className="space-y-3 p-4">
                        <div className="grid grid-cols-1 gap-3 md:grid-cols-12">
                          <div className="md:col-span-5">
                            <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-[var(--text-muted)]">
                              Título do Bloco
                            </label>
                            <input
                              type="text"
                              value={bloco.titulo}
                              onChange={(e) =>
                                handleBlocoFieldChange(
                                  bloco.localKey,
                                  "titulo",
                                  e.target.value
                                )
                              }
                              className="min-h-[40px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 text-sm font-medium text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                            />
                          </div>

                          <div className="md:col-span-3">
                            <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-[var(--text-muted)]">
                              Data
                            </label>
                            <input
                              type="date"
                              value={bloco.data_evento}
                              onChange={(e) =>
                                handleBlocoFieldChange(
                                  bloco.localKey,
                                  "data_evento",
                                  e.target.value
                                )
                              }
                              className="min-h-[40px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                            />
                          </div>

                          <div className="md:col-span-2">
                            <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-[var(--text-muted)]">
                              Início
                            </label>
                            <input
                              type="time"
                              value={bloco.hora_inicio}
                              onChange={(e) =>
                                handleBlocoFieldChange(
                                  bloco.localKey,
                                  "hora_inicio",
                                  e.target.value
                                )
                              }
                              className="min-h-[40px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                            />
                          </div>

                          <div className="md:col-span-2">
                            <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-[var(--text-muted)]">
                              Fim
                            </label>
                            <input
                              type="time"
                              value={bloco.hora_fim}
                              onChange={(e) =>
                                handleBlocoFieldChange(
                                  bloco.localKey,
                                  "hora_fim",
                                  e.target.value
                                )
                              }
                              className="min-h-[40px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                            />
                          </div>
                        </div>

                        <div>
                          <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-[var(--text-muted)]">
                            Descrição / Foco do Bloco
                          </label>
                          <textarea
                            rows={3}
                            value={bloco.descricao}
                            onChange={(e) =>
                              handleBlocoFieldChange(
                                bloco.localKey,
                                "descricao",
                                e.target.value
                              )
                            }
                            placeholder="Plano de estudo / foco do bloco"
                            className="w-full resize-y rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-2 text-sm leading-relaxed text-[var(--text-secondary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                          />
                        </div>

                        {bloco.motivo_agendamento && (
                          <p className="text-xs leading-relaxed text-[var(--text-muted)]">
                            {bloco.motivo_agendamento}
                          </p>
                        )}

                        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--border-subtle)] pt-3">
                          <label className="inline-flex items-center gap-2 text-xs font-medium text-[var(--text-secondary)] cursor-pointer">
                            <input
                              type="checkbox"
                              checked={Boolean(bloco.concluido)}
                              onChange={(e) =>
                                handleBlocoFieldChange(
                                  bloco.localKey,
                                  "concluido",
                                  e.target.checked
                                )
                              }
                              className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                            />
                            <span>Concluído</span>
                          </label>

                          <div className="flex items-center gap-2">
                            <button
                              type="button"
                              onClick={() => handleSalvarBlocoCamada4(bloco)}
                              disabled={salvandoBlocoKey === bloco.localKey}
                              className="inline-flex min-h-[38px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-3.5 text-xs font-semibold text-[var(--text-on-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 cursor-pointer transition-colors"
                            >
                              {salvandoBlocoKey === bloco.localKey ? (
                                <Loader2 className="h-3.5 w-3.5 animate-spin" />
                              ) : (
                                <Save className="h-3.5 w-3.5" />
                              )}
                              <span>
                                {bloco.evento_pessoal_id
                                  ? "Salvar edição"
                                  : "Salvar na agenda"}
                              </span>
                            </button>

                            <button
                              type="button"
                              onClick={() =>
                                setItemExclusao({ tipo: "BLOCO", bloco })
                              }
                              aria-label={`Remover bloco ${bloco.titulo}`}
                              className="inline-flex min-h-[38px] items-center justify-center rounded-lg border border-transparent px-2.5 text-[var(--text-muted)] hover:border-[var(--color-danger)]/30 hover:bg-[var(--color-danger-soft)] hover:text-[var(--color-danger)] cursor-pointer transition-colors"
                            >
                              <Trash2 className="h-4 w-4" />
                            </button>
                          </div>
                        </div>
                      </div>
                    </article>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      )}

      {(abaAtiva === "RESUMO" || abaAtiva === "SIMULADO") && (
        <form
          onSubmit={handleGerarGuiaSubmit}
          className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]"
        >
          <div className="flex items-center gap-2 text-[var(--color-primary)]">
            <BookOpen className="h-5 w-5" />
            <h3 className="text-base font-semibold text-[var(--text-primary)]">
              {abaAtiva === "RESUMO"
                ? "Gerar Resumo Ancorado com Materiais da Turma"
                : "Gerar Simulado Interativo com Materiais da Turma"}
            </h3>
          </div>

          <div className="grid grid-cols-1 gap-4 md:grid-cols-12">
            <div
              className={
                abaAtiva === "RESUMO" ? "md:col-span-6" : "md:col-span-5"
              }
            >
              <label
                htmlFor="guia-oferta"
                className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
              >
                Disciplina / Oferta
              </label>
              <select
                id="guia-oferta"
                value={ofertaId}
                onChange={(e) => setOfertaId(e.target.value)}
                disabled={carregandoOfertas || gerandoGuia}
                className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
              >
                {carregandoOfertas ? (
                  <option value="">Carregando disciplinas...</option>
                ) : ofertas.length === 0 ? (
                  <option value="">Nenhuma disciplina matriculada</option>
                ) : (
                  ofertas.map((oferta) => (
                    <option
                      key={oferta.ofertaDisciplinaId}
                      value={oferta.ofertaDisciplinaId}
                    >
                      {oferta.rotulo}
                    </option>
                  ))
                )}
              </select>
              {errosCampos.ofertaId && (
                <p className="mt-1 text-xs text-[var(--color-danger)]">
                  {errosCampos.ofertaId}
                </p>
              )}
            </div>

            <div
              className={
                abaAtiva === "RESUMO" ? "md:col-span-6" : "md:col-span-5"
              }
            >
              <label
                htmlFor="guia-topico"
                className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
              >
                Tópico de Foco (opcional)
              </label>
              <input
                id="guia-topico"
                name="topico_foco"
                type="text"
                value={formGuia.topico_foco}
                onChange={handleFormGuiaChange}
                placeholder="Ex.: Normalização e Transações ACID"
                className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
              />
            </div>

            {abaAtiva === "SIMULADO" && (
              <div className="md:col-span-2">
                <label
                  htmlFor="guia-questoes"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Questões
                </label>
                <input
                  id="guia-questoes"
                  name="quantidade_questoes"
                  type="number"
                  min={1}
                  max={15}
                  value={formGuia.quantidade_questoes}
                  onChange={handleFormGuiaChange}
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>
            )}
          </div>

          {/* Bloco recolhível: Material da aula fornecido manualmente pelo estudante */}
          <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/60">
            <button
              type="button"
              onClick={() => setMostrarMaterialManual((prev) => !prev)}
              aria-expanded={mostrarMaterialManual}
              className="flex w-full items-center justify-between gap-3 px-4 py-3 text-left text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)]/60 rounded-xl cursor-pointer transition-colors"
            >
              <span className="inline-flex items-center gap-2">
                <Paperclip
                  aria-hidden="true"
                  className="h-4 w-4 shrink-0 text-[var(--color-primary)]"
                />
                <span>Adicionar material da aula manualmente (opcional)</span>
                {possuiMaterialManual && (
                  <span className="rounded-full bg-[var(--color-sage-soft)] px-2 py-0.5 text-[11px] font-semibold text-[var(--color-primary)]">
                    Anexado
                  </span>
                )}
              </span>
              {mostrarMaterialManual ? (
                <ChevronUp className="h-4 w-4 shrink-0 text-[var(--text-muted)]" />
              ) : (
                <ChevronDown className="h-4 w-4 shrink-0 text-[var(--text-muted)]" />
              )}
            </button>

            {mostrarMaterialManual && (
              <div className="space-y-3 border-t border-[var(--border-subtle)] px-4 py-3.5">
                <div>
                  <label
                    htmlFor="material-manual-texto"
                    className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                  >
                    Colar anotações, resumo da aula ou trechos de slides
                  </label>
                  <textarea
                    id="material-manual-texto"
                    rows={4}
                    value={materialManualTexto}
                    onChange={(e) => setMaterialManualTexto(e.target.value)}
                    disabled={gerandoGuia}
                    placeholder="Cole aqui anotações do caderno, trechos de slides ou pontos destacados pelo docente..."
                    className="w-full resize-y rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-2 text-sm leading-relaxed text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                  />
                </div>

                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div className="flex flex-wrap items-center gap-2.5">
                    <label className="inline-flex min-h-[38px] items-center gap-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] cursor-pointer transition-colors">
                      <Upload aria-hidden="true" className="h-3.5 w-3.5 text-[var(--color-primary)]" />
                      <span>Anexar arquivo (.pdf, .txt, .md)</span>
                      <input
                        ref={inputArquivoMaterialRef}
                        type="file"
                        accept=".pdf,.txt,.md,application/pdf,text/plain,text/markdown"
                        onChange={handleAnexarArquivoMaterialManual}
                        disabled={gerandoGuia}
                        className="sr-only"
                      />
                    </label>
                    <span className="text-[11px] text-[var(--text-muted)]">
                      Máximo de 30 MB
                    </span>
                  </div>

                  {materialManualArquivo && (
                    <div className="inline-flex max-w-full items-center gap-2 rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3 py-1.5 text-xs text-[var(--text-primary)]">
                      <FileText
                        aria-hidden="true"
                        className="h-3.5 w-3.5 shrink-0 text-[var(--color-primary)]"
                      />
                      <span className="max-w-[220px] truncate font-medium">
                        {materialManualArquivo.nome}
                      </span>
                      <span className="font-mono text-[11px] text-[var(--text-muted)]">
                        · {formatarTamanhoArquivo(materialManualArquivo.tamanhoBytes)}
                      </span>
                      <button
                        type="button"
                        onClick={handleRemoverArquivoMaterialManual}
                        disabled={gerandoGuia}
                        aria-label="Remover arquivo anexado"
                        className="inline-flex items-center gap-1 rounded px-1.5 py-0.5 text-[11px] font-semibold text-[var(--color-danger)] hover:bg-[var(--color-danger-soft)] disabled:opacity-50 cursor-pointer"
                      >
                        <X className="h-3 w-3" />
                        <span>Remover</span>
                      </button>
                    </div>
                  )}
                </div>

                {erroMaterialManual && (
                  <p role="alert" className="text-xs font-medium text-[var(--color-danger)]">
                    {erroMaterialManual}
                  </p>
                )}
              </div>
            )}
          </div>

          <div className="flex justify-end border-t border-[var(--border-subtle)] pt-4">
            <button
              type="submit"
              disabled={gerandoGuia}
              className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-5 text-sm font-semibold text-[var(--text-on-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 cursor-pointer transition-colors"
            >
              {gerandoGuia ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  <span>
                    {etapaGeracaoGuia === "ENVIANDO_MATERIAL"
                      ? "Enviando material..."
                      : abaAtiva === "RESUMO"
                      ? "Gerando resumo ancorado..."
                      : "Gerando simulado interativo..."}
                  </span>
                </>
              ) : (
                <>
                  <BookOpen className="h-4 w-4" />
                  <span>
                    {abaAtiva === "RESUMO"
                      ? "Gerar Resumo Ancorado"
                      : "Gerar Simulado Interativo"}
                  </span>
                </>
              )}
            </button>
          </div>
        </form>
      )}

      {abaAtiva === "RESUMO" && !guiaRevisao && (
        <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]">
          <p className="rounded-xl border border-dashed border-[var(--border-subtle)] py-10 text-center text-sm text-[var(--text-muted)]">
            Selecione uma disciplina acima e clique em &ldquo;Gerar Resumo
            Ancorado&rdquo; para criar uma síntese baseada nos materiais da
            turma.
          </p>
        </div>
      )}

      {abaAtiva === "RESUMO" && guiaRevisao && (
        <div ref={resumoConteudoRef} className="space-y-6">
          <article className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]">
            <div className="flex flex-wrap items-start justify-between gap-3 border-b border-[var(--border-subtle)] pb-3.5">
              <div>
                <h3 className="text-base font-bold text-[var(--text-primary)]">
                  {guiaRevisao.disciplina_codigo
                    ? `${guiaRevisao.disciplina_codigo} · `
                    : ""}
                  {guiaRevisao.disciplina_nome}
                </h3>
                <p className="text-xs text-[var(--text-muted)]">
                  Docente: {guiaRevisao.docente_nome || "—"} · Foco:{" "}
                  {guiaRevisao.topico_foco || "Ementa completa"} ·{" "}
                  <span className="font-mono font-semibold tabular-nums text-[var(--color-primary)]">
                    {guiaRevisao.total_materiais_rag_utilizados ?? 0} material(is) utilizado(s)
                  </span>
                </p>
              </div>

              <div data-no-print="true" className="flex flex-wrap items-center gap-2">
                <button
                  type="button"
                  onClick={() => handleSalvarEstudoAtual("RESUMO")}
                  disabled={salvandoEstudoTipo === "RESUMO"}
                  className="inline-flex min-h-[36px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-60 cursor-pointer transition-colors"
                >
                  {salvandoEstudoTipo === "RESUMO" ? (
                    <Loader2 className="h-3.5 w-3.5 animate-spin" />
                  ) : ultimoEstudoSalvoTipo === "RESUMO" ? (
                    <BookmarkCheck className="h-3.5 w-3.5 text-[var(--color-success)]" />
                  ) : (
                    <Bookmark className="h-3.5 w-3.5 text-[var(--color-primary)]" />
                  )}
                  <span>
                    {ultimoEstudoSalvoTipo === "RESUMO"
                      ? "Salvo nos seus estudos"
                      : "Salvar estudo"}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() => handleExportarEstudoAtualPdf("RESUMO")}
                  className="inline-flex min-h-[36px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-3 py-1.5 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] cursor-pointer transition-colors"
                >
                  <Printer className="h-3.5 w-3.5 text-[var(--color-primary)]" />
                  <span>Exportar PDF</span>
                </button>
              </div>
            </div>

            <p className="text-sm leading-relaxed text-[var(--text-secondary)]">
              {guiaRevisao.resumo_geral}
            </p>

            {Array.isArray(guiaRevisao.topicos_chave) &&
              guiaRevisao.topicos_chave.length > 0 && (
                <div className="space-y-4 border-t border-[var(--border-subtle)] pt-4">
                  <h4 className="text-sm font-semibold text-[var(--text-primary)]">
                    Tópicos-Chave Ancorados
                  </h4>
                  <div className="divide-y divide-[var(--border-subtle)]">
                    {guiaRevisao.topicos_chave.map((topico, index) => (
                      <div key={`topico-${index}`} className="py-3">
                        <div className="flex flex-wrap items-baseline justify-between gap-2">
                          <h5 className="text-sm font-semibold text-[var(--color-primary)]">
                            {topico.titulo}
                          </h5>
                          {topico.referencia_material && (
                            <span className="font-mono text-[11px] text-[var(--text-muted)]">
                              Fonte: {topico.referencia_material}
                            </span>
                          )}
                        </div>
                        <p className="mt-1 text-sm text-[var(--text-secondary)]">
                          {topico.sintese}
                        </p>
                        {Array.isArray(topico.pontos_criticos) &&
                          topico.pontos_criticos.length > 0 && (
                            <ul className="mt-2 list-disc space-y-0.5 pl-5 text-xs text-[var(--text-secondary)]">
                              {topico.pontos_criticos.map((ponto, pIdx) => (
                                <li key={`ponto-${index}-${pIdx}`}>{ponto}</li>
                              ))}
                            </ul>
                          )}
                      </div>
                    ))}
                  </div>
                </div>
              )}
          </article>

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            {guiaRevisao.estilo_docente && (
              <div className="space-y-3 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)] lg:col-span-6">
                <h4 className="text-sm font-semibold text-[var(--text-primary)]">
                  Perfil Avaliativo e Estilo Docente
                </h4>
                <p className="text-sm text-[var(--text-secondary)]">
                  {guiaRevisao.estilo_docente.perfil_avaliativo}
                </p>
                {guiaRevisao.estilo_docente.enfase_teoria_vs_pratica && (
                  <p className="text-xs text-[var(--text-secondary)]">
                    <span className="font-semibold text-[var(--text-primary)]">
                      Ênfase:
                    </span>{" "}
                    {guiaRevisao.estilo_docente.enfase_teoria_vs_pratica}
                  </p>
                )}
                {Array.isArray(guiaRevisao.estilo_docente.padroes_cobranca) &&
                  guiaRevisao.estilo_docente.padroes_cobranca.length > 0 && (
                    <div>
                      <p className="text-xs font-semibold text-[var(--text-primary)]">
                        Padrões de cobrança observados:
                      </p>
                      <ul className="mt-1 list-disc space-y-0.5 pl-5 text-xs text-[var(--text-secondary)]">
                        {guiaRevisao.estilo_docente.padroes_cobranca.map(
                          (padrao, idx) => (
                            <li key={`padrao-${idx}`}>{padrao}</li>
                          )
                        )}
                      </ul>
                    </div>
                  )}
              </div>
            )}

            <div className="space-y-3 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)] lg:col-span-6">
              <h4 className="text-sm font-semibold text-[var(--text-primary)]">
                Dicas Práticas e Materiais Consultados
              </h4>

              {Array.isArray(guiaRevisao.dicas_estudo) &&
                guiaRevisao.dicas_estudo.length > 0 && (
                  <ul className="list-disc space-y-1 pl-5 text-xs text-[var(--text-secondary)]">
                    {guiaRevisao.dicas_estudo.map((dica, idx) => (
                      <li key={`dica-${idx}`}>{dica}</li>
                    ))}
                  </ul>
                )}

              {Array.isArray(guiaRevisao.materiais_referenciados) &&
                guiaRevisao.materiais_referenciados.length > 0 && (
                  <div className="border-t border-[var(--border-subtle)] pt-3">
                    <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-[var(--text-muted)]">
                      Materiais da disciplina utilizados
                    </p>
                    <ul className="divide-y divide-[var(--border-subtle)] text-xs">
                      {guiaRevisao.materiais_referenciados.map((mat) => (
                        <li
                          key={mat.material_id}
                          className="flex items-center justify-between gap-2 py-1.5"
                        >
                          <span className="truncate font-medium text-[var(--text-primary)]">
                            {mat.titulo}
                          </span>
                          <span className="shrink-0 font-mono tabular-nums text-[var(--text-muted)]">
                            {formatarTipoMaterial(mat.tipo_material)}
                          </span>
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
            </div>
          </div>
        </div>
      )}

      {abaAtiva === "SIMULADO" && (
        <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]">
          {!guiaRevisao || questoesSimulado.length === 0 ? (
            <p className="rounded-xl border border-dashed border-[var(--border-subtle)] py-10 text-center text-sm text-[var(--text-muted)]">
              Selecione uma disciplina acima e clique em &ldquo;Gerar Simulado
              Interativo&rdquo; para praticar questões ancoradas nos materiais
              da turma.
            </p>
          ) : (
            <form onSubmit={handleCorrigirSimuladoSubmit} className="space-y-6">
              <div className="flex flex-wrap items-start justify-between gap-3 border-b border-[var(--border-subtle)] pb-4">
                <div>
                  <h3 className="text-base font-semibold text-[var(--text-primary)]">
                    Simulado Interativo · {guiaRevisao.disciplina_nome}
                  </h3>
                  <p className="text-xs text-[var(--text-muted)]">
                    Responda às questões e clique em &ldquo;Corrigir
                    Simulado&rdquo; para conferir o gabarito comentado.
                  </p>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  {simuladoCorrigido && (
                    <div className="mr-1 font-mono text-sm font-bold tabular-nums text-[var(--color-primary)]">
                      Acertos objetivos: {acertosObjetivas}/
                      {questoesObjetivas.length}
                    </div>
                  )}

                  <button
                    type="button"
                    onClick={() => handleSalvarEstudoAtual("SIMULADO")}
                    disabled={salvandoEstudoTipo === "SIMULADO"}
                    className="inline-flex min-h-[36px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-60 cursor-pointer transition-colors"
                  >
                    {salvandoEstudoTipo === "SIMULADO" ? (
                      <Loader2 className="h-3.5 w-3.5 animate-spin" />
                    ) : ultimoEstudoSalvoTipo === "SIMULADO" ? (
                      <BookmarkCheck className="h-3.5 w-3.5 text-[var(--color-success)]" />
                    ) : (
                      <Bookmark className="h-3.5 w-3.5 text-[var(--color-primary)]" />
                    )}
                    <span>
                      {ultimoEstudoSalvoTipo === "SIMULADO"
                        ? "Salvo nos seus estudos"
                        : "Salvar estudo"}
                    </span>
                  </button>

                  <button
                    type="button"
                    onClick={() => handleExportarEstudoAtualPdf("SIMULADO")}
                    className="inline-flex min-h-[36px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-3 py-1.5 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] cursor-pointer transition-colors"
                  >
                    <Printer className="h-3.5 w-3.5 text-[var(--color-primary)]" />
                    <span>Exportar PDF</span>
                  </button>
                </div>
              </div>

              <div
                ref={simuladoInicioRef}
                key={`simulado-tentativa-${tentativaSimulado}`}
                className="space-y-6 scroll-mt-6"
              >
                {questoesSimulado.map((questao, qIdx) => {
                  const chaveQuestao = obterChaveQuestaoSimulado(questao, qIdx);
                  const numeroExibicao = questao.numero ?? qIdx + 1;
                  const temAlternativas =
                    Array.isArray(questao.alternativas) &&
                    questao.alternativas.length > 0;
                  const respostaUsuario =
                    respostasSimulado[chaveQuestao] || "";
                  const acertou =
                    simuladoCorrigido &&
                    temAlternativas &&
                    alternativaCorrespondeGabarito(
                      respostaUsuario,
                      questao.gabarito
                    );

                  return (
                    <div
                      key={`t-${tentativaSimulado}-q-${chaveQuestao}`}
                      className="space-y-3 border-b border-[var(--border-subtle)] pb-6 last:border-b-0 last:pb-0"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-[var(--text-muted)]">
                        <span className="font-mono font-semibold text-[var(--color-primary)]">
                          Questão {numeroExibicao}
                        </span>
                        <span className="font-mono">
                          {formatarTipoQuestao(questao.tipo)} ·{" "}
                          {formatarDificuldade(questao.nivel_dificuldade)}
                          {questao.topico_relacionado
                            ? ` · ${questao.topico_relacionado}`
                            : ""}
                        </span>
                      </div>

                      <p className="text-sm font-medium leading-relaxed text-[var(--text-primary)]">
                        {questao.enunciado}
                      </p>

                      {temAlternativas ? (
                        <div className="space-y-2">
                          {questao.alternativas.map((alt, idx) => {
                            const selecionada = respostaUsuario === alt;
                            const ehCorreta =
                              simuladoCorrigido &&
                              alternativaCorrespondeGabarito(
                                alt,
                                questao.gabarito
                              );
                            const marcadaErrada =
                              simuladoCorrigido && selecionada && !ehCorreta;

                            let estiloBotao =
                              "border-[var(--border-subtle)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:border-[var(--border-strong)] hover:bg-[var(--bg-surface-hover)]";
                            if (ehCorreta) {
                              estiloBotao =
                                "border-[var(--color-success)] bg-[var(--color-success-soft)] text-[var(--text-primary)] font-medium";
                            } else if (marcadaErrada) {
                              estiloBotao =
                                "border-[var(--color-danger)] bg-[var(--color-danger-soft)] text-[var(--text-primary)]";
                            } else if (selecionada) {
                              estiloBotao =
                                "border-[var(--color-primary)] bg-[var(--color-sage-soft)] text-[var(--text-primary)] font-medium";
                            }

                            return (
                              <button
                                key={`t-${tentativaSimulado}-q-${chaveQuestao}-alt-${idx}`}
                                type="button"
                                aria-pressed={selecionada}
                                onClick={() =>
                                  handleSelecionarRespostaSimulado(
                                    chaveQuestao,
                                    alt
                                  )
                                }
                                className={`flex min-h-[44px] w-full items-center justify-between gap-3 rounded-lg border px-3.5 py-2.5 text-left text-sm transition-colors cursor-pointer ${estiloBotao}`}
                              >
                                <span>{alt}</span>
                                {ehCorreta && (
                                  <span className="shrink-0 font-mono text-xs font-semibold text-[var(--color-success)]">
                                    Gabarito
                                  </span>
                                )}
                                {marcadaErrada && (
                                  <span className="shrink-0 font-mono text-xs font-semibold text-[var(--color-danger)]">
                                    Sua escolha
                                  </span>
                                )}
                              </button>
                            );
                          })}
                        </div>
                      ) : (
                        <textarea
                          key={`t-${tentativaSimulado}-q-${chaveQuestao}-txt`}
                          rows={3}
                          value={respostaUsuario}
                          disabled={simuladoCorrigido}
                          onChange={(e) =>
                            handleSelecionarRespostaSimulado(
                              chaveQuestao,
                              e.target.value
                            )
                          }
                          placeholder="Escreva sua resposta discursiva..."
                          className="w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-2 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none disabled:bg-[var(--bg-surface-muted)]"
                        />
                      )}

                      {simuladoCorrigido && (
                        <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] px-4 py-3 text-xs text-[var(--text-secondary)]">
                          <p className="font-semibold text-[var(--text-primary)]">
                            {temAlternativas
                              ? acertou
                                ? "Resultado: Correta"
                                : "Resultado: Incorreta"
                              : "Autoavaliação"}
                            {" · "}Gabarito:{" "}
                            <span className="font-mono text-[var(--color-primary)]">
                              {questao.gabarito}
                            </span>
                          </p>
                          {questao.justificativa && (
                            <p className="mt-1 leading-relaxed text-[var(--text-secondary)]">
                              {questao.justificativa}
                            </p>
                          )}
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>

              <div className="flex flex-wrap items-center justify-end gap-3 border-t border-[var(--border-subtle)] pt-4">
                {simuladoCorrigido ? (
                  <button
                    key="btn-refazer-simulado"
                    type="button"
                    onClick={handleReiniciarSimulado}
                    className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-4 text-sm font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] cursor-pointer transition-colors"
                  >
                    <RotateCcw className="h-4 w-4" />
                    <span>Refazer Simulado</span>
                  </button>
                ) : (
                  <button
                    key="btn-corrigir-simulado"
                    type="submit"
                    className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-5 text-sm font-semibold text-[var(--text-on-primary)] hover:bg-[var(--color-primary-hover)] cursor-pointer transition-colors"
                  >
                    <ClipboardCheck className="h-4 w-4" />
                    <span>Corrigir Simulado</span>
                  </button>
                )}
              </div>
            </form>
          )}
        </div>
      )}

      {abaAtiva === "SALVOS" && (
        <div className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]">
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[var(--border-subtle)] pb-4">
            <div>
              <h3 className="text-base font-semibold text-[var(--text-primary)]">
                Meus Estudos Salvos
              </h3>
              <p className="text-xs text-[var(--text-muted)]">
                Reabra resumos ancorados e simulados interativos salvos para
                revisar ou exportar em PDF.
              </p>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <div
                role="group"
                aria-label="Filtrar estudos salvos por tipo"
                className="inline-flex rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] p-0.5"
              >
                {[
                  { id: "TODOS", label: "Todos" },
                  { id: "RESUMO", label: "Resumos" },
                  { id: "SIMULADO", label: "Simulados" },
                ].map((filtro) => (
                  <button
                    key={filtro.id}
                    type="button"
                    onClick={() => setFiltroTipoSalvo(filtro.id)}
                    aria-pressed={filtroTipoSalvo === filtro.id}
                    className={`min-h-[32px] whitespace-nowrap rounded-md px-2.5 text-xs font-semibold cursor-pointer transition-colors ${
                      filtroTipoSalvo === filtro.id
                        ? "bg-[var(--bg-surface)] text-[var(--color-primary)] shadow-2xs"
                        : "text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                    }`}
                  >
                    {filtro.label}
                  </button>
                ))}
              </div>

              <button
                type="button"
                onClick={recarregarEstudosSalvos}
                disabled={carregandoEstudosSalvos}
                className="inline-flex min-h-[34px] items-center gap-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-60 cursor-pointer"
              >
                <RotateCcw
                  className={`h-3.5 w-3.5 ${carregandoEstudosSalvos ? "animate-spin" : ""}`}
                />
                <span>Atualizar</span>
              </button>
            </div>
          </div>

          {carregandoEstudosSalvos ? (
            <div className="space-y-3">
              {[1, 2, 3].map((item) => (
                <div
                  key={item}
                  className="h-20 animate-pulse rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]"
                />
              ))}
            </div>
          ) : estudosSalvosFiltrados.length === 0 ? (
            <div className="rounded-xl border border-dashed border-[var(--border-subtle)] py-10 px-4 text-center">
              <p className="text-sm text-[var(--text-muted)]">
                {estudosSalvos.length === 0
                  ? "Você ainda não salvou nenhum resumo ou simulado. Gere um estudo nas abas ao lado e clique em \"Salvar estudo\"."
                  : "Nenhum estudo salvo encontrado para o filtro selecionado."}
              </p>
            </div>
          ) : (
            <ul className="space-y-3">
              {estudosSalvosFiltrados.map((estudo) => {
                const ehSimulado =
                  String(estudo.tipo || "").toUpperCase() === "SIMULADO";
                return (
                  <li
                    key={estudo.id}
                    className="flex flex-col justify-between gap-3 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/50 p-4 sm:flex-row sm:items-center"
                  >
                    <div className="min-w-0 space-y-1">
                      <div className="flex flex-wrap items-center gap-2 text-xs">
                        <span
                          className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-[11px] font-bold leading-none ${
                            ehSimulado
                              ? "sincronif-classroom-badge"
                              : "bg-[var(--color-sage-soft)] text-[var(--color-primary)] border border-[var(--border-strong)]"
                          }`}
                        >
                          {ehSimulado ? "Simulado" : "Resumo"}
                        </span>
                        {estudo.disciplina_nome && (
                          <span className="font-semibold text-[var(--text-primary)]">
                            {estudo.disciplina_nome}
                          </span>
                        )}
                        <span className="font-mono text-[11px] tabular-nums text-[var(--text-muted)]">
                          {formatarDataHoraCurtaPtBr(estudo.criado_em)}
                        </span>
                      </div>

                      <h4 className="truncate text-sm font-bold text-[var(--text-primary)]">
                        {estudo.titulo}
                      </h4>

                      {estudo.topico_foco && (
                        <p className="text-xs text-[var(--text-secondary)]">
                          Tópico: {estudo.topico_foco}
                        </p>
                      )}
                    </div>

                    <div className="flex shrink-0 flex-wrap items-center gap-2">
                      <button
                        type="button"
                        onClick={() => handleAbrirEstudoSalvo(estudo)}
                        className="inline-flex min-h-[36px] items-center gap-1.5 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-3 py-1.5 text-xs font-semibold text-[var(--text-on-primary)] hover:bg-[var(--color-primary-hover)] cursor-pointer transition-colors"
                      >
                        <BookOpen className="h-3.5 w-3.5" />
                        <span>Abrir para revisar</span>
                      </button>

                      <button
                        type="button"
                        onClick={() => handleExportarEstudoSalvoPdf(estudo)}
                        className="inline-flex min-h-[36px] items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] cursor-pointer transition-colors"
                      >
                        <Printer className="h-3.5 w-3.5 text-[var(--color-primary)]" />
                        <span>Exportar PDF</span>
                      </button>

                      <button
                        type="button"
                        onClick={() =>
                          setItemExclusao({ tipo: "ESTUDO", estudo })
                        }
                        disabled={excluindoEstudoId === estudo.id}
                        aria-label={`Excluir estudo salvo ${estudo.titulo}`}
                        className="inline-flex min-h-[36px] items-center justify-center rounded-lg border border-transparent px-2.5 text-[var(--text-muted)] hover:border-[var(--color-danger)]/30 hover:bg-[var(--color-danger-soft)] hover:text-[var(--color-danger)] disabled:opacity-50 cursor-pointer transition-colors"
                      >
                        {excluindoEstudoId === estudo.id ? (
                          <Loader2 className="h-4 w-4 animate-spin" />
                        ) : (
                          <Trash2 className="h-4 w-4" />
                        )}
                      </button>
                    </div>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      )}

      <ConfirmDeleteModal
        isOpen={Boolean(itemExclusao)}
        title={
          itemExclusao?.tipo === "ESTUDO"
            ? "Excluir estudo salvo"
            : "Remover bloco de estudo"
        }
        message={
          itemExclusao?.tipo === "ESTUDO"
            ? "Tem certeza que deseja excluir este estudo de Meus Estudos Salvos? Esta ação não poderá ser desfeita."
            : "Tem certeza que deseja remover este bloco do seu plano semanal de estudos?"
        }
        itemName={
          itemExclusao?.tipo === "ESTUDO"
            ? itemExclusao?.estudo?.titulo || ""
            : itemExclusao?.bloco?.titulo || ""
        }
        confirmLabel={itemExclusao?.tipo === "ESTUDO" ? "Excluir estudo" : "Remover bloco"}
        loading={
          itemExclusao?.tipo === "ESTUDO"
            ? Boolean(excluindoEstudoId)
            : excluindoBloco
        }
        onConfirm={handleConfirmarExclusaoModal}
        onCancel={() => {
          if (!excluindoBloco && !excluindoEstudoId) {
            setItemExclusao(null);
          }
        }}
      />
    </section>
  );
}
