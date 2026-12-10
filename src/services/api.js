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

export function definirTokenAutenticacao(token) {
  authTokenEmMemoria = token && typeof token === "string" ? token : null;
}

export function obterTokenAutenticacao() {
  return authTokenEmMemoria;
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
    throw new ApiError(
      `Não foi possível conectar ao servidor SincronIF (${API_BASE_URL}). Verifique se a API está em execução.`,
      {
        status: 0,
        isNetworkError: true,
      }
    );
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

  // 400 Bad Request (BusinessException ou MethodArgumentNotValidException com fields)
  if (response.status === 400) {
    const message =
      data?.error ||
      data?.message ||
      "Erro de validação nos dados informados. Revise os campos destacados.";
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

  // Demais erros (401, 403, 404, 500, etc.)
  const fallbackMessage =
    data?.error ||
    data?.message ||
    `Erro inesperado ao comunicar com o servidor (HTTP ${response.status}).`;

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

export function listarOfertasDisciplina({ page = 0, size = 100, cursoId, periodoLetivoId } = {}) {
  return apiRequest(
    `/ofertas-disciplina/findall${montarQueryString({ page, size, cursoId, periodoLetivoId })}`,
    { method: "GET" }
  );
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

// --- Perfis de Estudante (Minha Rotina) ---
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

const api = {
  API_BASE_URL,
  ApiError,
  definirTokenAutenticacao,
  obterTokenAutenticacao,
  apiRequest,
  listarAgendaPublicaMes,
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
  listarOfertasDisciplina,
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
  listarPerfisEstudante,
  atualizarPerfilEstudante,
};

export default api;
