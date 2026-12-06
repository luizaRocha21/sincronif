import type {
  ClassroomDomSnapshot,
  ClassroomTurmaDetectada,
  ItemExtensaoClassroomDto,
  MensagemExtensao,
  RespostaInspecaoClassroom,
  RespostaSincronizacaoClassroom,
  SyncClassroomExtensaoRequestDto,
  SyncClassroomResponseDto,
  TipoMaterialClassroom,
} from "./types.ts";

const MAX_ITENS_LOTE = 200;

const MESES_MAPA: Record<string, number> = {
  jan: 0,
  janeiro: 0,
  january: 0,
  fev: 1,
  feb: 1,
  fevereiro: 1,
  february: 1,
  mar: 2,
  marco: 2,
  março: 2,
  march: 2,
  abr: 3,
  apr: 3,
  abril: 3,
  april: 3,
  mai: 4,
  may: 4,
  maio: 4,
  jun: 5,
  junho: 5,
  june: 5,
  jul: 6,
  julho: 6,
  july: 6,
  ago: 7,
  aug: 7,
  agosto: 7,
  august: 7,
  set: 8,
  sep: 8,
  sept: 8,
  setembro: 8,
  september: 8,
  out: 9,
  oct: 9,
  outubro: 9,
  october: 9,
  nov: 10,
  novembro: 10,
  november: 10,
  dez: 11,
  dec: 11,
  dezembro: 11,
  december: 11,
};

function limparTexto(valor: string | null | undefined): string {
  return (valor || "").replace(/\s+/g, " ").trim();
}

function truncar(valor: string, limite: number): string {
  return valor.length <= limite ? valor : valor.slice(0, limite).trim();
}

function gerarHashEstavel(entrada: string): string {
  let hash = 5381;
  for (let i = 0; i < entrada.length; i += 1) {
    hash = (hash * 33) ^ entrada.charCodeAt(i);
  }
  return (hash >>> 0).toString(36);
}

function extrairCourseIdDaUrl(url: string): string | null {
  const match = url.match(/\/(?:c|w|g)\/([A-Za-z0-9_-]+)/);
  return match ? match[1] : null;
}

function extrairActivityIdDaUrl(url: string): string | null {
  const match = url.match(/\/(?:a|m|sa|p|details)\/([A-Za-z0-9_-]+)/);
  return match ? match[1] : null;
}

function inferirTipoMaterial(
  url: string | null,
  titulo: string,
  conteudo: string,
  temPrazo: boolean
): TipoMaterialClassroom {
  const texto = `${titulo} ${conteudo}`.toLowerCase();

  if (texto.includes("ementa")) {
    return "EMENTA";
  }
  if (texto.includes("plano de ensino") || texto.includes("plano de curso")) {
    return "PLANO_ENSINO";
  }
  if (texto.includes("lista de exerc") || texto.includes("exercício")) {
    return "LISTA_EXERCICIO";
  }
  if (texto.includes("slide") || texto.includes(".pptx") || texto.includes("apresentação")) {
    return "SLIDE";
  }
  if (url && /\/(?:a|sa)\//.test(url)) {
    return "ATIVIDADE";
  }
  if (temPrazo || texto.includes("entrega") || texto.includes("atividade") || texto.includes("prova") || texto.includes("avaliação")) {
    return "ATIVIDADE";
  }
  if (url && /\/m\//.test(url)) {
    return "MATERIAL_APOIO";
  }
  if (url && /\/p\//.test(url)) {
    return "AVISO";
  }
  return "MATERIAL_APOIO";
}

function parseHoraTexto(texto: string): { horas: number; minutos: number } {
  const match12h = texto.match(/(\d{1,2}):(\d{2})\s*(AM|PM)/i);
  if (match12h) {
    let horas = Number(match12h[1]);
    const minutos = Number(match12h[2]);
    const periodo = match12h[3].toUpperCase();
    if (periodo === "PM" && horas < 12) {
      horas += 12;
    } else if (periodo === "AM" && horas === 12) {
      horas = 0;
    }
    return { horas, minutos };
  }

  const match24h = texto.match(/(\d{1,2}):(\d{2})/);
  if (match24h) {
    return {
      horas: Math.min(23, Number(match24h[1])),
      minutos: Math.min(59, Number(match24h[2])),
    };
  }

  return { horas: 23, minutos: 59 };
}

function tentarConverterPrazoIso(textoBruto: string): string | null {
  const texto = limparTexto(textoBruto);
  if (!texto) {
    return null;
  }

  const agora = new Date();
  const { horas, minutos } = parseHoraTexto(texto);
  const minusculo = texto.toLowerCase();

  if (minusculo.includes("hoje") || minusculo.includes("today")) {
    const data = new Date(
      agora.getFullYear(),
      agora.getMonth(),
      agora.getDate(),
      horas,
      minutos,
      0
    );
    return data.toISOString();
  }

  if (minusculo.includes("amanhã") || minusculo.includes("amanha") || minusculo.includes("tomorrow")) {
    const data = new Date(
      agora.getFullYear(),
      agora.getMonth(),
      agora.getDate() + 1,
      horas,
      minutos,
      0
    );
    return data.toISOString();
  }

  // Formato numérico: dd/MM/yyyy ou dd/MM
  const matchBr = texto.match(/(\d{1,2})\/(\d{1,2})(?:\/(\d{2,4}))?/);
  if (matchBr) {
    const dia = Number(matchBr[1]);
    const mes = Number(matchBr[2]) - 1;
    let ano = matchBr[3] ? Number(matchBr[3]) : agora.getFullYear();
    if (ano < 100) {
      ano += 2000;
    }
    const data = new Date(ano, mes, dia, horas, minutos, 0);
    if (!Number.isNaN(data.getTime())) {
      return data.toISOString();
    }
  }

  // Formato PT-BR: "15 de mai." ou "15 de mai. de 2026"
  const matchPt = minusculo.match(
    /(\d{1,2})\s+de\s+([a-zç]+)\.?(?:\s+de\s+(\d{4}))?/i
  );
  if (matchPt) {
    const dia = Number(matchPt[1]);
    const mesChave = matchPt[2].replace(/\.$/, "");
    const mes = MESES_MAPA[mesChave];
    if (mes !== undefined) {
      const ano = matchPt[3] ? Number(matchPt[3]) : agora.getFullYear();
      const data = new Date(ano, mes, dia, horas, minutos, 0);
      if (!Number.isNaN(data.getTime())) {
        return data.toISOString();
      }
    }
  }

  // Formato EN: "May 15, 2026" ou "May 15"
  const matchEn = minusculo.match(
    /\b([a-z]{3,9})\.?\s+(\d{1,2})(?:,\s*(\d{4}))?/i
  );
  if (matchEn) {
    const mes = MESES_MAPA[matchEn[1]];
    if (mes !== undefined) {
      const dia = Number(matchEn[2]);
      const ano = matchEn[3] ? Number(matchEn[3]) : agora.getFullYear();
      const data = new Date(ano, mes, dia, horas, minutos, 0);
      if (!Number.isNaN(data.getTime())) {
        return data.toISOString();
      }
    }
  }

  return null;
}

function extrairTurmasVisiveis(): ClassroomTurmaDetectada[] {
  const mapa = new Map<string, ClassroomTurmaDetectada>();

  const cards = document.querySelectorAll<HTMLElement>(
    "[data-course-id], li[data-course-id], ol li a[href*='/c/']"
  );

  cards.forEach((el) => {
    const linkEl =
      el.tagName === "A"
        ? (el as HTMLAnchorElement)
        : el.querySelector<HTMLAnchorElement>("a[href*='/c/']");
    const href = linkEl?.href || "";
    const courseId =
      el.getAttribute("data-course-id") || extrairCourseIdDaUrl(href);

    if (!courseId || mapa.has(courseId)) {
      return;
    }

    const tituloEl =
      el.querySelector<HTMLElement>("h2, h3, [data-course-title], .YVvGBb") ||
      linkEl;
    const secaoEl = el.querySelector<HTMLElement>(
      "[data-course-section], .Mdb1Xb, .tLDEHd"
    );

    const nome = limparTexto(tituloEl?.textContent) || `Turma ${courseId}`;
    const secao = limparTexto(secaoEl?.textContent) || undefined;

    mapa.set(courseId, {
      classroom_course_id: courseId,
      nome: truncar(nome, 140),
      secao: secao ? truncar(secao, 100) : undefined,
      url: href || `https://classroom.google.com/c/${courseId}`,
    });
  });

  return Array.from(mapa.values());
}

function extrairTurmaAtual(
  turmasVisiveis: ClassroomTurmaDetectada[]
): ClassroomTurmaDetectada | null {
  const courseIdUrl = extrairCourseIdDaUrl(window.location.href);
  const courseEl = document.querySelector<HTMLElement>("[data-course-id]");
  const courseId = courseIdUrl || courseEl?.getAttribute("data-course-id");

  if (!courseId) {
    return turmasVisiveis[0] || null;
  }

  const existente = turmasVisiveis.find(
    (t) => t.classroom_course_id === courseId
  );
  const tituloDom = limparTexto(
    document.querySelector<HTMLElement>("h1, [role='heading'][aria-level='1']")
      ?.textContent || document.title.replace(/\s*-\s*Google Classroom$/i, "")
  );

  return {
    classroom_course_id: courseId,
    nome: truncar(tituloDom || existente?.nome || `Turma ${courseId}`, 140),
    secao: existente?.secao,
    url: window.location.href,
  };
}

function extrairPrazoDoElemento(elemento: Element): string | null {
  const candidatos = elemento.querySelectorAll<HTMLElement>(
    "[data-due-date], time, [aria-label*='entrega' i], [aria-label*='due' i], span, div"
  );

  for (const no of Array.from(candidatos)) {
    const attrIso =
      no.getAttribute("datetime") || no.getAttribute("data-due-date");
    if (attrIso && !Number.isNaN(Date.parse(attrIso))) {
      return new Date(attrIso).toISOString();
    }

    const texto = limparTexto(
      no.getAttribute("aria-label") || no.textContent
    );
    if (!texto || texto.length > 90) {
      continue;
    }

    if (
      /(?:data de entrega|entrega|prazo|due|sem data)/i.test(texto) &&
      !/(?:sem data|no due date)/i.test(texto)
    ) {
      const iso = tentarConverterPrazoIso(texto);
      if (iso) {
        return iso;
      }
    }
  }

  return null;
}

function extrairDataPublicacaoDoElemento(elemento: Element): string | null {
  const candidatos = elemento.querySelectorAll<HTMLElement>("time, span");
  for (const no of Array.from(candidatos)) {
    const attrIso = no.getAttribute("datetime");
    if (attrIso && !Number.isNaN(Date.parse(attrIso))) {
      return new Date(attrIso).toISOString();
    }
    const texto = limparTexto(no.textContent);
    if (
      texto.length <= 60 &&
      /(?:postado|publicado|editado|posted|edited)/i.test(texto)
    ) {
      const iso = tentarConverterPrazoIso(texto);
      if (iso) {
        return iso;
      }
    }
  }
  return null;
}

function extrairItensDoDom(courseId: string | null): ItemExtensaoClassroomDto[] {
  const itensPorId = new Map<string, ItemExtensaoClassroomDto>();

  const seletores = [
    "[data-stream-item-id]",
    "[data-item-id]",
    "li[data-stream-item-id]",
    "div[role='listitem']",
    "article",
  ];

  const elementos = document.querySelectorAll<HTMLElement>(seletores.join(", "));

  elementos.forEach((el) => {
    if (itensPorId.size >= MAX_ITENS_LOTE) {
      return;
    }

    const linkItem = el.querySelector<HTMLAnchorElement>(
      "a[href*='/a/'], a[href*='/m/'], a[href*='/sa/'], a[href*='/p/'], a[href*='/details']"
    );
    const urlItem = linkItem?.href || null;

    const idAtributo =
      el.getAttribute("data-stream-item-id") ||
      el.getAttribute("data-item-id") ||
      el.getAttribute("data-assignment-id") ||
      el.getAttribute("data-material-id");
    const idUrl = urlItem ? extrairActivityIdDaUrl(urlItem) : null;

    const tituloEl = el.querySelector<HTMLElement>(
      "h2, h3, [role='heading'], .BGp3bb, .YVvGBb, a[href*='/a/'], a[href*='/m/']"
    );
    const tituloBruto = limparTexto(tituloEl?.textContent);
    const textoCompleto = limparTexto(el.innerText || el.textContent);

    if (!tituloBruto && !idAtributo && !idUrl) {
      return;
    }
    if (!textoCompleto || textoCompleto.length < 4) {
      return;
    }

    const titulo = truncar(
      tituloBruto || textoCompleto.split("\n")[0] || "Item do Google Classroom",
      255
    );
    const externalId = truncar(
      idAtributo ||
        idUrl ||
        `dom-${courseId || "global"}-${gerarHashEstavel(`${titulo}|${urlItem || ""}`)}`,
      140
    );

    if (itensPorId.has(externalId)) {
      return;
    }

    const dataEntregaLimite = extrairPrazoDoElemento(el);
    const dataPublicacaoOrigem = extrairDataPublicacaoDoElemento(el);
    const tipoMaterial = inferirTipoMaterial(
      urlItem,
      titulo,
      textoCompleto,
      Boolean(dataEntregaLimite)
    );

    const conteudoExtraido = limparTexto(textoCompleto) || titulo;

    itensPorId.set(externalId, {
      external_activity_id: externalId,
      tipo_material: tipoMaterial,
      titulo,
      conteudo_extraido: truncar(conteudoExtraido, 8000),
      url_original: urlItem || window.location.href,
      data_publicacao_origem: dataPublicacaoOrigem,
      data_entrega_limite: dataEntregaLimite,
    });
  });

  // Fallback para página de detalhes de uma única atividade/material (/c/.../a/.../details)
  if (itensPorId.size === 0) {
    const idUrlAtual = extrairActivityIdDaUrl(window.location.href);
    const mainEl = document.querySelector<HTMLElement>("main, [role='main']");
    const textoMain = limparTexto(mainEl?.innerText || document.body.innerText);
    const tituloPagina = limparTexto(
      document.querySelector<HTMLElement>("h1, h2")?.textContent ||
        document.title.replace(/\s*-\s*Google Classroom$/i, "")
    );

    if (idUrlAtual && tituloPagina && textoMain) {
      const prazo = mainEl ? extrairPrazoDoElemento(mainEl) : null;
      itensPorId.set(idUrlAtual, {
        external_activity_id: truncar(idUrlAtual, 140),
        tipo_material: inferirTipoMaterial(
          window.location.href,
          tituloPagina,
          textoMain,
          Boolean(prazo)
        ),
        titulo: truncar(tituloPagina, 255),
        conteudo_extraido: truncar(textoMain, 8000),
        url_original: window.location.href,
        data_publicacao_origem: mainEl
          ? extrairDataPublicacaoDoElemento(mainEl)
          : null,
        data_entrega_limite: prazo,
      });
    }
  }

  return Array.from(itensPorId.values());
}

function coletarSnapshotClassroom(): ClassroomDomSnapshot {
  const turmasVisiveis = extrairTurmasVisiveis();
  const turmaAtual = extrairTurmaAtual(turmasVisiveis);
  const itens = extrairItensDoDom(turmaAtual?.classroom_course_id || null);

  return {
    url_pagina: window.location.href,
    turma_atual: turmaAtual,
    turmas_visiveis: turmasVisiveis,
    itens,
  };
}

function normalizarApiUrl(apiUrl: string): string {
  const limpa = apiUrl.trim().replace(/\/+$/, "");
  const parsed = new URL(limpa);
  if (parsed.protocol !== "https:" && parsed.protocol !== "http:") {
    throw new Error("A URL da API deve utilizar http:// ou https://.");
  }
  return parsed.origin + parsed.pathname.replace(/\/+$/, "");
}

async function sincronizarComApi(
  apiUrl: string,
  token: string,
  ofertaDisciplinaId: number | null,
  classroomCourseIdOverride?: string | null
): Promise<RespostaSincronizacaoClassroom> {
  const snapshot = coletarSnapshotClassroom();

  if (snapshot.itens.length === 0) {
    return {
      ok: false,
      snapshot,
      erro:
        "Nenhuma atividade, aviso ou material foi encontrado nesta página do Classroom. Abra uma turma (Mural ou Atividades) e tente novamente.",
    };
  }

  const courseIdFinal =
    (classroomCourseIdOverride || "").trim() ||
    snapshot.turma_atual?.classroom_course_id ||
    null;

  if (!ofertaDisciplinaId && !courseIdFinal) {
    return {
      ok: false,
      snapshot,
      erro:
        "Não foi possível identificar a turma do Classroom. Entre em uma turma ou selecione uma oferta de disciplina no popup.",
    };
  }

  let baseUrl: string;
  try {
    baseUrl = normalizarApiUrl(apiUrl);
  } catch (err) {
    return {
      ok: false,
      snapshot,
      erro:
        err instanceof Error
          ? err.message
          : "URL da API SincronIF inválida.",
    };
  }

  const payload: SyncClassroomExtensaoRequestDto = {
    oferta_disciplina_id: ofertaDisciplinaId,
    classroom_course_id: courseIdFinal,
    itens: snapshot.itens.slice(0, MAX_ITENS_LOTE),
  };

  try {
    const response = await fetch(`${baseUrl}/classroom/extensao/sincronizar`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Accept: "application/json",
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify(payload),
    });

    const texto = await response.text();
    let corpo: Record<string, unknown> | null = null;
    try {
      corpo = texto ? (JSON.parse(texto) as Record<string, unknown>) : null;
    } catch {
      corpo = null;
    }

    if (!response.ok) {
      const mensagem =
        (typeof corpo?.message === "string" && corpo.message) ||
        (typeof corpo?.error === "string" && corpo.error) ||
        `Erro ao sincronizar com o SincronIF (HTTP ${response.status}).`;
      const fields =
        corpo?.fields && typeof corpo.fields === "object"
          ? (corpo.fields as Record<string, string>)
          : undefined;
      return {
        ok: false,
        status: response.status,
        snapshot,
        erro: mensagem,
        fields,
      };
    }

    return {
      ok: true,
      status: response.status,
      snapshot,
      resultado: corpo as unknown as SyncClassroomResponseDto,
    };
  } catch {
    return {
      ok: false,
      snapshot,
      erro: `Falha de rede ao enviar dados para ${baseUrl}/classroom/extensao/sincronizar. Verifique a URL da API e o CORS.`,
    };
  }
}

chrome.runtime.onMessage.addListener((mensagemBruta, _sender, sendResponse) => {
  const mensagem = mensagemBruta as MensagemExtensao | undefined;
  if (!mensagem || typeof mensagem !== "object" || !("tipo" in mensagem)) {
    return false;
  }

  if (mensagem.tipo === "INSPECIONAR_CLASSROOM") {
    const resposta: RespostaInspecaoClassroom = {
      ok: true,
      snapshot: coletarSnapshotClassroom(),
    };
    sendResponse(resposta);
    return false;
  }

  if (mensagem.tipo === "SINCRONIZAR_CLASSROOM") {
    sincronizarComApi(
      mensagem.apiUrl,
      mensagem.token,
      mensagem.ofertaDisciplinaId ?? null,
      mensagem.classroomCourseIdOverride
    ).then((resposta) => {
      sendResponse(resposta);
    });
    return true;
  }

  return false;
});
