import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  AlertTriangle,
  CalendarDays,
  CheckCircle2,
  Clock,
  Coffee,
  RefreshCw,
  XCircle,
} from "lucide-react";
import {
  listarDisciplinas,
  listarFaixasHorario,
  listarOfertasDisciplina,
  listarSessoesAula,
} from "../services/api.js";

const BLOCOS_NOTURNOS_CAMPUS = [
  {
    id: "N12",
    rotulo: "1º Bloco (N12)",
    inicio: "17:20",
    fim: "18:50",
    ehIntervalo: false,
  },
  {
    id: "N34",
    rotulo: "2º Bloco (N34)",
    inicio: "18:50",
    fim: "20:20",
    ehIntervalo: false,
  },
  {
    id: "INTERVALO",
    rotulo: "Intervalo institucional",
    inicio: "20:20",
    fim: "20:30",
    ehIntervalo: true,
  },
  {
    id: "N56",
    rotulo: "3º Bloco (N56)",
    inicio: "20:30",
    fim: "22:00",
    ehIntervalo: false,
  },
];

const DIAS_SEMANA_CURTOS = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];

const STATUS_DESCRICAO = {
  CONFIRMADA: { rotulo: "Confirmada", classe: "text-[var(--color-success)]", ponto: "bg-[var(--color-success)]", ativaPresencial: true },
  REPOSICAO: { rotulo: "Reposição confirmada", classe: "text-[var(--color-success)]", ponto: "bg-[var(--color-success)]", ativaPresencial: true },
  ANTECIPACAO: { rotulo: "Antecipação", classe: "text-[var(--color-success)]", ponto: "bg-[var(--color-success)]", ativaPresencial: true },
  PENDENTE: { rotulo: "Aguardando confirmação", classe: "text-[var(--text-primary)]", ponto: "bg-[var(--color-warning)]", ativaPresencial: true },
  NEGADA: { rotulo: "Aula negada / cancelada", classe: "text-[var(--color-danger)]", ponto: "bg-[var(--color-danger)]", ativaPresencial: false },
  CANCELADA_DOCENTE: { rotulo: "Cancelada pelo docente", classe: "text-[var(--color-danger)]", ponto: "bg-[var(--color-danger)]", ativaPresencial: false },
  CANCELADA_INSTITUCIONAL: { rotulo: "Cancelada institucionalmente", classe: "text-[var(--color-danger)]", ponto: "bg-[var(--color-danger)]", ativaPresencial: false },
  ASSINCRONA: { rotulo: "Atividade assíncrona", classe: "text-[var(--text-secondary)]", ponto: "bg-[var(--color-sage)]", ativaPresencial: false },
  LIBERADA_ACORDO: { rotulo: "Liberada por acordo", classe: "text-[var(--text-muted)]", ponto: "bg-[var(--color-sage)]", ativaPresencial: false },
};

function classeCartaoStatusSessao(status) {
  if (
    status === "CONFIRMADA" ||
    status === "REPOSICAO" ||
    status === "ANTECIPACAO"
  ) {
    return "sincronif-timeline-card-confirmada";
  }
  if (
    status === "NEGADA" ||
    status === "CANCELADA_DOCENTE" ||
    status === "CANCELADA_INSTITUCIONAL" ||
    status === "ASSINCRONA" ||
    status === "LIBERADA_ACORDO"
  ) {
    return "sincronif-timeline-card-cancelada";
  }
  if (status === "PENDENTE") {
    return "sincronif-timeline-card-pendente";
  }
  return "border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)]";
}

function classeLarguraBarra(porcentagem) {
  if (porcentagem <= 0) return "w-0";
  if (porcentagem <= 20) return "w-1/6";
  if (porcentagem <= 30) return "w-1/4";
  if (porcentagem <= 42) return "w-1/3";
  if (porcentagem <= 58) return "w-1/2";
  if (porcentagem <= 70) return "w-2/3";
  if (porcentagem <= 80) return "w-3/4";
  if (porcentagem < 100) return "w-5/6";
  return "w-full";
}

function formatarDataIso(data) {
  const ano = data.getFullYear();
  const mes = String(data.getMonth() + 1).padStart(2, "0");
  const dia = String(data.getDate()).padStart(2, "0");
  return `${ano}-${mes}-${dia}`;
}

function gerarProximosSeteDias() {
  const hoje = new Date();
  hoje.setHours(12, 0, 0, 0);
  return Array.from({ length: 7 }, (_, indice) => {
    const data = new Date(hoje);
    data.setDate(hoje.getDate() + indice);
    return {
      iso: formatarDataIso(data),
      diaSemana: DIAS_SEMANA_CURTOS[data.getDay()],
      diaMes: `${String(data.getDate()).padStart(2, "0")}/${String(
        data.getMonth() + 1
      ).padStart(2, "0")}`,
      ehHoje: indice === 0,
    };
  });
}

function normalizarHora(valor) {
  if (!valor) {
    return "";
  }
  return String(valor).slice(0, 5);
}

/**
 * Resumo operacional diário do estudante:
 * - Termômetro Logístico (status consolidado de deslocamento)
 * - Linha do Tempo noturna do Campus Irecê (17:20-18:50, 18:50-20:20, intervalo 20:20-20:30, 20:30-22:00)
 * - Radar 7 dias com navegação interativa por data.
 */
export default function ResumoDiaEstudante() {
  const diasRadar = useMemo(() => gerarProximosSeteDias(), []);
  const [dataSelecionada, setDataSelecionada] = useState(diasRadar[0].iso);
  const [carregando, setCarregando] = useState(true);
  const [erroCarga, setErroCarga] = useState("");

  const [faixas, setFaixas] = useState([]);
  const [ofertas, setOfertas] = useState([]);
  const [disciplinas, setDisciplinas] = useState([]);
  const [sessoesPorDia, setSessoesPorDia] = useState({});

  const carregarSemana = useCallback(async () => {
    setCarregando(true);
    setErroCarga("");
    try {
      const [faixasResp, ofertasResp, disciplinasResp, ...respostasDias] =
        await Promise.all([
          listarFaixasHorario({ size: 50 }),
          listarOfertasDisciplina({ size: 100 }),
          listarDisciplinas({ size: 100 }),
          ...diasRadar.map((dia) =>
            listarSessoesAula({ dataAula: dia.iso, size: 50 })
          ),
        ]);

      setFaixas(Array.isArray(faixasResp?.content) ? faixasResp.content : []);
      setOfertas(Array.isArray(ofertasResp?.content) ? ofertasResp.content : []);
      setDisciplinas(
        Array.isArray(disciplinasResp?.content) ? disciplinasResp.content : []
      );

      const mapaDias = {};
      diasRadar.forEach((dia, idx) => {
        const resp = respostasDias[idx];
        mapaDias[dia.iso] = Array.isArray(resp?.content) ? resp.content : [];
      });
      setSessoesPorDia(mapaDias);
    } catch (erro) {
      setErroCarga(
        erro?.message ||
          "Não foi possível carregar o resumo diário e o radar de 7 dias."
      );
    } finally {
      setCarregando(false);
    }
  }, [diasRadar]);

  useEffect(() => {
    carregarSemana();
  }, [carregarSemana]);

  const mapaFaixas = useMemo(() => {
    const mapa = new Map();
    faixas.forEach((f) => mapa.set(f.id, f));
    return mapa;
  }, [faixas]);

  const mapaOfertas = useMemo(() => {
    const mapa = new Map();
    ofertas.forEach((o) => mapa.set(o.id, o));
    return mapa;
  }, [ofertas]);

  const mapaDisciplinas = useMemo(() => {
    const mapa = new Map();
    disciplinas.forEach((d) => mapa.set(d.id, d));
    return mapa;
  }, [disciplinas]);

  const sessoesDoDia = useMemo(
    () => sessoesPorDia[dataSelecionada] || [],
    [sessoesPorDia, dataSelecionada]
  );

  // Cálculo do Termômetro Logístico
  const termometro = useMemo(() => {
    let confirmadas = 0;
    let pendentes = 0;
    let canceladasOuAssincronas = 0;

    sessoesDoDia.forEach((sessao) => {
      if (
        sessao.status === "CONFIRMADA" ||
        sessao.status === "REPOSICAO" ||
        sessao.status === "ANTECIPACAO"
      ) {
        confirmadas++;
      } else if (sessao.status === "PENDENTE") {
        pendentes++;
      } else {
        canceladasOuAssincronas++;
      }
    });

    const total = sessoesDoDia.length;
    const presenciaisAtivas = confirmadas + pendentes;

    if (total === 0) {
      return {
        nivel: "SEM_AULAS",
        titulo: "Sem aulas presenciais registradas",
        recomendacao: "Nenhuma sessão agendada para esta data no cronograma.",
        porcentagemConfirmada: 0,
        corBarra: "bg-[var(--color-sage-muted)]",
        corTexto: "text-[var(--text-primary)]",
        confirmadas,
        pendentes,
        canceladasOuAssincronas,
        total,
      };
    }

    if (presenciaisAtivas === 0) {
      return {
        nivel: "VIAGEM_DISPENSADA",
        titulo: "Deslocamento dispensado",
        recomendacao:
          "Todas as aulas do turno foram negadas ou convertidas em atividades assíncronas.",
        porcentagemConfirmada: 0,
        corBarra: "bg-[var(--color-danger)]",
        corTexto: "text-[var(--color-danger)]",
        confirmadas,
        pendentes,
        canceladasOuAssincronas,
        total,
      };
    }

    if (presenciaisAtivas === 1 && canceladasOuAssincronas > 0) {
      return {
        nivel: "AULA_UNICA",
        titulo: "Atenção: apenas 1 aula presencial no turno",
        recomendacao:
          "Parte do turno foi cancelada. Avalie o deslocamento conforme o comentário docente.",
        porcentagemConfirmada: Math.round((confirmadas / total) * 100),
        corBarra: "bg-[var(--color-warning)]",
        corTexto: "text-[var(--text-primary)]",
        confirmadas,
        pendentes,
        canceladasOuAssincronas,
        total,
      };
    }

    if (pendentes > 0) {
      return {
        nivel: "AGUARDANDO",
        titulo: "Confirmação parcial do turno",
        recomendacao: `${pendentes} aula(s) ainda aguardam confirmação antes do horário de embarque.`,
        porcentagemConfirmada: Math.round((confirmadas / total) * 100),
        corBarra: "bg-[var(--color-warning)]",
        corTexto: "text-[var(--text-primary)]",
        confirmadas,
        pendentes,
        canceladasOuAssincronas,
        total,
      };
    }

    return {
      nivel: "CONFIRMADO",
      titulo: "Turno confirmado para deslocamento",
      recomendacao:
        "Todas as aulas presenciais do turno foram confirmadas pelos docentes.",
      porcentagemConfirmada: 100,
      corBarra: "bg-[var(--color-success)]",
      corTexto: "text-[var(--color-success)]",
      confirmadas,
      pendentes,
      canceladasOuAssincronas,
      total,
    };
  }, [sessoesDoDia]);

  function localizarSessoesDoBloco(bloco) {
    if (bloco.ehIntervalo) {
      return [];
    }
    return sessoesDoDia.filter((sessao) => {
      const faixa = mapaFaixas.get(sessao.faixa_horario_id);
      if (!faixa) {
        return false;
      }
      const codigo = (faixa.codigo || "").toUpperCase();
      const inicio = normalizarHora(faixa.horaInicio);
      return codigo === bloco.id || inicio === bloco.inicio;
    });
  }

  function handleSelecionarDia(iso) {
    setDataSelecionada(iso);
  }

  function handleAtualizar() {
    carregarSemana();
  }

  return (
    <section className="space-y-8" aria-label="Resumo do dia do estudante">
      {erroCarga && (
        <div
          role="alert"
          className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center justify-between gap-3"
        >
          <div className="flex items-center gap-2.5">
            <AlertCircle className="w-4 h-4 shrink-0 text-[var(--color-danger)]" aria-hidden="true" />
            <span>{erroCarga}</span>
          </div>
          <button
            type="button"
            onClick={handleAtualizar}
            className="text-xs font-semibold text-[var(--color-danger)] underline whitespace-nowrap shrink-0 cursor-pointer"
          >
            Tentar novamente
          </button>
        </div>
      )}

      {/* Termômetro Logístico */}
      <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 shadow-[var(--shadow-surface)]">
        <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-4">
          <div>
            <p className="text-xs font-medium text-[var(--text-muted)]">
              Termômetro Logístico ·{" "}
              <span className="font-mono tabular-nums text-[var(--text-primary)]">
                {dataSelecionada}
              </span>
            </p>
            <div className="mt-1.5 flex items-center gap-2">
              {termometro.nivel === "CONFIRMADO" && (
                <CheckCircle2
                  className="w-5 h-5 shrink-0 text-[var(--color-success)]"
                  aria-hidden="true"
                />
              )}
              {(termometro.nivel === "AULA_UNICA" ||
                termometro.nivel === "AGUARDANDO") && (
                <AlertTriangle
                  className="w-5 h-5 shrink-0 text-[var(--color-warning)]"
                  aria-hidden="true"
                />
              )}
              {termometro.nivel === "VIAGEM_DISPENSADA" && (
                <XCircle
                  className="w-5 h-5 shrink-0 text-[var(--color-danger)]"
                  aria-hidden="true"
                />
              )}
              <h2 className={`text-lg sm:text-xl font-bold ${termometro.corTexto}`}>
                {termometro.titulo}
              </h2>
            </div>
            <p className="mt-1 text-sm text-[var(--text-muted)]">{termometro.recomendacao}</p>
          </div>

          <button
            type="button"
            onClick={handleAtualizar}
            disabled={carregando}
            className="min-h-[40px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-60 text-sm font-medium text-[var(--text-primary)] inline-flex items-center gap-2 self-start whitespace-nowrap shrink-0 cursor-pointer transition-colors"
          >
            <RefreshCw
              className={`w-4 h-4 shrink-0 ${carregando ? "animate-spin" : ""}`}
              aria-hidden="true"
            />
            <span>Atualizar</span>
          </button>
        </div>

        {/* Barra de confirmação do turno */}
        <div className="mt-5">
          <div className="flex items-center justify-between text-xs text-[var(--text-muted)] mb-1.5">
            <span>Índice de confirmação do turno</span>
            <span className="font-mono tabular-nums font-semibold text-[var(--text-primary)]">
              {termometro.porcentagemConfirmada}%
            </span>
          </div>
          <div className="w-full h-2.5 rounded-full bg-[var(--bg-surface-muted)] overflow-hidden">
            <div
              className={`h-full transition-all duration-300 ${termometro.corBarra} ${classeLarguraBarra(
                termometro.porcentagemConfirmada
              )}`}
            />
          </div>
        </div>

        {/* Métricas consolidadas do dia */}
        <div className="mt-5 pt-4 border-t border-[var(--border-subtle)] grid grid-cols-3 gap-4">
          <div>
            <p className="text-xs text-[var(--text-muted)]">Confirmadas</p>
            <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-[var(--color-success)]">
              {termometro.confirmadas}
            </p>
          </div>
          <div>
            <p className="text-xs text-[var(--text-muted)] inline-flex items-center gap-1.5">
              <span className="w-2 h-2 rounded-full bg-[var(--color-warning)]" aria-hidden="true" />
              <span>Pendentes</span>
            </p>
            <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-[var(--text-primary)]">
              {termometro.pendentes}
            </p>
          </div>
          <div>
            <p className="text-xs text-[var(--text-muted)]">Negadas / Assínc.</p>
            <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-[var(--color-danger)]">
              {termometro.canceladasOuAssincronas}
            </p>
          </div>
        </div>
      </div>

      {/* Linha do Tempo Noturna (17:20-18:50, 18:50-20:20, 20:20-20:30, 20:30-22:00) */}
      <div className="space-y-4">
        <div>
          <h2 className="text-lg font-bold text-[var(--text-primary)]">
            Linha do Tempo do Turno Noturno
          </h2>
          <p className="text-sm text-[var(--text-muted)]">
            Acompanhe seus horários de hoje e confirme rapidamente quais aulas
            vão acontecer antes de sair de casa.
          </p>
        </div>

        <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl divide-y divide-[var(--border-subtle)] overflow-hidden shadow-[var(--shadow-surface)]">
          {BLOCOS_NOTURNOS_CAMPUS.map((bloco) => {
            if (bloco.ehIntervalo) {
              return (
                <div
                  key={bloco.id}
                  className="px-5 py-3.5 bg-[var(--bg-surface-muted)] flex flex-col sm:flex-row sm:items-center gap-2 sm:gap-6"
                >
                  <div className="sm:w-36 shrink-0 font-mono tabular-nums text-sm font-medium text-[var(--text-secondary)] flex items-center gap-2">
                    <Coffee className="w-4 h-4 text-[var(--text-muted)] shrink-0" aria-hidden="true" />
                    <span>
                      {bloco.inicio}–{bloco.fim}
                    </span>
                  </div>
                  <div className="text-sm text-[var(--text-muted)]">
                    Intervalo institucional (10 minutos)
                  </div>
                </div>
              );
            }

            const sessoesBloco = localizarSessoesDoBloco(bloco);

            return (
              <div
                key={bloco.id}
                className="px-5 py-4 flex flex-col sm:flex-row sm:items-start gap-3 sm:gap-6"
              >
                <div className="sm:w-36 shrink-0">
                  <div className="font-mono tabular-nums text-sm font-semibold text-[var(--text-primary)] flex items-center gap-1.5">
                    <Clock className="w-4 h-4 text-[var(--color-primary)] shrink-0" aria-hidden="true" />
                    <span>
                      {bloco.inicio}–{bloco.fim}
                    </span>
                  </div>
                  <p className="mt-0.5 text-xs text-[var(--text-muted)]">{bloco.rotulo}</p>
                </div>

                <div className="flex-1 space-y-2.5">
                  {carregando ? (
                    <div className="h-5 w-56 bg-[var(--bg-surface-muted)] rounded animate-pulse" />
                  ) : sessoesBloco.length === 0 ? (
                    <p className="text-sm text-[var(--text-muted)]">
                      Horário livre — sem sessão agendada neste bloco.
                    </p>
                  ) : (
                    sessoesBloco.map((sessao) => {
                      const oferta = mapaOfertas.get(sessao.oferta_disciplina_id);
                      const disciplina = oferta
                        ? mapaDisciplinas.get(oferta.disciplina_id)
                        : null;
                      const infoStatus = STATUS_DESCRICAO[sessao.status] || {
                        rotulo: "Programada",
                        classe: "text-[var(--text-secondary)]",
                        ponto: "bg-[var(--color-sage)]",
                      };
                      const tituloDisciplina = disciplina
                        ? `${disciplina.sigla || disciplina.codigo || ""} — ${disciplina.nome}`.replace(
                            /^ — /,
                            ""
                          )
                        : oferta?.codigoDisciplina && oferta?.nomeDisciplina
                        ? `${oferta.codigoDisciplina} — ${oferta.nomeDisciplina}`
                        : oferta?.nomeDisciplina || oferta?.disciplinaNome
                        ? oferta.nomeDisciplina || oferta.disciplinaNome
                        : oferta?.diario_suap
                        ? `Diário ${oferta.diario_suap}`
                        : `Sessão #${sessao.id}`;

                      return (
                        <div
                          key={sessao.id}
                          className={`rounded-xl px-4 py-3 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 transition-colors ${classeCartaoStatusSessao(
                            sessao.status
                          )}`}
                        >
                          <div>
                            <p className="text-sm font-semibold text-[var(--text-primary)]">
                              {tituloDisciplina}
                            </p>
                            <p className="mt-0.5 text-xs text-[var(--text-muted)]">
                              {sessao.sala_utilizada
                                ? `Sala ${sessao.sala_utilizada}`
                                : "Sala padrão do bloco"}
                              {sessao.comentario_docente
                                ? ` · "${sessao.comentario_docente}"`
                                : ""}
                            </p>
                          </div>

                          <span
                            className={`inline-flex items-center gap-1.5 text-xs font-semibold whitespace-nowrap shrink-0 ${infoStatus.classe}`}
                          >
                            <span className={`w-2 h-2 rounded-full ${infoStatus.ponto}`} aria-hidden="true" />
                            {infoStatus.rotulo}
                          </span>
                        </div>
                      );
                    })
                  )}
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* Radar 7 dias */}
      <div className="space-y-4">
        <div className="flex items-center gap-2">
          <CalendarDays className="w-5 h-5 text-[var(--color-primary)] shrink-0" aria-hidden="true" />
          <div>
            <h2 className="text-lg font-bold text-[var(--text-primary)]">Radar 7 dias</h2>
            <p className="text-sm text-[var(--text-muted)]">
              Selecione qualquer dia da próxima semana para inspecionar a linha do
              tempo e o termômetro logístico.
            </p>
          </div>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-7 gap-2.5">
          {diasRadar.map((dia) => {
            const lista = sessoesPorDia[dia.iso] || [];
            const confirmadas = lista.filter(
              (s) => s.status === "CONFIRMADA" || s.status === "REPOSICAO"
            ).length;
            const pendentes = lista.filter((s) => s.status === "PENDENTE").length;
            const canceladas = lista.length - confirmadas - pendentes;
            const selecionado = dataSelecionada === dia.iso;

            return (
              <button
                key={dia.iso}
                type="button"
                onClick={() => handleSelecionarDia(dia.iso)}
                aria-pressed={selecionado}
                className={`p-3.5 rounded-xl border text-left transition-colors duration-150 cursor-pointer ${
                  selecionado
                    ? "bg-[var(--color-sage-soft)] border-[var(--color-primary)] text-[var(--text-primary)]"
                    : "bg-[var(--bg-surface)] border-[var(--border-subtle)] hover:bg-[var(--bg-surface-hover)] text-[var(--text-primary)]"
                }`}
              >
                <div className="flex items-center justify-between text-xs">
                  <span className="font-semibold">
                    {dia.ehHoje ? "Hoje" : dia.diaSemana}
                  </span>
                  <span className="font-mono tabular-nums text-[var(--text-muted)]">
                    {dia.diaMes}
                  </span>
                </div>

                <div className="mt-3 text-xs space-y-0.5 font-mono tabular-nums">
                  {lista.length === 0 ? (
                    <span className="text-[var(--text-muted)] font-sans">Sem sessões</span>
                  ) : (
                    <>
                      <p className="text-[var(--color-success)] font-medium">{confirmadas} conf.</p>
                      {pendentes > 0 && (
                        <p className="text-[var(--text-primary)] inline-flex items-center gap-1">
                          <span className="w-1.5 h-1.5 rounded-full bg-[var(--color-warning)]" aria-hidden="true" />
                          {pendentes} pend.
                        </p>
                      )}
                      {canceladas > 0 && (
                        <p className="text-[var(--color-danger)] font-medium">{canceladas} alt.</p>
                      )}
                    </>
                  )}
                </div>
              </button>
            );
          })}
        </div>
      </div>
    </section>
  );
}
