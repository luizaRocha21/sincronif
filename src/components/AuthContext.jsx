import { createContext, useContext, useEffect, useState } from "react";
import {
  ApiError,
  autenticarUsuario,
  definirTokenAutenticacao,
  sanitizarMensagemErro,
  validarSessaoAtual,
} from "../services/api.js";

/**
 * @typedef {Object} AuthContextValue
 * @property {any} usuario
 * @property {string | null} token
 * @property {boolean} autenticado
 * @property {boolean} carregandoAuth
 * @property {string} erroAuth
 * @property {(credenciais: { login: string, senha: string }) => Promise<any>} entrar
 * @property {(loginResponseDto: any, loginFallback?: string) => any} concluirLogin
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

  useEffect(() => {
    definirTokenAutenticacao(token);
  }, [token]);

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
      expiraEmSegundos: loginResponseDto?.expiraEmSegundos ?? null,
    };

    setUsuario(dadosUsuario);
    return dadosUsuario;
  }

  async function entrar({ login, senha }) {
    setCarregandoAuth(true);
    setErroAuth("");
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

  function sair() {
    definirTokenAutenticacao(null);
    setToken(null);
    setUsuario(null);
    setErroAuth("");
    limparCacheServiceWorker();
  }

  const valorContexto = {
    usuario,
    token,
    autenticado: Boolean(token && usuario),
    carregandoAuth,
    erroAuth,
    entrar,
    concluirLogin,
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
