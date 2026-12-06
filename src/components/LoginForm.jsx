import { useState } from "react";
import { AlertCircle, Eye, EyeOff, LogIn } from "lucide-react";
import { useAuth } from "./AuthContext.jsx";

/**
 * Formulário de autenticação institucional do SincronIF (POST /auth/login).
 * Trata erros 400 por campo (fields) e mensagens gerais da API Spring Boot.
 */
export default function LoginForm({ onLoginSucesso }) {
  const { entrar, carregandoAuth } = useAuth();

  const [login, setLogin] = useState("");
  const [senha, setSenha] = useState("");
  const [mostrarSenha, setMostrarSenha] = useState(false);
  const [erroGeral, setErroGeral] = useState("");
  const [errosCampos, setErrosCampos] = useState({});

  function handleAlterarLogin(event) {
    setLogin(event.target.value);
    if (errosCampos.login) {
      setErrosCampos((anterior) => ({ ...anterior, login: "" }));
    }
    if (erroGeral) {
      setErroGeral("");
    }
  }

  function handleAlterarSenha(event) {
    setSenha(event.target.value);
    if (errosCampos.senha) {
      setErrosCampos((anterior) => ({ ...anterior, senha: "" }));
    }
    if (erroGeral) {
      setErroGeral("");
    }
  }

  function handleAlternarMostrarSenha() {
    setMostrarSenha((anterior) => !anterior);
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setErroGeral("");

    const validacaoLocal = {};
    if (!login.trim()) {
      validacaoLocal.login = "Informe seu login SUAP ou e-mail institucional.";
    }
    if (!senha) {
      validacaoLocal.senha = "Informe sua senha de acesso.";
    }

    if (Object.keys(validacaoLocal).length > 0) {
      setErrosCampos(validacaoLocal);
      return;
    }

    setErrosCampos({});

    try {
      const usuarioAutenticado = await entrar({
        login: login.trim(),
        senha,
      });
      setSenha("");
      if (onLoginSucesso) {
        onLoginSucesso(usuarioAutenticado);
      }
    } catch (erro) {
      if (erro?.status === 400 && erro?.fields && Object.keys(erro.fields).length > 0) {
        setErrosCampos(erro.fields);
      }
      setErroGeral(
        erro?.message || "Credenciais inválidas ou servidor indisponível."
      );
    }
  }

  return (
    <section
      aria-labelledby="titulo-login-sincronif"
      className="w-full max-w-md mx-auto bg-white border border-slate-200 rounded-xl p-6 sm:p-8"
    >
      <div className="mb-6">
        <p className="text-xs font-medium text-[#1B5E3A]">
          IFBA Campus Irecê · Acesso Institucional
        </p>
        <h2
          id="titulo-login-sincronif"
          className="mt-1 text-2xl font-bold tracking-tight text-slate-900 text-balance"
        >
          Entrar no SincronIF
        </h2>
        <p className="mt-1.5 text-sm text-slate-600">
          Utilize seu login SUAP ou e-mail institucional para acompanhar o
          cronograma diário de aulas e deslocamento.
        </p>
      </div>

      {erroGeral && (
        <div
          role="alert"
          className="mb-5 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800 flex items-start gap-2.5"
        >
          <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-red-600" aria-hidden="true" />
          <span>{erroGeral}</span>
        </div>
      )}

      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        <div>
          <label
            htmlFor="login-identificador"
            className="block text-sm font-medium text-slate-800 mb-1.5"
          >
            Login SUAP ou e-mail
          </label>
          <input
            id="login-identificador"
            name="login"
            type="text"
            autoComplete="username"
            value={login}
            onChange={handleAlterarLogin}
            placeholder="matricula ou nome@ifba.edu.br"
            aria-invalid={Boolean(errosCampos.login)}
            aria-describedby={errosCampos.login ? "erro-login" : undefined}
            className={`w-full min-h-[44px] px-3.5 py-2.5 rounded-lg border text-sm text-slate-900 bg-white transition-colors focus:outline-none focus:ring-2 focus:ring-[#1B5E3A]/25 ${
              errosCampos.login
                ? "border-red-400 focus:border-red-500"
                : "border-slate-300 focus:border-[#1B5E3A]"
            }`}
          />
          {errosCampos.login && (
            <p id="erro-login" className="mt-1 text-xs text-red-700">
              {errosCampos.login}
            </p>
          )}
        </div>

        <div>
          <label
            htmlFor="login-senha"
            className="block text-sm font-medium text-slate-800 mb-1.5"
          >
            Senha
          </label>
          <div className="relative">
            <input
              id="login-senha"
              name="senha"
              type={mostrarSenha ? "text" : "password"}
              autoComplete="current-password"
              value={senha}
              onChange={handleAlterarSenha}
              placeholder="Digite sua senha"
              aria-invalid={Boolean(errosCampos.senha)}
              aria-describedby={errosCampos.senha ? "erro-senha" : undefined}
              className={`w-full min-h-[44px] pl-3.5 pr-11 py-2.5 rounded-lg border text-sm text-slate-900 bg-white transition-colors focus:outline-none focus:ring-2 focus:ring-[#1B5E3A]/25 ${
                errosCampos.senha
                  ? "border-red-400 focus:border-red-500"
                  : "border-slate-300 focus:border-[#1B5E3A]"
              }`}
            />
            <button
              type="button"
              onClick={handleAlternarMostrarSenha}
              aria-label={mostrarSenha ? "Ocultar senha" : "Mostrar senha"}
              className="absolute right-1.5 top-1/2 -translate-y-1/2 min-h-[36px] min-w-[36px] inline-flex items-center justify-center rounded-md text-slate-500 hover:text-slate-800 hover:bg-slate-100 cursor-pointer"
            >
              {mostrarSenha ? (
                <EyeOff className="w-4 h-4" aria-hidden="true" />
              ) : (
                <Eye className="w-4 h-4" aria-hidden="true" />
              )}
            </button>
          </div>
          {errosCampos.senha && (
            <p id="erro-senha" className="mt-1 text-xs text-red-700">
              {errosCampos.senha}
            </p>
          )}
        </div>

        <button
          type="submit"
          disabled={carregandoAuth}
          className="w-full min-h-[44px] px-4 py-2.5 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] active:bg-[#103A24] disabled:opacity-60 text-white text-sm font-semibold inline-flex items-center justify-center gap-2 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#1B5E3A]"
        >
          <LogIn className="w-4 h-4 shrink-0" aria-hidden="true" />
          <span>{carregandoAuth ? "Autenticando..." : "Entrar"}</span>
        </button>
      </form>
    </section>
  );
}
