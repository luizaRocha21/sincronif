import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  Check,
  CheckCircle2,
  Clock,
  Laptop,
  RefreshCw,
  ShieldCheck,
  Users,
  XCircle,
} from "lucide-react";
import {
  alterarStatusSessaoAula,
  listarAlertasDeslocamento,
  listarCursos,
  listarDisciplinas,
  listarFaixasHorario,
  listarOfertasDisciplina,
  listarSessoesAula,
} from "../services/api.js";

const FILTROS_CURSO = [
  { id: "TODOS", rotulo: "Todos os Cursos" },
  { id: "ADS", rotulo: "ADS" },
  { id: "MIND", rotulo: "MIND" },
];

const ROTULOS_STATUS = {
  PENDENTE: { texto: "Pendente", classe: "text-amber-700" },
  CONFIRMADA: { texto: "Confirmada", classe: "text-[#1B5E3A]" },
  NEGADA: { texto: "Negada", classe: "text-red-700" },
  ASSINCRONA: { texto: "Assíncrona", classe: "text-slate-700" },
  CANCELADA_DOCENTE: { texto: "Cancelada pelo docente", classe: "text-red-700" },
  CANCELADA_INSTITUCIONAL: { texto: "Cancelada institucionalmente", classe: "text-red-700" },
  REPOSICAO: { texto: "Reposição", classe: "text-[#1B5E3A]" },
  ANTECIPACAO: { texto: "Antecipação", classe: "text-[#1B5E3A]" },
  LIBERADA_ACORDO: { texto: "Liberada por acordo", classe: "text-slate-600" },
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

/**
 * Painel operacional diário do docente (multi-curso ADS / MIND).
 * Inclui filtro superior, Card de Ação Imediata com selo anônimo LGPD de Aula Única
 * e menor embarque, comentário docente, botões 1-clique [Confirmar], [Negar], [Assíncrona]
 * e grid "Minhas Turmas".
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
        listarOfertasDisciplina({ size: 100 }),
        listarSessoesAula({ dataAula: dataReferencia, size: 100 }),
        listarAlertasDeslocamento({ dataReferencia, size: 100 }),
      ]);

      setCursos(Array.isArray(cursosResp?.content) ? cursosResp.content : []);
      setDisciplinas(Array.isArray(disciplinasResp?.content) ? disciplinasResp.content : []);
      setFaixas(Array.isArray(faixasResp?.content) ? faixasResp.content : []);
      setOfertas(Array.isArray(ofertasResp?.content) ? ofertasResp.content : []);
      const listaSessoes = Array.isArray(sessoesResp?.content) ? sessoesResp.content : [];
      setSessoes(listaSessoes);
      setAlertas(Array.isArray(alertasResp?.content) ? alertasResp.content : []);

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

  const correspondeAoFiltroCurso = useCallback(
    (cursoId) => {
      if (filtroCurso === "TODOS") {
        return true;
      }
      const curso = mapaCursos.get(cursoId);
      const sigla = (curso?.sigla || "").toUpperCase();
      return sigla === filtroCurso;
    },
    [filtroCurso, mapaCursos]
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

  function handleSelecionarFiltroCurso(novoFiltro) {
    setFiltroCurso(novoFiltro);
  }

  function handleAlterarData(event) {
    setDataReferencia(event.target.value);
    setAvisoOperacao("");
    setErroOperacao("");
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

      const sessaoAtualizada = resposta?.sessao;
      if (sessaoAtualizada) {
        setSessoes((anterior) =>
          anterior.map((item) =>
            item.id === sessaoAtualizada.id ? sessaoAtualizada : item
          )
        );
      }

      if (Array.isArray(resposta?.alertas_atualizados) && resposta.alertas_atualizados.length > 0) {
        setAlertas((anterior) => {
          const mapa = new Map(anterior.map((a) => [a.sessao_aula_id, a]));
          resposta.alertas_atualizados.forEach((a) => mapa.set(a.sessao_aula_id, a));
          return Array.from(mapa.values());
        });
      }

      const rotulo = ROTULOS_STATUS[novoStatus]?.texto || novoStatus;
      const detalheCascata = resposta?.recalculo_cascata_executado
        ? ` Recálculo em cascata RF12 atualizou ${resposta.total_alertas_atualizados_no_dia} alerta(s) do dia.`
        : "";
      setAvisoOperacao(`Sessão #${sessaoId} marcada como ${rotulo}.${detalheCascata}`);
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

    const qtdAulaUnica = alerta?.qtd_alunos_aula_unica ?? 0;
    const qtdDeslocamento = alerta?.qtd_alunos_deslocamento ?? 0;
    const menorEmbarque = formatarHoraCurta(
      alerta?.menor_saida_aula_unica || alerta?.menor_horario_saida
    );
    const infoStatus = ROTULOS_STATUS[sessao.status] || {
      texto: sessao.status,
      classe: "text-slate-700",
    };
    const processando = sessaoEmAtualizacaoId === sessao.id;

    return (
      <article
        key={sessao.id}
        className="bg-white border border-slate-200 rounded-xl p-5 sm:p-6"
      >
        <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-3 pb-4 border-b border-slate-100">
          <div>
            <div className="flex flex-wrap items-center gap-2 text-xs text-slate-600">
              <span className="font-semibold text-[#1B5E3A]">{siglaCurso}</span>
              <span aria-hidden="true">·</span>
              <span>{nomeCurso}</span>
              <span aria-hidden="true">·</span>
              <span className="font-mono tabular-nums text-slate-800">
                {horarioTexto}
              </span>
              {sessao.sala_utilizada && (
                <>
                  <span aria-hidden="true">·</span>
                  <span>Sala {sessao.sala_utilizada}</span>
                </>
              )}
            </div>
            <h3 className="mt-1.5 text-lg font-semibold text-slate-900">
              {tituloDisciplina}
            </h3>
          </div>

          <div className="text-xs sm:text-right shrink-0">
            <span className="text-slate-500">Status atual: </span>
            <span className={`font-semibold ${infoStatus.classe}`}>
              {infoStatus.texto}
            </span>
          </div>
        </div>

        {/* Selo anônimo LGPD: somente contagens agregadas e menor embarque */}
        <div className="mt-4 py-3 px-4 rounded-lg bg-[#F7F9F8] border border-slate-200/80 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div className="flex items-start gap-2.5">
            <ShieldCheck
              className="w-4 h-4 shrink-0 text-[#1B5E3A] mt-0.5"
              aria-hidden="true"
            />
            <div className="text-xs sm:text-sm text-slate-700">
              <span className="font-semibold text-slate-900">
                Aula Única (dados anônimos LGPD):
              </span>{" "}
              <span className="font-mono tabular-nums font-semibold text-slate-900">
                {qtdAulaUnica}
              </span>{" "}
              estudante(s) têm apenas esta aula hoje{" "}
              <span className="text-slate-500">
                (<span className="font-mono tabular-nums">{qtdDeslocamento}</span> em
                deslocamento)
              </span>
            </div>
          </div>

          <div className="flex items-center gap-1.5 text-xs sm:text-sm text-slate-700 shrink-0">
            <Clock className="w-4 h-4 text-slate-500 shrink-0" aria-hidden="true" />
            <span>Menor embarque:</span>
            <span className="font-mono tabular-nums font-semibold text-slate-900">
              {menorEmbarque}
            </span>
          </div>
        </div>

        {/* Campo de comentário docente */}
        <div className="mt-4">
          <label
            htmlFor={`comentario-sessao-${sessao.id}`}
            className="block text-xs font-medium text-slate-700 mb-1.5"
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
            className="w-full min-h-[42px] px-3.5 py-2 rounded-lg border border-slate-300 text-sm text-slate-900 bg-white focus:outline-none focus:border-[#1B5E3A] focus:ring-2 focus:ring-[#1B5E3A]/20"
          />
        </div>

        {/* Botões de ação 1-clique */}
        <div className="mt-4 flex flex-wrap items-center gap-2.5">
          <button
            type="button"
            disabled={processando}
            onClick={() => handleAlterarStatusSessao(sessao.id, "CONFIRMADA")}
            className="min-h-[42px] px-4 py-2 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] disabled:opacity-60 text-white text-sm font-semibold inline-flex items-center gap-2 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Check className="w-4 h-4 shrink-0" aria-hidden="true" />
            <span>Confirmar</span>
          </button>

          <button
            type="button"
            disabled={processando}
            onClick={() => handleAlterarStatusSessao(sessao.id, "NEGADA")}
            className="min-h-[42px] px-4 py-2 rounded-lg border border-red-300 bg-white hover:bg-red-50 disabled:opacity-60 text-red-700 text-sm font-semibold inline-flex items-center gap-2 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <XCircle className="w-4 h-4 shrink-0" aria-hidden="true" />
            <span>Negar</span>
          </button>

          <button
            type="button"
            disabled={processando}
            onClick={() => handleAlterarStatusSessao(sessao.id, "ASSINCRONA")}
            className="min-h-[42px] px-4 py-2 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 disabled:opacity-60 text-slate-800 text-sm font-semibold inline-flex items-center gap-2 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Laptop className="w-4 h-4 shrink-0" aria-hidden="true" />
            <span>Assíncrona</span>
          </button>

          {processando && (
            <span className="text-xs text-slate-500">Atualizando status...</span>
          )}
        </div>
      </article>
    );
  }

  return (
    <section className="space-y-8" aria-label="Painel docente do dia">
      {/* Barra superior de filtros */}
      <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
        <div
          role="tablist"
          aria-label="Filtrar por curso"
          className="inline-flex items-center p-1 rounded-lg bg-slate-200/70 self-start"
        >
          {FILTROS_CURSO.map((item) => {
            const ativo = filtroCurso === item.id;
            return (
              <button
                key={item.id}
                type="button"
                role="tab"
                aria-selected={ativo}
                onClick={() => handleSelecionarFiltroCurso(item.id)}
                className={`min-h-[40px] px-4 py-1.5 rounded-md text-sm font-medium transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer ${
                  ativo
                    ? "bg-white text-slate-900 shadow-xs"
                    : "text-slate-600 hover:text-slate-900"
                }`}
              >
                {item.rotulo}
              </button>
            );
          })}
        </div>

        <div className="flex items-center gap-2.5">
          <label htmlFor="docente-data-dia" className="text-xs font-medium text-slate-600">
            Data
          </label>
          <input
            id="docente-data-dia"
            type="date"
            value={dataReferencia}
            onChange={handleAlterarData}
            className="min-h-[40px] px-3 py-1.5 rounded-lg border border-slate-300 bg-white text-sm font-mono tabular-nums text-slate-900 focus:outline-none focus:border-[#1B5E3A]"
          />
          <button
            type="button"
            onClick={handleAtualizarManual}
            disabled={carregando}
            className="min-h-[40px] px-3.5 py-2 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 disabled:opacity-60 text-sm font-medium text-slate-700 inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer"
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
          className="rounded-lg border border-[#1B5E3A]/30 bg-[#EEF5F1] px-4 py-3 text-sm text-[#14482C] flex items-center gap-2.5"
        >
          <CheckCircle2 className="w-4 h-4 shrink-0 text-[#1B5E3A]" aria-hidden="true" />
          <span>{avisoOperacao}</span>
        </div>
      )}

      {(erroCarga || erroOperacao) && (
        <div
          role="alert"
          className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800 flex items-center justify-between gap-3"
        >
          <div className="flex items-center gap-2.5">
            <AlertCircle className="w-4 h-4 shrink-0 text-red-600" aria-hidden="true" />
            <span>{erroOperacao || erroCarga}</span>
          </div>
          {erroCarga && (
            <button
              type="button"
              onClick={handleAtualizarManual}
              className="text-xs font-semibold text-red-800 underline whitespace-nowrap shrink-0 cursor-pointer"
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
            <h2 className="text-lg font-bold text-slate-900">Ação Imediata</h2>
            <p className="text-sm text-slate-600">
              Confirme, negue ou converta em assíncrona as sessões previstas para{" "}
              <span className="font-mono tabular-nums text-slate-800">
                {dataReferencia}
              </span>
              .
            </p>
          </div>
          <span className="text-xs text-slate-500 font-mono tabular-nums whitespace-nowrap">
            {sessoesFiltradas.length} sessão(ões)
          </span>
        </div>

        {carregando ? (
          <div className="bg-white border border-slate-200 rounded-xl p-6 space-y-4 animate-pulse">
            <div className="h-4 w-48 bg-slate-200 rounded" />
            <div className="h-6 w-72 bg-slate-200 rounded" />
            <div className="h-12 w-full bg-slate-100 rounded-lg" />
            <div className="flex gap-2">
              <div className="h-10 w-28 bg-slate-200 rounded-lg" />
              <div className="h-10 w-24 bg-slate-200 rounded-lg" />
              <div className="h-10 w-28 bg-slate-200 rounded-lg" />
            </div>
          </div>
        ) : sessoesFiltradas.length === 0 ? (
          <div className="bg-white border border-slate-200 rounded-xl p-8 text-center">
            <p className="text-sm font-medium text-slate-800">
              Nenhuma sessão de aula encontrada para esta data e filtro de curso.
            </p>
            <p className="mt-1 text-xs text-slate-500">
              Altere a data selecionada ou gere as sessões da oferta no backend para
              visualizar os cartões de confirmação.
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
            <h2 className="text-lg font-bold text-slate-900">Minhas Turmas</h2>
            <p className="text-sm text-slate-600">
              Ofertas ativas sob sua atuação docente no filtro selecionado.
            </p>
          </div>
          <span className="text-xs text-slate-500 font-mono tabular-nums whitespace-nowrap">
            {ofertasFiltradas.length} turma(s)
          </span>
        </div>

        {carregando ? (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {[1, 2, 3].map((idx) => (
              <div
                key={idx}
                className="bg-white border border-slate-200 rounded-xl p-5 space-y-3 animate-pulse"
              >
                <div className="h-3.5 w-24 bg-slate-200 rounded" />
                <div className="h-5 w-48 bg-slate-200 rounded" />
                <div className="h-4 w-36 bg-slate-100 rounded" />
              </div>
            ))}
          </div>
        ) : ofertasFiltradas.length === 0 ? (
          <div className="bg-white border border-slate-200 rounded-xl p-6 text-sm text-slate-600">
            Nenhuma turma cadastrada para o filtro de curso selecionado.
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
                  className="bg-white border border-slate-200 rounded-xl p-5 flex flex-col justify-between gap-3"
                >
                  <div>
                    <div className="flex items-center gap-2 text-xs text-slate-500">
                      <span className="font-semibold text-[#1B5E3A]">
                        {curso?.sigla || `Curso #${oferta.curso_id}`}
                      </span>
                      <span aria-hidden="true">·</span>
                      <span className="font-mono tabular-nums">
                        Diário {oferta.diario_suap}
                      </span>
                    </div>

                    <h3 className="mt-1.5 text-base font-semibold text-slate-900">
                      {disciplina
                        ? `${disciplina.sigla} — ${disciplina.nome}`
                        : oferta.codigo_oferta || `Oferta #${oferta.id}`}
                    </h3>
                  </div>

                  <div className="pt-3 border-t border-slate-100 flex items-center justify-between text-xs text-slate-600">
                    <span>{oferta.sala_padrao ? `Sala ${oferta.sala_padrao}` : "Sala a definir"}</span>
                    <span className="inline-flex items-center gap-1 font-mono tabular-nums">
                      <Users className="w-3.5 h-3.5 text-slate-400" aria-hidden="true" />
                      {oferta.vagas_totais ?? 40} vagas
                    </span>
                  </div>

                  <div className="text-xs text-slate-500">
                    {sessoesDaOfertaHoje.length > 0 ? (
                      <span>
                        Hoje:{" "}
                        <span className="font-medium text-slate-800">
                          {sessoesDaOfertaHoje
                            .map((s) => ROTULOS_STATUS[s.status]?.texto || s.status)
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
