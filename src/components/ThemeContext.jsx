import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";

export const CHAVE_TEMA_STORAGE = "sincronif_tema";
export const TEMA_PADRAO = "claro";

export const TEMAS_SINCRONIF = [
  {
    id: "claro",
    emoji: "☀️",
    rotulo: "Claro",
    descricao: "Fundo creme e verde oliva",
  },
  {
    id: "escuro",
    emoji: "🌙",
    rotulo: "Escuro",
    descricao: "Modo noturno suave",
  },
  {
    id: "alto-contraste",
    emoji: "◐",
    rotulo: "Alto Contraste",
    descricao: "Acessibilidade WCAG AAA",
  },
];

const IDS_TEMAS_VALIDOS = new Set(TEMAS_SINCRONIF.map((item) => item.id));

function lerTemaSalvo() {
  if (typeof window === "undefined") {
    return TEMA_PADRAO;
  }
  try {
    const salvo = window.localStorage.getItem(CHAVE_TEMA_STORAGE);
    if (salvo && IDS_TEMAS_VALIDOS.has(salvo)) {
      return salvo;
    }
  } catch {
    // Ambiente sem acesso a localStorage (ex.: iframe restrito)
  }
  return TEMA_PADRAO;
}

function aplicarTemaNoDocumento(tema) {
  if (typeof document === "undefined") {
    return;
  }
  document.documentElement.setAttribute("data-theme", tema);
}

/**
 * @typedef {Object} ThemeContextValue
 * @property {"claro" | "escuro" | "alto-contraste"} tema
 * @property {(novoTema: "claro" | "escuro" | "alto-contraste") => void} definirTema
 * @property {() => void} alternarTema
 * @property {typeof TEMAS_SINCRONIF} temasDisponiveis
 */

/** @type {import("react").Context<ThemeContextValue | null>} */
export const ThemeContext = createContext(null);

/**
 * Provedor global de acessibilidade visual e temas do SincronIF.
 * Persiste exclusivamente a preferência visual ("sincronif_tema") em localStorage
 * e aplica data-theme="<tema>" em document.documentElement.
 */
export function ThemeProvider({ children }) {
  const [tema, setTema] = useState(() => {
    const inicial = lerTemaSalvo();
    aplicarTemaNoDocumento(inicial);
    return inicial;
  });

  useEffect(() => {
    aplicarTemaNoDocumento(tema);
    if (typeof window === "undefined") {
      return;
    }
    try {
      window.localStorage.setItem(CHAVE_TEMA_STORAGE, tema);
    } catch {
      // Ignora erro de quota ou bloqueio de storage
    }
  }, [tema]);

  const definirTema = useCallback((novoTema) => {
    if (IDS_TEMAS_VALIDOS.has(novoTema)) {
      setTema(novoTema);
    }
  }, []);

  const alternarTema = useCallback(() => {
    setTema((atual) => {
      const indiceAtual = TEMAS_SINCRONIF.findIndex((item) => item.id === atual);
      const proximoIndice = (indiceAtual + 1) % TEMAS_SINCRONIF.length;
      return TEMAS_SINCRONIF[proximoIndice].id;
    });
  }, []);

  const valorContexto = useMemo(
    () => ({
      tema,
      definirTema,
      alternarTema,
      temasDisponiveis: TEMAS_SINCRONIF,
    }),
    [tema, definirTema, alternarTema]
  );

  return (
    <ThemeContext.Provider value={valorContexto}>
      {children}
    </ThemeContext.Provider>
  );
}

export function useTheme() {
  const contexto = useContext(ThemeContext);
  if (!contexto) {
    throw new Error("useTheme deve ser utilizado dentro de um ThemeProvider.");
  }
  return contexto;
}

export default ThemeProvider;
