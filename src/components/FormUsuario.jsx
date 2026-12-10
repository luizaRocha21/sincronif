import { useState } from "react";
import { AlertCircle, CheckCircle2, Eye, EyeOff, Loader2, Save } from "lucide-react";
import { salvarUsuario } from "../services/api.js";

const PAPEIS_USUARIO = [
  { valor: "ESTUDANTE", rotulo: "Estudante" },
  { valor: "DOCENTE", rotulo: "Docente" },
  { valor: "REPRESENTANTE_TURMA", rotulo: "Representante de Turma" },
  { valor: "MEMBRO_DA", rotulo: "Membro de Diretório Acadêmico" },
  { valor: "ADMIN_CURSO", rotulo: "Administrador de Curso" },
  { valor: "SUPER_ADMIN", rotulo: "Super Administrador" },
];

const ESTADO_INICIAL = {
  nomeCompleto: "",
  nomeExibicao: "",
  login: "",
  email: "",
  hashAcesso: "",
  papelPrincipal: "ESTUDANTE",
  telefoneWhatsapp: "",
  ativo: true,
};

/**
 * Formulário de cadastro de usuário integrado ao endpoint POST /usuarios/save.
 * Exibe erros de validação HTTP 400 por campo (data.fields) retornados pelo backend PRG04.
 */
export default function FormUsuario({ onUsuarioSalvo, onCancelar }) {
  const [formulario, setFormulario] = useState(ESTADO_INICIAL);
  const [errosCampos, setErrosCampos] = useState({});
  const [erroGeral, setErroGeral] = useState("");
  const [mensagemSucesso, setMensagemSucesso] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [mostrarCredencial, setMostrarCredencial] = useState(false);

  function handleChange(event) {
    const { name, value, type, checked } = event.target;
    const novoValor = type === "checkbox" ? checked : value;

    setFormulario((anterior) => ({
      ...anterior,
      [name]: novoValor,
    }));

    if (errosCampos[name]) {
      setErrosCampos((anterior) => {
        const proximo = { ...anterior };
        delete proximo[name];
        return proximo;
      });
    }

    if (erroGeral) {
      setErroGeral("");
    }
    if (mensagemSucesso) {
      setMensagemSucesso("");
    }
  }

  function handleAlternarVisibilidadeCredencial() {
    setMostrarCredencial((anterior) => !anterior);
  }

  function handleLimparFormulario() {
    setFormulario(ESTADO_INICIAL);
    setErrosCampos({});
    setErroGeral("");
    setMensagemSucesso("");
  }

  function handleCancelar() {
    handleLimparFormulario();
    if (onCancelar) {
      onCancelar();
    }
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setMensagemSucesso("");
    setErrosCampos({});
    setEnviando(true);

    const payload = {
      login: formulario.login.trim(),
      email: formulario.email.trim(),
      hashAcesso: formulario.hashAcesso,
      nomeCompleto: formulario.nomeCompleto.trim(),
      nomeExibicao: formulario.nomeExibicao.trim() || null,
      papelPrincipal: formulario.papelPrincipal,
      telefoneWhatsapp: formulario.telefoneWhatsapp.trim() || null,
      ativo: Boolean(formulario.ativo),
    };

    try {
      const usuarioSalvo = await salvarUsuario(payload);
      setMensagemSucesso(
        `Usuário "${usuarioSalvo?.nomeCompleto || payload.nomeCompleto}" cadastrado com sucesso.`
      );
      setFormulario(ESTADO_INICIAL);

      if (onUsuarioSalvo) {
        onUsuarioSalvo(usuarioSalvo);
      }
    } catch (error) {
      if (error?.status === 400 && error?.fields && Object.keys(error.fields).length > 0) {
        setErrosCampos(error.fields);
        setErroGeral(
          error.message || "Revise os campos destacados antes de enviar novamente."
        );
      } else {
        setErroGeral(
          error?.message || "Não foi possível cadastrar o usuário. Tente novamente."
        );
      }
    } finally {
      setEnviando(false);
    }
  }

  function obterClasseInput(campo) {
    const possuiErro = Boolean(errosCampos[campo]);
    return `w-full min-h-[44px] rounded-xl border bg-[var(--bg-surface)] px-3.5 py-2.5 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] transition-colors duration-150 focus:outline-none ${
      possuiErro
        ? "border-[var(--color-danger)] focus:border-[var(--color-danger)]"
        : "border-[var(--border-strong)] focus:border-[var(--color-primary)]"
    }`;
  }

  return (
    <section
      aria-labelledby="titulo-form-usuario"
      className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 shadow-[var(--shadow-surface)]"
    >
      <div className="pb-5 border-b border-[var(--border-subtle)]">
        <h2
          id="titulo-form-usuario"
          className="text-lg sm:text-xl font-semibold text-[var(--text-primary)] tracking-tight"
        >
          Cadastrar usuário
        </h2>
        <p className="mt-1 text-sm text-[var(--text-secondary)]">
          Preencha os dados institucionais para criar uma nova conta no SincronIF.
        </p>
      </div>

      {mensagemSucesso && (
        <div
          role="status"
          className="mt-5 rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-start gap-2.5"
        >
          <CheckCircle2 className="w-5 h-5 shrink-0 mt-0.5 text-[var(--color-success)]" aria-hidden="true" />
          <span>{mensagemSucesso}</span>
        </div>
      )}

      {erroGeral && (
        <div
          role="alert"
          className="mt-5 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-start gap-2.5"
        >
          <AlertCircle className="w-5 h-5 shrink-0 mt-0.5 text-[var(--color-danger)]" aria-hidden="true" />
          <span>{erroGeral}</span>
        </div>
      )}

      <form onSubmit={handleSubmit} noValidate className="mt-6 space-y-5">
        <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
          {/* Nome completo */}
          <div className="md:col-span-2">
            <label
              htmlFor="usuario-nomeCompleto"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Nome completo <span className="text-[var(--color-danger)]">*</span>
            </label>
            <input
              id="usuario-nomeCompleto"
              name="nomeCompleto"
              type="text"
              required
              autoComplete="name"
              placeholder="Ex.: Maria Clara Oliveira Souza"
              value={formulario.nomeCompleto}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.nomeCompleto)}
              aria-describedby={
                errosCampos.nomeCompleto ? "erro-nomeCompleto" : undefined
              }
              className={obterClasseInput("nomeCompleto")}
            />
            {errosCampos.nomeCompleto && (
              <p id="erro-nomeCompleto" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.nomeCompleto}
              </p>
            )}
          </div>

          {/* Nome de exibição */}
          <div>
            <label
              htmlFor="usuario-nomeExibicao"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Nome de exibição
            </label>
            <input
              id="usuario-nomeExibicao"
              name="nomeExibicao"
              type="text"
              placeholder="Ex.: Maria Clara"
              value={formulario.nomeExibicao}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.nomeExibicao)}
              aria-describedby={
                errosCampos.nomeExibicao ? "erro-nomeExibicao" : undefined
              }
              className={obterClasseInput("nomeExibicao")}
            />
            {errosCampos.nomeExibicao && (
              <p id="erro-nomeExibicao" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.nomeExibicao}
              </p>
            )}
          </div>

          {/* Papel principal */}
          <div>
            <label
              htmlFor="usuario-papelPrincipal"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Papel principal <span className="text-[var(--color-danger)]">*</span>
            </label>
            <select
              id="usuario-papelPrincipal"
              name="papelPrincipal"
              required
              value={formulario.papelPrincipal}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.papelPrincipal)}
              aria-describedby={
                errosCampos.papelPrincipal ? "erro-papelPrincipal" : undefined
              }
              className={obterClasseInput("papelPrincipal")}
            >
              {PAPEIS_USUARIO.map((papel) => (
                <option key={papel.valor} value={papel.valor}>
                  {papel.rotulo}
                </option>
              ))}
            </select>
            {errosCampos.papelPrincipal && (
              <p id="erro-papelPrincipal" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.papelPrincipal}
              </p>
            )}
          </div>

          {/* Login */}
          <div>
            <label
              htmlFor="usuario-login"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Login institucional <span className="text-[var(--color-danger)]">*</span>
            </label>
            <input
              id="usuario-login"
              name="login"
              type="text"
              required
              autoComplete="username"
              placeholder="Ex.: maria.souza ou matrícula"
              value={formulario.login}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.login)}
              aria-describedby={errosCampos.login ? "erro-login" : undefined}
              className={`${obterClasseInput("login")} font-mono`}
            />
            {errosCampos.login && (
              <p id="erro-login" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.login}
              </p>
            )}
          </div>

          {/* E-mail */}
          <div>
            <label
              htmlFor="usuario-email"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              E-mail institucional <span className="text-[var(--color-danger)]">*</span>
            </label>
            <input
              id="usuario-email"
              name="email"
              type="email"
              required
              autoComplete="email"
              placeholder="nome@ifba.edu.br"
              value={formulario.email}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.email)}
              aria-describedby={errosCampos.email ? "erro-email" : undefined}
              className={obterClasseInput("email")}
            />
            {errosCampos.email && (
              <p id="erro-email" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.email}
              </p>
            )}
          </div>

          {/* Credencial / Senha (hashAcesso) */}
          <div>
            <label
              htmlFor="usuario-hashAcesso"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Credencial de acesso <span className="text-[var(--color-danger)]">*</span>
            </label>
            <div className="relative">
              <input
                id="usuario-hashAcesso"
                name="hashAcesso"
                type={mostrarCredencial ? "text" : "password"}
                required
                autoComplete="new-password"
                placeholder="Mínimo de 6 caracteres"
                value={formulario.hashAcesso}
                onChange={handleChange}
                disabled={enviando}
                aria-invalid={Boolean(errosCampos.hashAcesso)}
                aria-describedby={
                  errosCampos.hashAcesso ? "erro-hashAcesso" : undefined
                }
                className={`${obterClasseInput("hashAcesso")} pr-11`}
              />
              <button
                type="button"
                onClick={handleAlternarVisibilidadeCredencial}
                aria-label={
                  mostrarCredencial ? "Ocultar credencial" : "Mostrar credencial"
                }
                className="absolute right-1 top-1/2 -translate-y-1/2 min-h-[36px] min-w-[36px] inline-flex items-center justify-center rounded-lg text-[var(--text-muted)] hover:text-[var(--text-primary)] cursor-pointer"
              >
                {mostrarCredencial ? (
                  <EyeOff className="w-4 h-4" aria-hidden="true" />
                ) : (
                  <Eye className="w-4 h-4" aria-hidden="true" />
                )}
              </button>
            </div>
            {errosCampos.hashAcesso && (
              <p id="erro-hashAcesso" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.hashAcesso}
              </p>
            )}
          </div>

          {/* Telefone / WhatsApp */}
          <div>
            <label
              htmlFor="usuario-telefoneWhatsapp"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Telefone / WhatsApp
            </label>
            <input
              id="usuario-telefoneWhatsapp"
              name="telefoneWhatsapp"
              type="tel"
              autoComplete="tel"
              placeholder="(74) 99999-0000"
              value={formulario.telefoneWhatsapp}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.telefoneWhatsapp)}
              aria-describedby={
                errosCampos.telefoneWhatsapp ? "erro-telefoneWhatsapp" : undefined
              }
              className={`${obterClasseInput("telefoneWhatsapp")} tabular-nums`}
            />
            {errosCampos.telefoneWhatsapp && (
              <p
                id="erro-telefoneWhatsapp"
                className="mt-1.5 text-xs font-medium text-[var(--color-danger)]"
              >
                {errosCampos.telefoneWhatsapp}
              </p>
            )}
          </div>
        </div>

        {/* Status ativo */}
        <div className="pt-1">
          <label className="inline-flex items-center gap-3 min-h-[44px] cursor-pointer select-none">
            <input
              id="usuario-ativo"
              name="ativo"
              type="checkbox"
              checked={formulario.ativo}
              onChange={handleChange}
              disabled={enviando}
              className="h-4 w-4 rounded border-[var(--border-strong)] accent-[var(--color-primary)]"
            />
            <span className="text-sm text-[var(--text-secondary)]">
              Manter conta ativa imediatamente após o cadastro
            </span>
          </label>
        </div>

        {/* Ações */}
        <div className="pt-4 border-t border-[var(--border-subtle)] flex flex-col-reverse sm:flex-row sm:items-center sm:justify-end gap-3">
          <button
            type="button"
            onClick={handleCancelar}
            disabled={enviando}
            className="min-h-[44px] px-4 py-2.5 rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] text-sm font-medium text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-50 transition-colors duration-150 whitespace-nowrap cursor-pointer"
          >
            Cancelar
          </button>

          <button
            type="submit"
            disabled={enviando}
            className="min-h-[44px] px-5 py-2.5 rounded-xl bg-[var(--color-primary)] text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center justify-center gap-2 hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] disabled:opacity-60 transition-colors duration-150 whitespace-nowrap cursor-pointer"
          >
            {enviando ? (
              <>
                <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />
                <span>Salvando...</span>
              </>
            ) : (
              <>
                <Save className="w-4 h-4" aria-hidden="true" />
                <span>Salvar usuário</span>
              </>
            )}
          </button>
        </div>
      </form>
    </section>
  );
}
