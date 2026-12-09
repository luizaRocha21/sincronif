import { createContext, useContext, useEffect, useState } from "react";
import {
  autenticarUsuario,
  definirTokenAutenticacao,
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

  async function entrar({ login, senha }) {
    setCarregandoAuth(true);
    setErroAuth("");
    try {
      const resposta = await autenticarUsuario({ login, senha });
      const jwt = resposta?.token || null;
      definirTokenAutenticacao(jwt);
      setToken(jwt);

      const dadosUsuario = {
        usuarioId: resposta?.usuarioId ?? null,
        login: resposta?.login ?? login,
        nomeCompleto: resposta?.nomeCompleto ?? login,
        papelPrincipal: resposta?.papelPrincipal ?? "ESTUDANTE",
        cursosPermitidos: Array.isArray(resposta?.cursosPermitidos)
          ? resposta.cursosPermitidos
          : [],
        mandatosDaVigentesCursos: Array.isArray(resposta?.mandatosDaVigentesCursos)
          ? resposta.mandatosDaVigentesCursos
          : [],
        expiraEmSegundos: resposta?.expiraEmSegundos ?? null,
      };
      setUsuario(dadosUsuario);
      return dadosUsuario;
    } catch (erro) {
      setErroAuth(erro?.message || "Não foi possível realizar a autenticação.");
      throw erro;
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
