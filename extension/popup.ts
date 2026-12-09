import type {
  ClassroomDomSnapshot,
  OfertaResumoDto,
  RespostaInspecaoClassroom,
  SessaoUsuarioExtensao,
  SyncClassroomExtensaoRequestDto,
  SyncClassroomResponseDto,
} from "./types.ts";

const STORAGE_API_URL = "sincronif_api_url";
const STORAGE_SESSAO = "sincronif_sessao_jwt";
const API_URL_PADRAO = "http://localhost:8080";
const MAX_ITENS_LOTE = 200;

let apiUrlAtual = API_URL_PADRAO;
let sessaoAtual: SessaoUsuarioExtensao | null = null;
let abaClassroomId: number | null = null;
let snapshotAtual: ClassroomDomSnapshot | null = null;

function obterElemento<T extends HTMLElement>(id: string): T {
  const el = document.getElementById(id);
  if (!el) {
    throw new Error(`Elemento #${id} não encontrado no popup.`);
  }
  return el as T;
}

const elAlertaErro = obterElemento<HTMLDivElement>("alerta-erro");
const elAlertaSucesso = obterElemento<HTMLDivElement>("alerta-sucesso");
const elFormConfig = obterElemento<HTMLFormElement>("form-config");
const elInputApiUrl = obterElemento<HTMLInputElement>("input-api-url");
const elFormLogin = obterElemento<HTMLFormElement>("form-login");
const elInputLogin = obterElemento<HTMLInputElement>("input-login");
const elInputSenha = obterElemento<HTMLInputElement>("input-senha");
const elBtnEntrar = obterElemento<HTMLButtonElement>("btn-entrar");
const elBtnSair = obterElemento<HTMLButtonElement>("btn-sair");
const elSecaoLogin = obterElemento<HTMLElement>("secao-login");
const elSecaoSessao = obterElemento<HTMLElement>("secao-sessao");
const elSessaoUsuario = obterElemento<HTMLParagraphElement>("sessao-usuario");
const elSecaoSync = obterElemento<HTMLElement>("secao-sync");
const elStatusAba = obterElemento<HTMLParagraphElement>("status-aba");
const elSelectOferta = obterElemento<HTMLSelectElement>("select-oferta");
const elBtnSincronizar = obterElemento<HTMLButtonElement>("btn-sincronizar");
const elPainelResultado = obterElemento<HTMLDivElement>("painel-resultado");
const elStatNovos = obterElemento<HTMLDivElement>("stat-novos");
const elStatDedup = obterElemento<HTMLDivElement>("stat-dedup");
const elStatEmbNovos = obterElemento<HTMLDivElement>("stat-emb-novos");
const elStatEmbReap = obterElemento<HTMLDivElement>("stat-emb-reap");

function obterStorageSessao(): ChromeStorageArea | null {
  return chrome.storage.session ?? null;
}

async function salvarSessaoEmMemoriaSegura(sessao: SessaoUsuarioExtensao) {
  const storageSessao = obterStorageSessao();
  if (storageSessao) {
    await storageSessao.set({ [STORAGE_SESSAO]: sessao });
  }
  await chrome.storage.local.remove(STORAGE_SESSAO).catch(() => undefined);
}

async function carregarSessaoDeMemoriaSegura(): Promise<SessaoUsuarioExtensao | null> {
  await chrome.storage.local.remove(STORAGE_SESSAO).catch(() => undefined);
  const storageSessao = obterStorageSessao();
  if (!storageSessao) {
    return null;
  }
  const dadosSessao = await storageSessao.get(STORAGE_SESSAO);
  const sessaoSalva = dadosSessao[STORAGE_SESSAO] as
    | SessaoUsuarioExtensao
    | undefined;
  return sessaoSalva && typeof sessaoSalva.token === "string"
    ? sessaoSalva
    : null;
}

async function limparSessaoArmazenada() {
  const storageSessao = obterStorageSessao();
  if (storageSessao) {
    await storageSessao.remove(STORAGE_SESSAO).catch(() => undefined);
  }
  await chrome.storage.local.remove(STORAGE_SESSAO).catch(() => undefined);
}

function limparAlertas() {
  elAlertaErro.textContent = "";
  elAlertaErro.classList.remove("visible");
  elAlertaSucesso.textContent = "";
  elAlertaSucesso.classList.remove("visible");
}

function mostrarErro(mensagem: string, fields?: Record<string, string>) {
  limparAlertas();
  let textoFinal = mensagem;
  if (fields && Object.keys(fields).length > 0) {
    const detalhes = Object.entries(fields)
      .map(([campo, detalhe]) => `${campo}: ${detalhe}`)
      .join(" · ");
    textoFinal = `${mensagem} (${detalhes})`;
  }
  elAlertaErro.textContent = textoFinal;
  elAlertaErro.classList.add("visible");
}

function mostrarSucesso(mensagem: string) {
  limparAlertas();
  elAlertaSucesso.textContent = mensagem;
  elAlertaSucesso.classList.add("visible");
}

function normalizarApiUrl(valor: string): string {
  const limpa = valor.trim().replace(/\/+$/, "");
  const parsed = new URL(limpa);
  if (parsed.protocol !== "https:" && parsed.protocol !== "http:") {
    throw new Error("A URL da API deve iniciar com http:// ou https://.");
  }
  return parsed.origin + parsed.pathname.replace(/\/+$/, "");
}

function atualizarVisibilidadeSessao() {
  const autenticado = Boolean(sessaoAtual?.token);

  elSecaoLogin.classList.toggle("hidden", autenticado);
  elSecaoSessao.classList.toggle("hidden", !autenticado);
  elSecaoSync.classList.toggle("hidden", !autenticado);
  elBtnSair.classList.toggle("hidden", !autenticado);

  if (autenticado && sessaoAtual) {
    elSessaoUsuario.textContent = `${sessaoAtual.nomeCompleto} (${sessaoAtual.login}) · ${sessaoAtual.papelPrincipal}`;
  } else {
    elSessaoUsuario.textContent = "";
    elPainelResultado.classList.add("hidden");
  }
}

async function carregarOfertasDisciplina() {
  if (!sessaoAtual?.token) {
    return;
  }

  try {
    const response = await fetch(
      `${apiUrlAtual}/ofertas-disciplina/findall?size=50`,
      {
        method: "GET",
        headers: {
          Accept: "application/json",
          Authorization: `Bearer ${sessaoAtual.token}`,
        },
      }
    );

    if (!response.ok) {
      return;
    }

    const data = (await response.json()) as { content?: OfertaResumoDto[] };
    const lista = Array.isArray(data?.content) ? data.content : [];

    while (elSelectOferta.options.length > 1) {
      elSelectOferta.remove(1);
    }

    for (const oferta of lista) {
      const option = document.createElement("option");
      option.value = String(oferta.id);
      const nome =
        oferta.disciplinaNome ||
        oferta.disciplina_nome ||
        oferta.codigoDiarioSuap ||
        oferta.codigo_diario_suap ||
        `Oferta #${oferta.id}`;
      const courseId =
        oferta.classroomCourseId || oferta.classroom_course_id || "";
      option.textContent = courseId ? `${nome} (${courseId})` : nome;
      elSelectOferta.appendChild(option);
    }
  } catch {
    // Ofertas permanecem opcionais quando o courseId já está vinculado na API.
  }
}

async function inspecionarAbaClassroom() {
  abaClassroomId = null;
  snapshotAtual = null;

  try {
    const abas = await chrome.tabs.query({
      active: true,
      currentWindow: true,
    });
    const abaAtiva = abas[0];

    if (
      !abaAtiva?.id ||
      !abaAtiva.url ||
      !abaAtiva.url.startsWith("https://classroom.google.com/")
    ) {
      elStatusAba.textContent =
        "Abra uma turma em classroom.google.com para ler atividades e prazos.";
      elBtnSincronizar.disabled = true;
      return;
    }

    abaClassroomId = abaAtiva.id;
    const resposta = await chrome.tabs.sendMessage<RespostaInspecaoClassroom>(
      abaAtiva.id,
      { tipo: "INSPECIONAR_CLASSROOM" }
    );

    if (!resposta?.ok || !resposta.snapshot) {
      elStatusAba.textContent =
        "Recarregue a página do Google Classroom para ativar o conector.";
      elBtnSincronizar.disabled = true;
      return;
    }

    snapshotAtual = resposta.snapshot;
    const turma = resposta.snapshot.turma_atual;
    const totalItens = resposta.snapshot.itens.length;

    if (turma) {
      elStatusAba.textContent = `Turma: ${turma.nome} (${turma.classroom_course_id}) · ${totalItens} item(ns) detectado(s) no DOM.`;
    } else {
      elStatusAba.textContent = `${totalItens} item(ns) detectado(s) na página atual do Classroom.`;
    }

    elBtnSincronizar.disabled = false;
  } catch {
    elStatusAba.textContent =
      "Recarregue a aba do Google Classroom (F5) para conectar a extensão.";
    elBtnSincronizar.disabled = true;
  }
}

async function handleSalvarConfigSubmit(event: SubmitEvent) {
  event.preventDefault();
  limparAlertas();

  try {
    const urlNormalizada = normalizarApiUrl(elInputApiUrl.value);
    apiUrlAtual = urlNormalizada;
    elInputApiUrl.value = urlNormalizada;
    await chrome.storage.local.set({ [STORAGE_API_URL]: urlNormalizada });
    mostrarSucesso(`URL da API salva: ${urlNormalizada}`);
    if (sessaoAtual?.token) {
      await carregarOfertasDisciplina();
    }
  } catch (err) {
    mostrarErro(
      err instanceof Error ? err.message : "URL da API SincronIF inválida."
    );
  }
}

async function handleLoginSubmit(event: SubmitEvent) {
  event.preventDefault();
  limparAlertas();

  try {
    apiUrlAtual = normalizarApiUrl(elInputApiUrl.value);
    await chrome.storage.local.set({ [STORAGE_API_URL]: apiUrlAtual });
  } catch (err) {
    mostrarErro(
      err instanceof Error ? err.message : "Configure uma URL de API válida."
    );
    return;
  }

  const login = elInputLogin.value.trim();
  const senha = elInputSenha.value;
  if (!login || !senha) {
    mostrarErro("Informe login e senha para autenticar no SincronIF.");
    return;
  }

  elBtnEntrar.disabled = true;
  elBtnEntrar.textContent = "Autenticando...";

  try {
    const response = await fetch(`${apiUrlAtual}/auth/login`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Accept: "application/json",
      },
      body: JSON.stringify({ login, senha }),
    });

    const texto = await response.text();
    let corpo: Record<string, unknown> | null = null;
    try {
      corpo = texto ? (JSON.parse(texto) as Record<string, unknown>) : null;
    } catch {
      corpo = null;
    }

    if (!response.ok || typeof corpo?.token !== "string") {
      const mensagem =
        (typeof corpo?.message === "string" && corpo.message) ||
        (typeof corpo?.error === "string" && corpo.error) ||
        `Falha na autenticação (HTTP ${response.status}).`;
      const fields =
        corpo?.fields && typeof corpo.fields === "object"
          ? (corpo.fields as Record<string, string>)
          : undefined;
      mostrarErro(mensagem, fields);
      return;
    }

    sessaoAtual = {
      token: corpo.token,
      usuarioId:
        typeof corpo.usuarioId === "number" ? corpo.usuarioId : null,
      login: typeof corpo.login === "string" ? corpo.login : login,
      nomeCompleto:
        typeof corpo.nomeCompleto === "string" ? corpo.nomeCompleto : login,
      papelPrincipal:
        typeof corpo.papelPrincipal === "string"
          ? corpo.papelPrincipal
          : "ESTUDANTE",
    };

    await salvarSessaoEmMemoriaSegura(sessaoAtual);
    elInputSenha.value = "";
    atualizarVisibilidadeSessao();
    mostrarSucesso("Autenticado no SincronIF com sucesso.");

    await Promise.all([
      carregarOfertasDisciplina(),
      inspecionarAbaClassroom(),
    ]);
  } catch {
    mostrarErro(
      `Não foi possível conectar a ${apiUrlAtual}/auth/login. Verifique a URL da API.`
    );
  } finally {
    elBtnEntrar.disabled = false;
    elBtnEntrar.textContent = "Entrar no SincronIF";
  }
}

async function handleSairClick() {
  sessaoAtual = null;
  await limparSessaoArmazenada();
  atualizarVisibilidadeSessao();
  mostrarSucesso("Sessão encerrada.");
}

async function handleSincronizarClick() {
  limparAlertas();

  if (!sessaoAtual?.token) {
    mostrarErro("Autentique-se no SincronIF antes de sincronizar.");
    return;
  }

  if (abaClassroomId === null) {
    await inspecionarAbaClassroom();
    if (abaClassroomId === null) {
      mostrarErro("Abra uma turma no Google Classroom para sincronizar.");
      return;
    }
  }

  const ofertaSelecionada = elSelectOferta.value
    ? Number(elSelectOferta.value)
    : null;

  elBtnSincronizar.disabled = true;
  elBtnSincronizar.textContent = "Sincronizando...";

  try {
    let snapshot: ClassroomDomSnapshot | null = null;
    try {
      const respostaInspecao =
        await chrome.tabs.sendMessage<RespostaInspecaoClassroom>(
          abaClassroomId,
          { tipo: "INSPECIONAR_CLASSROOM" }
        );
      if (respostaInspecao?.ok && respostaInspecao.snapshot) {
        snapshot = respostaInspecao.snapshot;
        snapshotAtual = snapshot;
      }
    } catch {
      mostrarErro(
        "Não foi possível comunicar com o content script. Recarregue a aba do Classroom e tente novamente."
      );
      return;
    }

    if (!snapshot) {
      mostrarErro(
        "Recarregue a página do Google Classroom para coletar os itens da turma."
      );
      return;
    }

    if (snapshot.itens.length === 0) {
      mostrarErro(
        "Nenhuma atividade, aviso ou material foi encontrado nesta página do Classroom. Abra uma turma (Mural ou Atividades) e tente novamente."
      );
      return;
    }

    const courseIdFinal =
      snapshot.turma_atual?.classroom_course_id?.trim() || null;

    if (!ofertaSelecionada && !courseIdFinal) {
      mostrarErro(
        "Não foi possível identificar a turma do Classroom. Entre em uma turma ou selecione uma oferta de disciplina no popup."
      );
      return;
    }

    const payload: SyncClassroomExtensaoRequestDto = {
      oferta_disciplina_id: ofertaSelecionada,
      classroom_course_id: courseIdFinal,
      itens: snapshot.itens.slice(0, MAX_ITENS_LOTE),
    };

    const baseUrl = normalizarApiUrl(apiUrlAtual);
    const response = await fetch(`${baseUrl}/classroom/extensao/sincronizar`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Accept: "application/json",
        Authorization: `Bearer ${sessaoAtual.token}`,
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
      if (response.status === 401) {
        await handleSairClick();
        mostrarErro("Sessão expirada. Faça login novamente no SincronIF.");
        return;
      }
      const mensagem =
        (typeof corpo?.message === "string" && corpo.message) ||
        (typeof corpo?.error === "string" && corpo.error) ||
        `Erro ao sincronizar com o SincronIF (HTTP ${response.status}).`;
      const fields =
        corpo?.fields && typeof corpo.fields === "object"
          ? (corpo.fields as Record<string, string>)
          : undefined;
      mostrarErro(mensagem, fields);
      return;
    }

    const res = corpo as unknown as SyncClassroomResponseDto;
    elStatNovos.textContent = String(res.total_materiais_novos ?? 0);
    elStatDedup.textContent = String(res.total_materiais_deduplicados ?? 0);
    elStatEmbNovos.textContent = String(res.total_embeddings_indexados ?? 0);
    elStatEmbReap.textContent = String(
      res.total_embeddings_reaproveitados ?? 0
    );
    elPainelResultado.classList.remove("hidden");

    const avisosTexto =
      Array.isArray(res.avisos) && res.avisos.length > 0
        ? ` Avisos: ${res.avisos.join(" | ")}`
        : "";
    mostrarSucesso(
      `Sincronização concluída: ${res.total_itens_recebidos} item(ns) processado(s).${avisosTexto}`
    );
  } catch {
    mostrarErro(
      `Falha de rede ao enviar dados para ${apiUrlAtual}/classroom/extensao/sincronizar. Verifique a URL da API e o CORS.`
    );
  } finally {
    elBtnSincronizar.disabled = false;
    elBtnSincronizar.textContent = "Sincronizar com SincronIF";
  }
}

async function inicializarPopup() {
  const dadosLocal = await chrome.storage.local.get(STORAGE_API_URL);
  if (typeof dadosLocal[STORAGE_API_URL] === "string" && dadosLocal[STORAGE_API_URL]) {
    apiUrlAtual = dadosLocal[STORAGE_API_URL] as string;
  }
  elInputApiUrl.value = apiUrlAtual;

  sessaoAtual = await carregarSessaoDeMemoriaSegura();

  atualizarVisibilidadeSessao();

  if (sessaoAtual?.token) {
    await Promise.all([
      carregarOfertasDisciplina(),
      inspecionarAbaClassroom(),
    ]);
  }
}

elFormConfig.addEventListener("submit", handleSalvarConfigSubmit);
elFormLogin.addEventListener("submit", handleLoginSubmit);
elBtnSair.addEventListener("click", handleSairClick);
elBtnSincronizar.addEventListener("click", handleSincronizarClick);

void inicializarPopup();
