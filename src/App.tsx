import { useEffect, useState } from "react";
import { CheckCircle2, Plus, ShieldAlert, X } from "lucide-react";
import AuthProvider, { useAuth } from "./components/AuthContext.jsx";
import AppShell, { validarViewPermitida } from "./components/AppShell.jsx";
import LandingPage from "./pages/LandingPage.jsx";
import AgendaPublicaPage from "./pages/AgendaPublicaPage.jsx";
import AuthPage from "./pages/AuthPage.jsx";
import MinhaAgendaPage from "./pages/MinhaAgendaPage.jsx";
import PainelDocenteDia from "./components/PainelDocenteDia.jsx";
import ResumoDiaEstudante from "./components/ResumoDiaEstudante.jsx";
import MinhaRotinaForm from "./components/MinhaRotinaForm.jsx";
import ImportadorPrintSuap from "./components/ImportadorPrintSuap.jsx";
import AgendaPessoalCamada4 from "./components/AgendaPessoalCamada4.jsx";
import GoogleClassroomEstudante from "./components/GoogleClassroomEstudante.jsx";
import CompanheiroEstudosIA from "./components/CompanheiroEstudosIA.jsx";
import GestaoTurmasMateriaisDocente from "./components/GestaoTurmasMateriaisDocente.jsx";
import ModuloGestaoDA from "./components/ModuloGestaoDA.jsx";
import CentralMediacaoDocente from "./components/CentralMediacaoDocente.jsx";
import CalendarioQuatroCamadas from "./components/CalendarioQuatroCamadas.jsx";
import FormEventoAcademico from "./components/FormEventoAcademico.jsx";
import BotaoProvaEstendida from "./components/BotaoProvaEstendida.jsx";
import ModalVisibilidadeCruzada from "./components/ModalVisibilidadeCruzada.jsx";
import ModalMarcarProvaDocente from "./components/ModalMarcarProvaDocente.jsx";
import ImportadorCalendarioPdf from "./components/ImportadorCalendarioPdf.jsx";
import PainelAdminInstitucional from "./components/PainelAdminInstitucional.jsx";
import ListaUsuarios from "./components/ListaUsuarios.jsx";
import FormUsuario from "./components/FormUsuario.jsx";

type RotaPublica = "/" | "/agenda-publica" | "/entrar";

type ViewAutenticada =
  | "minha-agenda"
  | "rotina-suap"
  | "materiais-ia"
  | "eventos-da"
  | "painel-dia"
  | "mediacao-provas"
  | "turmas-classroom"
  | "calendario-ia"
  | "gestao-academica"
  | "usuarios-auditoria";

function normalizarRotaPublica(pathname: string): RotaPublica {
  const limpo = (pathname || "/").replace(/\/+$/, "") || "/";
  if (limpo === "/agenda-publica") {
    return "/agenda-publica";
  }
  if (limpo === "/entrar") {
    return "/entrar";
  }
  return "/";
}

function atualizarHistoricoNavegador(caminho: string) {
  if (typeof window === "undefined") {
    return;
  }
  try {
    if (window.location.pathname !== caminho) {
      window.history.pushState({}, "", caminho);
    }
  } catch {
    // Ignora restrições de history em ambientes isolados
  }
}

function SincronIfRouter() {
  const { usuario, autenticado, avisoSessaoExpirada, sair } = useAuth();

  const [rotaPublica, setRotaPublica] = useState<RotaPublica>(() =>
    typeof window !== "undefined"
      ? normalizarRotaPublica(window.location.pathname)
      : "/"
  );
  const [viewAtiva, setViewAtiva] = useState<ViewAutenticada>("minha-agenda");
  const [subAbaRotina, setSubAbaRotina] = useState<
    "resumo" | "rotina" | "suap" | "pessoal" | "classroom"
  >("rotina");
  const [subAbaMediacao, setSubAbaMediacao] = useState<
    "mediacao" | "provas"
  >("mediacao");
  const [subAbaCalendarioIa, setSubAbaCalendarioIa] = useState<
    "pdf" | "calendario"
  >("pdf");
  const [subAbaUsuarios, setSubAbaUsuarios] = useState<"lista" | "cadastro">(
    "lista"
  );

  const [chaveAtualizacao, setChaveAtualizacao] = useState(0);
  const [notificacaoSucesso, setNotificacaoSucesso] = useState("");
  const [avisoRbac, setAvisoRbac] = useState("");
  const [estaOffline, setEstaOffline] = useState(
    typeof navigator !== "undefined" ? !navigator.onLine : false
  );

  // Estados auxiliares do Calendário em Quatro Camadas
  const [exibirFormEvento, setExibirFormEvento] = useState(false);
  const [eventoSelecionadoCalendario, setEventoSelecionadoCalendario] =
    useState<any>(null);
  const [eventoVisibilidadeCruzada, setEventoVisibilidadeCruzada] =
    useState<any>(null);

  // Estados de Marcação de Provas & Mediação Professor -> Professor
  const [modalMarcarProvaAberto, setModalMarcarProvaAberto] = useState(false);
  const [provaEdicaoDocente, setProvaEdicaoDocente] = useState<any>(null);
  const [negociacaoInicialId, setNegociacaoInicialId] = useState<number | null>(
    null
  );
  const [contextoNovaMediacao, setContextoNovaMediacao] = useState<any>(null);

  const possuiMandatoDaAtivo =
    Array.isArray(usuario?.mandatosDaVigentesCursos) &&
    usuario.mandatosDaVigentesCursos.length > 0;
  const papelPrincipal = usuario?.papelPrincipal || "ESTUDANTE";

  useEffect(() => {
    function tratarOnline() {
      setEstaOffline(false);
    }
    function tratarOffline() {
      setEstaOffline(true);
    }
    function tratarPopState() {
      if (!autenticado) {
        setRotaPublica(normalizarRotaPublica(window.location.pathname));
      }
    }

    window.addEventListener("online", tratarOnline);
    window.addEventListener("offline", tratarOffline);
    window.addEventListener("popstate", tratarPopState);
    return () => {
      window.removeEventListener("online", tratarOnline);
      window.removeEventListener("offline", tratarOffline);
      window.removeEventListener("popstate", tratarPopState);
    };
  }, [autenticado]);

  // Garante visualmente que o usuário autenticado nunca permaneça em uma view fora do seu papel
  useEffect(() => {
    if (!autenticado) {
      return;
    }
    if (!validarViewPermitida(papelPrincipal, viewAtiva, possuiMandatoDaAtivo)) {
      setViewAtiva("minha-agenda");
    }
  }, [autenticado, papelPrincipal, possuiMandatoDaAtivo, viewAtiva]);

  // Redireciona automaticamente para /entrar quando a sessão expirar (HTTP 401)
  useEffect(() => {
    if (!autenticado && avisoSessaoExpirada) {
      setNotificacaoSucesso("");
      setAvisoRbac("");
      if (rotaPublica !== "/entrar") {
        setRotaPublica("/entrar");
        atualizarHistoricoNavegador("/entrar");
      }
    }
  }, [autenticado, avisoSessaoExpirada, rotaPublica]);

  function navegarPublico(destino: RotaPublica) {
    setRotaPublica(destino);
    atualizarHistoricoNavegador(destino);
    if (typeof window !== "undefined") {
      window.scrollTo({ top: 0, behavior: "smooth" });
    }
  }

  function handleIrInicio() {
    navegarPublico("/");
  }

  function handleIrAgendaPublica() {
    navegarPublico("/agenda-publica");
  }

  function handleIrEntrar() {
    navegarPublico("/entrar");
  }

  function handleSucessoLogin(dadosUsuario?: { nomeCompleto?: string }) {
    setAvisoRbac("");
    setViewAtiva("minha-agenda");
    atualizarHistoricoNavegador("/app");
    setNotificacaoSucesso(
      dadosUsuario?.nomeCompleto
        ? `Bem-vindo(a), ${dadosUsuario.nomeCompleto}.`
        : "Sessão iniciada com sucesso."
    );
  }

  function handleSelecionarView(destino: string) {
    setNotificacaoSucesso("");
    if (!validarViewPermitida(papelPrincipal, destino, possuiMandatoDaAtivo)) {
      setAvisoRbac(
        "Você não possui permissão para acessar esta área com o seu perfil atual."
      );
      setViewAtiva("minha-agenda");
      return;
    }
    setAvisoRbac("");
    setViewAtiva(destino as ViewAutenticada);
  }

  function handleSair() {
    sair();
    setNotificacaoSucesso("");
    setAvisoRbac("");
    setViewAtiva("minha-agenda");
    navegarPublico("/");
  }

  function handleFecharNotificacao() {
    setNotificacaoSucesso("");
  }

  function handleFecharAvisoRbac() {
    setAvisoRbac("");
  }

  function handleUsuarioSalvo(usuarioSalvo?: { nomeCompleto?: string }) {
    const nome = usuarioSalvo?.nomeCompleto;
    setNotificacaoSucesso(
      nome
        ? `Usuário "${nome}" cadastrado com sucesso.`
        : "Usuário cadastrado com sucesso."
    );
    setChaveAtualizacao((anterior) => anterior + 1);
    setSubAbaUsuarios("lista");
  }

  function handleNovoEventoCalendario(dataIso?: string) {
    setEventoSelecionadoCalendario(dataIso ? { data_evento: dataIso } : null);
    setExibirFormEvento(true);
  }

  function handleSelecionarEventoCalendario(evento: any) {
    setEventoSelecionadoCalendario(evento);
  }

  function handleAbrirVisibilidadeCruzada(evento: any) {
    setEventoVisibilidadeCruzada(evento);
  }

  function handleFecharVisibilidadeCruzada() {
    setEventoVisibilidadeCruzada(null);
  }

  function handleEventoSalvoCalendario(eventoSalvo: any) {
    setEventoSelecionadoCalendario(eventoSalvo);
    setExibirFormEvento(false);
    setChaveAtualizacao((anterior) => anterior + 1);
  }

  function handleNegociacaoAbertaPeloForm() {
    setExibirFormEvento(false);
    if (validarViewPermitida(papelPrincipal, "mediacao-provas", possuiMandatoDaAtivo)) {
      setViewAtiva("mediacao-provas");
      setSubAbaMediacao("mediacao");
    }
  }

  function handleProvaEstendida(resultado: any) {
    if (resultado?.evento) {
      setEventoSelecionadoCalendario(resultado.evento);
    }
    setChaveAtualizacao((anterior) => anterior + 1);
  }

  function handleCalendarioPdfPublicado() {
    setNotificacaoSucesso("Calendário institucional publicado com sucesso.");
    setChaveAtualizacao((anterior) => anterior + 1);
    setSubAbaCalendarioIa("calendario");
  }

  // VISITANTE SEM LOGIN: nunca renderiza telas protegidas nem dispara chamadas autenticadas
  if (!autenticado || !usuario) {
    if (rotaPublica === "/agenda-publica") {
      return (
        <AgendaPublicaPage
          onIrInicio={handleIrInicio}
          onIrEntrar={handleIrEntrar}
        />
      );
    }
    if (rotaPublica === "/entrar") {
      return (
        <AuthPage
          onVoltarInicio={handleIrInicio}
          onSucessoLogin={handleSucessoLogin}
        />
      );
    }
    return (
      <LandingPage
        onIrEntrar={handleIrEntrar}
        onIrAgenda={handleIrAgendaPublica}
      />
    );
  }

  // USUÁRIO AUTENTICADO: protege todas as views com RBAC visual dentro do AppShell
  const viewAutorizada: ViewAutenticada = validarViewPermitida(
    papelPrincipal,
    viewAtiva,
    possuiMandatoDaAtivo
  )
    ? viewAtiva
    : "minha-agenda";

  function renderizarBlocoCalendarioCompleto() {
    return (
      <div className="space-y-6">
        {exibirFormEvento && (
          <FormEventoAcademico
            eventoInicial={eventoSelecionadoCalendario}
            onEventoSalvo={handleEventoSalvoCalendario}
            onNegociacaoAberta={handleNegociacaoAbertaPeloForm}
            onCancelar={() => setExibirFormEvento(false)}
          />
        )}

        {eventoSelecionadoCalendario?.id &&
          eventoSelecionadoCalendario?.tipo_evento === "PROVA_PRESENCIAL" && (
            <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4 sm:p-5">
              <BotaoProvaEstendida
                eventoId={eventoSelecionadoCalendario.id}
                eventoTitulo={eventoSelecionadoCalendario.titulo}
                minutosAtuais={
                  eventoSelecionadoCalendario.minutos_extensao_prova || 0
                }
                onProvaEstendida={handleProvaEstendida}
              />
            </div>
          )}

        <CalendarioQuatroCamadas
          key={chaveAtualizacao}
          modoDocente={papelPrincipal === "DOCENTE"}
          onNovoEvento={
            papelPrincipal === "DOCENTE" ? undefined : handleNovoEventoCalendario
          }
          onSelecionarEvento={handleSelecionarEventoCalendario}
          onAbrirVisibilidadeCruzada={handleAbrirVisibilidadeCruzada}
          onEditarProvaDocente={
            papelPrincipal === "DOCENTE"
              ? (prova: any) => {
                  setProvaEdicaoDocente(prova);
                  setModalMarcarProvaAberto(true);
                }
              : undefined
          }
          onExcluirProvaConcluida={
            papelPrincipal === "DOCENTE"
              ? () => {
                  setChaveAtualizacao((anterior) => anterior + 1);
                  setNotificacaoSucesso("Avaliação excluída com sucesso.");
                }
              : undefined
          }
          onSolicitarMediacaoDocente={
            papelPrincipal === "DOCENTE"
              ? (ctx: any) => {
                  setContextoNovaMediacao(ctx);
                  setSubAbaMediacao("mediacao");
                }
              : undefined
          }
        />

        <ModalVisibilidadeCruzada
          aberto={Boolean(eventoVisibilidadeCruzada)}
          evento={eventoVisibilidadeCruzada}
          onFechar={handleFecharVisibilidadeCruzada}
        />
      </div>
    );
  }

  return (
    <AppShell
      usuario={usuario}
      viewAtiva={viewAutorizada}
      estaOffline={estaOffline}
      onSelecionarView={handleSelecionarView}
      onSair={handleSair}
    >
      {notificacaoSucesso && (
        <div
          role="status"
          className="sincronif-welcome-banner mb-6 flex items-center justify-between gap-3 rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm font-medium text-[var(--text-primary)]"
        >
          <div className="flex items-center gap-2.5">
            <CheckCircle2
              aria-hidden="true"
              className="sincronif-welcome-banner-icon h-5 w-5 shrink-0 text-[var(--color-success)]"
            />
            <span>{notificacaoSucesso}</span>
          </div>
          <button
            type="button"
            onClick={handleFecharNotificacao}
            aria-label="Fechar aviso"
            className="inline-flex h-8 w-8 items-center justify-center rounded-lg text-current hover:bg-[var(--bg-surface)]/80"
          >
            <X aria-hidden="true" className="h-4 w-4" />
          </button>
        </div>
      )}

      {avisoRbac && (
        <div
          role="alert"
          className="mb-6 flex items-center justify-between gap-3 rounded-xl border border-[var(--color-warning)] bg-[var(--color-warning-soft)] px-4 py-3 text-sm text-[var(--text-primary)]"
        >
          <div className="flex items-center gap-2.5">
            <ShieldAlert
              aria-hidden="true"
              className="h-5 w-5 shrink-0 text-[var(--color-warning)]"
            />
            <span>{avisoRbac}</span>
          </div>
          <button
            type="button"
            onClick={handleFecharAvisoRbac}
            aria-label="Fechar alerta de permissão"
            className="inline-flex h-8 w-8 items-center justify-center rounded-lg text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
          >
            <X aria-hidden="true" className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* Tela inicial padrão de qualquer perfil */}
      {viewAutorizada === "minha-agenda" && (
        <MinhaAgendaPage
          key={chaveAtualizacao}
          onNavegar={handleSelecionarView}
        />
      )}

      {/* ESTUDANTE / MEMBRO_DA: Minha Rotina & SUAP */}
      {viewAutorizada === "rotina-suap" && (
        <div className="space-y-6">
          <div className="flex flex-wrap items-center gap-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] p-1 w-fit">
            {[
              { id: "rotina", rotulo: "Minha Rotina" },
              { id: "resumo", rotulo: "Resumo do Dia" },
              { id: "suap", rotulo: "Importar Print SUAP" },
              { id: "pessoal", rotulo: "Agenda Pessoal" },
              { id: "classroom", rotulo: "Google Classroom" },
            ].map((aba) => (
              <button
                key={aba.id}
                type="button"
                onClick={() =>
                  setSubAbaRotina(
                    aba.id as
                      | "resumo"
                      | "rotina"
                      | "suap"
                      | "pessoal"
                      | "classroom"
                  )
                }
                aria-pressed={subAbaRotina === aba.id}
                className={`min-h-[38px] whitespace-nowrap rounded-lg px-3.5 py-1.5 text-sm font-medium transition-colors duration-150 ${
                  subAbaRotina === aba.id
                    ? "bg-[var(--color-primary)] font-semibold text-[var(--text-on-primary)]"
                    : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
                }`}
              >
                {aba.rotulo}
              </button>
            ))}
          </div>

          {subAbaRotina === "rotina" && <MinhaRotinaForm />}
          {subAbaRotina === "resumo" && <ResumoDiaEstudante />}
          {subAbaRotina === "suap" && (
            <ImportadorPrintSuap
              onConfirmado={() => {
                setChaveAtualizacao((anterior) => anterior + 1);
                handleSelecionarView("minha-agenda");
              }}
            />
          )}
          {subAbaRotina === "pessoal" && <AgendaPessoalCamada4 />}
          {subAbaRotina === "classroom" && <GoogleClassroomEstudante />}
        </div>
      )}

      {/* ESTUDANTE / MEMBRO_DA: Materiais & IA */}
      {viewAutorizada === "materiais-ia" && <CompanheiroEstudosIA />}

      {/* MEMBRO_DA: Eventos do DA (Camada 2B) */}
      {viewAutorizada === "eventos-da" && <ModuloGestaoDA />}

      {/* DOCENTE: Painel do Dia */}
      {viewAutorizada === "painel-dia" && <PainelDocenteDia />}

      {/* DOCENTE: Mediação & Provas */}
      {viewAutorizada === "mediacao-provas" && (
        <div className="space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="inline-flex items-center gap-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] p-1">
              <button
                type="button"
                onClick={() => setSubAbaMediacao("mediacao")}
                aria-pressed={subAbaMediacao === "mediacao"}
                className={`min-h-[38px] whitespace-nowrap rounded-lg px-3.5 py-1.5 text-sm font-medium transition-colors duration-150 ${
                  subAbaMediacao === "mediacao"
                    ? "bg-[var(--color-primary)] font-semibold text-[var(--text-on-primary)]"
                    : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
                }`}
              >
                Central de Mediação
              </button>
              <button
                type="button"
                onClick={() => setSubAbaMediacao("provas")}
                aria-pressed={subAbaMediacao === "provas"}
                className={`min-h-[38px] whitespace-nowrap rounded-lg px-3.5 py-1.5 text-sm font-medium transition-colors duration-150 ${
                  subAbaMediacao === "provas"
                    ? "bg-[var(--color-primary)] font-semibold text-[var(--text-on-primary)]"
                    : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
                }`}
              >
                Provas &amp; Calendário
              </button>
            </div>

            <button
              type="button"
              onClick={() => {
                setProvaEdicaoDocente(null);
                setModalMarcarProvaAberto(true);
              }}
              className="min-h-[40px] px-4 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer shadow-[var(--shadow-surface)] transition-colors"
            >
              <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
              <span>Marcar Prova</span>
            </button>
          </div>

          {subAbaMediacao === "mediacao" ? (
            <CentralMediacaoDocente
              negociacaoInicialId={negociacaoInicialId}
              contextoNovaMediacao={contextoNovaMediacao}
              onContextoMediacaoConsumido={() => setContextoNovaMediacao(null)}
              onMediacaoAlterada={() =>
                setChaveAtualizacao((anterior) => anterior + 1)
              }
            />
          ) : (
            renderizarBlocoCalendarioCompleto()
          )}

          <ModalMarcarProvaDocente
            aberto={modalMarcarProvaAberto}
            provaEdicao={provaEdicaoDocente}
            onFechar={() => {
              setModalMarcarProvaAberto(false);
              setProvaEdicaoDocente(null);
            }}
            onProvaSalva={(provaSalva: any) => {
              setChaveAtualizacao((anterior) => anterior + 1);
              if (!provaSalva?.possuiConflitoDetectado) {
                setNotificacaoSucesso(
                  provaEdicaoDocente?.id
                    ? "Avaliação atualizada com sucesso no calendário."
                    : "Avaliação marcada com sucesso no calendário."
                );
              }
            }}
            onAbrirMediacao={(negCriada: any) => {
              setModalMarcarProvaAberto(false);
              setProvaEdicaoDocente(null);
              setChaveAtualizacao((anterior) => anterior + 1);
              setNegociacaoInicialId(negCriada?.id || null);
              setSubAbaMediacao("mediacao");
              setNotificacaoSucesso(
                "Solicitação de mediação aberta com o colega docente."
              );
            }}
          />
        </div>
      )}

      {/* DOCENTE: Turmas & Classroom */}
      {viewAutorizada === "turmas-classroom" && <GestaoTurmasMateriaisDocente />}

      {/* ADMIN_CURSO / SUPER_ADMIN: Calendário & IA */}
      {viewAutorizada === "calendario-ia" && (
        <div className="space-y-6">
          <div className="inline-flex items-center gap-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] p-1">
            <button
              type="button"
              onClick={() => setSubAbaCalendarioIa("pdf")}
              aria-pressed={subAbaCalendarioIa === "pdf"}
              className={`min-h-[38px] whitespace-nowrap rounded-lg px-3.5 py-1.5 text-sm font-medium transition-colors duration-150 ${
                subAbaCalendarioIa === "pdf"
                  ? "bg-[var(--color-primary)] font-semibold text-[var(--text-on-primary)]"
                  : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
              }`}
            >
              Importar Calendário PDF (IA)
            </button>
            <button
              type="button"
              onClick={() => setSubAbaCalendarioIa("calendario")}
              aria-pressed={subAbaCalendarioIa === "calendario"}
              className={`min-h-[38px] whitespace-nowrap rounded-lg px-3.5 py-1.5 text-sm font-medium transition-colors duration-150 ${
                subAbaCalendarioIa === "calendario"
                  ? "bg-[var(--color-primary)] font-semibold text-[var(--text-on-primary)]"
                  : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
              }`}
            >
              Calendário Acadêmico
            </button>
          </div>

          {subAbaCalendarioIa === "pdf" ? (
            <ImportadorCalendarioPdf onPublicado={handleCalendarioPdfPublicado} />
          ) : (
            renderizarBlocoCalendarioCompleto()
          )}
        </div>
      )}

      {/* ADMIN_CURSO / SUPER_ADMIN: Gestão Acadêmica */}
      {viewAutorizada === "gestao-academica" && <PainelAdminInstitucional />}

      {/* ADMIN_CURSO / SUPER_ADMIN: Usuários & Auditoria */}
      {viewAutorizada === "usuarios-auditoria" && (
        <div className="space-y-6">
          <div className="inline-flex items-center gap-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] p-1">
            <button
              type="button"
              onClick={() => setSubAbaUsuarios("lista")}
              aria-pressed={subAbaUsuarios === "lista"}
              className={`min-h-[38px] whitespace-nowrap rounded-lg px-3.5 py-1.5 text-sm font-medium transition-colors duration-150 ${
                subAbaUsuarios === "lista"
                  ? "bg-[var(--color-primary)] font-semibold text-[var(--text-on-primary)]"
                  : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
              }`}
            >
              Lista de Usuários
            </button>
            <button
              type="button"
              onClick={() => setSubAbaUsuarios("cadastro")}
              aria-pressed={subAbaUsuarios === "cadastro"}
              className={`min-h-[38px] whitespace-nowrap rounded-lg px-3.5 py-1.5 text-sm font-medium transition-colors duration-150 ${
                subAbaUsuarios === "cadastro"
                  ? "bg-[var(--color-primary)] font-semibold text-[var(--text-on-primary)]"
                  : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
              }`}
            >
              Novo Cadastro
            </button>
          </div>

          {subAbaUsuarios === "lista" ? (
            <ListaUsuarios
              chaveAtualizacao={chaveAtualizacao}
              onNovoUsuario={() => setSubAbaUsuarios("cadastro")}
            />
          ) : (
            <FormUsuario
              onUsuarioSalvo={handleUsuarioSalvo}
              onCancelar={() => setSubAbaUsuarios("lista")}
            />
          )}
        </div>
      )}
    </AppShell>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <SincronIfRouter />
    </AuthProvider>
  );
}
