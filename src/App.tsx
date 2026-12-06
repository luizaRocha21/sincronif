import { useEffect, useState } from "react";
import { CheckCircle2, WifiOff, X } from "lucide-react";
import AuthProvider, { useAuth } from "./components/AuthContext.jsx";
import NavbarSincronIf from "./components/NavbarSincronIf.jsx";
import LoginForm from "./components/LoginForm.jsx";
import PainelDocenteDia from "./components/PainelDocenteDia.jsx";
import ResumoDiaEstudante from "./components/ResumoDiaEstudante.jsx";
import MinhaRotinaForm from "./components/MinhaRotinaForm.jsx";
import PainelAdminInstitucional from "./components/PainelAdminInstitucional.jsx";
import ListaUsuarios from "./components/ListaUsuarios.jsx";
import FormUsuario from "./components/FormUsuario.jsx";
import CalendarioQuatroCamadas from "./components/CalendarioQuatroCamadas.jsx";
import FormEventoAcademico from "./components/FormEventoAcademico.jsx";
import ModalVisibilidadeCruzada from "./components/ModalVisibilidadeCruzada.jsx";
import BotaoProvaEstendida from "./components/BotaoProvaEstendida.jsx";
import CentralMediacaoDocente from "./components/CentralMediacaoDocente.jsx";
import ModuloGestaoDA from "./components/ModuloGestaoDA.jsx";

type AbaSistema =
  | "docente"
  | "calendario"
  | "mediacao"
  | "gestao-da"
  | "estudante"
  | "rotina"
  | "admin"
  | "usuarios"
  | "cadastro"
  | "login";

const CABECALHOS_ABA: Record<
  AbaSistema,
  { titulo: string; descricao: string }
> = {
  docente: {
    titulo: "Painel Docente do Dia",
    descricao:
      "Acompanhe suas sessões em ADS e MIND, visualize o impacto anônimo de deslocamento (LGPD) e confirme aulas em um clique.",
  },
  calendario: {
    titulo: "Calendário em Quatro Camadas",
    descricao:
      "Visualize as camadas institucionais, de curso, disciplina e agenda pessoal, cadastre eventos com detecção de conflitos e estenda provas presenciais.",
  },
  mediacao: {
    titulo: "Central de Mediação Docente",
    descricao:
      "Negocie conflitos de datas em threads contextualizadas e acompanhe o ranking VERDE/AMARELO e acordos de liberação para reposições.",
  },
  "gestao-da": {
    titulo: "Gestão do Diretório Acadêmico",
    descricao:
      "Publique e gerencie eventos estudantis na Camada 2B do seu curso durante a vigência do mandato do Diretório Acadêmico.",
  },
  estudante: {
    titulo: "Resumo do Dia",
    descricao:
      "Consulte o termômetro logístico do turno noturno, a linha do tempo por bloco de horário e o radar dos próximos 7 dias.",
  },
  rotina: {
    titulo: "Minha Rotina",
    descricao:
      "Mantenha atualizados sua cidade, horário de saída e meio de transporte para receber alertas antes do embarque.",
  },
  admin: {
    titulo: "Painel Institucional",
    descricao:
      "Gerencie cursos, de-para de horários SUAP, ofertas de disciplina, mandatos do Diretório Acadêmico e importação em lote de matrículas.",
  },
  usuarios: {
    titulo: "Gestão de Usuários",
    descricao:
      "Consulte as contas cadastradas e registre novos docentes, estudantes e administradores de curso no cronograma acadêmico.",
  },
  cadastro: {
    titulo: "Novo Cadastro de Usuário",
    descricao:
      "Registre uma nova conta institucional vinculada ao perfil docente, estudantil ou administrativo.",
  },
  login: {
    titulo: "Autenticação Institucional",
    descricao:
      "Acesse o SincronIF com suas credenciais para operar sessões de aula, consultar seu resumo diário e atualizar sua rotina.",
  },
};

function SincronIfShell() {
  const { usuario, autenticado, sair } = useAuth();
  const [abaAtiva, setAbaAtiva] = useState<AbaSistema>("docente");
  const [chaveAtualizacao, setChaveAtualizacao] = useState(0);
  const [notificacaoSucesso, setNotificacaoSucesso] = useState("");
  const [estaOffline, setEstaOffline] = useState(
    typeof navigator !== "undefined" ? !navigator.onLine : false
  );
  const [exibirFormEvento, setExibirFormEvento] = useState(false);
  const [eventoSelecionadoCalendario, setEventoSelecionadoCalendario] = useState<any>(null);
  const [eventoVisibilidadeCruzada, setEventoVisibilidadeCruzada] = useState<any>(null);

  const possuiMandatoDaAtivo =
    Array.isArray(usuario?.mandatosDaVigentesCursos) &&
    usuario.mandatosDaVigentesCursos.length > 0;

  useEffect(() => {
    function handleOnline() {
      setEstaOffline(false);
    }
    function handleOffline() {
      setEstaOffline(true);
    }
    window.addEventListener("online", handleOnline);
    window.addEventListener("offline", handleOffline);
    return () => {
      window.removeEventListener("online", handleOnline);
      window.removeEventListener("offline", handleOffline);
    };
  }, []);

  function handleSelecionarAba(novaAba: AbaSistema) {
    setNotificacaoSucesso("");
    setAbaAtiva(novaAba);
  }

  function handleAbrirLogin() {
    setNotificacaoSucesso("");
    setAbaAtiva("login");
  }

  function handleLoginSucesso(usuarioAutenticado: {
    nomeCompleto?: string;
    papelPrincipal?: string;
  }) {
    const papel = usuarioAutenticado?.papelPrincipal;
    const destino: AbaSistema =
      papel === "ESTUDANTE"
        ? "estudante"
        : papel === "ADMIN_SUPERIOR" || papel === "ADMIN_CURSO" || papel === "SUPER_ADMIN"
        ? "admin"
        : "docente";
    setAbaAtiva(destino);
    setNotificacaoSucesso(
      usuarioAutenticado?.nomeCompleto
        ? `Sessão iniciada como ${usuarioAutenticado.nomeCompleto}.`
        : "Sessão iniciada com sucesso."
    );
  }

  function handleSair() {
    sair();
    setNotificacaoSucesso("Sessão encerrada com segurança.");
    setAbaAtiva("login");
  }

  function handleAbrirListaUsuarios() {
    setAbaAtiva("usuarios");
  }

  function handleAbrirCadastroUsuario() {
    setNotificacaoSucesso("");
    setAbaAtiva("cadastro");
  }

  function handleUsuarioSalvo(usuarioSalvo?: { nomeCompleto?: string }) {
    const nome = usuarioSalvo?.nomeCompleto;
    setNotificacaoSucesso(
      nome
        ? `Usuário "${nome}" cadastrado com sucesso.`
        : "Usuário cadastrado com sucesso."
    );
    setChaveAtualizacao((anterior) => anterior + 1);
    setAbaAtiva("usuarios");
  }

  function handleFecharNotificacao() {
    setNotificacaoSucesso("");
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
    setAbaAtiva("mediacao");
  }

  function handleProvaEstendida(resultado: any) {
    if (resultado?.evento) {
      setEventoSelecionadoCalendario(resultado.evento);
    }
    setChaveAtualizacao((anterior) => anterior + 1);
  }

  const cabecalhoAtual = CABECALHOS_ABA[abaAtiva];

  return (
    <div className="min-h-screen flex flex-col bg-[#F7F9F8] text-slate-900">
      <NavbarSincronIf
        abaAtiva={abaAtiva}
        autenticado={autenticado}
        possuiMandatoDaAtivo={possuiMandatoDaAtivo}
        onSelecionarAba={handleSelecionarAba}
        onAbrirLogin={handleAbrirLogin}
        onSair={handleSair}
      />

      {estaOffline && (
        <div
          role="status"
          className="bg-amber-50 border-b border-amber-200 px-4 py-2 text-xs text-amber-900 flex items-center justify-center gap-2"
        >
          <WifiOff className="w-3.5 h-3.5 shrink-0 text-amber-700" aria-hidden="true" />
          <span>
            Modo offline ativo — exibindo a última grade do dia armazenada em cache.
          </span>
        </div>
      )}

      <main className="flex-1 w-full max-w-6xl mx-auto px-4 sm:px-6 py-6 sm:py-8">
        <div className="mb-6 sm:mb-8">
          <p className="text-xs font-medium text-[#1B5E3A]">
            IFBA Campus Irecê · Gestão Acadêmica Multi-Curso
            {autenticado && usuario?.nomeCompleto
              ? ` · ${usuario.nomeCompleto}`
              : ""}
          </p>
          <h1 className="mt-1 text-2xl sm:text-3xl font-bold tracking-tight text-slate-900 text-balance">
            {cabecalhoAtual.titulo}
          </h1>
          <p className="mt-1.5 text-sm sm:text-base text-slate-600 max-w-2xl">
            {cabecalhoAtual.descricao}
          </p>
        </div>

        {(abaAtiva === "usuarios" || abaAtiva === "cadastro") && (
          <div className="mb-6 inline-flex items-center p-1 rounded-lg bg-slate-200/70">
            <button
              type="button"
              onClick={handleAbrirListaUsuarios}
              className={`min-h-[40px] px-4 py-1.5 rounded-md text-sm font-medium transition-colors duration-150 whitespace-nowrap cursor-pointer ${
                abaAtiva === "usuarios"
                  ? "bg-white text-slate-900 shadow-xs"
                  : "text-slate-600 hover:text-slate-900"
              }`}
            >
              Lista de usuários
            </button>
            <button
              type="button"
              onClick={handleAbrirCadastroUsuario}
              className={`min-h-[40px] px-4 py-1.5 rounded-md text-sm font-medium transition-colors duration-150 whitespace-nowrap cursor-pointer ${
                abaAtiva === "cadastro"
                  ? "bg-white text-slate-900 shadow-xs"
                  : "text-slate-600 hover:text-slate-900"
              }`}
            >
              Novo cadastro
            </button>
          </div>
        )}

        {notificacaoSucesso && (
          <div
            role="status"
            className="mb-6 rounded-lg border border-[#1B5E3A]/30 bg-[#EEF5F1] px-4 py-3 text-sm text-[#14482C] flex items-center justify-between gap-3"
          >
            <div className="flex items-center gap-2.5">
              <CheckCircle2
                className="w-5 h-5 shrink-0 text-[#1B5E3A]"
                aria-hidden="true"
              />
              <span>{notificacaoSucesso}</span>
            </div>
            <button
              type="button"
              onClick={handleFecharNotificacao}
              aria-label="Fechar aviso"
              className="min-h-[36px] min-w-[36px] inline-flex items-center justify-center rounded-md text-[#1B5E3A] hover:bg-[#1B5E3A]/10 cursor-pointer"
            >
              <X className="w-4 h-4" aria-hidden="true" />
            </button>
          </div>
        )}

        {abaAtiva === "login" && (
          <LoginForm onLoginSucesso={handleLoginSucesso} />
        )}
        {abaAtiva === "docente" && <PainelDocenteDia />}
        {abaAtiva === "calendario" && (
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
                <div className="bg-white border border-slate-200 rounded-xl p-4 sm:p-5">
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
              onNovoEvento={handleNovoEventoCalendario}
              onSelecionarEvento={handleSelecionarEventoCalendario}
              onAbrirVisibilidadeCruzada={handleAbrirVisibilidadeCruzada}
            />

            <ModalVisibilidadeCruzada
              aberto={Boolean(eventoVisibilidadeCruzada)}
              evento={eventoVisibilidadeCruzada}
              onFechar={handleFecharVisibilidadeCruzada}
            />
          </div>
        )}
        {abaAtiva === "mediacao" && <CentralMediacaoDocente />}
        {abaAtiva === "gestao-da" && <ModuloGestaoDA />}
        {abaAtiva === "estudante" && <ResumoDiaEstudante />}
        {abaAtiva === "rotina" && <MinhaRotinaForm />}
        {abaAtiva === "admin" && <PainelAdminInstitucional />}
        {abaAtiva === "usuarios" && (
          <ListaUsuarios
            chaveAtualizacao={chaveAtualizacao}
            onNovoUsuario={handleAbrirCadastroUsuario}
          />
        )}
        {abaAtiva === "cadastro" && (
          <FormUsuario
            onUsuarioSalvo={handleUsuarioSalvo}
            onCancelar={handleAbrirListaUsuarios}
          />
        )}
      </main>

      <footer className="border-t border-slate-200 bg-white mt-auto">
        <div className="max-w-6xl mx-auto px-4 sm:px-6 py-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 text-xs text-slate-500">
          <span>SincronIF — Cronograma Acadêmico IFBA Campus Irecê</span>
          <span>Instituto Federal de Educação, Ciência e Tecnologia da Bahia</span>
        </div>
      </footer>
    </div>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <SincronIfShell />
    </AuthProvider>
  );
}
