import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  AlertTriangle,
  Bus,
  Calendar,
  CheckCircle2,
  Clock,
  Loader2,
  MessageSquarePlus,
  Save,
  Sparkles,
  Users,
  X,
} from "lucide-react";
import {
  abrirMediacaoDocente,
  atualizarProvaDocente,
  criarProvaDocente,
  listarCursos,
  listarDisciplinas,
  listarFaixasHorario,
  listarMinhasOfertasDisciplina,
  sanitizarMensagemErro,
  sugerirMelhoresDiasProva,
} from "../services/api.js";

const TIPOS_AVALIACAO = [
  { valor: "PROVA_PRESENCIAL", rotulo: "Prova", prefixoTitulo: "Prova" },
  { valor: "APRESENTACAO", rotulo: "Apresentação", prefixoTitulo: "Apresentação" },
  { valor: "SEMINARIO", rotulo: "Seminário", prefixoTitulo: "Seminário" },
  { valor: "ENTREGA_TRABALHO", rotulo: "Entrega", prefixoTitulo: "Entrega" },
];

const OPCOES_EXTENSAO_MINUTOS = [15, 30, 45];

const ROTULOS_DIA_SEMANA_CURTO = {
  SEGUNDA: "Seg",
  TERCA: "Ter",
  QUARTA: "Qua",
  QUINTA: "Qui",
  SEXTA: "Sex",
  SABADO: "Sáb",
  DOMINGO: "Dom",
};

function extrairLista(resposta) {
  if (Array.isArray(resposta)) {
    return resposta;
  }
  if (Array.isArray(resposta?.content)) {
    return resposta.content;
  }
  return [];
}

function formatarDataBr(dataIso) {
  if (!dataIso) {
    return "--/--/----";
  }
  const partes = String(dataIso).slice(0, 10).split("-");
  if (partes.length !== 3) {
    return String(dataIso);
  }
  return `${partes[2]}/${partes[1]}/${partes[0]}`;
}

function formatarHoraCurta(valor) {
  if (!valor) {
    return "";
  }
  return String(valor).slice(0, 5);
}

function obterHojeIsoLocal() {
  const agora = new Date();
  const ano = agora.getFullYear();
  const mes = String(agora.getMonth() + 1).padStart(2, "0");
  const dia = String(agora.getDate()).padStart(2, "0");
  return `${ano}-${mes}-${dia}`;
}

function resolverTipoInicialEdicao(prova) {
  if (!prova) {
    return "PROVA_PRESENCIAL";
  }
  const tipoRaw = String(prova.tipoEvento || prova.tipo_evento || "PROVA_PRESENCIAL").toUpperCase();
  const tituloRaw = String(prova.titulo || "");
  if (tipoRaw === "SEMINARIO" && /apresenta[çc][ãa]o/i.test(tituloRaw)) {
    return "APRESENTACAO";
  }
  if (TIPOS_AVALIACAO.some((item) => item.valor === tipoRaw)) {
    return tipoRaw;
  }
  return "PROVA_PRESENCIAL";
}

function gerarSugestaoTitulo(tipoValor, oferta) {
  const cfgTipo =
    TIPOS_AVALIACAO.find((t) => t.valor === tipoValor) || TIPOS_AVALIACAO[0];
  if (!oferta) {
    return cfgTipo.prefixoTitulo;
  }
  const nomeBase = oferta.nomeDisciplina || oferta.codigoDisciplina || "";
  return nomeBase ? `${cfgTipo.prefixoTitulo} — ${nomeBase}` : cfgTipo.prefixoTitulo;
}

function normalizarErrosCampos(fields) {
  if (!fields || typeof fields !== "object") {
    return {};
  }
  const mapa = {
    oferta_disciplina_id: "ofertaDisciplinaId",
    tipo_evento: "tipoEvento",
    data_evento: "dataEvento",
    faixa_horario_id: "faixaHorarioId",
    local_evento: "localEvento",
    minutos_extensao_prova: "minutosExtensaoProva",
  };
  const out = {};
  Object.entries(fields).forEach(([chave, mensagem]) => {
    const camel = mapa[chave] || chave;
    out[chave] = mensagem;
    out[camel] = mensagem;
  });
  return out;
}

function inferirTipoMediacaoParaConflito(conflito, impactaOutrosHorarios) {
  const tipo = String(conflito?.tipoConflito || "").toUpperCase();
  if (tipo === "EXTENSAO_HORARIO_AULA_SEGUINTE" || impactaOutrosHorarios) {
    return "EXTENSAO_HORARIO";
  }
  if (tipo === "SOBRECARGA_PROVAS_MESMO_DIA") {
    return "CONFLITO_MESMO_DIA";
  }
  return "REMARCAR_PROVA";
}

/**
 * Modal inteligente de Marcação e Edição de Provas / Avaliações Docentes.
 * Integra o motor de cálculo do melhor dia (`GET /docente/provas/sugestoes`),
 * o CRUD exclusivo docente (`/docente/provas`) e abertura direta de mediação
 * professor -> professor (`POST /negociacoes-conflito`) quando houver conflito com colegas.
 */
export default function ModalMarcarProvaDocente({
  aberto = false,
  provaEdicao = null,
  dataInicial = "",
  onFechar,
  onProvaSalva,
  onAbrirMediacao,
}) {
  const ehEdicao = Boolean(provaEdicao?.id);

  const [carregandoCatalogos, setCarregandoCatalogos] = useState(false);
  const [ofertas, setOfertas] = useState([]);
  const [disciplinas, setDisciplinas] = useState([]);
  const [cursos, setCursos] = useState([]);
  const [faixas, setFaixas] = useState([]);

  // Campos do formulário
  const [ofertaDisciplinaId, setOfertaDisciplinaId] = useState("");
  const [tipoEvento, setTipoEvento] = useState("PROVA_PRESENCIAL");
  const [titulo, setTitulo] = useState("");
  const [tituloEditadoManual, setTituloEditadoManual] = useState(false);
  const [dataEvento, setDataEvento] = useState("");
  const [faixaHorarioId, setFaixaHorarioId] = useState("");
  const [localEvento, setLocalEvento] = useState("");
  const [descricao, setDescricao] = useState("");
  const [impactaOutrosHorarios, setImpactaOutrosHorarios] = useState(false);
  const [minutosExtensaoProva, setMinutosExtensaoProva] = useState(30);

  // Motor de sugestões
  const [buscandoSugestoes, setBuscandoSugestoes] = useState(false);
  const [respostaSugestoes, setRespostaSugestoes] = useState(null);
  const [erroSugestoes, setErroSugestoes] = useState("");
  const [sugestaoSelecionadaChave, setSugestaoSelecionadaChave] = useState("");

  // Salvamento e mediação direta
  const [salvando, setSalvando] = useState(false);
  const [abrindoMediacaoChave, setAbrindoMediacaoChave] = useState("");
  const [errosCampos, setErrosCampos] = useState({});
  const [erroGeral, setErroGeral] = useState("");
  const [avisoSucesso, setAvisoSucesso] = useState("");
  const [resultadoSalvo, setResultadoSalvo] = useState(null);

  const mapaDisciplinas = useMemo(() => {
    const mapa = new Map();
    disciplinas.forEach((d) => mapa.set(String(d.id), d));
    return mapa;
  }, [disciplinas]);

  const mapaCursos = useMemo(() => {
    const mapa = new Map();
    cursos.forEach((c) => mapa.set(String(c.id), c));
    return mapa;
  }, [cursos]);

  const ofertasEnriquecidas = useMemo(() => {
    return ofertas
      .filter((o) => o?.ativa !== false)
      .map((oferta) => {
        const disc = mapaDisciplinas.get(String(oferta.disciplina_id ?? oferta.disciplinaId));
        const curso = mapaCursos.get(String(oferta.curso_id ?? oferta.cursoId));
        const codigoDisciplina =
          disc?.codigo || disc?.sigla || oferta.codigo_oferta || oferta.codigoOferta || `Oferta #${oferta.id}`;
        const nomeDisciplina =
          disc?.nome || oferta.disciplinaNome || oferta.disciplina_nome || "Disciplina";
        const cursoSigla = curso?.sigla || oferta.cursoSigla || "";
        return {
          ...oferta,
          codigoDisciplina,
          nomeDisciplina,
          cursoSigla,
          rotuloDropdown: cursoSigla
            ? `${codigoDisciplina} — ${nomeDisciplina} (${cursoSigla})`
            : `${codigoDisciplina} — ${nomeDisciplina}`,
        };
      });
  }, [ofertas, mapaDisciplinas, mapaCursos]);

  const ofertaSelecionada = useMemo(() => {
    return (
      ofertasEnriquecidas.find(
        (o) => String(o.id) === String(ofertaDisciplinaId)
      ) || null
    );
  }, [ofertasEnriquecidas, ofertaDisciplinaId]);

  const faixasOrdenadas = useMemo(() => {
    const oficiaisNoturnas = new Set(["N12", "N34", "N56"]);
    const filtradas = faixas.filter((f) => {
      if (f?.ativa === false) {
        return false;
      }
      const qtd = f?.quantidadeTempos ?? f?.quantidade_tempos;
      if (qtd != null && Number(qtd) > 2) {
        return false;
      }
      return true;
    });
    return [...filtradas].sort((a, b) => {
      const codA = String(a?.codigoSuap || a?.codigo || "").toUpperCase();
      const codB = String(b?.codigoSuap || b?.codigo || "").toUpperCase();
      const prioA = oficiaisNoturnas.has(codA) ? 0 : 1;
      const prioB = oficiaisNoturnas.has(codB) ? 0 : 1;
      if (prioA !== prioB) {
        return prioA - prioB;
      }
      return Number(a?.ordem ?? 99) - Number(b?.ordem ?? 99);
    });
  }, [faixas]);

  const carregarCatalogosModal = useCallback(async () => {
    setCarregandoCatalogos(true);
    try {
      const [ofertasResp, discResp, cursosResp, faixasResp] = await Promise.allSettled([
        listarMinhasOfertasDisciplina(),
        listarDisciplinas({ size: 100 }),
        listarCursos({ size: 50 }),
        listarFaixasHorario({ size: 50 }),
      ]);

      const listaOfertas =
        ofertasResp.status === "fulfilled" ? extrairLista(ofertasResp.value) : [];
      setOfertas(listaOfertas);
      if (discResp.status === "fulfilled") {
        setDisciplinas(extrairLista(discResp.value));
      }
      if (cursosResp.status === "fulfilled") {
        setCursos(extrairLista(cursosResp.value));
      }
      if (faixasResp.status === "fulfilled") {
        setFaixas(extrairLista(faixasResp.value));
      }

      if (!provaEdicao?.id && listaOfertas.length > 0) {
        setOfertaDisciplinaId((atual) =>
          atual && listaOfertas.some((o) => String(o.id) === String(atual))
            ? atual
            : String(listaOfertas[0].id)
        );
      }
    } catch (erro) {
      setErroGeral(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível carregar suas turmas no momento."
        )
      );
    } finally {
      setCarregandoCatalogos(false);
    }
  }, [provaEdicao?.id]);

  // Inicializa ou reseta estado sempre que o modal abrir
  useEffect(() => {
    if (!aberto) {
      return;
    }

    setErroGeral("");
    setErroSugestoes("");
    setAvisoSucesso("");
    setErrosCampos({});
    setRespostaSugestoes(null);
    setSugestaoSelecionadaChave("");
    setResultadoSalvo(null);

    if (provaEdicao?.id) {
      const ofertaId =
        provaEdicao.ofertaDisciplinaId ?? provaEdicao.oferta_disciplina_id ?? "";
      const tipoInicial = resolverTipoInicialEdicao(provaEdicao);
      const extMin = Number(
        provaEdicao.minutosExtensaoProva ?? provaEdicao.minutos_extensao_prova ?? 0
      );
      const impacta = Boolean(
        provaEdicao.impactaOutrosHorarios ??
          provaEdicao.impacta_outros_horarios ??
          extMin > 0
      );
      setOfertaDisciplinaId(ofertaId ? String(ofertaId) : "");
      setTipoEvento(tipoInicial);
      setTitulo(provaEdicao.titulo || "");
      setTituloEditadoManual(true);
      setDataEvento(
        String(provaEdicao.dataEvento || provaEdicao.data_evento || "").slice(0, 10)
      );
      setFaixaHorarioId(
        provaEdicao.faixaHorarioId ?? provaEdicao.faixa_horario_id
          ? String(provaEdicao.faixaHorarioId ?? provaEdicao.faixa_horario_id)
          : ""
      );
      setLocalEvento(provaEdicao.localEvento || provaEdicao.local_evento || "");
      setDescricao(provaEdicao.descricao || "");
      setImpactaOutrosHorarios(impacta);
      setMinutosExtensaoProva(extMin > 0 ? extMin : 30);
    } else {
      setOfertaDisciplinaId("");
      setTipoEvento("PROVA_PRESENCIAL");
      setTitulo("");
      setTituloEditadoManual(false);
      setDataEvento(dataInicial ? String(dataInicial).slice(0, 10) : "");
      setFaixaHorarioId("");
      setLocalEvento("");
      setDescricao("");
      setImpactaOutrosHorarios(false);
      setMinutosExtensaoProva(30);
    }

    carregarCatalogosModal();
  }, [aberto, carregarCatalogosModal, dataInicial, provaEdicao]);

  // Atualiza sugestão automática de título ao trocar disciplina/tipo (apenas se não editado manualmente)
  useEffect(() => {
    if (!aberto || ehEdicao || tituloEditadoManual) {
      return;
    }
    if (ofertaSelecionada) {
      setTitulo(gerarSugestaoTitulo(tipoEvento, ofertaSelecionada));
    }
  }, [aberto, ehEdicao, ofertaSelecionada, tipoEvento, tituloEditadoManual]);

  // Se veio de edição apenas com faixaHorarioCodigo (ex: do calendário sem faixaHorarioId), casa com faixasOrdenadas
  useEffect(() => {
    if (!aberto || faixaHorarioId || !provaEdicao) {
      return;
    }
    const cod = String(
      provaEdicao.faixaHorarioCodigo || provaEdicao.faixa_horario_codigo || ""
    )
      .trim()
      .toUpperCase();
    if (!cod || faixasOrdenadas.length === 0) {
      return;
    }
    const encontrada = faixasOrdenadas.find(
      (f) =>
        String(f.codigoSuap || f.codigo || "")
          .trim()
          .toUpperCase() === cod
    );
    if (encontrada?.id != null) {
      setFaixaHorarioId(String(encontrada.id));
    }
  }, [aberto, faixaHorarioId, faixasOrdenadas, provaEdicao]);

  const sugestoesLista = useMemo(() => {
    return Array.isArray(respostaSugestoes?.sugestoes)
      ? respostaSugestoes.sugestoes
      : [];
  }, [respostaSugestoes]);

  const sugestaoCorrespondenteAtual = useMemo(() => {
    if (!dataEvento || sugestoesLista.length === 0) {
      return null;
    }
    return (
      sugestoesLista.find((s) => {
        const mesmaData = String(s.data || "").slice(0, 10) === dataEvento;
        if (!mesmaData) {
          return false;
        }
        if (!faixaHorarioId) {
          return true;
        }
        return String(s.faixaHorarioId) === String(faixaHorarioId);
      }) || null
    );
  }, [dataEvento, faixaHorarioId, sugestoesLista]);

  const conflitosAtivosParaMediacao = useMemo(() => {
    if (
      resultadoSalvo &&
      Array.isArray(resultadoSalvo.conflitosDetectados) &&
      resultadoSalvo.conflitosDetectados.length > 0
    ) {
      return resultadoSalvo.conflitosDetectados;
    }
    if (
      sugestaoCorrespondenteAtual &&
      Array.isArray(sugestaoCorrespondenteAtual.conflitosDetectados) &&
      sugestaoCorrespondenteAtual.conflitosDetectados.length > 0
    ) {
      return sugestaoCorrespondenteAtual.conflitosDetectados;
    }
    return [];
  }, [resultadoSalvo, sugestaoCorrespondenteAtual]);

  async function handleSugerirMelhoresDatas() {
    setErroSugestoes("");
    setErroGeral("");
    if (!ofertaDisciplinaId) {
      setErroSugestoes(
        "Selecione uma disciplina/turma antes de calcular os melhores dias."
      );
      return;
    }

    setBuscandoSugestoes(true);
    try {
      const dados = await sugerirMelhoresDiasProva({
        ofertaDisciplinaId: Number(ofertaDisciplinaId),
        impactaOutrosHorarios: Boolean(impactaOutrosHorarios),
        minutosExtensaoProva: impactaOutrosHorarios
          ? Number(minutosExtensaoProva) || 30
          : 0,
      });
      setRespostaSugestoes(dados);
    } catch (erro) {
      setErroSugestoes(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível calcular as sugestões de datas agora."
        )
      );
      setRespostaSugestoes(null);
    } finally {
      setBuscandoSugestoes(false);
    }
  }

  function handleSelecionarSugestao(sugestao) {
    const chave = `${sugestao.data}-${sugestao.faixaHorarioId}`;
    setSugestaoSelecionadaChave(chave);
    setDataEvento(String(sugestao.data || "").slice(0, 10));
    if (sugestao.faixaHorarioId != null) {
      setFaixaHorarioId(String(sugestao.faixaHorarioId));
    }
    setResultadoSalvo(null);
    setErrosCampos((ant) => {
      const prox = { ...ant };
      delete prox.dataEvento;
      delete prox.data_evento;
      delete prox.faixaHorarioId;
      delete prox.faixa_horario_id;
      return prox;
    });
  }

  function montarPayloadProva() {
    return {
      ofertaDisciplinaId: ofertaDisciplinaId ? Number(ofertaDisciplinaId) : null,
      titulo: titulo.trim(),
      tipoEvento,
      dataEvento: dataEvento || null,
      faixaHorarioId: faixaHorarioId ? Number(faixaHorarioId) : null,
      localEvento: localEvento.trim() || null,
      descricao: descricao.trim() || null,
      impactaOutrosHorarios: Boolean(impactaOutrosHorarios),
      minutosExtensaoProva: impactaOutrosHorarios
        ? Number(minutosExtensaoProva) || 30
        : 0,
    };
  }

  async function handleSalvarProva(event) {
    event.preventDefault();
    setErroGeral("");
    setAvisoSucesso("");
    setErrosCampos({});

    const validacaoLocal = {};
    if (!ofertaDisciplinaId) {
      validacaoLocal.ofertaDisciplinaId = "Selecione a disciplina / turma.";
    }
    if (!titulo.trim()) {
      validacaoLocal.titulo = "Informe o título da avaliação.";
    }
    if (!dataEvento) {
      validacaoLocal.dataEvento = "Selecione ou informe a data da avaliação.";
    }
    if (Object.keys(validacaoLocal).length > 0) {
      setErrosCampos(validacaoLocal);
      return;
    }

    setSalvando(true);
    try {
      const payload = montarPayloadProva();
      const resposta = ehEdicao
        ? await atualizarProvaDocente(provaEdicao.id, payload)
        : await criarProvaDocente(payload);

      setResultadoSalvo(resposta);

      const conflitos = Array.isArray(resposta?.conflitosDetectados)
        ? resposta.conflitosDetectados
        : [];
      const possuiConflitoComColega = conflitos.some(
        (c) => c?.docenteConflitoId || c?.docenteConflitoUsuarioId
      );

      if (onProvaSalva) {
        onProvaSalva(resposta);
      }

      if (possuiConflitoComColega) {
        setAvisoSucesso(
          ehEdicao
            ? "Avaliação atualizada. Atenção: há conflitos detectados abaixo — você pode abrir uma mediação direta com o colega."
            : "Avaliação salva. Atenção: há conflitos detectados abaixo — você pode abrir uma mediação direta com o colega."
        );
      } else if (onFechar) {
        onFechar();
      }
    } catch (erro) {
      if (erro?.status === 400 && erro?.fields) {
        setErrosCampos(normalizarErrosCampos(erro.fields));
      }
      setErroGeral(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível salvar a avaliação agora."
        )
      );
    } finally {
      setSalvando(false);
    }
  }

  async function handleAbrirMediacaoComColega(conflito, chaveBotao) {
    setErroGeral("");
    setAbrindoMediacaoChave(chaveBotao);

    try {
      let eventoOrigemId = resultadoSalvo?.id ?? provaEdicao?.id ?? null;

      // Se a avaliação ainda não foi salva e não há eventoConflitanteId (ex.: extensão sobre aula seguinte),
      // salvamos a avaliação primeiro para vincular a mediação corretamente.
      if (!eventoOrigemId && !conflito?.eventoConflitanteId) {
        if (!ofertaDisciplinaId || !titulo.trim() || !dataEvento) {
          setErroGeral(
            "Preencha Disciplina, Título e Data antes de iniciar a mediação."
          );
          setAbrindoMediacaoChave("");
          return;
        }
        const provaCriada = await criarProvaDocente(montarPayloadProva());
        eventoOrigemId = provaCriada?.id ?? null;
        setResultadoSalvo(provaCriada);
        if (onProvaSalva) {
          onProvaSalva(provaCriada);
        }
      }

      const tipoSolicitacao = inferirTipoMediacaoParaConflito(
        conflito,
        impactaOutrosHorarios
      );

      const faixaNome = faixasOrdenadas.find(
        (f) => String(f.id) === String(faixaHorarioId)
      );
      const rotuloFaixa =
        faixaNome?.codigoSuap || faixaNome?.codigo || conflito?.faixaHorario || "";
      const disciplinaOrigemLabel = ofertaSelecionada
        ? `${ofertaSelecionada.codigoDisciplina} — ${ofertaSelecionada.nomeDisciplina}`
        : "minha disciplina";
      const resumoConflito = conflito?.descricao
        ? conflito.descricao
        : `Possível choque envolvendo ${disciplinaOrigemLabel} em ${formatarDataBr(
            dataEvento || conflito?.dataConflito
          )}.`;

      const mensagemInicial = [
        `Olá ${conflito?.docenteConflitoNome || "colega"}, estou planejando "${
          titulo.trim() || "avaliação"
        }" (${disciplinaOrigemLabel}) para ${formatarDataBr(
          dataEvento || conflito?.dataConflito
        )}${rotuloFaixa ? ` (${rotuloFaixa})` : ""}.`,
        resumoConflito,
        impactaOutrosHorarios
          ? `A avaliação prevê extensão aproximada de ${minutosExtensaoProva} min. Podemos alinhar o melhor horário para os estudantes em comum?`
          : "Podemos alinhar a melhor data para evitar sobrecarga aos estudantes em comum?",
      ].join(" ");

      const payloadMediacao = {
        docenteDestinatarioId: conflito?.docenteConflitoId ?? null,
        destinatarioUsuarioId: conflito?.docenteConflitoUsuarioId ?? null,
        ofertaSolicitanteId: ofertaDisciplinaId
          ? Number(ofertaDisciplinaId)
          : null,
        eventoOrigemId: eventoOrigemId ? Number(eventoOrigemId) : null,
        eventoConflitanteId: conflito?.eventoConflitanteId
          ? Number(conflito.eventoConflitanteId)
          : null,
        tipoSolicitacao,
        dataProposta: dataEvento || conflito?.dataConflito || null,
        faixaHorarioPropostaId: faixaHorarioId
          ? Number(faixaHorarioId)
          : conflito?.faixaHorarioId
          ? Number(conflito.faixaHorarioId)
          : null,
        minutosExtensaoProposto: impactaOutrosHorarios
          ? Number(minutosExtensaoProva) || 30
          : null,
        mensagemInicial,
      };

      const negociacaoCriada = await abrirMediacaoDocente(payloadMediacao);
      if (onAbrirMediacao) {
        onAbrirMediacao(negociacaoCriada);
      } else if (onFechar) {
        onFechar();
      }
    } catch (erro) {
      setErroGeral(
        sanitizarMensagemErro(
          erro?.message ||
            "Não foi possível abrir a mediação com o docente agora."
        )
      );
    } finally {
      setAbrindoMediacaoChave("");
    }
  }

  if (!aberto) {
    return null;
  }

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="titulo-modal-marcar-prova"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-3 sm:p-4 overflow-y-auto"
    >
      <div className="w-full max-w-4xl max-h-[92vh] rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] shadow-[var(--shadow-popover)] flex flex-col overflow-hidden">
        {/* Cabeçalho */}
        <div className="px-5 sm:px-6 py-4 border-b border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] flex items-start justify-between gap-3">
          <div>
            <h2
              id="titulo-modal-marcar-prova"
              className="text-lg font-semibold text-[var(--text-primary)] tracking-tight"
            >
              {ehEdicao
                ? "Editar Prova / Avaliação"
                : "Marcar Prova / Avaliação"}
            </h2>
            <p className="mt-0.5 text-xs sm:text-sm text-[var(--text-secondary)]">
              Calcule o melhor dia considerando choques de horário, carga avaliativa e deslocamento intermunicipal dos estudantes.
            </p>
          </div>
          <button
            type="button"
            onClick={onFechar}
            aria-label="Fechar modal"
            className="min-h-[36px] min-w-[36px] rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] inline-flex items-center justify-center text-[var(--text-secondary)] hover:text-[var(--text-primary)] cursor-pointer shrink-0"
          >
            <X className="w-4 h-4" aria-hidden="true" />
          </button>
        </div>

        {/* Corpo rolável */}
        <form
          onSubmit={handleSalvarProva}
          noValidate
          className="flex-1 overflow-y-auto p-5 sm:p-6 space-y-6"
        >
          {avisoSucesso && (
            <div
              role="status"
              className="rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-start gap-2.5"
            >
              <CheckCircle2
                className="w-4 h-4 shrink-0 mt-0.5 text-[var(--color-success)]"
                aria-hidden="true"
              />
              <span>{avisoSucesso}</span>
            </div>
          )}

          {erroGeral && (
            <div
              role="alert"
              className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-start gap-2.5"
            >
              <AlertCircle
                className="w-4 h-4 shrink-0 mt-0.5 text-[var(--color-danger)]"
                aria-hidden="true"
              />
              <span>{erroGeral}</span>
            </div>
          )}

          {/* Bloco A: Dados da Avaliação */}
          <div className="space-y-4">
            <h3 className="text-sm font-semibold text-[var(--text-primary)]">
              1. Dados da Avaliação
            </h3>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {/* Disciplina / Turma */}
              <div>
                <label
                  htmlFor="prova-oferta"
                  className="block text-xs font-semibold text-[var(--text-secondary)] mb-1.5"
                >
                  Disciplina / Turma{" "}
                  <span className="text-[var(--color-danger)]">*</span>
                </label>
                <select
                  id="prova-oferta"
                  value={ofertaDisciplinaId}
                  onChange={(e) => {
                    setOfertaDisciplinaId(e.target.value);
                    setRespostaSugestoes(null);
                    setSugestaoSelecionadaChave("");
                    setResultadoSalvo(null);
                    setErrosCampos((ant) => ({ ...ant, ofertaDisciplinaId: undefined }));
                  }}
                  disabled={carregandoCatalogos || salvando || ehEdicao}
                  className={`w-full min-h-[42px] rounded-lg border px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] ${
                    errosCampos.ofertaDisciplinaId
                      ? "border-[var(--color-danger)]"
                      : "border-[var(--border-subtle)] focus:border-[var(--color-primary)]"
                  }`}
                >
                  <option value="">
                    {carregandoCatalogos
                      ? "Carregando suas turmas..."
                      : "Selecione uma disciplina"}
                  </option>
                  {ofertasEnriquecidas.map((oferta) => (
                    <option key={oferta.id} value={oferta.id}>
                      {oferta.rotuloDropdown}
                    </option>
                  ))}
                </select>
                {errosCampos.ofertaDisciplinaId && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.ofertaDisciplinaId}
                  </p>
                )}
              </div>

              {/* Tipo */}
              <div>
                <label
                  htmlFor="prova-tipo"
                  className="block text-xs font-semibold text-[var(--text-secondary)] mb-1.5"
                >
                  Tipo <span className="text-[var(--color-danger)]">*</span>
                </label>
                <select
                  id="prova-tipo"
                  value={tipoEvento}
                  onChange={(e) => setTipoEvento(e.target.value)}
                  disabled={salvando}
                  className="w-full min-h-[42px] rounded-lg border border-[var(--border-subtle)] focus:border-[var(--color-primary)] px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)]"
                >
                  {TIPOS_AVALIACAO.map((op) => (
                    <option key={op.valor} value={op.valor}>
                      {op.rotulo}
                    </option>
                  ))}
                </select>
              </div>

              {/* Título */}
              <div className="md:col-span-2">
                <label
                  htmlFor="prova-titulo"
                  className="block text-xs font-semibold text-[var(--text-secondary)] mb-1.5"
                >
                  Título <span className="text-[var(--color-danger)]">*</span>
                </label>
                <input
                  id="prova-titulo"
                  type="text"
                  maxLength={180}
                  value={titulo}
                  onChange={(e) => {
                    setTitulo(e.target.value);
                    setTituloEditadoManual(true);
                    setErrosCampos((ant) => ({ ...ant, titulo: undefined }));
                  }}
                  placeholder="Ex.: Prova 2 — Programação Web"
                  disabled={salvando}
                  className={`w-full min-h-[42px] rounded-lg border px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] ${
                    errosCampos.titulo
                      ? "border-[var(--color-danger)]"
                      : "border-[var(--border-subtle)] focus:border-[var(--color-primary)]"
                  }`}
                />
                {errosCampos.titulo && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.titulo}
                  </p>
                )}
              </div>

              {/* Data */}
              <div>
                <label
                  htmlFor="prova-data"
                  className="block text-xs font-semibold text-[var(--text-secondary)] mb-1.5"
                >
                  Data <span className="text-[var(--color-danger)]">*</span>
                </label>
                <input
                  id="prova-data"
                  type="date"
                  min={obterHojeIsoLocal()}
                  value={dataEvento}
                  onChange={(e) => {
                    setDataEvento(e.target.value);
                    setSugestaoSelecionadaChave("");
                    setResultadoSalvo(null);
                    setErrosCampos((ant) => ({
                      ...ant,
                      dataEvento: undefined,
                      data_evento: undefined,
                    }));
                  }}
                  disabled={salvando}
                  className={`w-full min-h-[42px] rounded-lg border px-3 py-2 text-sm font-mono tabular-nums bg-[var(--bg-surface)] text-[var(--text-primary)] ${
                    errosCampos.dataEvento
                      ? "border-[var(--color-danger)]"
                      : "border-[var(--border-subtle)] focus:border-[var(--color-primary)]"
                  }`}
                />
                {errosCampos.dataEvento && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.dataEvento}
                  </p>
                )}
              </div>

              {/* Faixa Horária */}
              <div>
                <label
                  htmlFor="prova-faixa"
                  className="block text-xs font-semibold text-[var(--text-secondary)] mb-1.5"
                >
                  Faixa Horária
                </label>
                <select
                  id="prova-faixa"
                  value={faixaHorarioId}
                  onChange={(e) => {
                    setFaixaHorarioId(e.target.value);
                    setSugestaoSelecionadaChave("");
                    setResultadoSalvo(null);
                  }}
                  disabled={salvando}
                  className="w-full min-h-[42px] rounded-lg border border-[var(--border-subtle)] focus:border-[var(--color-primary)] px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)]"
                >
                  <option value="">A definir / horário regular</option>
                  {faixasOrdenadas.map((faixa) => {
                    const cod = faixa.codigoSuap || faixa.codigo || `Faixa #${faixa.id}`;
                    const ini = formatarHoraCurta(faixa.horaInicio);
                    const fim = formatarHoraCurta(faixa.horaFim);
                    return (
                      <option key={faixa.id} value={faixa.id}>
                        {ini && fim ? `${cod} (${ini}–${fim})` : cod}
                      </option>
                    );
                  })}
                </select>
              </div>

              {/* Local e Descrição */}
              <div>
                <label
                  htmlFor="prova-local"
                  className="block text-xs font-semibold text-[var(--text-secondary)] mb-1.5"
                >
                  Local / Sala (opcional)
                </label>
                <input
                  id="prova-local"
                  type="text"
                  maxLength={120}
                  value={localEvento}
                  onChange={(e) => setLocalEvento(e.target.value)}
                  placeholder="Ex.: Laboratório 02"
                  disabled={salvando}
                  className="w-full min-h-[42px] rounded-lg border border-[var(--border-subtle)] focus:border-[var(--color-primary)] px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)]"
                />
              </div>

              <div>
                <label
                  htmlFor="prova-descricao"
                  className="block text-xs font-semibold text-[var(--text-secondary)] mb-1.5"
                >
                  Conteúdo / Orientações (opcional)
                </label>
                <input
                  id="prova-descricao"
                  type="text"
                  value={descricao}
                  onChange={(e) => setDescricao(e.target.value)}
                  placeholder="Unidades cobradas, consulta permitida, etc."
                  disabled={salvando}
                  className="w-full min-h-[42px] rounded-lg border border-[var(--border-subtle)] focus:border-[var(--color-primary)] px-3 py-2 text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)]"
                />
              </div>
            </div>

            {/* Extensão de horário */}
            <div className="flex flex-wrap items-center gap-4 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] px-4 py-3">
              <label className="inline-flex items-center gap-2.5 text-sm font-medium text-[var(--text-primary)] cursor-pointer select-none">
                <input
                  type="checkbox"
                  checked={impactaOutrosHorarios}
                  onChange={(e) => {
                    setImpactaOutrosHorarios(e.target.checked);
                    setResultadoSalvo(null);
                  }}
                  disabled={salvando}
                  className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                />
                <span>Esta avaliação pode estender o horário?</span>
              </label>

              {impactaOutrosHorarios && (
                <div className="flex items-center gap-2">
                  <label
                    htmlFor="prova-extensao-min"
                    className="text-xs font-medium text-[var(--text-secondary)]"
                  >
                    Tempo adicional:
                  </label>
                  <select
                    id="prova-extensao-min"
                    value={minutosExtensaoProva}
                    onChange={(e) => setMinutosExtensaoProva(Number(e.target.value))}
                    disabled={salvando}
                    className="min-h-[36px] rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 py-1 text-xs font-mono tabular-nums text-[var(--text-primary)]"
                  >
                    {OPCOES_EXTENSAO_MINUTOS.map((min) => (
                      <option key={min} value={min}>
                        +{min} min
                      </option>
                    ))}
                  </select>
                </div>
              )}
            </div>
          </div>

          {/* Bloco B: Calcular Melhor Dia para Prova */}
          <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] p-4 space-y-4">
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
              <div>
                <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                  2. Calcular Melhor Dia para Prova
                </h3>
                <p className="text-xs text-[var(--text-muted)]">
                  Cruza as turmas e horários reais dos estudantes matriculados para sugerir os melhores dias e faixas.
                </p>
              </div>

              <button
                type="button"
                onClick={handleSugerirMelhoresDatas}
                disabled={buscandoSugestoes || !ofertaDisciplinaId}
                className="min-h-[40px] px-4 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-50 text-[var(--text-on-primary)] text-xs sm:text-sm font-semibold inline-flex items-center justify-center gap-2 whitespace-nowrap shrink-0 cursor-pointer transition-colors"
              >
                {buscandoSugestoes ? (
                  <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />
                ) : (
                  <Sparkles className="w-4 h-4" aria-hidden="true" />
                )}
                <span>Sugerir melhores datas</span>
              </button>
            </div>

            {erroSugestoes && (
              <p className="text-xs font-medium text-[var(--color-danger)]">
                {erroSugestoes}
              </p>
            )}

            {respostaSugestoes && (
              <div className="space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-[var(--text-muted)]">
                  <span>
                    Janela:{" "}
                    <strong className="font-mono tabular-nums text-[var(--text-primary)]">
                      {formatarDataBr(respostaSugestoes.dataInicio)} –{" "}
                      {formatarDataBr(respostaSugestoes.dataFim)}
                    </strong>
                  </span>
                  <span className="font-mono tabular-nums">
                    {respostaSugestoes.totalAlunosMatriculados ?? 0} aluno(s) matriculado(s) ·{" "}
                    {respostaSugestoes.totalIntermunicipais ?? 0} intermunicipal(is)
                  </span>
                </div>

                {sugestoesLista.length === 0 ? (
                  <p className="text-xs text-[var(--text-muted)]">
                    Nenhuma data letiva disponível na janela consultada.
                  </p>
                ) : (
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-3 max-h-[320px] overflow-y-auto pr-1">
                    {sugestoesLista.slice(0, 12).map((sugestao, idx) => {
                      const chave = `${sugestao.data}-${sugestao.faixaHorarioId}`;
                      const selecionada =
                        sugestaoSelecionadaChave === chave ||
                        (String(sugestao.data).slice(0, 10) === dataEvento &&
                          String(sugestao.faixaHorarioId) === String(faixaHorarioId));
                      const classif = String(sugestao.classificacao || "IDEAL").toUpperCase();

                      const badgeClasse =
                        classif === "IDEAL"
                          ? "bg-[var(--color-success-soft)] border-[var(--color-success)] text-[var(--text-primary)]"
                          : classif === "CONFLITO"
                          ? "bg-[var(--agenda-cat-aula-cancelada-soft)] border-[var(--agenda-cat-aula-cancelada-border)] text-[var(--agenda-cat-aula-cancelada-text)]"
                          : "bg-[var(--color-warning-soft)] border-[var(--color-warning)] text-[var(--text-primary)]";

                      const rotuloBadge =
                        classif === "IDEAL"
                          ? "Ideal"
                          : classif === "CONFLITO"
                          ? "Conflito"
                          : "Atenção";

                      const conflitosItem = Array.isArray(sugestao.conflitosDetectados)
                        ? sugestao.conflitosDetectados
                        : [];

                      const diaCurto =
                        ROTULOS_DIA_SEMANA_CURTO[sugestao.diaSemana] ||
                        sugestao.diaSemanaLabel ||
                        "";
                      const horarioTexto =
                        sugestao.horaInicio && sugestao.horaFim
                          ? `${formatarHoraCurta(sugestao.horaInicio)}–${formatarHoraCurta(
                              sugestao.horaFim
                            )}`
                          : "";

                      return (
                        <button
                          key={`${chave}-${idx}`}
                          type="button"
                          onClick={() => handleSelecionarSugestao(sugestao)}
                          className={`text-left p-3.5 rounded-xl border transition-colors cursor-pointer space-y-2.5 ${
                            selecionada
                              ? "border-[var(--color-primary)] bg-[var(--color-sage-soft)]"
                              : "border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)]"
                          }`}
                        >
                          <div className="flex items-start justify-between gap-2">
                            <div className="space-y-0.5">
                              <p className="text-xs font-mono tabular-nums font-semibold text-[var(--text-primary)]">
                                {formatarDataBr(sugestao.data)}
                                {diaCurto ? ` (${diaCurto})` : ""} ·{" "}
                                {sugestao.faixaHorarioCodigo}
                                {horarioTexto ? ` (${horarioTexto})` : ""}
                              </p>
                              <div className="flex flex-wrap items-center gap-1.5 text-[11px] text-[var(--text-muted)]">
                                {sugestao.ehHorarioRegularDisciplina && (
                                  <span className="font-semibold text-[var(--color-primary)]">
                                    Horário da disciplina
                                  </span>
                                )}
                                {sugestao.ehSabadoLetivo && (
                                  <span>· Sábado letivo</span>
                                )}
                              </div>
                            </div>

                            <span
                              className={`px-2 py-0.5 rounded-md border text-[11px] font-semibold font-mono tabular-nums whitespace-nowrap ${badgeClasse}`}
                            >
                              {rotuloBadge} · {sugestao.pontuacao ?? 0}/100
                            </span>
                          </div>

                          <div className="space-y-1.5 text-xs">
                            <div className="flex items-center gap-1.5 text-[var(--text-primary)]">
                              <Users
                                className="w-3.5 h-3.5 shrink-0 text-[var(--color-primary)]"
                                aria-hidden="true"
                              />
                              <span>
                                <strong className="font-mono tabular-nums">
                                  {sugestao.qtdAlunosLivres ?? 0}/
                                  {sugestao.qtdAlunosMatriculados ?? 0}
                                </strong>{" "}
                                alunos livres
                                {sugestao.qtdAlunosConflitoHorario > 0 &&
                                Array.isArray(sugestao.disciplinasConflitantes) &&
                                sugestao.disciplinasConflitantes.length > 0
                                  ? ` · choque com ${sugestao.disciplinasConflitantes.join(", ")}`
                                  : ""}
                              </span>
                            </div>

                            {(sugestao.qtdIntermunicipais ?? 0) > 0 && (
                              <div className="flex items-center gap-1.5 text-[var(--text-secondary)]">
                                <Bus
                                  className="w-3.5 h-3.5 shrink-0 text-[var(--text-muted)]"
                                  aria-hidden="true"
                                />
                                <span>
                                  <strong className="font-mono tabular-nums">
                                    {sugestao.qtdIntermunicipais}
                                  </strong>{" "}
                                  intermunicipal(is)
                                  {sugestao.menorHorarioSaida
                                    ? ` · saída ${formatarHoraCurta(
                                        sugestao.menorHorarioSaida
                                      )}`
                                    : ""}
                                  {sugestao.aproveitaDeslocamento
                                    ? " · aproveita dia no campus"
                                    : sugestao.geraDeslocamentoExclusivo
                                    ? " · deslocamento exclusivo"
                                    : ""}
                                </span>
                              </div>
                            )}

                            {conflitosItem.map((conf, cIdx) => (
                              <div
                                key={`${conf.tipoConflito}-${cIdx}`}
                                className="flex items-start gap-1.5 rounded-lg border border-[var(--color-warning)] bg-[var(--color-warning-soft)] px-2.5 py-1.5 text-[11px] text-[var(--text-primary)]"
                              >
                                <AlertTriangle
                                  className="w-3.5 h-3.5 shrink-0 mt-0.5 text-[var(--color-warning)]"
                                  aria-hidden="true"
                                />
                                <span>{conf.descricao}</span>
                              </div>
                            ))}
                          </div>
                        </button>
                      );
                    })}
                  </div>
                )}
              </div>
            )}
          </div>

          {/* Alerta explícito de conflito + botão direto para Abrir Mediação com o colega */}
          {conflitosAtivosParaMediacao.length > 0 && (
            <div className="rounded-xl border border-[var(--color-warning)] bg-[var(--color-warning-soft)] p-4 space-y-3">
              <div className="flex items-center gap-2 text-sm font-semibold text-[var(--text-primary)]">
                <AlertTriangle
                  className="w-4 h-4 shrink-0 text-[var(--color-warning)]"
                  aria-hidden="true"
                />
                <span>
                  Conflitos detectados para esta data/horário
                </span>
              </div>

              <div className="space-y-2.5">
                {conflitosAtivosParaMediacao.map((conflito, idx) => {
                  const temColega = Boolean(
                    conflito?.docenteConflitoId || conflito?.docenteConflitoUsuarioId
                  );
                  const chaveBotao = `${conflito?.tipoConflito || "conf"}-${
                    conflito?.docenteConflitoId || idx
                  }`;
                  const abrindoEste = abrindoMediacaoChave === chaveBotao;
                  const nomeColega =
                    conflito?.docenteConflitoNome || "docente responsável";

                  return (
                    <div
                      key={chaveBotao}
                      className="rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-3 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3"
                    >
                      <div className="space-y-0.5 text-xs">
                        <p className="font-semibold text-[var(--text-primary)]">
                          {conflito.descricao ||
                            `${nomeColega} · ${conflito.disciplinaCodigo || ""}`}
                        </p>
                        {(conflito.disciplinaCodigo ||
                          typeof conflito.qtdAlunosEmComum === "number") && (
                          <p className="text-[var(--text-muted)] font-mono tabular-nums">
                            {conflito.disciplinaCodigo
                              ? `${conflito.disciplinaCodigo}${
                                  conflito.disciplinaNome
                                    ? ` — ${conflito.disciplinaNome}`
                                    : ""
                                }`
                              : ""}
                            {typeof conflito.qtdAlunosEmComum === "number"
                              ? ` · ${conflito.qtdAlunosEmComum} aluno(s) em comum`
                              : ""}
                          </p>
                        )}
                      </div>

                      {temColega && (
                        <button
                          type="button"
                          onClick={() =>
                            handleAbrirMediacaoComColega(conflito, chaveBotao)
                          }
                          disabled={Boolean(abrindoMediacaoChave) || salvando}
                          className="min-h-[38px] px-3.5 py-1.5 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-xs font-semibold inline-flex items-center justify-center gap-1.5 whitespace-nowrap shrink-0 cursor-pointer"
                        >
                          {abrindoEste ? (
                            <Loader2
                              className="w-3.5 h-3.5 animate-spin"
                              aria-hidden="true"
                            />
                          ) : (
                            <MessageSquarePlus
                              className="w-3.5 h-3.5"
                              aria-hidden="true"
                            />
                          )}
                          <span>Abrir mediação com {nomeColega}</span>
                        </button>
                      )}
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          {/* Rodapé de ações */}
          <div className="pt-4 border-t border-[var(--border-subtle)] flex flex-wrap items-center justify-between gap-3">
            <span className="text-xs text-[var(--text-muted)] inline-flex items-center gap-1.5">
              <Calendar className="w-3.5 h-3.5" aria-hidden="true" />
              {dataEvento
                ? `Data selecionada: ${formatarDataBr(dataEvento)}`
                : "Escolha uma data ou clique em uma sugestão"}
              {faixaHorarioId && (
                <>
                  <Clock className="w-3.5 h-3.5 ml-2" aria-hidden="true" />
                  <span>
                    {faixasOrdenadas.find((f) => String(f.id) === String(faixaHorarioId))
                      ?.codigoSuap ||
                      faixasOrdenadas.find((f) => String(f.id) === String(faixaHorarioId))
                        ?.codigo ||
                      ""}
                  </span>
                </>
              )}
            </span>

            <div className="flex items-center gap-2.5 ml-auto">
              <button
                type="button"
                onClick={onFechar}
                disabled={salvando || Boolean(abrindoMediacaoChave)}
                className="min-h-[42px] px-4 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-sm font-medium text-[var(--text-primary)] cursor-pointer"
              >
                {resultadoSalvo ? "Fechar" : "Cancelar"}
              </button>
              <button
                type="submit"
                disabled={salvando || Boolean(abrindoMediacaoChave)}
                className="min-h-[42px] px-5 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center gap-2 cursor-pointer"
              >
                {salvando ? (
                  <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />
                ) : (
                  <Save className="w-4 h-4" aria-hidden="true" />
                )}
                <span>{ehEdicao ? "Salvar alterações" : "Salvar Prova"}</span>
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
}
