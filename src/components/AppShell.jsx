import { useState } from "react";
import {
  BookOpen,
  CalendarDays,
  ClipboardCheck,
  FileText,
  GraduationCap,
  LayoutDashboard,
  LogOut,
  Menu,
  Scale,
  Settings2,
  Users,
  WifiOff,
  X,
} from "lucide-react";
import SincronIFLogo from "./SincronIFLogo.jsx";
import ThemeSwitcher from "./ThemeSwitcher.jsx";

export const ROTULOS_PAPEL = {
  SUPER_ADMIN: "Administração Geral",
  ADMIN_CURSO: "Coordenação de Curso",
  MEMBRO_DA: "Diretório Acadêmico",
  DOCENTE: "Docente",
  ESTUDANTE: "Estudante",
  REPRESENTANTE_TURMA: "Estudante",
};

export function obterRotuloPapel(papelPrincipal, possuiMandatoDa = false) {
  const papelNormalizado = String(papelPrincipal || "").toUpperCase();
  if (ROTULOS_PAPEL[papelNormalizado]) {
    return ROTULOS_PAPEL[papelNormalizado];
  }
  return possuiMandatoDa ? "Diretório Acadêmico" : "Estudante";
}

const MENUS_POR_PAPEL = {
  ESTUDANTE: [
    { id: "minha-agenda", rotulo: "Minha Agenda", icone: CalendarDays },
    { id: "rotina-suap", rotulo: "Minha Rotina & SUAP", icone: GraduationCap },
    { id: "materiais-ia", rotulo: "Materiais & IA", icone: BookOpen },
  ],
  MEMBRO_DA: [
    { id: "minha-agenda", rotulo: "Minha Agenda", icone: CalendarDays },
    { id: "eventos-da", rotulo: "Eventos Estudantis", icone: Users },
    { id: "rotina-suap", rotulo: "Minha Rotina & SUAP", icone: GraduationCap },
    { id: "materiais-ia", rotulo: "Materiais & IA", icone: BookOpen },
  ],
  DOCENTE: [
    { id: "minha-agenda", rotulo: "Minha Agenda", icone: CalendarDays },
    { id: "painel-dia", rotulo: "Painel do Dia", icone: ClipboardCheck },
    { id: "mediacao-provas", rotulo: "Mediação & Provas", icone: Scale },
    { id: "turmas-classroom", rotulo: "Turmas & Classroom", icone: BookOpen },
  ],
  ADMIN_CURSO: [
    { id: "minha-agenda", rotulo: "Minha Agenda", icone: CalendarDays },
    { id: "calendario-ia", rotulo: "Calendário do Campus", icone: FileText },
    { id: "gestao-academica", rotulo: "Gestão Acadêmica", icone: Settings2 },
    { id: "usuarios-auditoria", rotulo: "Usuários & Auditoria", icone: LayoutDashboard },
  ],
  SUPER_ADMIN: [
    { id: "minha-agenda", rotulo: "Minha Agenda", icone: CalendarDays },
    { id: "calendario-ia", rotulo: "Calendário do Campus", icone: FileText },
    { id: "gestao-academica", rotulo: "Gestão Acadêmica", icone: Settings2 },
    { id: "usuarios-auditoria", rotulo: "Usuários & Auditoria", icone: LayoutDashboard },
  ],
};

export function resolverChavePapelMenu(papelPrincipal, possuiMandatoDa = false) {
  const papelNormalizado = String(papelPrincipal || "ESTUDANTE").toUpperCase();
  if (papelNormalizado === "SUPER_ADMIN") {
    return "SUPER_ADMIN";
  }
  if (papelNormalizado === "ADMIN_CURSO") {
    return "ADMIN_CURSO";
  }
  if (papelNormalizado === "DOCENTE") {
    return "DOCENTE";
  }
  if (papelNormalizado === "MEMBRO_DA" || possuiMandatoDa) {
    return "MEMBRO_DA";
  }
  return "ESTUDANTE";
}

export function obterMenusPorPapel(papelPrincipal, possuiMandatoDa = false) {
  const chave = resolverChavePapelMenu(papelPrincipal, possuiMandatoDa);
  return MENUS_POR_PAPEL[chave] || MENUS_POR_PAPEL.ESTUDANTE;
}

export function validarViewPermitida(
  papelPrincipal,
  viewId,
  possuiMandatoDa = false
) {
  const menus = obterMenusPorPapel(papelPrincipal, possuiMandatoDa);
  return menus.some((item) => item.id === viewId);
}

const PAPEIS_ESTUDANTIS_PAINEL = new Set([
  "ESTUDANTE",
  "REPRESENTANTE_TURMA",
  "MEMBRO_DA",
]);

const CURSOS_TEMA_ESTUDANTE = new Set(["ADS", "MIND"]);

export function ehPerfilEstudantil(usuario) {
  const papel = String(usuario?.papelPrincipal || "").toUpperCase();
  return PAPEIS_ESTUDANTIS_PAINEL.has(papel);
}

export function obterSiglaCursoEstudante(usuario) {
  if (!ehPerfilEstudantil(usuario)) {
    return null;
  }
  const sigla = String(usuario?.cursoSigla || usuario?.curso_sigla || "")
    .trim()
    .toUpperCase();
  return sigla || null;
}

/**
 * Layout autenticado (AppShell) do SincronIF com RBAC visual estrito,
 * ThemeSwitcher obrigatório no cabeçalho e navegação responsiva para desktop e mobile.
 */
export default function AppShell({
  usuario,
  viewAtiva,
  estaOffline = false,
  onSelecionarView,
  onSair,
  children,
}) {
  const [menuMobileAberto, setMenuMobileAberto] = useState(false);

  const possuiMandatoDa =
    Array.isArray(usuario?.mandatosDaVigentesCursos) &&
    usuario.mandatosDaVigentesCursos.length > 0;

  const papelPrincipal = usuario?.papelPrincipal || "ESTUDANTE";
  const rotuloPapel = obterRotuloPapel(papelPrincipal, possuiMandatoDa);

  const itensMenu = obterMenusPorPapel(papelPrincipal, possuiMandatoDa);
  const nomeUsuario = usuario?.nomeCompleto || usuario?.login || "Usuário";
  const ehEstudante = ehPerfilEstudantil(usuario);
  const siglaCursoEstudante = obterSiglaCursoEstudante(usuario);
  const cidadeEstudante = ehEstudante
    ? String(usuario?.cidadeResidencia || usuario?.cidade_residencia || "").trim()
    : "";
  const subtituloPerfil = ehEstudante
    ? [rotuloPapel, siglaCursoEstudante, cidadeEstudante]
        .filter(Boolean)
        .join(" · ")
    : rotuloPapel;
  const atributoCursoEstudante =
    siglaCursoEstudante && CURSOS_TEMA_ESTUDANTE.has(siglaCursoEstudante)
      ? siglaCursoEstudante
      : undefined;

  function tratarSelecionarItem(idView) {
    setMenuMobileAberto(false);
    if (typeof onSelecionarView === "function") {
      onSelecionarView(idView);
    }
  }

  function tratarIrHome() {
    tratarSelecionarItem("minha-agenda");
  }

  function tratarAlternarMenuMobile() {
    setMenuMobileAberto((atual) => !atual);
  }

  function tratarSair() {
    setMenuMobileAberto(false);
    if (typeof onSair === "function") {
      onSair();
    }
  }

  return (
    <div
      data-student-course={atributoCursoEstudante}
      className="app-canvas-bg flex min-h-screen flex-col text-[var(--text-primary)]"
    >
      {/* Cabeçalho principal autenticado */}
      <header className="sticky top-0 z-40 border-b border-[var(--border-subtle)] bg-[var(--bg-surface)]/95 backdrop-blur">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-3 px-4 py-3 sm:px-6 lg:px-8">
          {/* Identidade SincronIF */}
          <div className="flex items-center gap-2.5 min-w-0">
            <button
              type="button"
              onClick={tratarAlternarMenuMobile}
              aria-expanded={menuMobileAberto}
              aria-controls="sincronif-menu-mobile"
              aria-label={
                menuMobileAberto
                  ? "Fechar menu de navegação"
                  : "Abrir menu de navegação"
              }
              className="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:bg-[var(--bg-surface-alt)] lg:hidden"
            >
              {menuMobileAberto ? (
                <X aria-hidden="true" className="h-5 w-5" />
              ) : (
                <Menu aria-hidden="true" className="h-5 w-5" />
              )}
            </button>

            <button
              type="button"
              onClick={tratarIrHome}
              aria-label="SincronIF — ir para Minha Agenda"
              className="inline-flex min-h-[40px] shrink-0 items-center rounded-lg px-1 text-left transition-opacity duration-150 hover:opacity-90 cursor-pointer"
            >
              <SincronIFLogo size="sm" />
            </button>
          </div>

          {/* Navegação desktop filtrada pelo papelPrincipal */}
          <nav
            aria-label="Menu principal autenticado"
            className="sincronif-nav-scroll hidden items-center gap-1 lg:flex"
          >
            {itensMenu.map((item) => {
              const Icone = item.icone;
              const ativo = viewAtiva === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => tratarSelecionarItem(item.id)}
                  aria-current={ativo ? "page" : undefined}
                  className={`inline-flex min-h-[40px] shrink-0 items-center gap-2 whitespace-nowrap rounded-lg px-3 py-2 text-sm transition-colors duration-150 ${
                    ativo
                      ? "sincronif-nav-tab-active border border-transparent bg-[var(--color-sage-soft)] font-semibold text-[var(--text-primary)]"
                      : "border border-transparent font-medium text-[var(--text-secondary)] hover:bg-[var(--bg-surface-alt)] hover:text-[var(--text-primary)]"
                  }`}
                >
                  <Icone
                    aria-hidden="true"
                    className={`h-4 w-4 shrink-0 ${
                      ativo
                        ? "sincronif-nav-tab-icon text-[var(--color-primary)]"
                        : "text-[var(--text-muted)]"
                    }`}
                  />
                  <span>{item.rotulo}</span>
                </button>
              );
            })}
          </nav>

          {/* Identificação do usuário + selo do papel + ThemeSwitcher + Sair */}
          <div className="flex items-center gap-2 sm:gap-3 shrink-0">
            <div className="hidden text-right md:block">
              <p className="max-w-[220px] truncate text-sm font-semibold leading-tight text-[var(--text-primary)]">
                {nomeUsuario}
              </p>
              <p className="max-w-[220px] truncate text-xs font-medium text-[var(--color-primary)]">
                {subtituloPerfil}
              </p>
            </div>

            <ThemeSwitcher compacto />

            <button
              type="button"
              onClick={tratarSair}
              aria-label="Sair da conta SincronIF"
              className="inline-flex min-h-[40px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-2 text-sm font-medium text-[var(--text-primary)] transition-colors duration-150 hover:border-[var(--color-danger)] hover:bg-[var(--color-danger-soft)]"
            >
              <LogOut aria-hidden="true" className="h-4 w-4 text-[var(--color-danger)]" />
              <span className="hidden sm:inline">Sair</span>
            </button>
          </div>
        </div>

        {/* Menu mobile expansível */}
        {menuMobileAberto && (
          <div
            id="sincronif-menu-mobile"
            className="border-t border-[var(--border-subtle)] bg-[var(--bg-surface)] px-4 py-3 lg:hidden"
          >
            <div className="mb-3 flex items-center justify-between gap-2 border-b border-[var(--border-subtle)] pb-2.5 text-sm">
              <span className="truncate font-semibold text-[var(--text-primary)]">
                {nomeUsuario}
              </span>
              <span className="shrink-0 text-xs font-semibold text-[var(--color-primary)]">
                {subtituloPerfil}
              </span>
            </div>

            <nav aria-label="Menu móvel autenticado" className="flex flex-col gap-1">
              {itensMenu.map((item) => {
                const Icone = item.icone;
                const ativo = viewAtiva === item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => tratarSelecionarItem(item.id)}
                    aria-current={ativo ? "page" : undefined}
                    className={`flex min-h-[44px] w-full items-center gap-2.5 rounded-lg px-3 py-2 text-left text-sm transition-colors duration-150 ${
                      ativo
                        ? "sincronif-nav-tab-active border border-transparent bg-[var(--color-sage-soft)] font-semibold text-[var(--text-primary)]"
                        : "border border-transparent font-medium text-[var(--text-secondary)] hover:bg-[var(--bg-surface-alt)] hover:text-[var(--text-primary)]"
                    }`}
                  >
                    <Icone
                      aria-hidden="true"
                      className={`h-4 w-4 shrink-0 ${
                        ativo
                          ? "sincronif-nav-tab-icon text-[var(--color-primary)]"
                          : "text-[var(--text-muted)]"
                      }`}
                    />
                    <span>{item.rotulo}</span>
                  </button>
                );
              })}
            </nav>
          </div>
        )}
      </header>

      {/* Aviso de modo offline */}
      {estaOffline && (
        <div
          role="status"
          className="flex items-center justify-center gap-2 border-b border-[var(--color-warning)] bg-[var(--color-warning-soft)] px-4 py-2 text-xs font-medium text-[var(--text-primary)]"
        >
          <WifiOff
            aria-hidden="true"
            className="h-3.5 w-3.5 shrink-0 text-[var(--color-warning)]"
          />
          <span>
            Sem conexão no momento — exibindo as informações mais recentes salvas.
          </span>
        </div>
      )}

      {/* Conteúdo principal */}
      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6 lg:px-8 lg:py-8">
        {children}
      </main>

      <footer className="mt-auto border-t border-[var(--border-subtle)] bg-[var(--bg-surface)]">
        <div className="mx-auto flex max-w-7xl flex-col gap-1.5 px-4 py-4 text-xs text-[var(--text-muted)] sm:flex-row sm:items-center sm:justify-between sm:px-6 lg:px-8">
          <span className="font-medium text-[var(--text-primary)]">
            SincronIF · IFBA Campus Irecê
          </span>
          <span>
            Agenda Acadêmica · Cursos Superiores
          </span>
        </div>
      </footer>
    </div>
  );
}
