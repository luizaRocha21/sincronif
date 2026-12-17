import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  Bus,
  Check,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Clock,
  Laptop,
  Loader2,
  MapPin,
  RefreshCw,
  ShieldCheck,
  Users,
  XCircle,
} from "lucide-react";
import {
  alterarStatusSessaoAula,
  listarAlertasDeslocamento,
  listarAlunosHorariosSessaoDocente,
  listarCursos,
  listarDisciplinas,
  listarFaixasHorario,
  listarMinhasOfertasDisciplina,
  listarOfertasDisciplina,
  listarSessoesAula,
} from "../services/api.js";

const ROTULOS_STATUS = {
  PENDENTE: { texto: "Aguardando confirmação", classe: "text-[var(--agenda-cat-aula-pendente-text)]", ponto: "bg-[var(--agenda-cat-aula-pendente)]" },
  CONFIRMADA: { texto: "Confirmada", classe: "text-[var(--agenda-cat-aula-confirmada-text)]", ponto: "bg-[var(--agenda-cat-aula-confirmada)]" },
  NEGADA: { texto: "Negada", classe: "text-[var(--agenda-cat-aula-cancelada-text)]", ponto: "bg-[var(--agenda-cat-aula-cancelada)]" },
  ASSINCRONA: { texto: "Assíncrona", classe: "text-[var(--agenda-cat-aula-assincrona-text)]", ponto: "bg-[var(--agenda-cat-aula-assincrona)]" },
  CANCELADA_DOCENTE: { texto: "Cancelada pelo docente", classe: "text-[var(--agenda-cat-aula-cancelada-text)]", ponto: "bg-[var(--agenda-cat-aula-cancelada)]" },
  CANCELADA_INSTITUCIONAL: { texto: "Cancelada institucionalmente", classe: "text-[var(--agenda-cat-aula-cancelada-text)]", ponto: "bg-[var(--agenda-cat-aula-cancelada)]" },
  REPOSICAO: { texto: "Reposição", classe: "text-[var(--agenda-cat-aula-confirmada-text)]", ponto: "bg-[var(--agenda-cat-aula-confirmada)]" },
  ANTECIPACAO: { texto: "Antecipação", classe: "text-[var(--agenda-cat-aula-confirmada-text)]", ponto: "bg-[var(--agenda-cat-aula-confirmada)]" },
  LIBERADA_ACORDO: { texto: "Liberada por acordo", classe: "text-[var(--text-muted)]", ponto: "bg-[var(--color-sage)]" },
};

function obterDataHojeIso() {
  const agora = new Date();
  const ano = agora.getFullYear();
  const mes = String(agora.getMonth() + 1).padStart(2, "0");
  const dia = String(agora.getDate()).padStart(2, "0");
  return `${ano}-${mes}-${dia}`;
}

function formatarHoraCurta(valor) {
  if (!valor) {
    return "--:--";
  }
  return String(valor).slice(0, 5);
}

function extrairLista(resposta) {
  if (Array.isArray(resposta)) {
    return resposta;
  }
  if (Array.isArray(resposta?.content)) {
    return resposta.content;
  }
  return [];
}

/**
 * Painel operacional diário do docente.
 * Exibe exclusivamente as sessões e ofertas vinculadas ao professor autenticado,
 * com métricas em tempo real de deslocamento dos estudantes, botão expansível
 * de horários individuais por sessão e ações 1-clique [Confirmar], [Negar], [Assíncrona].
 */
export default function PainelDocenteDia() {
  const [filtroCurso, setFiltroCurso] = useState("TODOS");
  const [dataReferencia, setDataReferencia] = useState(obterDataHojeIso);
  const [carregando, setCarregando] = useState(true);
  const [erroCarga, setErroCarga] = useState("");
  const [avisoOperacao, setAvisoOperacao] = useState("");
  const [erroOperacao, setErroOperacao] = useState("");
  const [sessaoEmAtualizacaoId, setSessaoEmAtualizacaoId] = useState(null);
  const [comentariosPorSessao, setComentariosPorSessao] = useState({});

  const [cursos, setCursos] = useState([]);
  const [disciplinas, setDisciplinas] = useState([]);
  const [faixas, setFaixas] = useState([]);
  const [ofertas, setOfertas] = useState([]);
  const [sessoes, setSessoes] = useState([]);
  const [alertas, setAlertas] = useState([]);

  // Estado para expansão de horários dos alunos por sessão
  const [sessoesExpandidas, setSessoesExpandidas] = useState({});
  const [detalhesAlunosPorSessao, setDetalhesAlunosPorSessao] = useState({});
  const [carregandoAlunosPorSessao, setCarregandoAlunosPorSessao] = useState({});
  const [erroAlunosPorSessao, setErroAlunosPorSessao] = useState({});

  const carregarDadosDia = useCallback(async () => {
    setCarregando(true);
    setErroCarga("");
    try {
      const [
        cursosResp,
        disciplinasResp,
        faixasResp,
        ofertasResp,
        sessoesResp,
        alertasResp,
      ] = await Promise.all([
        listarCursos({ size: 50 }),
        listarDisciplinas({ size: 100 }),
        listarFaixasHorario({ size: 50 }),
        listarMinhasOfertasDisciplina().catch(() =>
          listarOfertasDisciplina({ size: 100 })
        ),
        listarSessoesAula({ dataAula: dataReferencia, size: 100 }),
        listarAlertasDeslocamento({ dataReferencia, size: 100 }),
      ]);

      setCursos(extrairLista(cursosResp));
      setDisciplinas(extrairLista(disciplinasResp));
      setFaixas(extrairLista(faixasResp));
      setOfertas(extrairLista(ofertasResp));
      const listaSessoes = extrairLista(sessoesResp);
      setSessoes(listaSessoes);
      setAlertas(extrairLista(alertasResp));

      setDetalhesAlunosPorSessao({});
      setErroAlunosPorSessao({});

      setComentariosPorSessao((anterior) => {
        const proximo = { ...anterior };
        listaSessoes.forEach((sessao) => {
          if (proximo[sessao.id] === undefined) {
            proximo[sessao.id] = sessao.comentario_docente || "";
          }
        });
        return proximo;
      });
    } catch (erro) {
      setErroCarga(
        erro?.message || "Não foi possível carregar as sessões e turmas do dia."
      );
    } finally {
      setCarregando(false);
    }
  }, [dataReferencia]);

  useEffect(() => {
    carregarDadosDia();
  }, [carregarDadosDia]);

  const mapaCursos = useMemo(() => {
    const mapa = new Map();
    cursos.forEach((curso) => mapa.set(curso.id, curso));
    return mapa;
  }, [cursos]);

  const mapaDisciplinas = useMemo(() => {
    const mapa = new Map();
    disciplinas.forEach((disc) => mapa.set(disc.id, disc));
    return mapa;
  }, [disciplinas]);

  const mapaFaixas = useMemo(() => {
    const mapa = new Map();
    faixas.forEach((faixa) => mapa.set(faixa.id, faixa));
    return mapa;
  }, [faixas]);

  const mapaOfertas = useMemo(() => {
    const mapa = new Map();
    ofertas.forEach((oferta) => mapa.set(oferta.id, oferta));
    return mapa;
  }, [ofertas]);

  const mapaAlertasPorSessao = useMemo(() => {
    const mapa = new Map();
    alertas.forEach((alerta) => mapa.set(alerta.sessao_aula_id, alerta));
    return mapa;
  }, [alertas]);

  // Cursos efetivamente vinculados ao docente (a partir das ofertas/sessões ou cursos retornados)
  const cursosDoDocente = useMemo(() => {
    const idsPresentes = new Set();
    ofertas.forEach((o) => {
      if (o?.curso_id != null) {
        idsPresentes.add(o.curso_id);
      }
    });
    sessoes.forEach((s) => {
      if (s?.curso_id != null) {
        idsPresentes.add(s.curso_id);
      }
    });

    const filtrados =
      idsPresentes.size > 0
        ? cursos.filter((c) => idsPresentes.has(c.id))
        : cursos;

    const vistos = new Set();
    return filtrados.filter((curso) => {
      const chave = String(curso?.sigla || curso?.id || "").toUpperCase();
      if (!chave || vistos.has(chave)) {
        return false;
      }
      vistos.add(chave);
      return true;
    });
  }, [cursos, ofertas, sessoes]);

  const filtrosCursoDisponiveis = useMemo(() => {
    if (cursosDoDocente.length === 0) {
      return [];
    }
    if (cursosDoDocente.length === 1) {
      const unico = cursosDoDocente[0];
      const sigla = String(unico.sigla || "").toUpperCase();
      return [{ id: sigla, rotulo: `${sigla} — ${unico.nome}` }];
    }
    return [
      { id: "TODOS", rotulo: "Todos os meus cursos" },
      ...cursosDoDocente.map((curso) => {
        const sigla = String(curso.sigla || "").toUpperCase();
        return { id: sigla, rotulo: sigla };
      }),
    ];
  }, [cursosDoDocente]);

  useEffect(() => {
    if (filtrosCursoDisponiveis.length === 0) {
      return;
    }
    const existe = filtrosCursoDisponiveis.some((item) => item.id === filtroCurso);
    if (!existe) {
      setFiltroCurso(filtrosCursoDisponiveis[0].id);
    }
  }, [filtrosCursoDisponiveis, filtroCurso]);

  const correspondeAoFiltroCurso = useCallback(
    (cursoId) => {
      if (filtroCurso === "TODOS" || filtrosCursoDisponiveis.length <= 1) {
        return true;
      }
      const curso = mapaCursos.get(cursoId);
      const sigla = (curso?.sigla || "").toUpperCase();
      return sigla === filtroCurso;
    },
    [filtroCurso, filtrosCursoDisponiveis.length, mapaCursos]
  );

  const sessoesFiltradas = useMemo(() => {
    return sessoes
      .filter((sessao) => correspondeAoFiltroCurso(sessao.curso_id))
      .sort((a, b) => {
        const pendenteA = a.status === "PENDENTE" ? 0 : 1;
        const pendenteB = b.status === "PENDENTE" ? 0 : 1;
        if (pendenteA !== pendenteB) {
          return pendenteA - pendenteB;
        }
        const horaA = mapaFaixas.get(a.faixa_horario_id)?.horaInicio || "";
        const horaB = mapaFaixas.get(b.faixa_horario_id)?.horaInicio || "";
        return String(horaA).localeCompare(String(horaB));
      });
  }, [sessoes, correspondeAoFiltroCurso, mapaFaixas]);

  const ofertasFiltradas = useMemo(() => {
    return ofertas.filter((oferta) => correspondeAoFiltroCurso(oferta.curso_id));
  }, [ofertas, correspondeAoFiltroCurso]);

  const buscarHorariosAlunosSessao = useCallback(async (sessaoId) => {
    setCarregandoAlunosPorSessao((anterior) => ({ ...anterior, [sessaoId]: true }));
    setErroAlunosPorSessao((anterior) => ({ ...anterior, [sessaoId]: "" }));
    try {
      const resposta = await listarAlunosHorariosSessaoDocente(sessaoId);
      setDetalhesAlunosPorSessao((anterior) => ({
        ...anterior,
        [sessaoId]: resposta,
      }));
    } catch (erro) {
      setErroAlunosPorSessao((anterior) => ({
        ...anterior,
        [sessaoId]:
          erro?.message ||
          "Não foi possível carregar os horários de deslocamento dos alunos desta sessão.",
      }));
    } finally {
      setCarregandoAlunosPorSessao((anterior) => ({ ...anterior, [sessaoId]: false }));
    }
  }, []);

  function handleToggleHorariosAlunos(sessaoId) {
    const proximoEstado = !sessoesExpandidas[sessaoId];
    setSessoesExpandidas((anterior) => ({
      ...anterior,
      [sessaoId]: proximoEstado,
    }));

    if (
      proximoEstado &&
      !detalhesAlunosPorSessao[sessaoId] &&
      !carregandoAlunosPorSessao[sessaoId]
    ) {
      buscarHorariosAlunosSessao(sessaoId);
    }
  }

  function handleSelecionarFiltroCurso(novoFiltro) {
    setFiltroCurso(novoFiltro);
  }

  function handleAlterarData(event) {
    setDataReferencia(event.target.value);
    setAvisoOperacao("");
    setErroOperacao("");
    setSessoesExpandidas({});
  }

  function handleAtualizarManual() {
    setAvisoOperacao("");
    setErroOperacao("");
    carregarDadosDia();
  }

  function handleAlterarComentario(sessaoId, valor) {
    setComentariosPorSessao((anterior) => ({
      ...anterior,
      [sessaoId]: valor,
    }));
  }

  async function handleAlterarStatusSessao(sessaoId, novoStatus) {
    setSessaoEmAtualizacaoId(sessaoId);
    setAvisoOperacao("");
    setErroOperacao("");

    const comentarioDocente = (comentariosPorSessao[sessaoId] || "").trim();

    try {
      const resposta = await alterarStatusSessaoAula({
        id: sessaoId,
        status: novoStatus,
        comentarioDocente,
      });

      const sessaoAtualizada =
        resposta?.sessao || (resposta && resposta.id != null ? resposta : null);
      setSessoes((anterior) =>
        anterior.map((item) =>
          item.id === sessaoId
            ? {
                ...item,
                ...(sessaoAtualizada || {}),
                status: sessaoAtualizada?.status || novoStatus,
                comentario_docente:
                  sessaoAtualizada?.comentario_docente !== undefined
                    ? sessaoAtualizada.comentario_docente
                    : comentarioDocente || item.comentario_docente || null,
              }
            : item
        )
      );

      if (
        Array.isArray(resposta?.alertas_atualizados) &&
        resposta.alertas_atualizados.length > 0
      ) {
        setAlertas((anterior) => {
          const mapa = new Map(anterior.map((a) => [a.sessao_aula_id, a]));
          resposta.alertas_atualizados.forEach((a) => mapa.set(a.sessao_aula_id, a));
          return Array.from(mapa.values());
        });
      }

      if (sessoesExpandidas[sessaoId]) {
        buscarHorariosAlunosSessao(sessaoId);
      }

      const rotulo = ROTULOS_STATUS[novoStatus]?.texto || "Atualizada";
      setAvisoOperacao(`Aula marcada como ${rotulo}.`);
    } catch (erro) {
      setErroOperacao(
        erro?.message || "Não foi possível alterar o status da sessão de aula."
      );
    } finally {
      setSessaoEmAtualizacaoId(null);
    }
  }

  function renderizarCardAcaoImediata(sessao) {
    const oferta = mapaOfertas.get(sessao.oferta_disciplina_id);
    const disciplina = oferta ? mapaDisciplinas.get(oferta.disciplina_id) : null;
    const curso = mapaCursos.get(sessao.curso_id);
    const faixa = mapaFaixas.get(sessao.faixa_horario_id);
    const alerta = mapaAlertasPorSessao.get(sessao.id);
    const detalheAlunos = detalhesAlunosPorSessao[sessao.id];

    const siglaCurso = curso?.sigla || `Curso #${sessao.curso_id}`;
    const nomeCurso = curso?.nome || "Curso IFBA Irecê";
    const tituloDisciplina = disciplina
      ? `${disciplina.sigla} — ${disciplina.nome}`
      : oferta?.diario_suap
      ? `Diário SUAP ${oferta.diario_suap}`
      : `Sessão de aula #${sessao.id}`;

    const horarioTexto = faixa
      ? `${formatarHoraCurta(faixa.horaInicio)}–${formatarHoraCurta(faixa.horaFim)}`
      : `Faixa #${sessao.faixa_horario_id}`;

    const qtdTotal =
      detalheAlunos?.qtdAlunosTotal ??
      sessao.qtd_alunos_total ??
      sessao.qtdAlunosTotal ??
      alerta?.qtd_alunos_total ??
      0;
    const qtdDeslocamento =
      detalheAlunos?.qtdAlunosDeslocamento ??
      sessao.qtd_alunos_deslocamento ??
      sessao.qtdAlunosDeslocamento ??
      alerta?.qtd_alunos_deslocamento ??
      0;
    const qtdAulaUnica =
      detalheAlunos?.qtdAlunosAulaUnica ??
      sessao.qtd_alunos_aula_unica ??
      sessao.qtdAlunosAulaUnica ??
      alerta?.qtd_alunos_aula_unica ??
      0;

    const menorHorarioBruto =
      detalheAlunos?.menorHorarioSaida ||
      sessao.menor_horario_saida ||
      sessao.menorHorarioSaida ||
      alerta?.menor_horario_saida ||
      detalheAlunos?.menorSaidaAulaUnica ||
      sessao.menor_saida_aula_unica ||
      sessao.menorSaidaAulaUnica ||
      alerta?.menor_saida_aula_unica ||
      null;
    const menorEmbarque = formatarHoraCurta(menorHorarioBruto);

    const infoStatus = ROTULOS_STATUS[sessao.status] || {
      texto: "Agendada",
      classe: "text-[var(--text-secondary)]",
      ponto: "bg-[var(--color-sage)]",
    };
    const processando = sessaoEmAtualizacaoId === sessao.id;
    const expandido = Boolean(sessoesExpandidas[sessao.id]);
    const carregandoAlunos = Boolean(carregandoAlunosPorSessao[sessao.id]);
    const erroAlunos = erroAlunosPorSessao[sessao.id] || "";
    const listaAlunos = Array.isArray(detalheAlunos?.alunos) ? detalheAlunos.alunos : [];
    const aulaImpactadaRaw = sessao.aulaImpactada ?? sessao.aula_impactada;
    const aulaImpactada =
      typeof aulaImpactadaRaw === "boolean" ? aulaImpactadaRaw : null;
    const motivoImpacto = sessao.motivoImpacto || sessao.motivo_impacto || "";

    return (
      <article
        key={sessao.id}
        className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 shadow-[var(--shadow-surface)]"
      >
        <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-3 pb-4 border-b border-[var(--border-subtle)]">
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-2 text-xs text-[var(--text-muted)]">
              <span className="font-semibold text-[var(--color-primary)]">{siglaCurso}</span>
              <span aria-hidden="true">·</span>
              <span>{nomeCurso}</span>
              <span aria-hidden="true">·</span>
              <span className="font-mono tabular-nums text-[var(--text-primary)]">
                {horarioTexto}
              </span>
              {sessao.sala_utilizada && (
                <>
                  <span aria-hidden="true">·</span>
                  <span>Sala {sessao.sala_utilizada}</span>
                </>
              )}
            </div>
            <h3 className="mt-1.5 text-lg font-semibold text-[var(--text-primary)]">
              {tituloDisciplina}
            </h3>

            {aulaImpactada !== null && (
              <div className="mt-2.5 flex flex-col items-start gap-1">
                {aulaImpactada ? (
                  <>
                    <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg border border-[var(--color-danger)] bg-[var(--color-danger-soft)] text-xs font-semibold text-[var(--text-primary)] whitespace-nowrap">
                      <AlertCircle
                        className="w-3.5 h-3.5 shrink-0 text-[var(--color-danger)]"
                        aria-hidden="true"
                      />
                      <span>Aula impactada</span>
                    </span>
                    {motivoImpacto && (
                      <p className="text-xs text-[var(--text-secondary)]">
                        {motivoImpacto}
                      </p>
                    )}
                  </>
                ) : (
                  <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-lg border border-[var(--color-success)] bg-[var(--color-success-soft)] text-xs font-medium text-[var(--text-primary)] whitespace-nowrap">
                    <CheckCircle2
                      className="w-3.5 h-3.5 shrink-0 text-[var(--color-success)]"
                      aria-hidden="true"
                    />
                    <span>Sem impacto previsto</span>
                  </span>
                )}
              </div>
            )}
          </div>

          <div className="inline-flex items-center gap-2 text-xs sm:text-right shrink-0">
            <span className="text-[var(--text-muted)]">Status atual:</span>
            <span className={`inline-flex items-center gap-1.5 font-semibold ${infoStatus.classe}`}>
              <span className={`w-2 h-2 rounded-full ${infoStatus.ponto}`} aria-hidden="true" />
              {infoStatus.texto}
            </span>
          </div>
        </div>

        {/* Bloco de impacto logístico em tempo real */}
        <div className="mt-4 rounded-xl bg-[var(--bg-surface-muted)] border border-[var(--border-subtle)] p-4 space-y-3">
          <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-3">
            <div className="space-y-1.5">
              <div className="flex flex-wrap items-center gap-x-2 gap-y-1 text-xs sm:text-sm text-[var(--text-primary)]">
                <Users
                  className="w-4 h-4 shrink-0 text-[var(--color-primary)]"
                  aria-hidden="true"
                />
                <span className="font-mono tabular-nums font-semibold">{qtdTotal}</span>
                <span>{qtdTotal === 1 ? "matriculado" : "matriculados"}</span>
                <span className="text-[var(--text-muted)]" aria-hidden="true">
                  ·
                </span>
                <Bus
                  className="w-4 h-4 shrink-0 text-[var(--color-primary)]"
                  aria-hidden="true"
                />
                <span className="font-mono tabular-nums font-semibold">{qtdDeslocamento}</span>
                <span>em transporte intermunicipal</span>
              </div>

              <div className="flex items-start gap-2 text-xs sm:text-sm text-[var(--text-secondary)]">
                <ShieldCheck
                  className="w-4 h-4 shrink-0 text-[var(--color-primary)] mt-0.5"
                  aria-hidden="true"
                />
                <span>
                  <span className="font-semibold text-[var(--text-primary)]">Aula Única:</span>{" "}
                  <span className="font-mono tabular-nums font-semibold text-[var(--text-primary)]">
                    {qtdAulaUnica}
                  </span>{" "}
                  {qtdAulaUnica === 1
                    ? "estudante vem ao campus apenas para esta aula hoje"
                    : "estudantes vêm ao campus apenas para esta aula hoje"}
                </span>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-3 shrink-0">
              <div className="inline-flex items-center gap-2 px-3 py-2 rounded-lg bg-[var(--bg-surface)] border border-[var(--border-subtle)]">
                <Clock
                  className="w-4 h-4 text-[var(--color-primary)] shrink-0"
                  aria-hidden="true"
                />
                <span className="text-xs text-[var(--text-secondary)]">
                  Menor horário de embarque:
                </span>
                <span className="font-mono tabular-nums text-sm font-bold text-[var(--text-primary)]">
                  {menorEmbarque}
                </span>
              </div>

              <button
                type="button"
                onClick={() => handleToggleHorariosAlunos(sessao.id)}
                aria-expanded={expandido}
                aria-controls={`horarios-alunos-sessao-${sessao.id}`}
                className="min-h-[40px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs sm:text-sm font-semibold text-[var(--color-primary)] inline-flex items-center gap-1.5 whitespace-nowrap shrink-0 cursor-pointer transition-colors"
              >
                <span>
                  {expandido ? "Ocultar horários dos alunos" : "Ver horários dos alunos"}
                </span>
                {expandido ? (
                  <ChevronUp className="w-4 h-4 shrink-0" aria-hidden="true" />
                ) : (
                  <ChevronDown className="w-4 h-4 shrink-0" aria-hidden="true" />
                )}
              </button>
            </div>
          </div>

          {expandido && (
            <div
              id={`horarios-alunos-sessao-${sessao.id}`}
              className="pt-3 border-t border-[var(--border-subtle)]"
            >
              {carregandoAlunos ? (
                <div className="py-4 flex items-center gap-2 text-xs sm:text-sm text-[var(--text-secondary)]">
                  <Loader2 className="w-4 h-4 animate-spin text-[var(--color-primary)]" aria-hidden="true" />
                  <span>Carregando horários de deslocamento dos estudantes...</span>
                </div>
              ) : erroAlunos ? (
                <div className="py-3 px-3.5 rounded-lg border border-[var(--color-danger)] bg-[var(--color-danger-soft)] text-xs sm:text-sm text-[var(--text-primary)] flex items-center justify-between gap-3">
                  <span>{erroAlunos}</span>
                  <button
                    type="button"
                    onClick={() => buscarHorariosAlunosSessao(sessao.id)}
                    className="text-xs font-semibold text-[var(--color-danger)] underline whitespace-nowrap shrink-0 cursor-pointer"
                  >
                    Tentar novamente
                  </button>
                </div>
              ) : listaAlunos.length === 0 ? (
                <p className="py-2 text-xs sm:text-sm text-[var(--text-muted)]">
                  Nenhum estudante matriculado encontrado para esta turma.
                </p>
              ) : (
                <div className="rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] overflow-x-auto">
                  <table className="w-full text-left border-collapse">
                    <thead>
                      <tr className="bg-[var(--bg-surface-muted)] border-b border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-secondary)]">
                        <th className="py-2.5 px-3">Estudante</th>
                        <th className="py-2.5 px-3">Cidade</th>
                        <th className="py-2.5 px-3">Saída de casa</th>
                        <th className="py-2.5 px-3">Transporte</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-[var(--border-subtle)] text-xs sm:text-sm">
                      {listaAlunos.map((aluno) => (
                        <tr
                          key={aluno.perfilEstudanteId || aluno.usuarioId || aluno.nome}
                          className="hover:bg-[var(--bg-surface-hover)] transition-colors"
                        >
                          <td className="py-2.5 px-3 text-[var(--text-primary)] font-medium">
                            <div className="flex flex-wrap items-center gap-2">
                              <span>{aluno.nome || "Estudante"}</span>
                              {aluno.aulaUnicaHoje && (
                                <span className="inline-flex items-center px-2 py-0.5 rounded-md border border-[var(--color-warning)] bg-[var(--color-warning-soft)] text-[11px] font-semibold text-[var(--text-primary)] whitespace-nowrap">
                                  Aula única
                                </span>
                              )}
                            </div>
                          </td>
                          <td className="py-2.5 px-3 text-[var(--text-secondary)] whitespace-nowrap">
                            <span className="inline-flex items-center gap-1">
                              <MapPin className="w-3.5 h-3.5 text-[var(--text-muted)] shrink-0" aria-hidden="true" />
                              {aluno.cidadeResidencia || "Não informada"}
                            </span>
                          </td>
                          <td className="py-2.5 px-3 font-mono tabular-nums whitespace-nowrap">
                            <span className="font-semibold text-[var(--text-primary)]">
                              {formatarHoraCurta(aluno.horarioSaidaCasa)}
                            </span>
                            {aluno.tempoMedioDeslocamentoMin != null && (
                              <span className="ml-1.5 text-xs text-[var(--text-muted)]">
                                ({aluno.tempoMedioDeslocamentoMin} min)
                              </span>
                            )}
                          </td>
                          <td className="py-2.5 px-3 text-[var(--text-secondary)] whitespace-nowrap">
                            <span>
                              {aluno.meioTransporte ||
                                (aluno.utilizaTransporteIntermunicipal
                                  ? "Transporte intermunicipal"
                                  : "Deslocamento local")}
                            </span>
                            {aluno.utilizaTransporteIntermunicipal &&
                              aluno.meioTransporte &&
                              !String(aluno.meioTransporte)
                                .toLowerCase()
                                .includes("intermunicipal") && (
                                <span className="ml-1.5 text-xs font-medium text-[var(--color-primary)]">
                                  · Intermunicipal
                                </span>
                              )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}
        </div>

        {/* Campo de comentário docente */}
        <div className="mt-4">
          <label
            htmlFor={`comentario-sessao-${sessao.id}`}
            className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5"
          >
            Comentário docente para a turma (opcional)
          </label>
          <input
            id={`comentario-sessao-${sessao.id}`}
            type="text"
            value={comentariosPorSessao[sessao.id] ?? ""}
            onChange={(event) => handleAlterarComentario(sessao.id, event.target.value)}
            placeholder="Ex.: Atividade assíncrona disponível no Classroom ou sala alterada para Lab 02"
            maxLength={1000}
            className="w-full min-h-[42px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] text-sm text-[var(--text-primary)] bg-[var(--bg-surface)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)]"
          />
        </div>

        {/* Botões de ação 1-clique */}
        <div className="mt-4 flex flex-wrap items-center gap-2.5">
          <button
            type="button"
            disabled={processando}
            onClick={() => handleAlterarStatusSessao(sessao.id, "CONFIRMADA")}
            className="min-h-[42px] px-4 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center gap-2 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Check className="w-4 h-4 shrink-0" aria-hidden="true" />
            <span>Confirmar</span>
          </button>

          <button
            type="button"
            disabled={processando}
            onClick={() => handleAlterarStatusSessao(sessao.id, "NEGADA")}
            className="min-h-[42px] px-4 py-2 rounded-lg border border-[var(--color-danger)] bg-[var(--bg-surface)] hover:bg-[var(--color-danger-soft)] disabled:opacity-60 text-[var(--color-danger)] text-sm font-semibold inline-flex items-center gap-2 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <XCircle className="w-4 h-4 shrink-0" aria-hidden="true" />
            <span>Negar</span>
          </button>

          <button
            type="button"
            disabled={processando}
            onClick={() => handleAlterarStatusSessao(sessao.id, "ASSINCRONA")}
            className="min-h-[42px] px-4 py-2 rounded-lg border border-[var(--agenda-cat-aula-assincrona)] bg-[var(--bg-surface)] hover:bg-[var(--agenda-cat-aula-assincrona-soft)] disabled:opacity-60 text-[var(--agenda-cat-aula-assincrona-text)] text-sm font-semibold inline-flex items-center gap-2 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Laptop className="w-4 h-4 shrink-0" aria-hidden="true" />
            <span>Assíncrona</span>
          </button>

          {processando && (
            <span className="text-xs text-[var(--text-muted)]">Atualizando status...</span>
          )}
        </div>
      </article>
    );
  }

  return (
    <section className="space-y-8" aria-label="Painel docente do dia">
      {/* Barra superior de filtros */}
      <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
        {filtrosCursoDisponiveis.length > 1 ? (
          <div
            role="tablist"
            aria-label="Filtrar por curso"
            className="inline-flex items-center p-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] self-start"
          >
            {filtrosCursoDisponiveis.map((item) => {
              const ativo = filtroCurso === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  role="tab"
                  aria-selected={ativo}
                  onClick={() => handleSelecionarFiltroCurso(item.id)}
                  className={`min-h-[40px] px-4 py-1.5 rounded-lg text-sm font-medium transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer ${
                    ativo
                      ? "bg-[var(--color-primary)] text-[var(--text-on-primary)] font-semibold"
                      : "text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
                  }`}
                >
                  {item.rotulo}
                </button>
              );
            })}
          </div>
        ) : filtrosCursoDisponiveis.length === 1 ? (
          <div className="inline-flex items-center gap-2 px-3.5 py-2 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] self-start">
            <span className="w-2 h-2 rounded-full bg-[var(--color-primary)]" aria-hidden="true" />
            <span className="text-sm font-semibold text-[var(--text-primary)]">
              {filtrosCursoDisponiveis[0].rotulo}
            </span>
          </div>
        ) : (
          <div />
        )}

        <div className="flex items-center gap-2.5">
          <label htmlFor="docente-data-dia" className="text-xs font-medium text-[var(--text-muted)]">
            Data
          </label>
          <input
            id="docente-data-dia"
            type="date"
            value={dataReferencia}
            onChange={handleAlterarData}
            className="min-h-[40px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm font-mono tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)]"
          />
          <button
            type="button"
            onClick={handleAtualizarManual}
            disabled={carregando}
            className="min-h-[40px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-60 text-sm font-medium text-[var(--text-primary)] inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer transition-colors"
          >
            <RefreshCw
              className={`w-4 h-4 shrink-0 ${carregando ? "animate-spin" : ""}`}
              aria-hidden="true"
            />
            <span>Atualizar</span>
          </button>
        </div>
      </div>

      {avisoOperacao && (
        <div
          role="status"
          className="rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center gap-2.5"
        >
          <CheckCircle2 className="w-4 h-4 shrink-0 text-[var(--color-success)]" aria-hidden="true" />
          <span>{avisoOperacao}</span>
        </div>
      )}

      {(erroCarga || erroOperacao) && (
        <div
          role="alert"
          className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center justify-between gap-3"
        >
          <div className="flex items-center gap-2.5">
            <AlertCircle className="w-4 h-4 shrink-0 text-[var(--color-danger)]" aria-hidden="true" />
            <span>{erroOperacao || erroCarga}</span>
          </div>
          {erroCarga && (
            <button
              type="button"
              onClick={handleAtualizarManual}
              className="text-xs font-semibold text-[var(--color-danger)] underline whitespace-nowrap shrink-0 cursor-pointer"
            >
              Tentar novamente
            </button>
          )}
        </div>
      )}

      {/* Card(s) de Ação Imediata */}
      <div className="space-y-4">
        <div className="flex items-baseline justify-between gap-4">
          <div>
            <h2 className="text-lg font-bold text-[var(--text-primary)]">Ação Imediata</h2>
            <p className="text-sm text-[var(--text-muted)]">
              Confirme, negue ou converta em assíncrona as suas sessões previstas para{" "}
              <span className="font-mono tabular-nums text-[var(--text-primary)]">
                {dataReferencia}
              </span>
              .
            </p>
          </div>
          <span className="text-xs text-[var(--text-muted)] font-mono tabular-nums whitespace-nowrap">
            {sessoesFiltradas.length} sessão(ões)
          </span>
        </div>

        {carregando ? (
          <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-6 space-y-4 animate-pulse">
            <div className="h-4 w-48 bg-[var(--bg-surface-muted)] rounded" />
            <div className="h-6 w-72 bg-[var(--bg-surface-muted)] rounded" />
            <div className="h-12 w-full bg-[var(--bg-surface-muted)] rounded-lg" />
            <div className="flex gap-2">
              <div className="h-10 w-28 bg-[var(--bg-surface-muted)] rounded-lg" />
              <div className="h-10 w-24 bg-[var(--bg-surface-muted)] rounded-lg" />
              <div className="h-10 w-28 bg-[var(--bg-surface-muted)] rounded-lg" />
            </div>
          </div>
        ) : sessoesFiltradas.length === 0 ? (
          <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-8 text-center">
            <p className="text-sm font-medium text-[var(--text-primary)]">
              Nenhuma aula sua prevista para esta data.
            </p>
            <p className="mt-1 text-xs text-[var(--text-muted)]">
              Selecione outro dia para visualizar as suas sessões agendadas.
            </p>
          </div>
        ) : (
          <div className="space-y-4">
            {sessoesFiltradas.map((sessao) => renderizarCardAcaoImediata(sessao))}
          </div>
        )}
      </div>

      {/* Grid "Minhas Turmas" */}
      <div className="space-y-4">
        <div className="flex items-baseline justify-between gap-4">
          <div>
            <h2 className="text-lg font-bold text-[var(--text-primary)]">Minhas Turmas</h2>
            <p className="text-sm text-[var(--text-muted)]">
              Ofertas ativas sob sua responsabilidade docente.
            </p>
          </div>
          <span className="text-xs text-[var(--text-muted)] font-mono tabular-nums whitespace-nowrap">
            {ofertasFiltradas.length} turma(s)
          </span>
        </div>

        {carregando ? (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {[1, 2].map((idx) => (
              <div
                key={idx}
                className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 space-y-3 animate-pulse"
              >
                <div className="h-3.5 w-24 bg-[var(--bg-surface-muted)] rounded" />
                <div className="h-5 w-48 bg-[var(--bg-surface-muted)] rounded" />
                <div className="h-4 w-36 bg-[var(--bg-surface-muted)] rounded" />
              </div>
            ))}
          </div>
        ) : ofertasFiltradas.length === 0 ? (
          <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-6 text-sm text-[var(--text-muted)]">
            Nenhuma turma ativa vinculada ao seu perfil docente.
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {ofertasFiltradas.map((oferta) => {
              const curso = mapaCursos.get(oferta.curso_id);
              const disciplina = mapaDisciplinas.get(oferta.disciplina_id);
              const sessoesDaOfertaHoje = sessoes.filter(
                (s) => s.oferta_disciplina_id === oferta.id
              );

              return (
                <div
                  key={oferta.id}
                  className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 flex flex-col justify-between gap-3 shadow-[var(--shadow-surface)]"
                >
                  <div>
                    <div className="flex items-center gap-2 text-xs text-[var(--text-muted)]">
                      <span className="font-semibold text-[var(--color-primary)]">
                        {curso?.sigla || `Curso #${oferta.curso_id}`}
                      </span>
                      <span aria-hidden="true">·</span>
                      <span className="font-mono tabular-nums">
                        Diário {oferta.diario_suap}
                      </span>
                    </div>

                    <h3 className="mt-1.5 text-base font-semibold text-[var(--text-primary)]">
                      {disciplina
                        ? `${disciplina.sigla} — ${disciplina.nome}`
                        : oferta.codigo_oferta || `Oferta #${oferta.id}`}
                    </h3>
                  </div>

                  <div className="pt-3 border-t border-[var(--border-subtle)] flex items-center justify-between text-xs text-[var(--text-muted)]">
                    <span>{oferta.sala_padrao ? `Sala ${oferta.sala_padrao}` : "Sala a definir"}</span>
                    <span className="inline-flex items-center gap-1 font-mono tabular-nums">
                      <Users className="w-3.5 h-3.5 text-[var(--text-muted)]" aria-hidden="true" />
                      {oferta.vagas_totais ?? 40} vagas
                    </span>
                  </div>

                  <div className="text-xs text-[var(--text-muted)]">
                    {sessoesDaOfertaHoje.length > 0 ? (
                      <span>
                        Hoje:{" "}
                        <span className="font-medium text-[var(--text-primary)]">
                          {sessoesDaOfertaHoje
                            .map((s) => ROTULOS_STATUS[s.status]?.texto || "Agendada")
                            .join(", ")}
                        </span>
                      </span>
                    ) : (
                      <span>Sem sessão agendada na data selecionada</span>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </section>
  );
}
