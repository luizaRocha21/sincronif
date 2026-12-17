import { createContext, useContext, useEffect, useState } from "react";
import {
  ApiError,
  autenticarUsuario,
  buscarMeuPerfilEstudante,
  definirTokenAutenticacao,
  listarCursos,
  registrarCallbackSessaoExpirada,
  sanitizarMensagemErro,
  validarSessaoAtual,
} from "../services/api.js";

const PAPEIS_ESTUDANTIS = new Set([
  "ESTUDANTE",
  "REPRESENTANTE_TURMA",
  "MEMBRO_DA",
]);

function normalizarSiglaCurso(valor) {
  if (!valor || typeof valor !== "string") {
    return null;
  }
  const limpo = valor.trim().toUpperCase();
  return limpo || null;
}

function normalizarTextoLimpo(valor) {
  if (!valor || typeof valor !== "string") {
    return null;
  }
  const limpo = valor.trim();
  return limpo || null;
}

/**
 * @typedef {Object} AuthContextValue
 * @property {any} usuario
 * @property {string | null} token
 * @property {boolean} autenticado
 * @property {boolean} carregandoAuth
 * @property {string} erroAuth
 * @property {string} avisoSessaoExpirada
 * @property {() => void} limparAvisoSessaoExpirada
 * @property {(credenciais: { login: string, senha: string }) => Promise<any>} entrar
 * @property {(loginResponseDto: any, loginFallback?: string) => any} concluirLogin
 * @property {(parcial: Record<string, any>) => void} atualizarDadosSessao
 * @property {() => void} sair
 * @property {() => Promise<boolean>} validarSessao
 */

/** @type {import("react").Context<AuthContextValue | null>} */
export const AuthContext = createContext(null);

/**
 * Provedor de contexto de autenticação do SincronIF.
 * Mantém o token JWT exclusivamente em memória React/JS (sem localStorage/sessionStorage),
 * sincronizando o cabeçalho Authorization: Bearer com src/services/api.js.
 */
export default function AuthProvider({ children }) {
  const [usuario, setUsuario] = useState(null);
  const [token, setToken] = useState(null);
  const [carregandoAuth, setCarregandoAuth] = useState(false);
  const [erroAuth, setErroAuth] = useState("");
  const [avisoSessaoExpirada, setAvisoSessaoExpirada] = useState("");

  useEffect(() => {
    definirTokenAutenticacao(token);
  }, [token]);

  useEffect(() => {
    return registrarCallbackSessaoExpirada(() => {
      definirTokenAutenticacao(null);
      setToken(null);
      setUsuario(null);
      setErroAuth("");
      setAvisoSessaoExpirada("Sua sessão expirou. Entre novamente.");
      limparCacheServiceWorker();
    });
  }, []);

  // Para perfis estudantis, garante que cursoSigla (ADS/MIND), cursoNome e cidadeResidencia estejam carregados
  useEffect(() => {
    const papel = String(usuario?.papelPrincipal || "").toUpperCase();
    if (!token || !usuario || !PAPEIS_ESTUDANTIS.has(papel)) {
      return undefined;
    }
    if (usuario.cursoSigla && usuario.cidadeResidencia) {
      return undefined;
    }

    let ativo = true;

    async function resolverCursoEstudante() {
      try {
        let cursoIdResolvido = usuario.cursoId ?? null;
        let cursoSiglaResolvida = usuario.cursoSigla ?? null;
        let cursoNomeResolvido = usuario.cursoNome ?? null;
        let cidadeResolvida = usuario.cidadeResidencia ?? null;

        try {
          const perfil = await buscarMeuPerfilEstudante();
          cursoIdResolvido =
            perfil?.cursoId ?? perfil?.curso_id ?? cursoIdResolvido;
          cursoSiglaResolvida =
            normalizarSiglaCurso(
              perfil?.cursoSigla ?? perfil?.curso_sigla ?? null
            ) ?? cursoSiglaResolvida;
          cursoNomeResolvido =
            normalizarTextoLimpo(
              perfil?.cursoNome ?? perfil?.curso_nome ?? null
            ) ?? cursoNomeResolvido;
          cidadeResolvida =
            normalizarTextoLimpo(
              perfil?.cidadeResidencia ?? perfil?.cidade_residencia ?? null
            ) ?? cidadeResolvida;
        } catch {
          // Segue para fallback via cursosPermitidos caso /estudantes/meu-perfil não exista para o usuário
        }

        if (
          !cursoIdResolvido &&
          Array.isArray(usuario.cursosPermitidos) &&
          usuario.cursosPermitidos.length === 1
        ) {
          cursoIdResolvido = usuario.cursosPermitidos[0];
        }

        if (!cursoSiglaResolvida && cursoIdResolvido != null) {
          const respostaCursos = await listarCursos({ page: 0, size: 50 });
          const listaCursos = Array.isArray(respostaCursos?.content)
            ? respostaCursos.content
            : Array.isArray(respostaCursos)
            ? respostaCursos
            : [];
          const cursoEncontrado = listaCursos.find(
            (c) => Number(c?.id) === Number(cursoIdResolvido)
          );
          if (cursoEncontrado) {
            cursoSiglaResolvida = normalizarSiglaCurso(
              cursoEncontrado.sigla || cursoEncontrado.codigo
            );
            cursoNomeResolvido = cursoEncontrado.nome || cursoNomeResolvido;
          }
        }

        if (
          !ativo ||
          (!cursoSiglaResolvida &&
            cursoIdResolvido == null &&
            !cidadeResolvida)
        ) {
          return;
        }

        setUsuario((anterior) => {
          if (!anterior || anterior.usuarioId !== usuario.usuarioId) {
            return anterior;
          }
          return {
            ...anterior,
            cursoId: cursoIdResolvido ?? anterior.cursoId ?? null,
            cursoSigla: cursoSiglaResolvida ?? anterior.cursoSigla ?? null,
            cursoNome: cursoNomeResolvido ?? anterior.cursoNome ?? null,
            cidadeResidencia:
              cidadeResolvida ?? anterior.cidadeResidencia ?? null,
          };
        });
      } catch {
        // Mantém fallback seguro sem interromper a sessão
      }
    }

    resolverCursoEstudante();
    return () => {
      ativo = false;
    };
  }, [token, usuario?.usuarioId, usuario?.papelPrincipal]);

  function concluirLogin(loginResponseDto, loginFallback = "") {
    const jwt = loginResponseDto?.token || null;
    if (!jwt) {
      throw new Error(
        "Não foi possível concluir seu acesso agora. Tente entrar novamente em alguns instantes."
      );
    }

    definirTokenAutenticacao(jwt);
    setToken(jwt);
    setErroAuth("");
    setAvisoSessaoExpirada("");

    const dadosUsuario = {
      usuarioId: loginResponseDto?.usuarioId ?? null,
      login: loginResponseDto?.login ?? loginFallback,
      nomeCompleto:
        loginResponseDto?.nomeCompleto ??
        loginResponseDto?.login ??
        loginFallback,
      papelPrincipal: loginResponseDto?.papelPrincipal ?? "ESTUDANTE",
      cursosPermitidos: Array.isArray(loginResponseDto?.cursosPermitidos)
        ? loginResponseDto.cursosPermitidos
        : [],
      mandatosDaVigentesCursos: Array.isArray(
        loginResponseDto?.mandatosDaVigentesCursos
      )
        ? loginResponseDto.mandatosDaVigentesCursos
        : [],
      cursoId: loginResponseDto?.cursoId ?? loginResponseDto?.curso_id ?? null,
      cursoSigla: normalizarSiglaCurso(
        loginResponseDto?.cursoSigla ?? loginResponseDto?.curso_sigla ?? null
      ),
      cursoNome:
        normalizarTextoLimpo(
          loginResponseDto?.cursoNome ?? loginResponseDto?.curso_nome ?? null
        ),
      cidadeResidencia: normalizarTextoLimpo(
        loginResponseDto?.cidadeResidencia ??
          loginResponseDto?.cidade_residencia ??
          null
      ),
      expiraEmSegundos: loginResponseDto?.expiraEmSegundos ?? null,
    };

    setUsuario(dadosUsuario);
    return dadosUsuario;
  }

  function atualizarDadosSessao(parcial) {
    if (!parcial || typeof parcial !== "object") {
      return;
    }
    setUsuario((anterior) => {
      if (!anterior) {
        return anterior;
      }
      const proximo = { ...anterior };
      if (parcial.cursoId !== undefined || parcial.curso_id !== undefined) {
        proximo.cursoId = parcial.cursoId ?? parcial.curso_id ?? anterior.cursoId ?? null;
      }
      if (parcial.cursoSigla !== undefined || parcial.curso_sigla !== undefined) {
        const sigla = normalizarSiglaCurso(
          parcial.cursoSigla ?? parcial.curso_sigla ?? null
        );
        if (sigla) {
          proximo.cursoSigla = sigla;
        }
      }
      if (parcial.cursoNome !== undefined || parcial.curso_nome !== undefined) {
        const nomeCurso = normalizarTextoLimpo(
          parcial.cursoNome ?? parcial.curso_nome ?? null
        );
        if (nomeCurso) {
          proximo.cursoNome = nomeCurso;
        }
      }
      if (
        parcial.cidadeResidencia !== undefined ||
        parcial.cidade_residencia !== undefined
      ) {
        proximo.cidadeResidencia = normalizarTextoLimpo(
          parcial.cidadeResidencia ?? parcial.cidade_residencia ?? null
        );
      }
      return proximo;
    });
  }

  async function entrar({ login, senha }) {
    setCarregandoAuth(true);
    setErroAuth("");
    setAvisoSessaoExpirada("");
    try {
      const resposta = await autenticarUsuario({ login, senha });
      return concluirLogin(resposta, login);
    } catch (erro) {
      const mensagemAmigavel = sanitizarMensagemErro(
        erro?.message,
        erro?.status
      );
      setErroAuth(mensagemAmigavel);
      throw new ApiError(mensagemAmigavel, {
        status: erro?.status || 0,
        fields: erro?.fields || {},
        timestamp: erro?.timestamp || null,
        isNetworkError: Boolean(erro?.isNetworkError),
        data: erro?.data || null,
      });
    } finally {
      setCarregandoAuth(false);
    }
  }

  async function validarSessao() {
    if (!token) {
      return false;
    }
    try {
      const validacao = await validarSessaoAtual();
      if (!validacao?.valido) {
        sair();
        return false;
      }
      const cursoSiglaValidada = normalizarSiglaCurso(
        validacao?.cursoSigla ?? validacao?.curso_sigla ?? null
      );
      const cidadeValidada = normalizarTextoLimpo(
        validacao?.cidadeResidencia ?? validacao?.cidade_residencia ?? null
      );
      if (cursoSiglaValidada || validacao?.cursoId != null || cidadeValidada) {
        setUsuario((anterior) =>
          anterior
            ? {
                ...anterior,
                cursoId: validacao?.cursoId ?? anterior.cursoId ?? null,
                cursoSigla: cursoSiglaValidada ?? anterior.cursoSigla ?? null,
                cursoNome:
                  validacao?.cursoNome ??
                  validacao?.curso_nome ??
                  anterior.cursoNome ??
                  null,
                cidadeResidencia:
                  cidadeValidada ?? anterior.cidadeResidencia ?? null,
              }
            : anterior
        );
      }
      return true;
    } catch {
      sair();
      return false;
    }
  }

  function limparCacheServiceWorker() {
    try {
      if (typeof navigator === "undefined" || !("serviceWorker" in navigator)) {
        return;
      }
      const mensagem = { type: "LIMPAR_CACHE_GRADE" };
      if (navigator.serviceWorker.controller) {
        navigator.serviceWorker.controller.postMessage(mensagem);
      }
      if (navigator.serviceWorker.ready) {
        navigator.serviceWorker.ready
          .then((registro) => {
            registro?.active?.postMessage(mensagem);
          })
          .catch(() => undefined);
      }
    } catch {
      // Ignora falhas silenciosas em ambientes sem suporte a Service Worker
    }
  }

  function limparAvisoSessaoExpirada() {
    setAvisoSessaoExpirada("");
  }

  function sair() {
    definirTokenAutenticacao(null);
    setToken(null);
    setUsuario(null);
    setErroAuth("");
    setAvisoSessaoExpirada("");
    limparCacheServiceWorker();
  }

  const valorContexto = {
    usuario,
    token,
    autenticado: Boolean(token && usuario),
    carregandoAuth,
    erroAuth,
    avisoSessaoExpirada,
    limparAvisoSessaoExpirada,
    entrar,
    concluirLogin,
    atualizarDadosSessao,
    sair,
    validarSessao,
  };

  return (
    <AuthContext.Provider value={valorContexto}>{children}</AuthContext.Provider>
  );
}

export function useAuth() {
  const contexto = useContext(AuthContext);
  if (!contexto) {
    throw new Error("useAuth deve ser utilizado dentro de um AuthProvider.");
  }
  return contexto;
}
