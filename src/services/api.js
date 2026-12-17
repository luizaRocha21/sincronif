/**
 * Cliente HTTP centralizado do SincronIF.
 * Consome a API Spring Boot configurada em VITE_API_URL (fallback: http://localhost:8080)
 * com tratamento padronizado para HTTP 200, 201, 204 e 400 (BusinessException e campos @Valid).
 * O token JWT é mantido exclusivamente em memória (nunca em localStorage/sessionStorage).
 */

export const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

let authTokenEmMemoria = null;
let callbackSessaoExpirada = null;

export function definirTokenAutenticacao(token) {
  authTokenEmMemoria = token && typeof token === "string" ? token : null;
}

export function obterTokenAutenticacao() {
  return authTokenEmMemoria;
}

export function registrarCallbackSessaoExpirada(callback) {
  callbackSessaoExpirada = typeof callback === "function" ? callback : null;
  return () => {
    if (callbackSessaoExpirada === callback) {
      callbackSessaoExpirada = null;
    }
  };
}

export function notificarSessaoExpirada() {
  definirTokenAutenticacao(null);
  if (typeof callbackSessaoExpirada === "function") {
    callbackSessaoExpirada();
  }
}

export function verificarSessaoExpiradaResposta(response) {
  if (response && response.status === 401) {
    notificarSessaoExpirada();
    return true;
  }
  return false;
}

export class ApiError extends Error {
  constructor(
    message,
    { status = 0, fields = {}, timestamp = null, isNetworkError = false, data = null } = {}
  ) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.fields = fields && typeof fields === "object" ? fields : {};
    this.timestamp = timestamp;
    this.isNetworkError = isNetworkError;
    this.data = data;
  }
}

async function parseJsonSafe(response) {
  const text = await response.text();
  if (!text) {
    return null;
  }

  try {
    return JSON.parse(text);
  } catch {
    return { error: text };
  }
}

const MENSAGEM_ERRO_CONEXAO =
  "Não foi possível carregar as informações agora. O servidor pode estar iniciando — tente novamente em alguns instantes.";
const MENSAGEM_ERRO_NAO_AUTENTICADO =
  "Sua sessão expirou. Entre novamente.";
const MENSAGEM_ERRO_SEM_PERMISSAO =
  "Você não tem permissão para acessar esta área.";
const MENSAGEM_ERRO_INSTABILIDADE =
  "Ocorreu uma instabilidade temporária. Tente novamente em instantes.";
const MENSAGEM_ERRO_VALIDACAO =
  "Revise as informações preenchidas e tente novamente.";

const PADRAO_CODIGO_PAPEL_INTERNO =
  /\b(SUPER_ADMIN|ADMIN_CURSO|MEMBRO_DA|DOCENTE|ESTUDANTE|REPRESENTANTE_TURMA)\b/;

const PADRAO_PERMISSAO_OU_ROTA =
  /(acesso negado|forbidden|sem permissão|\/(?:estudantes|usuarios|docentes|cursos|mandatos-da|ofertas-disciplina|sessoes-aula|eventos-pessoais|alertas-deslocamento)(?:\/[a-z0-9_-]+)*)/i;

const PADRAO_ERRO_TECNICO =
  /(https?:\/\/|localhost:\d+|failed to fetch|networkerror|load failed|err_connection|econnrefused|cors|bearer|authorization|jwt|idtoken|oauth|http\s*\d{3}|internal server error|bad gateway|service unavailable|gateway timeout|api está em execução|unexpected token|syntaxerror|typeerror|exception|stacktrace|<!doctype|<html)/i;

/**
 * Converte mensagens técnicas de rede, servidor ou protocolo em textos amigáveis.
 */
export function sanitizarMensagemErro(mensagemBruta, status = 0) {
  if (status === 401) {
    return MENSAGEM_ERRO_NAO_AUTENTICADO;
  }

  if (status === 403) {
    return MENSAGEM_ERRO_SEM_PERMISSAO;
  }

  if (status >= 500) {
    return MENSAGEM_ERRO_INSTABILIDADE;
  }

  const texto = typeof mensagemBruta === "string" ? mensagemBruta.trim() : "";

  if (!texto) {
    if (status === 400) {
      return MENSAGEM_ERRO_VALIDACAO;
    }
    if (status === 404) {
      return "As informações solicitadas não foram encontradas.";
    }
    return status === 0 ? MENSAGEM_ERRO_CONEXAO : MENSAGEM_ERRO_INSTABILIDADE;
  }

  if (
    PADRAO_CODIGO_PAPEL_INTERNO.test(texto) ||
    PADRAO_PERMISSAO_OU_ROTA.test(texto)
  ) {
    return MENSAGEM_ERRO_SEM_PERMISSAO;
  }

  if (PADRAO_ERRO_TECNICO.test(texto)) {
    if (/(failed to fetch|networkerror|load failed|err_connection|econnrefused|cors|localhost:|api está em execução)/i.test(texto)) {
      return MENSAGEM_ERRO_CONEXAO;
    }
    if (/(bearer|authorization|jwt)/i.test(texto)) {
      return MENSAGEM_ERRO_NAO_AUTENTICADO;
    }
    if (status === 400) {
      return MENSAGEM_ERRO_VALIDACAO;
    }
    return MENSAGEM_ERRO_INSTABILIDADE;
  }

  return texto;
}

/**
 * Executa uma requisição HTTP centralizada via fetch.
 *
 * @param {string} endpoint Caminho relativo na API (ex.: "/usuarios/findall")
 * @param {RequestInit} [options] Configurações opcionais do fetch
 * @returns {Promise<any>} Corpo JSON para 200/201 ou null para 204
 */
export async function apiRequest(endpoint, options = {}) {
  const normalizedEndpoint = endpoint.startsWith("/") ? endpoint : `/${endpoint}`;
  const url = `${API_BASE_URL}${normalizedEndpoint}`;

  const { omitirAuth = false, ...fetchOptions } = options;

  const headers = {
    Accept: "application/json",
    ...(fetchOptions.headers || {}),
  };

  if (!omitirAuth && authTokenEmMemoria && !headers.Authorization) {
    headers.Authorization = `Bearer ${authTokenEmMemoria}`;
  }

  if (
    fetchOptions.body !== undefined &&
    fetchOptions.body !== null &&
    !(fetchOptions.body instanceof FormData) &&
    !headers["Content-Type"]
  ) {
    headers["Content-Type"] = "application/json";
  }

  let response;
  try {
    response = await fetch(url, {
      ...fetchOptions,
      headers,
    });
  } catch {
    throw new ApiError(MENSAGEM_ERRO_CONEXAO, {
      status: 0,
      isNetworkError: true,
    });
  }

  // 204 No Content (PUT /update, DELETE /delete/{id})
  if (response.status === 204) {
    return null;
  }

  const data = await parseJsonSafe(response);

  // 200 OK e 201 Created
  if (response.status === 200 || response.status === 201) {
    return data;
  }

  // 400 Bad Request (validação ou regra de negócio)
  if (response.status === 400) {
    const message = sanitizarMensagemErro(
      data?.error || data?.message,
      400
    );
    throw new ApiError(message, {
      status: 400,
      fields: data?.fields || {},
      timestamp: data?.timestamp || null,
      data,
    });
  }

  // Demais respostas de sucesso 2xx
  if (response.ok) {
    return data;
  }

  // 401 Não autenticado / sessão expirada
  if (response.status === 401) {
    if (!omitirAuth) {
      notificarSessaoExpirada();
    }
    throw new ApiError(MENSAGEM_ERRO_NAO_AUTENTICADO, {
      status: 401,
      fields: data?.fields || {},
      timestamp: data?.timestamp || null,
      data,
    });
  }

  // 403 Sem permissão
  if (response.status === 403) {
    throw new ApiError(MENSAGEM_ERRO_SEM_PERMISSAO, {
      status: 403,
      fields: data?.fields || {},
      timestamp: data?.timestamp || null,
      data,
    });
  }

  // 500 ou demais erros inesperados
  const fallbackMessage = sanitizarMensagemErro(
    data?.error || data?.message,
    response.status
  );

  throw new ApiError(fallbackMessage, {
    status: response.status,
    fields: data?.fields || {},
    timestamp: data?.timestamp || null,
    data,
  });
}

function montarQueryString(parametros = {}) {
  const params = new URLSearchParams();
  Object.entries(parametros).forEach(([chave, valor]) => {
    if (valor !== undefined && valor !== null && valor !== "") {
      params.set(chave, String(valor));
    }
  });
  const query = params.toString();
  return query ? `?${query}` : "";
}

// --- Agenda Mensal Pública (somente leitura, sem token Bearer) ---
export function listarAgendaPublicaMes(ano, mes, cursoCodigo) {
  return apiRequest(
    `/public/agenda-mes${montarQueryString({ ano, mes, cursoCodigo })}`,
    {
      method: "GET",
      omitirAuth: true,
    }
  );
}

// --- Minha Agenda Mensal Autenticada (escopo automático por perfil no servidor) ---
export function listarMinhaAgendaMes(ano, mes, cursoCodigo) {
  return apiRequest(
    `/agenda/minha${montarQueryString({ ano, mes, cursoCodigo })}`,
    {
      method: "GET",
    }
  );
}

// --- Autenticação ---
export function autenticarUsuario(credenciais) {
  return apiRequest("/auth/login", {
    method: "POST",
    body: JSON.stringify(credenciais),
    omitirAuth: true,
  });
}

export function registrarUsuario(payload) {
  return apiRequest("/auth/register", {
    method: "POST",
    body: JSON.stringify(payload),
    omitirAuth: true,
  });
}

export function autenticarComGoogle(idToken) {
  return apiRequest("/auth/google", {
    method: "POST",
    body: JSON.stringify({ idToken }),
    omitirAuth: true,
  });
}

export function validarSessaoAtual() {
  return apiRequest("/auth/validar", {
    method: "GET",
  });
}

// --- Usuários ---
export function listarUsuarios({ page = 0, size = 10, sort = "nomeCompleto,asc" } = {}) {
  return apiRequest(`/usuarios/findall${montarQueryString({ page, size, sort })}`, {
    method: "GET",
  });
}

export function buscarUsuarioPorId(id) {
  return apiRequest(`/usuarios/findbyid/${encodeURIComponent(id)}`, {
    method: "GET",
  });
}

export function salvarUsuario(usuarioPayload) {
  return apiRequest("/usuarios/save", {
    method: "POST",
    body: JSON.stringify(usuarioPayload),
  });
}

export function atualizarUsuario(usuarioPayload) {
  return apiRequest("/usuarios/update", {
    method: "PUT",
    body: JSON.stringify(usuarioPayload),
  });
}

export function excluirUsuario(id) {
  return apiRequest(`/usuarios/delete/${encodeURIComponent(id)}`, {
    method: "DELETE",
  });
}

// --- Modalidades, Cursos, Disciplinas, Faixas de Horário e Ofertas ---
export function listarModalidades({ page = 0, size = 50 } = {}) {
  return apiRequest(`/modalidades/findall${montarQueryString({ page, size })}`, {
    method: "GET",
  });
}

export function listarCursos({ page = 0, size = 50, modalidadeId } = {}) {
  return apiRequest(`/cursos/findall${montarQueryString({ page, size, modalidadeId })}`, {
    method: "GET",
  });
}

export function salvarCurso(cursoPayload) {
  return apiRequest("/cursos/save", {
    method: "POST",
    body: JSON.stringify(cursoPayload),
  });
}

export function excluirCurso(id) {
  return apiRequest(`/cursos/delete/${encodeURIComponent(id)}`, {
    method: "DELETE",
  });
}

export function listarDisciplinas({ page = 0, size = 100, cursoId } = {}) {
  return apiRequest(`/disciplinas/findall${montarQueryString({ page, size, cursoId })}`, {
    method: "GET",
  });
}

export function listarFaixasHorario({ page = 0, size = 50 } = {}) {
  return apiRequest(`/faixas-horario/findall${montarQueryString({ page, size })}`, {
    method: "GET",
  });
}

export function salvarFaixaHorario(faixaPayload) {
  return apiRequest("/faixas-horario/save", {
    method: "POST",
    body: JSON.stringify(faixaPayload),
  });
}

export function excluirFaixaHorario(id) {
  return apiRequest(`/faixas-horario/delete/${encodeURIComponent(id)}`, {
    method: "DELETE",
  });
}

export function traduzirHorarioSuap(codigo, turno) {
  return apiRequest(
    `/faixas-horario/traduzir-suap${montarQueryString({ codigo, turno })}`,
    { method: "GET" }
  );
}

export function listarPeriodosLetivos({ page = 0, size = 50 } = {}) {
  return apiRequest(`/periodos-letivos/findall${montarQueryString({ page, size })}`, {
    method: "GET",
  });
}

export function listarTurmasBase({ page = 0, size = 100, cursoId } = {}) {
  return apiRequest(`/turmas-base/findall${montarQueryString({ page, size, cursoId })}`, {
    method: "GET",
  });
}

export function listarDocentes({ page = 0, size = 100 } = {}) {
  return apiRequest(`/docentes/findall${montarQueryString({ page, size })}`, {
    method: "GET",
  });
}

export function listarDocentesAtivos() {
  return apiRequest("/docentes", {
    method: "GET",
  });
}

export function listarOfertasDisciplina({ page = 0, size = 100, cursoId, periodoLetivoId } = {}) {
  return apiRequest(
    `/ofertas-disciplina/findall${montarQueryString({ page, size, cursoId, periodoLetivoId })}`,
    { method: "GET" }
  );
}

export function listarMinhasOfertasDisciplina() {
  return apiRequest("/ofertas-disciplina/minhas", {
    method: "GET",
  });
}

export function listarMinhasMatriculas() {
  return apiRequest("/matriculas/minhas", {
    method: "GET",
  });
}

export function alterarConcluidoEventoPessoal(id, concluido) {
  return apiRequest(`/eventos-pessoais/${encodeURIComponent(id)}/concluido`, {
    method: "PATCH",
    body: JSON.stringify({ concluido: Boolean(concluido) }),
  });
}

export function salvarOfertaDisciplina(ofertaPayload) {
  return apiRequest("/ofertas-disciplina/save", {
    method: "POST",
    body: JSON.stringify(ofertaPayload),
  });
}

export function excluirOfertaDisciplina(id) {
  return apiRequest(`/ofertas-disciplina/delete/${encodeURIComponent(id)}`, {
    method: "DELETE",
  });
}

export function gerarSessoesOferta(ofertaId) {
  return apiRequest(`/ofertas-disciplina/gerar-sessoes/${encodeURIComponent(ofertaId)}`, {
    method: "POST",
  });
}

// --- Mandatos do Diretório Acadêmico (DA) ---
export function listarMandatosDa({ page = 0, size = 50, cursoId } = {}) {
  return apiRequest(`/mandatos-da/findall${montarQueryString({ page, size, cursoId })}`, {
    method: "GET",
  });
}

export function salvarMandatoDa(mandatoPayload) {
  return apiRequest("/mandatos-da/save", {
    method: "POST",
    body: JSON.stringify(mandatoPayload),
  });
}

export function excluirMandatoDa(id) {
  return apiRequest(`/mandatos-da/delete/${encodeURIComponent(id)}`, {
    method: "DELETE",
  });
}

// --- Matrículas em Lote (CSV SUAP) ---
export function importarMatriculasLoteArquivo(arquivo) {
  const formData = new FormData();
  formData.append("arquivo", arquivo);
  return apiRequest("/matriculas/importar-lote", {
    method: "POST",
    body: formData,
  });
}

export function importarMatriculasLoteTexto(csvConteudo) {
  return apiRequest("/matriculas/importar-lote", {
    method: "POST",
    body: JSON.stringify({ csv_conteudo: csvConteudo }),
  });
}

// --- Sessões de Aula e Alertas de Deslocamento (RF12 / LGPD) ---
export function listarSessoesAula({ page = 0, size = 100, cursoId, ofertaDisciplinaId, dataAula } = {}) {
  return apiRequest(
    `/sessoes-aula/findall${montarQueryString({ page, size, cursoId, ofertaDisciplinaId, dataAula })}`,
    { method: "GET" }
  );
}

export function alterarStatusSessaoAula({ id, status, comentarioDocente }) {
  return apiRequest("/sessoes-aula/alterar-status", {
    method: "PUT",
    body: JSON.stringify({
      id,
      status,
      comentario_docente: comentarioDocente || null,
    }),
  });
}

export function listarAlertasDeslocamento({ page = 0, size = 100, cursoId, dataReferencia } = {}) {
  return apiRequest(
    `/alertas-deslocamento/findall${montarQueryString({ page, size, cursoId, dataReferencia })}`,
    { method: "GET" }
  );
}

// --- Perfis de Estudante (Minha Rotina e Gestão) ---
export function buscarMeuPerfilEstudante() {
  return apiRequest("/estudantes/meu-perfil", {
    method: "GET",
  });
}

export function atualizarMeuPerfilEstudante(perfilPayload) {
  return apiRequest("/estudantes/meu-perfil", {
    method: "PUT",
    body: JSON.stringify(perfilPayload),
  });
}

export function listarPerfisEstudante({ page = 0, size = 50, cursoId, turmaBaseId } = {}) {
  return apiRequest(
    `/estudantes/findall${montarQueryString({ page, size, cursoId, turmaBaseId })}`,
    { method: "GET" }
  );
}

export function atualizarPerfilEstudante(perfilPayload) {
  return apiRequest("/estudantes/update", {
    method: "PUT",
    body: JSON.stringify(perfilPayload),
  });
}

// --- Integração Google Classroom (Estudante) ---
export function sincronizarClassroom(accessToken) {
  return apiRequest("/classroom/sincronizar", {
    method: "POST",
    body: JSON.stringify({ accessToken }),
  });
}

export function listarTurmasClassroom() {
  return apiRequest("/classroom/turmas", {
    method: "GET",
  });
}

export function listarAtividadesClassroom(filtros = {}) {
  const { turmaId, status } = filtros || {};
  return apiRequest(
    `/classroom/atividades${montarQueryString({ turmaId, status })}`,
    {
      method: "GET",
    }
  );
}

// --- Estudos Salvos da IA (Resumos Ancorados e Simulados Interativos) ---
export function listarEstudosSalvosIa(tipo) {
  return apiRequest(
    `/ia/estudos-salvos${montarQueryString({ tipo })}`,
    {
      method: "GET",
    }
  );
}

export function salvarEstudoIa(payload) {
  return apiRequest("/ia/estudos-salvos", {
    method: "POST",
    body: JSON.stringify(payload),
  });
}

export function excluirEstudoIa(id) {
  return apiRequest(`/ia/estudos-salvos/${encodeURIComponent(id)}`, {
    method: "DELETE",
  });
}

// --- Upload de Material Manual de IA (até 30 MB via multipart/form-data) ---
export function uploadMaterialManualIA(file) {
  const formData = new FormData();
  formData.append("arquivo", file);
  return apiRequest("/ia/materiais-manuais/upload", {
    method: "POST",
    body: formData,
  });
}

// --- Portal Docente (Horários dos Alunos, Materiais da Turma e Calendário das Turmas) ---
export function listarAlunosHorariosSessaoDocente(sessaoId) {
  return apiRequest(
    `/docente/sessoes/${encodeURIComponent(sessaoId)}/alunos-horarios`,
    {
      method: "GET",
    }
  );
}

export function listarAlunosOfertaDocente(ofertaId, dataReferencia) {
  return apiRequest(
    `/docente/ofertas/${encodeURIComponent(ofertaId)}/alunos${montarQueryString({
      dataReferencia,
    })}`,
    {
      method: "GET",
    }
  );
}

export function listarMateriaisOfertaDocente(ofertaId) {
  return apiRequest(
    `/docente/ofertas/${encodeURIComponent(ofertaId)}/materiais`,
    {
      method: "GET",
    }
  );
}

export function publicarMaterialOfertaDocente(ofertaId, payload) {
  return apiRequest(
    `/docente/ofertas/${encodeURIComponent(ofertaId)}/materiais`,
    {
      method: "POST",
      body: JSON.stringify(payload),
    }
  );
}

export function removerMaterialDocente(materialId) {
  return apiRequest(`/docente/materiais/${encodeURIComponent(materialId)}`, {
    method: "DELETE",
  });
}

export function listarCalendarioTurmasDocente({ ano, mes, cursoId } = {}) {
  return apiRequest(
    `/docente/calendario-turmas${montarQueryString({
      ano,
      mes,
      cursoId,
    })}`,
    {
      method: "GET",
    }
  );
}

// --- Portal Docente (Marcação Inteligente de Provas e Mediação Professor -> Professor) ---
export function sugerirMelhoresDiasProva({
  ofertaDisciplinaId,
  dataInicio,
  dataFim,
  impactaOutrosHorarios = false,
  minutosExtensaoProva = 0,
} = {}) {
  return apiRequest(
    `/docente/provas/sugestoes${montarQueryString({
      ofertaDisciplinaId,
      dataInicio,
      dataFim,
      impactaOutrosHorarios: Boolean(impactaOutrosHorarios),
      minutosExtensaoProva: Number(minutosExtensaoProva) || 0,
    })}`,
    {
      method: "GET",
    }
  );
}

export function listarMinhasProvasDocente(ofertaDisciplinaId) {
  return apiRequest(
    `/docente/provas${montarQueryString({ ofertaDisciplinaId })}`,
    {
      method: "GET",
    }
  );
}

export function criarProvaDocente(payload) {
  return apiRequest("/docente/provas", {
    method: "POST",
    body: JSON.stringify(payload),
  });
}

export function atualizarProvaDocente(id, payload) {
  return apiRequest(`/docente/provas/${encodeURIComponent(id)}`, {
    method: "PUT",
    body: JSON.stringify(payload),
  });
}

export function excluirProvaDocente(id) {
  return apiRequest(`/docente/provas/${encodeURIComponent(id)}`, {
    method: "DELETE",
  });
}

export function listarColegasDocente() {
  return apiRequest("/docente/colegas", {
    method: "GET",
  });
}

export function listarMediacoesDocente(status) {
  return apiRequest(
    `/negociacoes-conflito${montarQueryString({
      status: status && status !== "TODOS" ? status : undefined,
    })}`,
    {
      method: "GET",
    }
  );
}

export function abrirMediacaoDocente(payload) {
  return apiRequest("/negociacoes-conflito", {
    method: "POST",
    body: JSON.stringify(payload),
  });
}

export function enviarMensagemMediacao(id, payload) {
  return apiRequest(`/negociacoes-conflito/${encodeURIComponent(id)}/mensagens`, {
    method: "POST",
    body: JSON.stringify(payload),
  });
}

export function responderMediacaoDocente(id, payload) {
  return apiRequest(`/negociacoes-conflito/${encodeURIComponent(id)}/responder`, {
    method: "PATCH",
    body: JSON.stringify(payload),
  });
}

const api = {
  API_BASE_URL,
  ApiError,
  definirTokenAutenticacao,
  obterTokenAutenticacao,
  registrarCallbackSessaoExpirada,
  notificarSessaoExpirada,
  verificarSessaoExpiradaResposta,
  apiRequest,
  listarAgendaPublicaMes,
  listarMinhaAgendaMes,
  autenticarUsuario,
  registrarUsuario,
  autenticarComGoogle,
  validarSessaoAtual,
  listarUsuarios,
  buscarUsuarioPorId,
  salvarUsuario,
  atualizarUsuario,
  excluirUsuario,
  listarModalidades,
  listarCursos,
  salvarCurso,
  excluirCurso,
  listarDisciplinas,
  listarFaixasHorario,
  salvarFaixaHorario,
  excluirFaixaHorario,
  traduzirHorarioSuap,
  listarPeriodosLetivos,
  listarTurmasBase,
  listarDocentes,
  listarDocentesAtivos,
  listarOfertasDisciplina,
  listarMinhasOfertasDisciplina,
  listarMinhasMatriculas,
  alterarConcluidoEventoPessoal,
  salvarOfertaDisciplina,
  excluirOfertaDisciplina,
  gerarSessoesOferta,
  listarMandatosDa,
  salvarMandatoDa,
  excluirMandatoDa,
  importarMatriculasLoteArquivo,
  importarMatriculasLoteTexto,
  listarSessoesAula,
  alterarStatusSessaoAula,
  listarAlertasDeslocamento,
  buscarMeuPerfilEstudante,
  atualizarMeuPerfilEstudante,
  listarPerfisEstudante,
  atualizarPerfilEstudante,
  sincronizarClassroom,
  listarTurmasClassroom,
  listarAtividadesClassroom,
  listarEstudosSalvosIa,
  salvarEstudoIa,
  excluirEstudoIa,
  uploadMaterialManualIA,
  listarAlunosHorariosSessaoDocente,
  listarAlunosOfertaDocente,
  listarMateriaisOfertaDocente,
  publicarMaterialOfertaDocente,
  removerMaterialDocente,
  listarCalendarioTurmasDocente,
  sugerirMelhoresDiasProva,
  listarMinhasProvasDocente,
  criarProvaDocente,
  atualizarProvaDocente,
  excluirProvaDocente,
  listarColegasDocente,
  listarMediacoesDocente,
  abrirMediacaoDocente,
  enviarMensagemMediacao,
  responderMediacaoDocente,
};

export default api;
