import { useCallback, useEffect, useRef, useState } from "react";
import {
  AlertCircle,
  ArrowLeft,
  Eye,
  EyeOff,
  Loader2,
  Lock,
  Mail,
  User,
} from "lucide-react";
import { useAuth } from "../components/AuthContext.jsx";
import { useTheme } from "../components/ThemeContext.jsx";
import SincronIFLogo from "../components/SincronIFLogo.jsx";
import ThemeSwitcher from "../components/ThemeSwitcher.jsx";
import {
  autenticarComGoogle,
  registrarUsuario,
  sanitizarMensagemErro,
} from "../services/api.js";

const GOOGLE_CLIENT_ID = (import.meta.env.VITE_GOOGLE_CLIENT_ID || "").trim();
const GOOGLE_GSI_SCRIPT_URL = "https://accounts.google.com/gsi/client";
const GOOGLE_GSI_SCRIPT_ID = "sincronif-google-gsi-script";

const CURSOS_PADRAO_CADASTRO = [
  { id: 1, sigla: "ADS", nome: "Análise e Desenvolvimento de Sistemas" },
  { id: 2, sigla: "MIND", nome: "Manutenção Industrial" },
];

function IconeGoogle() {
  return (
    <svg
      aria-hidden="true"
      viewBox="0 0 24 24"
      className="h-5 w-5 shrink-0"
      xmlns="http://www.w3.org/2000/svg"
    >
      <path
        d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"
        fill="#4285F4"
      />
      <path
        d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"
        fill="#34A853"
      />
      <path
        d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z"
        fill="#FBBC05"
      />
      <path
        d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z"
        fill="#EA4335"
      />
    </svg>
  );
}

/**
 * Página unificada de autenticação do SincronIF:
 * - Entrar (e-mail/login e senha via POST /auth/login)
 * - Criar conta (cadastro público seguro com papel fixo ESTUDANTE via POST /auth/register)
 * - Continuar com Google (Google Identity Services via POST /auth/google)
 */
export default function AuthPage({
  abaInicial = "entrar",
  cursosDisponiveis = CURSOS_PADRAO_CADASTRO,
  onVoltarInicio,
  onSucessoLogin,
}) {
  const {
    entrar,
    concluirLogin,
    avisoSessaoExpirada,
    limparAvisoSessaoExpirada,
  } = useAuth();
  const { tema } = useTheme();

  const [abaAtiva, setAbaAtiva] = useState(
    abaInicial === "cadastrar" ? "cadastrar" : "entrar"
  );

  // Estado da aba Entrar
  const [loginIdentificador, setLoginIdentificador] = useState("");
  const [loginSenha, setLoginSenha] = useState("");
  const [mostrarSenhaLogin, setMostrarSenhaLogin] = useState(false);

  // Estado da aba Criar conta
  const [nomeCompleto, setNomeCompleto] = useState("");
  const [emailCadastro, setEmailCadastro] = useState("");
  const [senhaCadastro, setSenhaCadastro] = useState("");
  const [cursoSelecionadoId, setCursoSelecionadoId] = useState("");
  const [mostrarSenhaCadastro, setMostrarSenhaCadastro] = useState(false);

  // Estado geral de envio e erros
  const [enviando, setEnviando] = useState(false);
  const [enviandoGoogle, setEnviandoGoogle] = useState(false);
  const [erroGeral, setErroGeral] = useState("");
  const [errosCampos, setErrosCampos] = useState({});
  const [googlePronto, setGooglePronto] = useState(false);
  const [erroCarregamentoGoogle, setErroCarregamentoGoogle] = useState(false);
  const [avisoGoogleEmFinalizacao, setAvisoGoogleEmFinalizacao] =
    useState(false);

  const googleBotaoContainerRef = useRef(null);

  const finalizarAutenticacao = useCallback(
    (dadosUsuario) => {
      if (typeof onSucessoLogin === "function") {
        onSucessoLogin(dadosUsuario);
      }
    },
    [onSucessoLogin]
  );

  const tratarCredencialGoogle = useCallback(
    async (respostaGsi) => {
      const credencialGoogle = respostaGsi?.credential;
      if (!credencialGoogle) {
        setErroGeral(
          "Não foi possível concluir o acesso com sua conta Google. Tente novamente."
        );
        return;
      }

      setEnviandoGoogle(true);
      setErroGeral("");
      setErrosCampos({});
      limparAvisoSessaoExpirada();

      try {
        const respostaLogin = await autenticarComGoogle(credencialGoogle);
        const dadosUsuario = concluirLogin(respostaLogin);
        finalizarAutenticacao(dadosUsuario);
      } catch (erro) {
        setErroGeral(
          sanitizarMensagemErro(
            erro?.message,
            erro?.status
          ) || "Não foi possível entrar com sua conta Google agora. Tente novamente."
        );
      } finally {
        setEnviandoGoogle(false);
      }
    },
    [concluirLogin, finalizarAutenticacao, limparAvisoSessaoExpirada]
  );

  // Carrega o script oficial do Google Identity Services somente quando VITE_GOOGLE_CLIENT_ID estiver configurado
  useEffect(() => {
    if (!GOOGLE_CLIENT_ID || typeof document === "undefined") {
      return undefined;
    }

    let desmontado = false;

    function inicializarBotaoGoogle() {
      if (desmontado) {
        return;
      }
      const gsi = window.google?.accounts?.id;
      const container = googleBotaoContainerRef.current;
      if (!gsi || !container) {
        return;
      }

      try {
        gsi.initialize({
          client_id: GOOGLE_CLIENT_ID,
          callback: tratarCredencialGoogle,
          ux_mode: "popup",
        });

        container.replaceChildren();
        gsi.renderButton(container, {
          type: "standard",
          theme: tema === "claro" ? "outline" : "filled_black",
          size: "large",
          text: "continue_with",
          shape: "rectangular",
          locale: "pt-BR",
          width: 340,
        });
        setGooglePronto(true);
        setErroCarregamentoGoogle(false);
      } catch {
        setErroCarregamentoGoogle(true);
      }
    }

    if (window.google?.accounts?.id) {
      inicializarBotaoGoogle();
      return () => {
        desmontado = true;
      };
    }

    let script = document.getElementById(GOOGLE_GSI_SCRIPT_ID);
    function aoCarregarScript() {
      inicializarBotaoGoogle();
    }
    function aoFalharScript() {
      if (!desmontado) {
        setErroCarregamentoGoogle(true);
      }
    }

    if (!script) {
      script = document.createElement("script");
      script.id = GOOGLE_GSI_SCRIPT_ID;
      script.src = GOOGLE_GSI_SCRIPT_URL;
      script.async = true;
      script.defer = true;
      script.addEventListener("load", aoCarregarScript);
      script.addEventListener("error", aoFalharScript);
      document.head.appendChild(script);
    } else {
      script.addEventListener("load", aoCarregarScript);
      script.addEventListener("error", aoFalharScript);
    }

    return () => {
      desmontado = true;
      script?.removeEventListener("load", aoCarregarScript);
      script?.removeEventListener("error", aoFalharScript);
    };
  }, [abaAtiva, tema, tratarCredencialGoogle]);

  function tratarVoltarInicio() {
    if (typeof onVoltarInicio === "function") {
      onVoltarInicio();
    }
  }

  function tratarMudarAba(novaAba) {
    setAbaAtiva(novaAba);
    setErroGeral("");
    setErrosCampos({});
    setAvisoGoogleEmFinalizacao(false);
    limparAvisoSessaoExpirada();
  }

  function tratarCliqueGoogleIndisponivel() {
    setAvisoGoogleEmFinalizacao(true);
  }

  function tratarAlternarSenhaLogin() {
    setMostrarSenhaLogin((atual) => !atual);
  }

  function tratarAlternarSenhaCadastro() {
    setMostrarSenhaCadastro((atual) => !atual);
  }

  async function tratarSubmitEntrar(evento) {
    evento.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    limparAvisoSessaoExpirada();

    const loginLimpo = loginIdentificador.trim();
    const errosLocais = {};
    if (!loginLimpo) {
      errosLocais.login = "Informe seu e-mail ou login institucional.";
    }
    if (!loginSenha) {
      errosLocais.senha = "Informe sua senha.";
    }
    if (Object.keys(errosLocais).length > 0) {
      setErrosCampos(errosLocais);
      return;
    }

    setEnviando(true);
    try {
      const dadosUsuario = await entrar({
        login: loginLimpo,
        senha: loginSenha,
      });
      finalizarAutenticacao(dadosUsuario);
    } catch (erro) {
      setErroGeral(
        sanitizarMensagemErro(erro?.message, erro?.status) ||
          "E-mail ou senha inválidos. Verifique seus dados e tente novamente."
      );
      if (erro?.fields && Object.keys(erro.fields).length > 0) {
        setErrosCampos(erro.fields);
      }
    } finally {
      setEnviando(false);
    }
  }

  async function tratarSubmitCadastro(evento) {
    evento.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    limparAvisoSessaoExpirada();

    const nomeLimpo = nomeCompleto.trim();
    const emailLimpo = emailCadastro.trim().toLowerCase();
    const errosLocais = {};

    if (!nomeLimpo) {
      errosLocais.nomeCompleto = "Informe seu nome completo.";
    }
    if (!emailLimpo || !emailLimpo.includes("@")) {
      errosLocais.email = "Informe um endereço de e-mail válido.";
    }
    if (!senhaCadastro || senhaCadastro.length < 8) {
      errosLocais.senha = "A senha deve ter no mínimo 8 caracteres.";
    }

    if (Object.keys(errosLocais).length > 0) {
      setErrosCampos(errosLocais);
      return;
    }

    const payload = {
      nomeCompleto: nomeLimpo,
      email: emailLimpo,
      senha: senhaCadastro,
      cursoId: cursoSelecionadoId ? Number(cursoSelecionadoId) : null,
    };

    setEnviando(true);
    try {
      const resposta = await registrarUsuario(payload);
      const dadosUsuario = concluirLogin(resposta, emailLimpo);
      finalizarAutenticacao(dadosUsuario);
    } catch (erro) {
      setErroGeral(
        sanitizarMensagemErro(erro?.message, erro?.status) ||
          "Não foi possível concluir o cadastro agora. Tente novamente em instantes."
      );
      if (erro?.fields && Object.keys(erro.fields).length > 0) {
        setErrosCampos(erro.fields);
      }
    } finally {
      setEnviando(false);
    }
  }

  const ocupandoRequisicao = enviando || enviandoGoogle;

  return (
    <div className="app-canvas-bg flex min-h-screen flex-col text-[var(--text-primary)]">
      {/* Cabeçalho com voltar para Landing Page e ThemeSwitcher visível */}
      <header className="border-b border-[var(--border-subtle)] bg-[var(--bg-surface)]">
        <div className="mx-auto flex max-w-5xl items-center justify-between gap-4 px-4 py-3.5 sm:px-6">
          <button
            type="button"
            onClick={tratarVoltarInicio}
            className="inline-flex min-h-[40px] items-center gap-2 whitespace-nowrap rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3.5 py-2 text-sm font-medium text-[var(--text-primary)] transition-colors duration-150 hover:bg-[var(--bg-surface-alt)]"
          >
            <ArrowLeft aria-hidden="true" className="h-4 w-4" />
            <span>Voltar para o início</span>
          </button>

          <ThemeSwitcher />
        </div>
      </header>

      {/* Cartão centralizado de autenticação */}
      <main className="flex flex-1 items-center justify-center px-4 py-10 sm:px-6">
        <section
          aria-labelledby="titulo-auth-sincronif"
          className="w-full max-w-md rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-6 shadow-[var(--shadow-surface)] sm:p-8"
        >
          {/* Identidade */}
          <div className="space-y-2.5">
            <SincronIFLogo size="sm" />
            <div>
              <h1
                id="titulo-auth-sincronif"
                className="font-[var(--font-display)] text-xl font-bold tracking-tight text-[var(--text-primary)]"
              >
                {abaAtiva === "entrar"
                  ? "Entrar no SincronIF"
                  : "Criar conta"}
              </h1>
              <p className="mt-0.5 text-xs text-[var(--text-muted)]">
                IFBA Campus Irecê · Cursos Superiores
              </p>
            </div>
          </div>

          {/* Abas Entrar / Criar conta */}
          <div
            role="tablist"
            aria-label="Modo de autenticação"
            className="mt-6 grid grid-cols-2 gap-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] p-1"
          >
            <button
              type="button"
              role="tab"
              aria-selected={abaAtiva === "entrar"}
              onClick={() => tratarMudarAba("entrar")}
              className={`min-h-[40px] rounded-lg px-3 py-2 text-sm font-medium transition-colors duration-150 ${
                abaAtiva === "entrar"
                  ? "bg-[var(--bg-surface)] font-semibold text-[var(--text-primary)] shadow-[var(--shadow-surface)]"
                  : "text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              }`}
            >
              Entrar
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={abaAtiva === "cadastrar"}
              onClick={() => tratarMudarAba("cadastrar")}
              className={`min-h-[40px] rounded-lg px-3 py-2 text-sm font-medium transition-colors duration-150 ${
                abaAtiva === "cadastrar"
                  ? "bg-[var(--bg-surface)] font-semibold text-[var(--text-primary)] shadow-[var(--shadow-surface)]"
                  : "text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              }`}
            >
              Criar conta
            </button>
          </div>

          {/* Aviso de sessão expirada (401) */}
          {avisoSessaoExpirada && !erroGeral && (
            <div
              role="alert"
              className="mt-5 flex items-start gap-2.5 rounded-xl border border-[var(--color-warning)] bg-[var(--color-warning-soft)] p-3.5 text-sm text-[var(--text-primary)]"
            >
              <AlertCircle
                aria-hidden="true"
                className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-warning)]"
              />
              <span>{avisoSessaoExpirada}</span>
            </div>
          )}

          {/* Erro geral */}
          {erroGeral && (
            <div
              role="alert"
              className="mt-5 flex items-start gap-2.5 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] p-3.5 text-sm text-[var(--text-primary)]"
            >
              <AlertCircle
                aria-hidden="true"
                className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-danger)]"
              />
              <span>{erroGeral}</span>
            </div>
          )}

          {/* Formulário: Entrar */}
          {abaAtiva === "entrar" ? (
            <form onSubmit={tratarSubmitEntrar} noValidate className="mt-6 space-y-4">
              <div>
                <label
                  htmlFor="auth-login"
                  className="block text-sm font-medium text-[var(--text-primary)]"
                >
                  E-mail ou login
                </label>
                <div className="relative mt-1.5">
                  <Mail
                    aria-hidden="true"
                    className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--text-muted)]"
                  />
                  <input
                    id="auth-login"
                    type="text"
                    autoComplete="username"
                    value={loginIdentificador}
                    onChange={(e) => setLoginIdentificador(e.target.value)}
                    placeholder="Digite seu login ou e-mail institucional"
                    disabled={ocupandoRequisicao}
                    aria-invalid={Boolean(errosCampos.login)}
                    className="w-full min-h-[44px] rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] py-2.5 pl-10 pr-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)]"
                  />
                </div>
                {errosCampos.login && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.login}
                  </p>
                )}
              </div>

              <div>
                <label
                  htmlFor="auth-senha"
                  className="block text-sm font-medium text-[var(--text-primary)]"
                >
                  Senha
                </label>
                <div className="relative mt-1.5">
                  <Lock
                    aria-hidden="true"
                    className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--text-muted)]"
                  />
                  <input
                    id="auth-senha"
                    type={mostrarSenhaLogin ? "text" : "password"}
                    autoComplete="current-password"
                    value={loginSenha}
                    onChange={(e) => setLoginSenha(e.target.value)}
                    placeholder="Digite sua senha"
                    disabled={ocupandoRequisicao}
                    aria-invalid={Boolean(errosCampos.senha)}
                    className="w-full min-h-[44px] rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] py-2.5 pl-10 pr-11 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)]"
                  />
                  <button
                    type="button"
                    onClick={tratarAlternarSenhaLogin}
                    aria-label={
                      mostrarSenhaLogin ? "Ocultar senha" : "Mostrar senha"
                    }
                    className="absolute right-2 top-1/2 inline-flex h-8 w-8 -translate-y-1/2 items-center justify-center rounded-lg text-[var(--text-muted)] hover:bg-[var(--bg-surface-alt)] hover:text-[var(--text-primary)]"
                  >
                    {mostrarSenhaLogin ? (
                      <EyeOff aria-hidden="true" className="h-4 w-4" />
                    ) : (
                      <Eye aria-hidden="true" className="h-4 w-4" />
                    )}
                  </button>
                </div>
                {errosCampos.senha && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.senha}
                  </p>
                )}
              </div>

              <button
                type="submit"
                disabled={ocupandoRequisicao}
                className="mt-2 inline-flex w-full min-h-[46px] items-center justify-center gap-2 rounded-xl bg-[var(--color-primary)] px-4 py-3 text-sm font-semibold text-[var(--text-on-primary)] transition-colors duration-150 hover:bg-[var(--color-primary-hover)] disabled:opacity-60"
              >
                {enviando ? (
                  <>
                    <Loader2 aria-hidden="true" className="h-4 w-4 animate-spin" />
                    <span>Entrando...</span>
                  </>
                ) : (
                  <span>Entrar</span>
                )}
              </button>
            </form>
          ) : (
            /* Formulário: Criar conta */
            <form
              onSubmit={tratarSubmitCadastro}
              noValidate
              className="mt-6 space-y-4"
            >
              <div>
                <label
                  htmlFor="reg-nome"
                  className="block text-sm font-medium text-[var(--text-primary)]"
                >
                  Nome completo
                </label>
                <div className="relative mt-1.5">
                  <User
                    aria-hidden="true"
                    className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--text-muted)]"
                  />
                  <input
                    id="reg-nome"
                    type="text"
                    autoComplete="name"
                    value={nomeCompleto}
                    onChange={(e) => setNomeCompleto(e.target.value)}
                    placeholder="Seu nome completo"
                    disabled={ocupandoRequisicao}
                    aria-invalid={Boolean(errosCampos.nomeCompleto)}
                    className="w-full min-h-[44px] rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] py-2.5 pl-10 pr-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)]"
                  />
                </div>
                {errosCampos.nomeCompleto && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.nomeCompleto}
                  </p>
                )}
              </div>

              <div>
                <label
                  htmlFor="reg-email"
                  className="block text-sm font-medium text-[var(--text-primary)]"
                >
                  E-mail
                </label>
                <div className="relative mt-1.5">
                  <Mail
                    aria-hidden="true"
                    className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--text-muted)]"
                  />
                  <input
                    id="reg-email"
                    type="email"
                    autoComplete="email"
                    value={emailCadastro}
                    onChange={(e) => setEmailCadastro(e.target.value)}
                    placeholder="Digite seu e-mail institucional"
                    disabled={ocupandoRequisicao}
                    aria-invalid={Boolean(errosCampos.email)}
                    className="w-full min-h-[44px] rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] py-2.5 pl-10 pr-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)]"
                  />
                </div>
                {errosCampos.email && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.email}
                  </p>
                )}
              </div>

              <div>
                <label
                  htmlFor="reg-senha"
                  className="block text-sm font-medium text-[var(--text-primary)]"
                >
                  Senha
                </label>
                <div className="relative mt-1.5">
                  <Lock
                    aria-hidden="true"
                    className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--text-muted)]"
                  />
                  <input
                    id="reg-senha"
                    type={mostrarSenhaCadastro ? "text" : "password"}
                    autoComplete="new-password"
                    minLength={8}
                    value={senhaCadastro}
                    onChange={(e) => setSenhaCadastro(e.target.value)}
                    placeholder="Mínimo de 8 caracteres"
                    disabled={ocupandoRequisicao}
                    aria-invalid={Boolean(errosCampos.senha)}
                    className="w-full min-h-[44px] rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] py-2.5 pl-10 pr-11 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)]"
                  />
                  <button
                    type="button"
                    onClick={tratarAlternarSenhaCadastro}
                    aria-label={
                      mostrarSenhaCadastro ? "Ocultar senha" : "Mostrar senha"
                    }
                    className="absolute right-2 top-1/2 inline-flex h-8 w-8 -translate-y-1/2 items-center justify-center rounded-lg text-[var(--text-muted)] hover:bg-[var(--bg-surface-alt)] hover:text-[var(--text-primary)]"
                  >
                    {mostrarSenhaCadastro ? (
                      <EyeOff aria-hidden="true" className="h-4 w-4" />
                    ) : (
                      <Eye aria-hidden="true" className="h-4 w-4" />
                    )}
                  </button>
                </div>
                {errosCampos.senha ? (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.senha}
                  </p>
                ) : (
                  <p className="mt-1 text-xs text-[var(--text-muted)]">
                    Use pelo menos 8 caracteres.
                  </p>
                )}
              </div>

              <div>
                <label
                  htmlFor="reg-curso"
                  className="block text-sm font-medium text-[var(--text-primary)]"
                >
                  Curso{" "}
                  <span className="font-normal text-[var(--text-muted)]">
                    (opcional)
                  </span>
                </label>
                <select
                  id="reg-curso"
                  value={cursoSelecionadoId}
                  onChange={(e) => setCursoSelecionadoId(e.target.value)}
                  disabled={ocupandoRequisicao}
                  aria-invalid={Boolean(errosCampos.cursoId)}
                  className="mt-1.5 w-full min-h-[44px] rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-3 py-2.5 text-sm text-[var(--text-primary)]"
                >
                  <option value="">Selecionar depois</option>
                  {cursosDisponiveis.map((curso) => (
                    <option key={curso.id} value={String(curso.id)}>
                      {curso.sigla} — {curso.nome}
                    </option>
                  ))}
                </select>
                {errosCampos.cursoId && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.cursoId}
                  </p>
                )}
              </div>

              <button
                type="submit"
                disabled={ocupandoRequisicao}
                className="mt-2 inline-flex w-full min-h-[46px] items-center justify-center gap-2 rounded-xl bg-[var(--color-primary)] px-4 py-3 text-sm font-semibold text-[var(--text-on-primary)] transition-colors duration-150 hover:bg-[var(--color-primary-hover)] disabled:opacity-60"
              >
                {enviando ? (
                  <>
                    <Loader2 aria-hidden="true" className="h-4 w-4 animate-spin" />
                    <span>Criando conta...</span>
                  </>
                ) : (
                  <span>Criar conta</span>
                )}
              </button>
            </form>
          )}

          {/* Divisor horizontal e opção de acesso com Google (presente nas abas Entrar e Criar conta) */}
          <div className="my-6 flex items-center gap-3" aria-hidden="true">
            <span className="h-px flex-1 bg-[var(--border-subtle)]" />
            <span className="text-xs font-medium text-[var(--text-muted)]">
              ou
            </span>
            <span className="h-px flex-1 bg-[var(--border-subtle)]" />
          </div>

          {GOOGLE_CLIENT_ID ? (
            <div className="flex flex-col items-center gap-2">
              {enviandoGoogle && (
                <p className="inline-flex items-center gap-2 text-xs font-medium text-[var(--text-secondary)]">
                  <Loader2 aria-hidden="true" className="h-3.5 w-3.5 animate-spin" />
                  <span>
                    {abaAtiva === "cadastrar"
                      ? "Criando acesso com sua conta Google..."
                      : "Entrando com sua conta Google..."}
                  </span>
                </p>
              )}
              <div
                ref={googleBotaoContainerRef}
                className="flex min-h-[44px] w-full items-center justify-center"
              />
              {!googlePronto && !erroCarregamentoGoogle && (
                <p className="text-xs text-[var(--text-muted)]">
                  Carregando acesso com Google...
                </p>
              )}
              {erroCarregamentoGoogle && (
                <p className="text-center text-xs text-[var(--color-danger)]">
                  O acesso com Google está indisponível no momento. Tente entrar com e-mail e senha.
                </p>
              )}
            </div>
          ) : (
            <div className="flex flex-col items-center gap-2.5">
              <button
                type="button"
                onClick={tratarCliqueGoogleIndisponivel}
                disabled={ocupandoRequisicao}
                className="inline-flex w-full min-h-[46px] cursor-pointer items-center justify-center gap-3 rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-4 py-3 text-sm font-semibold text-[var(--text-primary)] shadow-[var(--shadow-surface)] transition-colors duration-150 hover:bg-[var(--bg-surface-alt)] active:bg-[var(--bg-surface-hover)] disabled:cursor-not-allowed disabled:opacity-60"
              >
                <IconeGoogle />
                <span>Continuar com Google</span>
              </button>

              {avisoGoogleEmFinalizacao && (
                <p
                  role="status"
                  className="w-full rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-3.5 py-2.5 text-center text-xs leading-relaxed text-[var(--text-secondary)]"
                >
                  O acesso com Google está sendo finalizado. Entre com e-mail e senha por enquanto.
                </p>
              )}
            </div>
          )}
        </section>
      </main>
    </div>
  );
}
