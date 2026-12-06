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
  CONFIRMADA: { rotulo: "Confirmada", classe: "text-[#1B5E3A]", ativaPresencial: true },
  REPOSICAO: { rotulo: "Reposição confirmada", classe: "text-[#1B5E3A]", ativaPresencial: true },
  ANTECIPACAO: { rotulo: "Antecipação", classe: "text-[#1B5E3A]", ativaPresencial: true },
  PENDENTE: { rotulo: "Aguardando confirmação", classe: "text-amber-700", ativaPresencial: true },
  NEGADA: { rotulo: "Aula negada / cancelada", classe: "text-red-700", ativaPresencial: false },
  CANCELADA_DOCENTE: { rotulo: "Cancelada pelo docente", classe: "text-red-700", ativaPresencial: false },
  CANCELADA_INSTITUCIONAL: { rotulo: "Cancelada institucionalmente", classe: "text-red-700", ativaPresencial: false },
  ASSINCRONA: { rotulo: "Atividade assíncrona", classe: "text-slate-700", ativaPresencial: false },
  LIBERADA_ACORDO: { rotulo: "Liberada por acordo", classe: "text-slate-600", ativaPresencial: false },
};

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
        corBarra: "bg-slate-300",
        corTexto: "text-slate-700",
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
        corBarra: "bg-red-600",
        corTexto: "text-red-700",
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
        corBarra: "bg-amber-500",
        corTexto: "text-amber-700",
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
        corBarra: "bg-amber-500",
        corTexto: "text-amber-700",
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
      corBarra: "bg-[#1B5E3A]",
      corTexto: "text-[#1B5E3A]",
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
          className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800 flex items-center justify-between gap-3"
        >
          <div className="flex items-center gap-2.5">
            <AlertCircle className="w-4 h-4 shrink-0 text-red-600" aria-hidden="true" />
            <span>{erroCarga}</span>
          </div>
          <button
            type="button"
            onClick={handleAtualizar}
            className="text-xs font-semibold text-red-800 underline whitespace-nowrap shrink-0 cursor-pointer"
          >
            Tentar novamente
          </button>
        </div>
      )}

      {/* Termômetro Logístico */}
      <div className="bg-white border border-slate-200 rounded-xl p-5 sm:p-6">
        <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-4">
          <div>
            <p className="text-xs font-medium text-slate-500">
              Termômetro Logístico ·{" "}
              <span className="font-mono tabular-nums text-slate-800">
                {dataSelecionada}
              </span>
            </p>
            <div className="mt-1.5 flex items-center gap-2">
              {termometro.nivel === "CONFIRMADO" && (
                <CheckCircle2
                  className="w-5 h-5 shrink-0 text-[#1B5E3A]"
                  aria-hidden="true"
                />
              )}
              {(termometro.nivel === "AULA_UNICA" ||
                termometro.nivel === "AGUARDANDO") && (
                <AlertTriangle
                  className="w-5 h-5 shrink-0 text-amber-600"
                  aria-hidden="true"
                />
              )}
              {termometro.nivel === "VIAGEM_DISPENSADA" && (
                <XCircle
                  className="w-5 h-5 shrink-0 text-red-600"
                  aria-hidden="true"
                />
              )}
              <h2 className={`text-lg sm:text-xl font-bold ${termometro.corTexto}`}>
                {termometro.titulo}
              </h2>
            </div>
            <p className="mt-1 text-sm text-slate-600">{termometro.recomendacao}</p>
          </div>

          <button
            type="button"
            onClick={handleAtualizar}
            disabled={carregando}
            className="min-h-[40px] px-3.5 py-2 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 disabled:opacity-60 text-sm font-medium text-slate-700 inline-flex items-center gap-2 self-start whitespace-nowrap shrink-0 cursor-pointer"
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
          <div className="flex items-center justify-between text-xs text-slate-600 mb-1.5">
            <span>Índice de confirmação do turno</span>
            <span className="font-mono tabular-nums font-semibold text-slate-900">
              {termometro.porcentagemConfirmada}%
            </span>
          </div>
          <div className="w-full h-2.5 rounded-full bg-slate-100 overflow-hidden">
            <div
              className={`h-full transition-all duration-300 ${termometro.corBarra}`}
              style={{ width: `${termometro.porcentagemConfirmada}%` }}
            />
          </div>
        </div>

        {/* Métricas consolidadas do dia */}
        <div className="mt-5 pt-4 border-t border-slate-100 grid grid-cols-3 gap-4">
          <div>
            <p className="text-xs text-slate-500">Confirmadas</p>
            <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-[#1B5E3A]">
              {termometro.confirmadas}
            </p>
          </div>
          <div>
            <p className="text-xs text-slate-500">Pendentes</p>
            <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-amber-700">
              {termometro.pendentes}
            </p>
          </div>
          <div>
            <p className="text-xs text-slate-500">Negadas / Assínc.</p>
            <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-red-700">
              {termometro.canceladasOuAssincronas}
            </p>
          </div>
        </div>
      </div>

      {/* Linha do Tempo Noturna (17:20-18:50, 18:50-20:20, 20:20-20:30, 20:30-22:00) */}
      <div className="space-y-4">
        <div>
          <h2 className="text-lg font-bold text-slate-900">
            Linha do Tempo do Turno Noturno
          </h2>
          <p className="text-sm text-slate-600">
            Faixas oficiais do IFBA Campus Irecê com intervalo institucional.
          </p>
        </div>

        <div className="bg-white border border-slate-200 rounded-xl divide-y divide-slate-100">
          {BLOCOS_NOTURNOS_CAMPUS.map((bloco) => {
            if (bloco.ehIntervalo) {
              return (
                <div
                  key={bloco.id}
                  className="px-5 py-3.5 bg-[#F7F9F8] flex flex-col sm:flex-row sm:items-center gap-2 sm:gap-6"
                >
                  <div className="sm:w-36 shrink-0 font-mono tabular-nums text-sm font-medium text-slate-600 flex items-center gap-2">
                    <Coffee className="w-4 h-4 text-slate-500 shrink-0" aria-hidden="true" />
                    <span>
                      {bloco.inicio}–{bloco.fim}
                    </span>
                  </div>
                  <div className="text-sm text-slate-600">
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
                  <div className="font-mono tabular-nums text-sm font-semibold text-slate-900 flex items-center gap-1.5">
                    <Clock className="w-4 h-4 text-[#1B5E3A] shrink-0" aria-hidden="true" />
                    <span>
                      {bloco.inicio}–{bloco.fim}
                    </span>
                  </div>
                  <p className="mt-0.5 text-xs text-slate-500">{bloco.rotulo}</p>
                </div>

                <div className="flex-1 space-y-2.5">
                  {carregando ? (
                    <div className="h-5 w-56 bg-slate-100 rounded animate-pulse" />
                  ) : sessoesBloco.length === 0 ? (
                    <p className="text-sm text-slate-500">
                      Horário livre — sem sessão agendada neste bloco.
                    </p>
                  ) : (
                    sessoesBloco.map((sessao) => {
                      const oferta = mapaOfertas.get(sessao.oferta_disciplina_id);
                      const disciplina = oferta
                        ? mapaDisciplinas.get(oferta.disciplina_id)
                        : null;
                      const infoStatus = STATUS_DESCRICAO[sessao.status] || {
                        rotulo: sessao.status,
                        classe: "text-slate-700",
                      };

                      return (
                        <div
                          key={sessao.id}
                          className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2"
                        >
                          <div>
                            <p className="text-sm font-semibold text-slate-900">
                              {disciplina
                                ? `${disciplina.sigla} — ${disciplina.nome}`
                                : oferta?.diario_suap
                                ? `Diário ${oferta.diario_suap}`
                                : `Sessão #${sessao.id}`}
                            </p>
                            <p className="text-xs text-slate-500">
                              {sessao.sala_utilizada
                                ? `Sala ${sessao.sala_utilizada}`
                                : "Sala padrão do bloco"}
                              {sessao.comentario_docente
                                ? ` · "${sessao.comentario_docente}"`
                                : ""}
                            </p>
                          </div>

                          <span
                            className={`text-xs font-semibold whitespace-nowrap shrink-0 ${infoStatus.classe}`}
                          >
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
          <CalendarDays className="w-5 h-5 text-[#1B5E3A] shrink-0" aria-hidden="true" />
          <div>
            <h2 className="text-lg font-bold text-slate-900">Radar 7 dias</h2>
            <p className="text-sm text-slate-600">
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
                    ? "bg-[#EEF5F1] border-[#1B5E3A] text-slate-900"
                    : "bg-white border-slate-200 hover:border-slate-300 text-slate-800"
                }`}
              >
                <div className="flex items-center justify-between text-xs">
                  <span className="font-semibold">
                    {dia.ehHoje ? "Hoje" : dia.diaSemana}
                  </span>
                  <span className="font-mono tabular-nums text-slate-500">
                    {dia.diaMes}
                  </span>
                </div>

                <div className="mt-3 text-xs space-y-0.5 font-mono tabular-nums">
                  {lista.length === 0 ? (
                    <span className="text-slate-400 font-sans">Sem sessões</span>
                  ) : (
                    <>
                      <p className="text-[#1B5E3A]">{confirmadas} conf.</p>
                      {pendentes > 0 && (
                        <p className="text-amber-700">{pendentes} pend.</p>
                      )}
                      {canceladas > 0 && (
                        <p className="text-red-700">{canceladas} alt.</p>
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
