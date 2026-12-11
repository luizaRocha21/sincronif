import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  BookOpen,
  CalendarClock,
  CheckCircle2,
  ClipboardList,
  Clock,
  ExternalLink,
  GraduationCap,
  RefreshCw,
  X,
} from "lucide-react";
import {
  listarAtividadesClassroom,
  listarTurmasClassroom,
  sincronizarClassroom,
} from "../services/api.js";
import { solicitarTokenGoogleClassroom } from "../services/googleClassroomAuth.js";

const FILTROS_STATUS = [
  { id: "PENDENTE", rotulo: "Pendentes" },
  { id: "ENTREGUE", rotulo: "Entregues" },
  { id: "TODAS", rotulo: "Todas" },
];

const HORAS_PRAZO_PROXIMO = 48;

function obterUrlSegura(url) {
  if (!url || typeof url !== "string") {
    return null;
  }
  try {
    const parsed = new URL(url.trim());
    if (parsed.protocol === "https:" || parsed.protocol === "http:") {
      return parsed.toString();
    }
    return null;
  } catch {
    return null;
  }
}

function formatarDataHoraPtBr(valor) {
  if (!valor) {
    return "";
  }
  const data = new Date(valor);
  if (Number.isNaN(data.getTime())) {
    return "";
  }
  const dataTexto = new Intl.DateTimeFormat("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
  }).format(data);
  const horaTexto = new Intl.DateTimeFormat("pt-BR", {
    hour: "2-digit",
    minute: "2-digit",
  }).format(data);
  return `${dataTexto} às ${horaTexto}`;
}

function formatarPontuacao(valor) {
  if (valor === null || valor === undefined || valor === "") {
    return "";
  }
  const numero = Number(valor);
  if (Number.isNaN(numero)) {
    return "";
  }
  const formatado = new Intl.NumberFormat("pt-BR", {
    maximumFractionDigits: 2,
  }).format(numero);
  return `${formatado} ${numero === 1 ? "ponto" : "pontos"}`;
}

function avaliarPrazoAtividade(atividade) {
  const status = String(atividade?.statusEntrega || "").toUpperCase();
  const entregue = status === "ENTREGUE";

  if (!atividade?.dataEntrega) {
    return {
      entregue,
      rotuloPrazo: "Sem prazo definido",
      destaque: "NEUTRO",
      etiquetaUrgencia: null,
    };
  }

  const dataPrazo = new Date(atividade.dataEntrega);
  if (Number.isNaN(dataPrazo.getTime())) {
    return {
      entregue,
      rotuloPrazo: "Sem prazo definido",
      destaque: "NEUTRO",
      etiquetaUrgencia: null,
    };
  }

  const rotuloPrazo = formatarDataHoraPtBr(dataPrazo);

  if (entregue) {
    return {
      entregue: true,
      rotuloPrazo,
      destaque: "ENTREGUE",
      etiquetaUrgencia: null,
    };
  }

  const agoraMs = Date.now();
  const diferencaMs = dataPrazo.getTime() - agoraMs;
  const diferencaHoras = diferencaMs / (1000 * 60 * 60);

  if (diferencaMs < 0) {
    return {
      entregue: false,
      rotuloPrazo,
      destaque: "ATRASADA",
      etiquetaUrgencia: "Prazo encerrado",
    };
  }

  if (diferencaHoras <= HORAS_PRAZO_PROXIMO) {
    return {
      entregue: false,
      rotuloPrazo,
      destaque: "PROXIMA",
      etiquetaUrgencia: "Prazo próximo",
    };
  }

  return {
    entregue: false,
    rotuloPrazo,
    destaque: "REGULAR",
    etiquetaUrgencia: null,
  };
}

function obterUltimaSincronizacaoTurmas(turmas) {
  if (!Array.isArray(turmas) || turmas.length === 0) {
    return null;
  }
  let maisRecente = null;
  turmas.forEach((turma) => {
    const valor = turma?.sincronizadoEm;
    if (!valor) {
      return;
    }
    const tempo = new Date(valor).getTime();
    if (Number.isNaN(tempo)) {
      return;
    }
    if (!maisRecente || tempo > maisRecente.tempo) {
      maisRecente = { tempo, valor };
    }
  });
  return maisRecente ? maisRecente.valor : null;
}

/**
 * Painel do estudante para consulta de matérias e atividades sincronizadas
 * do Google Classroom.
 */
export default function GoogleClassroomEstudante() {
  const [turmas, setTurmas] = useState([]);
  const [atividades, setAtividades] = useState([]);
  const [ultimaSincronizacao, setUltimaSincronizacao] = useState(null);

  const [turmaSelecionadaId, setTurmaSelecionadaId] = useState(null);
  const [filtroStatus, setFiltroStatus] = useState("PENDENTE");

  const [carregandoInicial, setCarregandoInicial] = useState(true);
  const [carregandoAtividades, setCarregandoAtividades] = useState(false);
  const [sincronizando, setSincronizando] = useState(false);
  const [mensagemSucesso, setMensagemSucesso] = useState("");
  const [mensagemErro, setMensagemErro] = useState("");

  const carregarTurmas = useCallback(async () => {
    const resposta = await listarTurmasClassroom();
    const lista = Array.isArray(resposta)
      ? resposta
      : Array.isArray(resposta?.content)
      ? resposta.content
      : [];
    setTurmas(lista);
    const dataSync = obterUltimaSincronizacaoTurmas(lista);
    if (dataSync) {
      setUltimaSincronizacao(dataSync);
    }
    return lista;
  }, []);

  const carregarAtividades = useCallback(async (turmaId, status) => {
    setCarregandoAtividades(true);
    try {
      const filtros = {};
      if (turmaId) {
        filtros.turmaId = turmaId;
      }
      if (status && status !== "TODAS") {
        filtros.status = status;
      }
      const resposta = await listarAtividadesClassroom(filtros);
      const lista = Array.isArray(resposta)
        ? resposta
        : Array.isArray(resposta?.content)
        ? resposta.content
        : [];
      setAtividades(lista);
      return lista;
    } finally {
      setCarregandoAtividades(false);
    }
  }, []);

  useEffect(() => {
    let ativo = true;

    async function inicializarDados() {
      setCarregandoInicial(true);
      setMensagemErro("");
      try {
        const [listaTurmas] = await Promise.all([
          carregarTurmas(),
          carregarAtividades(null, "PENDENTE"),
        ]);
        if (!ativo) {
          return;
        }
        if (listaTurmas.length === 0) {
          setAtividades([]);
        }
      } catch (erro) {
        if (!ativo) {
          return;
        }
        setMensagemErro(
          erro?.message ||
            "Não foi possível carregar suas matérias e atividades agora."
        );
      } finally {
        if (ativo) {
          setCarregandoInicial(false);
        }
      }
    }

    inicializarDados();
    return () => {
      ativo = false;
    };
  }, [carregarTurmas, carregarAtividades]);

  const turmaSelecionada = useMemo(() => {
    if (!turmaSelecionadaId) {
      return null;
    }
    return turmas.find((item) => item.id === turmaSelecionadaId) || null;
  }, [turmas, turmaSelecionadaId]);

  const totalPendentesGeral = useMemo(() => {
    return turmas.reduce(
      (acumulado, turma) => acumulado + Number(turma?.atividadesPendentes || 0),
      0
    );
  }, [turmas]);

  async function handleSincronizarClassroom() {
    if (sincronizando) {
      return;
    }

    setSincronizando(true);
    setMensagemErro("");
    setMensagemSucesso("");

    try {
      const accessToken = await solicitarTokenGoogleClassroom();
      const resultado = await sincronizarClassroom(accessToken);

      if (resultado?.sincronizadoEm) {
        setUltimaSincronizacao(resultado.sincronizadoEm);
      }

      const turmasAtualizadas = await carregarTurmas();
      const turmaAindaExiste =
        turmaSelecionadaId &&
        turmasAtualizadas.some((item) => item.id === turmaSelecionadaId);
      const proximoTurmaId = turmaAindaExiste ? turmaSelecionadaId : null;
      if (!turmaAindaExiste) {
        setTurmaSelecionadaId(null);
      }

      await carregarAtividades(proximoTurmaId, filtroStatus);

      const totalMaterias =
        typeof resultado?.totalMaterias === "number"
          ? resultado.totalMaterias
          : turmasAtualizadas.length;
      const totalAtividades =
        typeof resultado?.totalAtividades === "number"
          ? resultado.totalAtividades
          : 0;

      setMensagemSucesso(
        `Sincronização concluída: ${totalMaterias} ${
          totalMaterias === 1 ? "matéria" : "matérias"
        } e ${totalAtividades} ${
          totalAtividades === 1 ? "atividade atualizada" : "atividades atualizadas"
        }.`
      );
    } catch (erro) {
      if (erro?.cancelado) {
        return;
      }
      setMensagemErro(
        erro?.message ||
          "Não foi possível sincronizar com o Google Classroom. Tente novamente."
      );
    } finally {
      setSincronizando(false);
    }
  }

  async function handleSelecionarTurma(turmaId) {
    const proximoId = turmaSelecionadaId === turmaId ? null : turmaId;
    setTurmaSelecionadaId(proximoId);
    setMensagemErro("");
    try {
      await carregarAtividades(proximoId, filtroStatus);
    } catch (erro) {
      setMensagemErro(
        erro?.message || "Não foi possível filtrar as atividades desta matéria."
      );
    }
  }

  async function handleLimparFiltroTurma() {
    setTurmaSelecionadaId(null);
    setMensagemErro("");
    try {
      await carregarAtividades(null, filtroStatus);
    } catch (erro) {
      setMensagemErro(
        erro?.message || "Não foi possível carregar todas as atividades."
      );
    }
  }

  async function handleAlterarFiltroStatus(novoStatus) {
    if (novoStatus === filtroStatus) {
      return;
    }
    setFiltroStatus(novoStatus);
    setMensagemErro("");
    try {
      await carregarAtividades(turmaSelecionadaId, novoStatus);
    } catch (erro) {
      setMensagemErro(
        erro?.message || "Não foi possível atualizar a lista de atividades."
      );
    }
  }

  function handlePararPropagacao(evento) {
    evento.stopPropagation();
  }

  const exibirEstadoVazio = !carregandoInicial && turmas.length === 0;

  return (
    <section className="space-y-6" aria-label="Google Classroom">
      {/* Cabeçalho principal */}
      <header className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <div className="flex items-center gap-2 text-xs font-semibold text-[var(--color-primary)]">
              <GraduationCap className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>Google Classroom</span>
            </div>
            <h1 className="mt-1 font-[var(--font-display)] text-xl sm:text-2xl font-bold text-[var(--text-primary)]">
              Suas matérias e entregas
            </h1>
            <p className="mt-1 text-sm text-[var(--text-secondary)]">
              {ultimaSincronizacao
                ? `Última sincronização em ${formatarDataHoraPtBr(ultimaSincronizacao)}.`
                : "Acompanhe suas turmas, prazos e atividades dos professores em um só lugar."}
            </p>
          </div>

          <button
            type="button"
            onClick={handleSincronizarClassroom}
            disabled={sincronizando}
            className="min-h-[44px] inline-flex items-center justify-center gap-2 rounded-xl bg-[var(--color-primary)] px-4 py-2.5 text-sm font-semibold text-[var(--text-on-primary)] transition-colors duration-150 hover:bg-[var(--color-primary-hover)] disabled:opacity-60 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <RefreshCw
              className={`h-4 w-4 shrink-0 ${sincronizando ? "animate-spin" : ""}`}
              aria-hidden="true"
            />
            <span>
              {sincronizando
                ? "Sincronizando..."
                : "Sincronizar Google Classroom"}
            </span>
          </button>
        </div>

        {!exibirEstadoVazio && !carregandoInicial && (
          <div className="mt-5 grid grid-cols-2 gap-3 border-t border-[var(--border-subtle)] pt-4 sm:grid-cols-3">
            <div>
              <p className="text-xs text-[var(--text-muted)]">Matérias ativas</p>
              <p className="mt-0.5 font-[var(--font-mono)] text-xl font-bold tabular-nums text-[var(--text-primary)]">
                {turmas.length}
              </p>
            </div>
            <div>
              <p className="text-xs text-[var(--text-muted)]">
                Atividades pendentes
              </p>
              <p
                className={`mt-0.5 font-[var(--font-mono)] text-xl font-bold tabular-nums ${
                  totalPendentesGeral > 0
                    ? "text-[var(--color-warning)]"
                    : "text-[var(--color-success)]"
                }`}
              >
                {totalPendentesGeral}
              </p>
            </div>
            <div className="col-span-2 sm:col-span-1">
              <p className="text-xs text-[var(--text-muted)]">Exibindo agora</p>
              <p className="mt-0.5 truncate text-sm font-semibold text-[var(--text-primary)]">
                {turmaSelecionada ? turmaSelecionada.nome : "Todas as matérias"}
              </p>
            </div>
          </div>
        )}
      </header>

      {/* Feedback de sucesso */}
      {mensagemSucesso && (
        <div
          role="status"
          className="flex items-center justify-between gap-3 rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)]"
        >
          <div className="flex items-center gap-2.5">
            <CheckCircle2
              className="h-4 w-4 shrink-0 text-[var(--color-success)]"
              aria-hidden="true"
            />
            <span>{mensagemSucesso}</span>
          </div>
          <button
            type="button"
            onClick={() => setMensagemSucesso("")}
            aria-label="Fechar aviso"
            className="inline-flex h-7 w-7 items-center justify-center rounded-lg text-[var(--text-primary)] hover:bg-[var(--bg-surface)] cursor-pointer"
          >
            <X className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>
      )}

      {/* Feedback de erro */}
      {mensagemErro && (
        <div
          role="alert"
          className="flex items-center justify-between gap-3 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)]"
        >
          <div className="flex items-center gap-2.5">
            <AlertCircle
              className="h-4 w-4 shrink-0 text-[var(--color-danger)]"
              aria-hidden="true"
            />
            <span>{mensagemErro}</span>
          </div>
          <button
            type="button"
            onClick={() => setMensagemErro("")}
            aria-label="Fechar alerta"
            className="inline-flex h-7 w-7 items-center justify-center rounded-lg text-[var(--text-primary)] hover:bg-[var(--bg-surface)] cursor-pointer"
          >
            <X className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>
      )}

      {/* Carregamento inicial */}
      {carregandoInicial ? (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {[1, 2, 3].map((item) => (
              <div
                key={item}
                className="h-32 animate-pulse rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)]"
              />
            ))}
          </div>
          <div className="h-48 animate-pulse rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)]" />
        </div>
      ) : exibirEstadoVazio ? (
        /* Estado vazio elegante convidando para a primeira sincronização */
        <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-6 py-12 text-center shadow-[var(--shadow-surface)]">
          <div className="mx-auto inline-flex h-12 w-12 items-center justify-center rounded-2xl border border-[var(--border-subtle)] bg-[var(--color-sage-soft)] text-[var(--color-primary)]">
            <BookOpen className="h-6 w-6" aria-hidden="true" />
          </div>
          <h2 className="mt-4 font-[var(--font-display)] text-lg font-bold text-[var(--text-primary)]">
            Nenhuma matéria sincronizada ainda
          </h2>
          <p className="mx-auto mt-1.5 max-w-md text-sm text-[var(--text-secondary)]">
            Faça sua primeira sincronização com o Google Classroom para listar
            suas turmas, acompanhar prazos de entrega e abrir suas atividades
            com um clique.
          </p>
          <div className="mt-6">
            <button
              type="button"
              onClick={handleSincronizarClassroom}
              disabled={sincronizando}
              className="min-h-[44px] inline-flex items-center justify-center gap-2 rounded-xl bg-[var(--color-primary)] px-5 py-2.5 text-sm font-semibold text-[var(--text-on-primary)] transition-colors duration-150 hover:bg-[var(--color-primary-hover)] disabled:opacity-60 cursor-pointer"
            >
              <RefreshCw
                className={`h-4 w-4 shrink-0 ${sincronizando ? "animate-spin" : ""}`}
                aria-hidden="true"
              />
              <span>
                {sincronizando
                  ? "Sincronizando..."
                  : "Sincronizar Google Classroom"}
              </span>
            </button>
          </div>
        </div>
      ) : (
        <>
          {/* Seção 1: Minhas Matérias */}
          <div className="space-y-3.5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <BookOpen
                  className="h-5 w-5 text-[var(--color-primary)] shrink-0"
                  aria-hidden="true"
                />
                <h2 className="font-[var(--font-display)] text-lg font-bold text-[var(--text-primary)]">
                  Minhas Matérias
                </h2>
              </div>

              {turmaSelecionada && (
                <button
                  type="button"
                  onClick={handleLimparFiltroTurma}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] transition-colors cursor-pointer"
                >
                  <X className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Mostrar todas as matérias</span>
                </button>
              )}
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {turmas.map((turma) => {
                const selecionada = turmaSelecionadaId === turma.id;
                const pendentes = Number(turma?.atividadesPendentes || 0);
                const linkSeguro = obterUrlSegura(turma?.linkClassroom);

                return (
                  <article
                    key={turma.id}
                    className={`flex flex-col justify-between rounded-2xl border p-4 shadow-[var(--shadow-surface)] transition-colors duration-150 ${
                      selecionada
                        ? "border-[var(--color-primary)] bg-[var(--color-sage-soft)]"
                        : "border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:border-[var(--color-primary)] hover:bg-[var(--bg-surface-alt)]"
                    }`}
                  >
                    <button
                      type="button"
                      onClick={() => handleSelecionarTurma(turma.id)}
                      aria-pressed={selecionada}
                      className="w-full text-left cursor-pointer"
                    >
                      <div className="flex items-start justify-between gap-2">
                        <h3 className="font-[var(--font-display)] text-base font-bold text-[var(--text-primary)] leading-snug">
                          {turma.nome}
                        </h3>
                        <span
                          className={`shrink-0 rounded-lg px-2 py-0.5 font-[var(--font-mono)] text-xs font-semibold tabular-nums ${
                            pendentes > 0
                              ? "bg-[var(--color-warning-soft)] text-[var(--text-primary)]"
                              : "bg-[var(--color-success-soft)] text-[var(--color-success)]"
                          }`}
                        >
                          {pendentes === 0
                            ? "Em dia"
                            : `${pendentes} ${
                                pendentes === 1 ? "pendente" : "pendentes"
                              }`}
                        </span>
                      </div>

                      {(turma.secao || turma.sala) && (
                        <p className="mt-1.5 text-xs text-[var(--text-secondary)]">
                          {[turma.secao, turma.sala ? `Sala ${turma.sala}` : ""]
                            .filter(Boolean)
                            .join(" · ")}
                        </p>
                      )}
                    </button>

                    <div className="mt-4 flex items-center justify-between gap-2 border-t border-[var(--border-subtle)] pt-3">
                      <span className="text-xs font-medium text-[var(--text-muted)]">
                        {selecionada
                          ? "Filtrando atividades"
                          : "Clique para filtrar"}
                      </span>

                      {linkSeguro && (
                        <a
                          href={linkSeguro}
                          target="_blank"
                          rel="noopener noreferrer"
                          onClick={handlePararPropagacao}
                          className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--bg-surface-alt)] transition-colors"
                        >
                          <span>Abrir</span>
                          <ExternalLink
                            className="h-3.5 w-3.5 shrink-0"
                            aria-hidden="true"
                          />
                        </a>
                      )}
                    </div>
                  </article>
                );
              })}
            </div>
          </div>

          {/* Seção 2: Atividades dos Professores */}
          <div className="space-y-4">
            <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
              <div className="flex items-center gap-2">
                <ClipboardList
                  className="h-5 w-5 text-[var(--color-primary)] shrink-0"
                  aria-hidden="true"
                />
                <div>
                  <h2 className="font-[var(--font-display)] text-lg font-bold text-[var(--text-primary)]">
                    Atividades dos Professores
                  </h2>
                  {turmaSelecionada && (
                    <p className="text-xs text-[var(--text-muted)]">
                      Filtrado por {turmaSelecionada.nome}
                    </p>
                  )}
                </div>
              </div>

              {/* Botões de filtro rápido */}
              <div
                role="group"
                aria-label="Filtrar atividades por situação"
                className="inline-flex items-center gap-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] p-1 w-fit"
              >
                {FILTROS_STATUS.map((opcao) => {
                  const ativo = filtroStatus === opcao.id;
                  return (
                    <button
                      key={opcao.id}
                      type="button"
                      onClick={() => handleAlterarFiltroStatus(opcao.id)}
                      aria-pressed={ativo}
                      className={`min-h-[34px] rounded-lg px-3 py-1 text-xs font-semibold transition-colors duration-150 cursor-pointer ${
                        ativo
                          ? "bg-[var(--color-primary)] text-[var(--text-on-primary)]"
                          : "text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
                      }`}
                    >
                      {opcao.rotulo}
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="overflow-hidden rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] shadow-[var(--shadow-surface)]">
              {carregandoAtividades ? (
                <div className="space-y-3 p-5">
                  {[1, 2, 3].map((item) => (
                    <div
                      key={item}
                      className="h-16 animate-pulse rounded-xl bg-[var(--bg-surface-alt)]"
                    />
                  ))}
                </div>
              ) : atividades.length === 0 ? (
                <div className="px-6 py-10 text-center">
                  <p className="text-sm font-semibold text-[var(--text-primary)]">
                    {filtroStatus === "PENDENTE"
                      ? "Nenhuma atividade pendente por aqui."
                      : filtroStatus === "ENTREGUE"
                      ? "Nenhuma atividade entregue encontrada para este filtro."
                      : "Nenhuma atividade encontrada para este filtro."}
                  </p>
                  <p className="mt-1 text-xs text-[var(--text-muted)]">
                    {filtroStatus === "PENDENTE"
                      ? "Você pode alternar para Todas ou Entregues para consultar o histórico."
                      : "Tente limpar o filtro de matéria ou sincronizar novamente."}
                  </p>
                  {filtroStatus !== "TODAS" && (
                    <button
                      type="button"
                      onClick={() => handleAlterarFiltroStatus("TODAS")}
                      className="mt-4 inline-flex items-center rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-3.5 py-2 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] transition-colors cursor-pointer"
                    >
                      Ver todas as atividades
                    </button>
                  )}
                </div>
              ) : (
                <ul className="divide-y divide-[var(--border-subtle)]">
                  {atividades.map((atividade) => {
                    const prazo = avaliarPrazoAtividade(atividade);
                    const pontuacaoTexto = formatarPontuacao(
                      atividade?.pontuacaoMaxima
                    );
                    const linkSeguro = obterUrlSegura(atividade?.linkClassroom);

                    const classePrazo =
                      prazo.destaque === "ATRASADA"
                        ? "border-[var(--color-danger)] bg-[var(--color-danger-soft)] text-[var(--color-danger)]"
                        : prazo.destaque === "PROXIMA"
                        ? "border-[var(--color-warning)] bg-[var(--color-warning-soft)] text-[var(--text-primary)]"
                        : prazo.destaque === "ENTREGUE"
                        ? "border-[var(--border-subtle)] bg-[var(--color-success-soft)] text-[var(--color-success)]"
                        : "border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] text-[var(--text-secondary)]";

                    return (
                      <li
                        key={atividade.id}
                        className="flex flex-col gap-3 p-4 sm:flex-row sm:items-center sm:justify-between sm:p-5"
                      >
                        <div className="min-w-0 flex-1 space-y-1.5">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="text-xs font-semibold text-[var(--color-primary)]">
                              {atividade.turmaNome || "Matéria"}
                            </span>

                            <span
                              aria-hidden="true"
                              className="text-xs text-[var(--text-muted)]"
                            >
                              ·
                            </span>

                            <span
                              className={`inline-flex items-center gap-1 text-xs font-semibold ${
                                prazo.entregue
                                  ? "text-[var(--color-success)]"
                                  : "text-[var(--text-secondary)]"
                              }`}
                            >
                              {prazo.entregue ? (
                                <CheckCircle2
                                  className="h-3.5 w-3.5 shrink-0"
                                  aria-hidden="true"
                                />
                              ) : (
                                <Clock
                                  className="h-3.5 w-3.5 shrink-0"
                                  aria-hidden="true"
                                />
                              )}
                              <span>
                                {prazo.entregue ? "Entregue" : "Pendente"}
                              </span>
                            </span>

                            {pontuacaoTexto && (
                              <>
                                <span
                                  aria-hidden="true"
                                  className="text-xs text-[var(--text-muted)]"
                                >
                                  ·
                                </span>
                                <span className="font-[var(--font-mono)] text-xs font-medium tabular-nums text-[var(--text-muted)]">
                                  {pontuacaoTexto}
                                </span>
                              </>
                            )}
                          </div>

                          <h3 className="font-[var(--font-display)] text-sm sm:text-base font-bold text-[var(--text-primary)]">
                            {atividade.titulo}
                          </h3>

                          <div className="flex flex-wrap items-center gap-2 pt-0.5">
                            <span
                              className={`inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1 text-xs font-medium tabular-nums ${classePrazo}`}
                            >
                              <CalendarClock
                                className="h-3.5 w-3.5 shrink-0"
                                aria-hidden="true"
                              />
                              <span>
                                {prazo.rotuloPrazo === "Sem prazo definido"
                                  ? prazo.rotuloPrazo
                                  : `Entrega: ${prazo.rotuloPrazo}`}
                              </span>
                            </span>

                            {prazo.etiquetaUrgencia && (
                              <span
                                className={`text-xs font-semibold ${
                                  prazo.destaque === "ATRASADA"
                                    ? "text-[var(--color-danger)]"
                                    : "text-[var(--color-warning)]"
                                }`}
                              >
                                {prazo.etiquetaUrgencia}
                              </span>
                            )}
                          </div>
                        </div>

                        {linkSeguro && (
                          <a
                            href={linkSeguro}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="min-h-[38px] inline-flex items-center justify-center gap-1.5 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-3.5 py-2 text-xs font-semibold text-[var(--text-primary)] hover:border-[var(--color-primary)] hover:bg-[var(--color-sage-soft)] transition-colors whitespace-nowrap shrink-0 self-start sm:self-center"
                          >
                            <span>Abrir no Classroom</span>
                            <ExternalLink
                              className="h-3.5 w-3.5 shrink-0 text-[var(--color-primary)]"
                              aria-hidden="true"
                            />
                          </a>
                        )}
                      </li>
                    );
                  })}
                </ul>
              )}
            </div>
          </div>
        </>
      )}
    </section>
  );
}
