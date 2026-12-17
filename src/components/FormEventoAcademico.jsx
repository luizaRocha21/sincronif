import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  AlertTriangle,
  CalendarCheck2,
  CheckCircle2,
  Loader2,
  MessageSquarePlus,
  Save,
  Search,
  ShieldAlert,
  Sparkles,
} from "lucide-react";
import {
  obterTokenAutenticacao,
  sanitizarMensagemErro,
  verificarSessaoExpiradaResposta,
} from "../services/api.js";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

const OPCOES_CAMADA = [
  { valor: "GERAL_CAMPUS", rotulo: "Calendário Institucional (Campus)" },
  { valor: "GERAL_CURSO", rotulo: "Eventos do Curso" },
  { valor: "DISCIPLINA", rotulo: "Aulas e Avaliações (Disciplina)" },
];

const ROTULOS_SEVERIDADE = {
  CRITICA: "Crítico",
  ALTA: "Alto",
  MODERADA: "Moderado",
  BAIXA: "Leve",
  INFO: "Informativo",
};

const ROTULOS_CATEGORIA_CONFLITO = {
  SOBREPOSICAO_HORARIO: "Sobreposição de horário",
  CARGA_AVALIATIVA: "Carga avaliativa no dia",
  CARGA_DIARIA: "Carga diária",
  INDISPONIBILIDADE_DOCENTE: "Indisponibilidade docente",
  CALENDARIO_INSTITUCIONAL: "Calendário institucional",
  FERIADO: "Feriado ou recesso",
  AGENDA_PESSOAL: "Agenda pessoal",
};

const ROTULOS_DIA_SEMANA = {
  SEGUNDA: "Seg",
  TERCA: "Ter",
  QUARTA: "Qua",
  QUINTA: "Qui",
  SEXTA: "Sex",
  SABADO: "Sáb",
  DOMINGO: "Dom",
};

const ROTULOS_CLASSIFICACAO = {
  VERDE: "Ideal",
  AMARELO: "Com atenção",
};

function formatarCategoriaConflito(categoria) {
  if (!categoria) {
    return "Conflito de agenda";
  }
  if (ROTULOS_CATEGORIA_CONFLITO[categoria]) {
    return ROTULOS_CATEGORIA_CONFLITO[categoria];
  }
  return String(categoria)
    .toLowerCase()
    .replace(/_/g, " ")
    .replace(/^\w/, (c) => c.toUpperCase());
}

const OPCOES_TIPO_EVENTO = [
  { valor: "PROVA_PRESENCIAL", rotulo: "Prova Presencial" },
  { valor: "ENTREGA_TRABALHO", rotulo: "Entrega de Trabalho" },
  { valor: "SEMINARIO", rotulo: "Seminário" },
  { valor: "AULA_CAMPO", rotulo: "Aula de Campo" },
  { valor: "DEFESA_TCC", rotulo: "Defesa de TCC" },
  { valor: "EVENTO_CURSO", rotulo: "Evento do Curso" },
  { valor: "EVENTO_ESTUDANTIL", rotulo: "Evento Estudantil (DA)" },
  { valor: "REUNIAO_COLEGIADO", rotulo: "Reunião de Colegiado" },
];

const OPCOES_STATUS = [
  { valor: "PREVISTO", rotulo: "Previsto" },
  { valor: "EM_ALINHAMENTO", rotulo: "Em alinhamento" },
  { valor: "CONFIRMADO", rotulo: "Confirmado" },
  { valor: "REMARCADO", rotulo: "Remarcado" },
  { valor: "CANCELADO", rotulo: "Cancelado" },
];

const MAPA_CHAVES_CAMPO = {
  cursoId: "curso_id",
  ofertaDisciplinaId: "oferta_disciplina_id",
  turmaBaseId: "turma_base_id",
  tipoEvento: "tipo_evento",
  dataEvento: "data_evento",
  faixaHorarioId: "faixa_horario_id",
  pesoNota: "peso_nota",
  localEvento: "local_evento",
  impactaOutrosHorarios: "impacta_outros_horarios",
  minutosExtensaoProva: "minutos_extensao_prova",
  motivoConflito: "motivo_conflito",
  novaDataProposta: "nova_data_proposta",
};

function normalizarErrosCampos(fields) {
  if (!fields || typeof fields !== "object") {
    return {};
  }
  const resultado = {};
  Object.entries(fields).forEach(([chave, mensagem]) => {
    const chaveSnake = MAPA_CHAVES_CAMPO[chave] || chave;
    resultado[chaveSnake] = mensagem;
    resultado[chave] = mensagem;
  });
  return resultado;
}

function formatarHoraCurta(valor) {
  if (!valor) {
    return "";
  }
  return String(valor).slice(0, 5);
}

function formatarDataBr(dataIso) {
  if (!dataIso) {
    return "--/--/----";
  }
  const partes = String(dataIso).split("-");
  if (partes.length !== 3) {
    return String(dataIso);
  }
  return `${partes[2]}/${partes[1]}/${partes[0]}`;
}

function montarHeaders(token, comJson = true) {
  const headers = { Accept: "application/json" };
  if (comJson) {
    headers["Content-Type"] = "application/json";
  }
  const jwt = token || obterTokenAutenticacao();
  if (jwt) {
    headers.Authorization = `Bearer ${jwt}`;
  }
  return headers;
}

/**
 * Formulário de criação/edição de EventoAcademico com:
 * - Validação HTTP 400 por campo (data.fields);
 * - Checagem determinística de conflitos em tempo real (POST /motor-conflito/detectar);
 * - Botão "Sugerir Melhores Datas" (GET /motor-conflito/ofertas/{ofertaId}/sugerir-datas-prova);
 * - Opção "Abrir Negociação" (POST /negociacoes-conflito/save) colocando o evento em EM_ALINHAMENTO.
 */
export default function FormEventoAcademico({
  eventoInicial = null,
  cursoIdInicial = "",
  ofertaDisciplinaIdInicial = "",
  token = null,
  onEventoSalvo,
  onNegociacaoAberta,
  onCancelar,
}) {
  const estadoInicial = useMemo(
    () => ({
      id: eventoInicial?.id ?? null,
      camada: eventoInicial?.camada || "DISCIPLINA",
      tipo_evento: eventoInicial?.tipo_evento || "PROVA_PRESENCIAL",
      status: eventoInicial?.status || "PREVISTO",
      curso_id: eventoInicial?.curso_id
        ? String(eventoInicial.curso_id)
        : cursoIdInicial
        ? String(cursoIdInicial)
        : "",
      oferta_disciplina_id: eventoInicial?.oferta_disciplina_id
        ? String(eventoInicial.oferta_disciplina_id)
        : ofertaDisciplinaIdInicial
        ? String(ofertaDisciplinaIdInicial)
        : "",
      turma_base_id: eventoInicial?.turma_base_id
        ? String(eventoInicial.turma_base_id)
        : "",
      titulo: eventoInicial?.titulo || "",
      descricao: eventoInicial?.descricao || "",
      data_evento: eventoInicial?.data_evento || "",
      faixa_horario_id: eventoInicial?.faixa_horario_id
        ? String(eventoInicial.faixa_horario_id)
        : "",
      peso_nota:
        eventoInicial?.peso_nota !== null && eventoInicial?.peso_nota !== undefined
          ? String(eventoInicial.peso_nota)
          : "",
      local_evento: eventoInicial?.local_evento || "",
      impacta_outros_horarios: Boolean(eventoInicial?.impacta_outros_horarios),
    }),
    [cursoIdInicial, eventoInicial, ofertaDisciplinaIdInicial]
  );

  const [formulario, setFormulario] = useState(estadoInicial);
  const [errosCampos, setErrosCampos] = useState({});
  const [erroGeral, setErroGeral] = useState("");
  const [mensagemSucesso, setMensagemSucesso] = useState("");
  const [enviando, setEnviando] = useState(false);

  // Listas de apoio carregadas via data.content
  const [cursos, setCursos] = useState([]);
  const [ofertas, setOfertas] = useState([]);
  const [turmas, setTurmas] = useState([]);
  const [faixas, setFaixas] = useState([]);

  // Motor determinístico de conflitos em tempo real
  const [checandoConflitos, setChecandoConflitos] = useState(false);
  const [analiseConflito, setAnaliseConflito] = useState(null);
  const [erroConflito, setErroConflito] = useState("");

  // Sugestão de melhores datas
  const [buscandoSugestoes, setBuscandoSugestoes] = useState(false);
  const [sugestoesDatas, setSugestoesDatas] = useState(null);
  const [erroSugestoes, setErroSugestoes] = useState("");

  // Abertura de negociação
  const [mostrarPainelNegociacao, setMostrarPainelNegociacao] = useState(false);
  const [motivoConflito, setMotivoConflito] = useState("");
  const [novaDataProposta, setNovaDataProposta] = useState("");
  const [abrindoNegociacao, setAbrindoNegociacao] = useState(false);
  const [eventoSalvoRecente, setEventoSalvoRecente] = useState(eventoInicial || null);

  useEffect(() => {
    setFormulario(estadoInicial);
    setEventoSalvoRecente(eventoInicial || null);
  }, [estadoInicial, eventoInicial]);

  useEffect(() => {
    let ativo = true;

    async function carregarCatalogos() {
      const headers = montarHeaders(token, false);
      const [cursosRes, ofertasRes, turmasRes, faixasRes] = await Promise.allSettled([
        fetch(`${API_BASE_URL}/cursos/findall?size=50`, { headers }).then((r) => {
          if (!r.ok) {
            verificarSessaoExpiradaResposta(r);
            return { content: [] };
          }
          return r.json();
        }),
        fetch(`${API_BASE_URL}/ofertas-disciplina/findall?size=100`, { headers }).then((r) => {
          if (!r.ok) {
            verificarSessaoExpiradaResposta(r);
            return { content: [] };
          }
          return r.json();
        }),
        fetch(`${API_BASE_URL}/turmas-base/findall?size=100`, { headers }).then((r) => {
          if (!r.ok) {
            verificarSessaoExpiradaResposta(r);
            return { content: [] };
          }
          return r.json();
        }),
        fetch(`${API_BASE_URL}/faixas-horario/findall?size=50`, { headers }).then((r) => {
          if (!r.ok) {
            verificarSessaoExpiradaResposta(r);
            return { content: [] };
          }
          return r.json();
        }),
      ]);

      if (!ativo) {
        return;
      }
      if (cursosRes.status === "fulfilled") {
        setCursos(Array.isArray(cursosRes.value?.content) ? cursosRes.value.content : []);
      }
      if (ofertasRes.status === "fulfilled") {
        setOfertas(Array.isArray(ofertasRes.value?.content) ? ofertasRes.value.content : []);
      }
      if (turmasRes.status === "fulfilled") {
        setTurmas(Array.isArray(turmasRes.value?.content) ? turmasRes.value.content : []);
      }
      if (faixasRes.status === "fulfilled") {
        setFaixas(Array.isArray(faixasRes.value?.content) ? faixasRes.value.content : []);
      }
    }

    carregarCatalogos();
    return () => {
      ativo = false;
    };
  }, [token]);

  const ehEventoDa = formulario.tipo_evento === "EVENTO_ESTUDANTIL";
  const ehEventoDaConjunto = ehEventoDa && !formulario.curso_id;

  const opcoesPublicoAlvoDa = useMemo(() => {
    const cursosAtivos = cursos.filter((c) => c?.ativo !== false);
    const encontrarPorSigla = (siglaAlvo) =>
      cursosAtivos.find(
        (c) =>
          String(c?.sigla || c?.codigo || "")
            .trim()
            .toUpperCase() === siglaAlvo
      );

    const lista = [];
    const idsAdicionados = new Set();

    const cursoAds = encontrarPorSigla("ADS");
    if (cursoAds?.id != null) {
      lista.push({ valor: String(cursoAds.id), rotulo: "DA de ADS" });
      idsAdicionados.add(String(cursoAds.id));
    }

    const cursoMind = encontrarPorSigla("MIND");
    if (cursoMind?.id != null) {
      lista.push({ valor: String(cursoMind.id), rotulo: "DA de MIND" });
      idsAdicionados.add(String(cursoMind.id));
    }

    cursosAtivos.forEach((c) => {
      if (c?.id == null || idsAdicionados.has(String(c.id))) {
        return;
      }
      const sigla = String(c.sigla || c.codigo || c.nome || `Curso #${c.id}`).trim();
      lista.push({ valor: String(c.id), rotulo: `DA de ${sigla}` });
      idsAdicionados.add(String(c.id));
    });

    lista.push({
      valor: "",
      rotulo: "Evento Conjunto · DA ADS + MIND",
    });

    return lista;
  }, [cursos]);

  const ofertasFiltradas = useMemo(() => {
    if (!formulario.curso_id) {
      return ofertas;
    }
    return ofertas.filter((o) => String(o.curso_id) === String(formulario.curso_id));
  }, [formulario.curso_id, ofertas]);

  const turmasFiltradas = useMemo(() => {
    if (!formulario.curso_id) {
      return turmas;
    }
    return turmas.filter((t) => String(t.cursoId ?? t.curso_id) === String(formulario.curso_id));
  }, [formulario.curso_id, turmas]);

  const executarChecagemConflitos = useCallback(async () => {
    if (!formulario.data_evento || !formulario.camada || !formulario.tipo_evento) {
      setAnaliseConflito(null);
      return;
    }

    setChecandoConflitos(true);
    setErroConflito("");

    const payloadDeteccao = {
      evento_id: formulario.id || null,
      curso_id: formulario.curso_id ? Number(formulario.curso_id) : null,
      oferta_disciplina_id: formulario.oferta_disciplina_id
        ? Number(formulario.oferta_disciplina_id)
        : null,
      turma_base_id: formulario.turma_base_id ? Number(formulario.turma_base_id) : null,
      camada: formulario.camada,
      tipo_evento: formulario.tipo_evento,
      status: formulario.status || "PREVISTO",
      titulo: formulario.titulo.trim() || "Verificação prévia de evento",
      data_evento: formulario.data_evento,
      faixa_horario_id: formulario.faixa_horario_id
        ? Number(formulario.faixa_horario_id)
        : null,
      impacta_outros_horarios: Boolean(formulario.impacta_outros_horarios),
    };

    try {
      const resposta = await fetch(`${API_BASE_URL}/motor-conflito/detectar`, {
        method: "POST",
        headers: montarHeaders(token, true),
        body: JSON.stringify(payloadDeteccao),
      });
      const data = await resposta.json().catch(() => null);
      if (!resposta.ok) {
        verificarSessaoExpiradaResposta(resposta);
        setErroConflito(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
        setAnaliseConflito(null);
        return;
      }
      setAnaliseConflito(data);
    } catch {
      setErroConflito(
        "Não foi possível verificar conflitos agora. Tente novamente em alguns instantes."
      );
      setAnaliseConflito(null);
    } finally {
      setChecandoConflitos(false);
    }
  }, [
    formulario.camada,
    formulario.curso_id,
    formulario.data_evento,
    formulario.faixa_horario_id,
    formulario.id,
    formulario.impacta_outros_horarios,
    formulario.oferta_disciplina_id,
    formulario.status,
    formulario.tipo_evento,
    formulario.titulo,
    formulario.turma_base_id,
    token,
  ]);

  // Checagem de conflitos em tempo real com debounce de 450ms
  useEffect(() => {
    if (!formulario.data_evento || !formulario.camada || !formulario.tipo_evento) {
      setAnaliseConflito(null);
      return undefined;
    }
    const timer = setTimeout(() => {
      executarChecagemConflitos();
    }, 450);
    return () => clearTimeout(timer);
  }, [
    executarChecagemConflitos,
    formulario.camada,
    formulario.curso_id,
    formulario.data_evento,
    formulario.faixa_horario_id,
    formulario.impacta_outros_horarios,
    formulario.oferta_disciplina_id,
    formulario.status,
    formulario.tipo_evento,
    formulario.turma_base_id,
  ]);

  function handleChange(event) {
    const { name, value, type, checked } = event.target;
    const novoValor = type === "checkbox" ? checked : value;

    setFormulario((anterior) => {
      const proximo = {
        ...anterior,
        [name]: novoValor,
      };

      if (name === "tipo_evento" && novoValor === "EVENTO_ESTUDANTIL") {
        if (anterior.camada === "DISCIPLINA") {
          proximo.camada = "GERAL_CURSO";
        }
        proximo.oferta_disciplina_id = "";
        if (!proximo.curso_id) {
          proximo.turma_base_id = "";
        }
      }

      if (
        name === "curso_id" &&
        anterior.tipo_evento === "EVENTO_ESTUDANTIL" &&
        !novoValor
      ) {
        proximo.turma_base_id = "";
        proximo.oferta_disciplina_id = "";
      }

      return proximo;
    });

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

  function montarPayloadEvento(statusOverride = null) {
    const conjuntoDa =
      formulario.tipo_evento === "EVENTO_ESTUDANTIL" && !formulario.curso_id;
    return {
      ...(formulario.id ? { id: formulario.id } : {}),
      curso_id: formulario.curso_id ? Number(formulario.curso_id) : null,
      oferta_disciplina_id:
        !conjuntoDa && formulario.oferta_disciplina_id
          ? Number(formulario.oferta_disciplina_id)
          : null,
      turma_base_id:
        !conjuntoDa && formulario.turma_base_id
          ? Number(formulario.turma_base_id)
          : null,
      camada: formulario.camada,
      tipo_evento: formulario.tipo_evento,
      status: statusOverride || formulario.status,
      titulo: formulario.titulo.trim(),
      descricao: formulario.descricao.trim() || null,
      data_evento: formulario.data_evento || null,
      faixa_horario_id: formulario.faixa_horario_id
        ? Number(formulario.faixa_horario_id)
        : null,
      peso_nota: formulario.peso_nota !== "" ? Number(formulario.peso_nota) : null,
      local_evento: formulario.local_evento.trim() || null,
      impacta_outros_horarios: Boolean(formulario.impacta_outros_horarios),
      possui_conflito_detectado: Boolean(analiseConflito?.possui_conflito),
    };
  }

  async function persistirEvento(statusOverride = null) {
    const editando = Boolean(formulario.id);
    const endpoint = editando
      ? "/eventos-academicos/update"
      : "/eventos-academicos/save";
    const metodo = editando ? "PUT" : "POST";

    const resposta = await fetch(`${API_BASE_URL}${endpoint}`, {
      method: metodo,
      headers: montarHeaders(token, true),
      body: JSON.stringify(montarPayloadEvento(statusOverride)),
    });

    if (resposta.status === 204) {
      return { ...montarPayloadEvento(statusOverride), id: formulario.id };
    }

    const data = await resposta.json().catch(() => null);
    if (resposta.status === 400) {
      const camposNormalizados = normalizarErrosCampos(data?.fields);
      if (Object.keys(camposNormalizados).length > 0) {
        setErrosCampos(camposNormalizados);
      }
      throw new Error(
        data?.error ||
          data?.message ||
          "Revise os campos destacados antes de salvar o evento."
      );
    }

    if (!resposta.ok) {
      verificarSessaoExpiradaResposta(resposta);
      throw new Error(
        sanitizarMensagemErro(data?.error || data?.message, resposta.status)
      );
    }

    return data;
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setMensagemSucesso("");
    setErrosCampos({});
    setEnviando(true);

    try {
      const eventoSalvo = await persistirEvento();
      setEventoSalvoRecente(eventoSalvo);
      setMensagemSucesso(
        formulario.id
          ? `Evento "${formulario.titulo.trim()}" atualizado com sucesso.`
          : `Evento "${eventoSalvo?.titulo || formulario.titulo.trim()}" cadastrado com sucesso.`
      );
      if (onEventoSalvo) {
        onEventoSalvo(eventoSalvo);
      }
    } catch (erro) {
      setErroGeral(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível salvar o evento acadêmico."
        )
      );
    } finally {
      setEnviando(false);
    }
  }

  async function handleSugerirMelhoresDatas() {
    setErroSugestoes("");
    setSugestoesDatas(null);

    if (!formulario.oferta_disciplina_id) {
      setErroSugestoes(
        "Selecione uma oferta de disciplina para calcular e ranquear as melhores datas."
      );
      return;
    }

    setBuscandoSugestoes(true);
    try {
      const endpoint = `/motor-conflito/ofertas/${encodeURIComponent(
        formulario.oferta_disciplina_id
      )}/sugerir-datas-prova?limite=8`;
      const resposta = await fetch(`${API_BASE_URL}${endpoint}`, {
        method: "GET",
        headers: montarHeaders(token, false),
      });
      const data = await resposta.json().catch(() => null);
      if (!resposta.ok) {
        verificarSessaoExpiradaResposta(resposta);
        throw new Error(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
      }
      setSugestoesDatas(data);
    } catch (erro) {
      setErroSugestoes(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível buscar sugestões de datas agora."
        )
      );
    } finally {
      setBuscandoSugestoes(false);
    }
  }

  function handleAplicarSlotSugerido(opcao) {
    setFormulario((anterior) => ({
      ...anterior,
      data_evento: opcao.data || anterior.data_evento,
      faixa_horario_id: opcao.faixa_horario_id
        ? String(opcao.faixa_horario_id)
        : anterior.faixa_horario_id,
    }));
    setMensagemSucesso(
      `Data ${formatarDataBr(opcao.data)} (${opcao.faixa_horario_codigo || "horário"}) aplicada ao formulário.`
    );
  }

  function handleAlternarPainelNegociacao() {
    setMostrarPainelNegociacao((anterior) => !anterior);
    if (!motivoConflito && analiseConflito?.conflitos?.length > 0) {
      setMotivoConflito(analiseConflito.conflitos[0].mensagem || "");
    }
  }

  async function handleAbrirNegociacao(event) {
    event.preventDefault();
    setErroGeral("");
    setMensagemSucesso("");
    setErrosCampos({});

    if (!formulario.curso_id) {
      setErrosCampos((ant) => ({
        ...ant,
        curso_id: "Selecione o curso para abrir uma negociação de conflito.",
      }));
      return;
    }
    if (!motivoConflito.trim()) {
      setErrosCampos((ant) => ({
        ...ant,
        motivo_conflito: "Descreva o motivo do conflito para iniciar o alinhamento.",
      }));
      return;
    }

    setAbrindoNegociacao(true);
    try {
      // Garante que o evento exista e entre em EM_ALINHAMENTO antes da thread
      let eventoAlvo = eventoSalvoRecente;
      if (!eventoAlvo?.id) {
        eventoAlvo = await persistirEvento("EM_ALINHAMENTO");
        setEventoSalvoRecente(eventoAlvo);
        setFormulario((ant) => ({
          ...ant,
          id: eventoAlvo.id,
          status: "EM_ALINHAMENTO",
        }));
      }

      const primeiroConflitoComRef = analiseConflito?.conflitos?.find(
        (c) => c.referencia_id && c.referencia_id !== eventoAlvo.id
      );

      const payloadNegociacao = {
        curso_id: Number(formulario.curso_id),
        turma_base_id: formulario.turma_base_id
          ? Number(formulario.turma_base_id)
          : null,
        evento_principal_id: eventoAlvo.id,
        evento_conflitante_id: primeiroConflitoComRef?.referencia_id || null,
        data_conflito: formulario.data_evento,
        nova_data_proposta: novaDataProposta || null,
        motivo_conflito: motivoConflito.trim(),
      };

      const resposta = await fetch(`${API_BASE_URL}/negociacoes-conflito/save`, {
        method: "POST",
        headers: montarHeaders(token, true),
        body: JSON.stringify(payloadNegociacao),
      });
      const data = await resposta.json().catch(() => null);

      if (resposta.status === 400) {
        const campos = normalizarErrosCampos(data?.fields);
        if (Object.keys(campos).length > 0) {
          setErrosCampos(campos);
        }
        throw new Error(
          data?.error || data?.message || "Erro ao validar dados da negociação."
        );
      }
      if (!resposta.ok) {
        verificarSessaoExpiradaResposta(resposta);
        throw new Error(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
      }

      setMensagemSucesso(
        "Negociação de conflito aberta. O evento entrou em alinhamento."
      );
      setMostrarPainelNegociacao(false);
      if (onNegociacaoAberta) {
        onNegociacaoAberta(data, eventoAlvo);
      }
    } catch (erro) {
      setErroGeral(
        sanitizarMensagemErro(
          erro?.message || "Não foi possível abrir a negociação de conflito."
        )
      );
    } finally {
      setAbrindoNegociacao(false);
    }
  }

  function handleCancelar() {
    setErrosCampos({});
    setErroGeral("");
    setMensagemSucesso("");
    if (onCancelar) {
      onCancelar();
    }
  }

  function obterClasseInput(campo) {
    const possuiErro = Boolean(errosCampos[campo]);
    return `w-full min-h-[42px] rounded-lg border bg-[var(--bg-surface)] px-3.5 py-2 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] transition-colors duration-150 focus:outline-none ${
      possuiErro
        ? "border-[var(--color-danger)] focus:border-[var(--color-danger)]"
        : "border-[var(--border-subtle)] focus:border-[var(--color-primary)]"
    }`;
  }

  return (
    <section
      aria-labelledby="titulo-form-evento-academico"
      className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 space-y-6 shadow-[var(--shadow-surface)]"
    >
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 pb-5 border-b border-[var(--border-subtle)]">
        <div>
          <h2
            id="titulo-form-evento-academico"
            className="text-lg sm:text-xl font-semibold text-[var(--text-primary)] tracking-tight"
          >
            {formulario.id ? "Editar evento acadêmico" : "Novo evento acadêmico"}
          </h2>
        </div>

        <button
          type="button"
          onClick={handleSugerirMelhoresDatas}
          disabled={buscandoSugestoes || !formulario.oferta_disciplina_id}
          className="min-h-[40px] px-4 py-2 rounded-lg border border-[var(--color-primary)] bg-[var(--color-sage-soft)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-50 text-[var(--text-primary)] text-sm font-semibold inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer transition-colors"
        >
          {buscandoSugestoes ? (
            <Loader2 className="w-4 h-4 animate-spin shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
          ) : (
            <Sparkles className="w-4 h-4 shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
          )}
          <span>Sugerir Melhores Datas</span>
        </button>
      </div>

      {mensagemSucesso && (
        <div
          role="status"
          className="rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-start gap-2.5"
        >
          <CheckCircle2 className="w-5 h-5 shrink-0 mt-0.5 text-[var(--color-success)]" aria-hidden="true" />
          <span>{mensagemSucesso}</span>
        </div>
      )}

      {erroGeral && (
        <div
          role="alert"
          className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-start gap-2.5"
        >
          <AlertCircle className="w-5 h-5 shrink-0 mt-0.5 text-[var(--color-danger)]" aria-hidden="true" />
          <span>{erroGeral}</span>
        </div>
      )}

      {/* Formulário principal */}
      <form onSubmit={handleSubmit} noValidate className="space-y-5">
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {/* Título */}
          <div className="md:col-span-2 lg:col-span-3">
            <label
              htmlFor="evento-titulo"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Título do evento <span className="text-[var(--color-danger)]">*</span>
            </label>
            <input
              id="evento-titulo"
              name="titulo"
              type="text"
              required
              maxLength={180}
              placeholder="Ex.: Avaliação I — Estruturas de Dados"
              value={formulario.titulo}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.titulo)}
              aria-describedby={errosCampos.titulo ? "erro-titulo" : undefined}
              className={obterClasseInput("titulo")}
            />
            {errosCampos.titulo && (
              <p id="erro-titulo" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.titulo}
              </p>
            )}
          </div>

          {/* Camada */}
          <div>
            <label
              htmlFor="evento-camada"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Categoria <span className="text-[var(--color-danger)]">*</span>
            </label>
            <select
              id="evento-camada"
              name="camada"
              value={formulario.camada}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.camada)}
              aria-describedby={errosCampos.camada ? "erro-camada" : undefined}
              className={obterClasseInput("camada")}
            >
              {OPCOES_CAMADA.map((op) => (
                <option key={op.valor} value={op.valor}>
                  {op.rotulo}
                </option>
              ))}
            </select>
            {errosCampos.camada && (
              <p id="erro-camada" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.camada}
              </p>
            )}
          </div>

          {/* Tipo do evento */}
          <div>
            <label
              htmlFor="evento-tipo"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Tipo de evento <span className="text-[var(--color-danger)]">*</span>
            </label>
            <select
              id="evento-tipo"
              name="tipo_evento"
              value={formulario.tipo_evento}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.tipo_evento)}
              aria-describedby={errosCampos.tipo_evento ? "erro-tipo_evento" : undefined}
              className={obterClasseInput("tipo_evento")}
            >
              {OPCOES_TIPO_EVENTO.map((op) => (
                <option key={op.valor} value={op.valor}>
                  {op.rotulo}
                </option>
              ))}
            </select>
            {errosCampos.tipo_evento && (
              <p id="erro-tipo_evento" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.tipo_evento}
              </p>
            )}
          </div>

          {/* Status */}
          <div>
            <label
              htmlFor="evento-status"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Status
            </label>
            <select
              id="evento-status"
              name="status"
              value={formulario.status}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.status)}
              aria-describedby={errosCampos.status ? "erro-status" : undefined}
              className={obterClasseInput("status")}
            >
              {OPCOES_STATUS.map((op) => (
                <option key={op.valor} value={op.valor}>
                  {op.rotulo}
                </option>
              ))}
            </select>
            {errosCampos.status && (
              <p id="erro-status" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.status}
              </p>
            )}
          </div>

          {/* Curso / Público-alvo do DA */}
          <div>
            <label
              htmlFor="evento-curso"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              {ehEventoDa ? "Público-alvo do evento (DA)" : "Curso"}
            </label>
            <select
              id="evento-curso"
              name="curso_id"
              value={formulario.curso_id}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.curso_id)}
              aria-describedby={errosCampos.curso_id ? "erro-curso_id" : undefined}
              className={obterClasseInput("curso_id")}
            >
              {ehEventoDa ? (
                opcoesPublicoAlvoDa.map((opcao) => (
                  <option key={opcao.valor || "CONJUNTO"} value={opcao.valor}>
                    {opcao.rotulo}
                  </option>
                ))
              ) : (
                <>
                  <option value="">Selecione um curso (se aplicável)</option>
                  {cursos.map((curso) => (
                    <option key={curso.id} value={curso.id}>
                      {curso.sigla} — {curso.nome}
                    </option>
                  ))}
                </>
              )}
            </select>
            {errosCampos.curso_id && (
              <p id="erro-curso_id" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.curso_id}
              </p>
            )}
          </div>

          {/* Oferta de disciplina */}
          <div>
            <label
              htmlFor="evento-oferta"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Oferta de disciplina
            </label>
            <select
              id="evento-oferta"
              name="oferta_disciplina_id"
              value={formulario.oferta_disciplina_id}
              onChange={handleChange}
              disabled={enviando || ehEventoDa}
              aria-invalid={Boolean(errosCampos.oferta_disciplina_id)}
              aria-describedby={
                errosCampos.oferta_disciplina_id ? "erro-oferta_disciplina_id" : undefined
              }
              className={obterClasseInput("oferta_disciplina_id")}
            >
              <option value="">
                {ehEventoDa
                  ? "Não aplicável a eventos do DA"
                  : "Selecione uma oferta de disciplina"}
              </option>
              {ofertasFiltradas.map((oferta) => (
                <option key={oferta.id} value={oferta.id}>
                  {oferta.codigo_oferta || `Oferta #${oferta.id}`}
                  {oferta.diario_suap ? ` · Diário ${oferta.diario_suap}` : ""}
                </option>
              ))}
            </select>
            {errosCampos.oferta_disciplina_id && (
              <p
                id="erro-oferta_disciplina_id"
                className="mt-1.5 text-xs font-medium text-[var(--color-danger)]"
              >
                {errosCampos.oferta_disciplina_id}
              </p>
            )}
          </div>

          {/* Turma base */}
          <div>
            <label
              htmlFor="evento-turma"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Turma base
            </label>
            <select
              id="evento-turma"
              name="turma_base_id"
              value={formulario.turma_base_id}
              onChange={handleChange}
              disabled={enviando || ehEventoDaConjunto}
              aria-invalid={Boolean(errosCampos.turma_base_id)}
              aria-describedby={errosCampos.turma_base_id ? "erro-turma_base_id" : undefined}
              className={obterClasseInput("turma_base_id")}
            >
              <option value="">
                {ehEventoDaConjunto
                  ? "Não aplicável (evento conjunto ADS + MIND)"
                  : "Todas / opcional"}
              </option>
              {turmasFiltradas.map((turma) => (
                <option key={turma.id} value={turma.id}>
                  {turma.codigo || turma.nome || `Turma #${turma.id}`}
                </option>
              ))}
            </select>
            {errosCampos.turma_base_id && (
              <p id="erro-turma_base_id" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.turma_base_id}
              </p>
            )}
          </div>

          {/* Data */}
          <div>
            <label
              htmlFor="evento-data"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Data do evento <span className="text-[var(--color-danger)]">*</span>
            </label>
            <input
              id="evento-data"
              name="data_evento"
              type="date"
              required
              value={formulario.data_evento}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.data_evento)}
              aria-describedby={errosCampos.data_evento ? "erro-data_evento" : undefined}
              className={`${obterClasseInput("data_evento")} font-mono tabular-nums`}
            />
            {errosCampos.data_evento && (
              <p id="erro-data_evento" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.data_evento}
              </p>
            )}
          </div>

          {/* Faixa horária */}
          <div>
            <label
              htmlFor="evento-faixa"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Faixa de horário
            </label>
            <select
              id="evento-faixa"
              name="faixa_horario_id"
              value={formulario.faixa_horario_id}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.faixa_horario_id)}
              aria-describedby={
                errosCampos.faixa_horario_id ? "erro-faixa_horario_id" : undefined
              }
              className={obterClasseInput("faixa_horario_id")}
            >
              <option value="">Dia inteiro / a definir</option>
              {faixas.map((faixa) => (
                <option key={faixa.id} value={faixa.id}>
                  {faixa.codigoSuap || `Faixa #${faixa.id}`} (
                  {formatarHoraCurta(faixa.horaInicio)}–{formatarHoraCurta(faixa.horaFim)})
                </option>
              ))}
            </select>
            {errosCampos.faixa_horario_id && (
              <p id="erro-faixa_horario_id" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.faixa_horario_id}
              </p>
            )}
          </div>

          {/* Local */}
          <div>
            <label
              htmlFor="evento-local"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Local / Sala
            </label>
            <input
              id="evento-local"
              name="local_evento"
              type="text"
              maxLength={120}
              placeholder="Ex.: Laboratório 02 ou Auditório"
              value={formulario.local_evento}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.local_evento)}
              aria-describedby={errosCampos.local_evento ? "erro-local_evento" : undefined}
              className={obterClasseInput("local_evento")}
            />
            {errosCampos.local_evento && (
              <p id="erro-local_evento" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.local_evento}
              </p>
            )}
          </div>

          {/* Peso na nota */}
          <div>
            <label
              htmlFor="evento-peso"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Peso na nota (0 a 100)
            </label>
            <input
              id="evento-peso"
              name="peso_nota"
              type="number"
              min="0"
              max="100"
              step="0.5"
              placeholder="Ex.: 10.0"
              value={formulario.peso_nota}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.peso_nota)}
              aria-describedby={errosCampos.peso_nota ? "erro-peso_nota" : undefined}
              className={`${obterClasseInput("peso_nota")} font-mono tabular-nums`}
            />
            {errosCampos.peso_nota && (
              <p id="erro-peso_nota" className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.peso_nota}
              </p>
            )}
          </div>

          {/* Descrição */}
          <div className="md:col-span-2">
            <label
              htmlFor="evento-descricao"
              className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
            >
              Descrição / Conteúdo
            </label>
            <input
              id="evento-descricao"
              name="descricao"
              type="text"
              placeholder="Orientações gerais, unidades cobradas ou requisitos"
              value={formulario.descricao}
              onChange={handleChange}
              disabled={enviando}
              aria-invalid={Boolean(errosCampos.descricao)}
              className={obterClasseInput("descricao")}
            />
            {errosCampos.descricao && (
              <p className="mt-1.5 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.descricao}
              </p>
            )}
          </div>
        </div>

        {/* Propagação Camada 2B */}
        <div className="pt-1">
          <label className="inline-flex items-center gap-3 min-h-[40px] cursor-pointer select-none">
            <input
              id="evento-impacta"
              name="impacta_outros_horarios"
              type="checkbox"
              checked={formulario.impacta_outros_horarios}
              onChange={handleChange}
              disabled={enviando}
              className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
            />
            <span className="text-sm text-[var(--text-secondary)]">
              Impacta outros horários
            </span>
          </label>
        </div>

        {/* Painel de Checagem de Conflitos */}
        <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] p-4 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <Search className="w-4 h-4 text-[var(--text-secondary)] shrink-0" aria-hidden="true" />
              <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                Verificação de conflitos
              </h3>
            </div>
            <button
              type="button"
              onClick={executarChecagemConflitos}
              disabled={checandoConflitos || !formulario.data_evento}
              className="text-xs font-semibold text-[var(--color-primary)] hover:underline disabled:opacity-50 cursor-pointer"
            >
              {checandoConflitos ? "Verificando..." : "Reverificar agora"}
            </button>
          </div>

          {!formulario.data_evento ? (
            <p className="text-xs text-[var(--text-secondary)]">
              Informe a data para verificar conflitos.
            </p>
          ) : checandoConflitos ? (
            <div className="flex items-center gap-2 text-xs text-[var(--text-secondary)]">
              <Loader2 className="w-3.5 h-3.5 animate-spin text-[var(--color-primary)]" aria-hidden="true" />
              <span>Consultando sobreposições, carga diária e disponibilidade docente...</span>
            </div>
          ) : erroConflito ? (
            <p className="rounded-lg border border-[var(--color-warning)] bg-[var(--color-warning-soft)] px-3 py-2 text-xs text-[var(--text-primary)]">
              {erroConflito}
            </p>
          ) : analiseConflito ? (
            <div className="space-y-3">
              <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-[var(--text-secondary)]">
                <span className="font-semibold text-[var(--text-primary)]">
                  Situação:{" "}
                  <span
                    className={
                      analiseConflito.possui_conflito
                        ? analiseConflito.severidade_maxima === "CRITICA"
                          ? "text-[var(--color-danger)]"
                          : "underline decoration-[var(--color-warning)] decoration-2 underline-offset-2"
                        : "text-[var(--color-success)]"
                    }
                  >
                    {analiseConflito.possui_conflito
                      ? `Conflito (${
                          ROTULOS_SEVERIDADE[analiseConflito.severidade_maxima] ||
                          "Detectado"
                        })`
                      : "Sem conflitos detectados"}
                  </span>
                </span>
                <span aria-hidden="true">·</span>
                <span className="font-mono tabular-nums">
                  Críticos: {analiseConflito.total_conflitos_criticos ?? 0}
                </span>
                <span aria-hidden="true">·</span>
                <span className="font-mono tabular-nums">
                  Moderados: {analiseConflito.total_conflitos_moderados ?? 0}
                </span>
                <span aria-hidden="true">·</span>
                <span>
                  Docente multi-curso:{" "}
                  <strong className="text-[var(--text-primary)]">
                    {analiseConflito.disponivel_docente_multicurso ? "Disponível" : "Ocupado"}
                  </strong>
                </span>
                <span aria-hidden="true">·</span>
                <span>
                  Agenda pessoal:{" "}
                  <strong className="text-[var(--text-primary)]">
                    {analiseConflito.disponivel_docente_camada_4 ? "Livre" : "Indisponível"}
                  </strong>
                </span>
              </div>

              {analiseConflito.possui_alerta_napne && (
                <div className="rounded-lg border border-[var(--border-strong)] bg-[var(--color-sage-soft)] px-3 py-2 text-xs text-[var(--text-primary)] flex items-center gap-2">
                  <ShieldAlert className="w-4 h-4 shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
                  <span>
                    Atendimento especializado:{" "}
                    <strong className="font-mono tabular-nums">
                      {analiseConflito.qtd_estudantes_napne ?? 0}
                    </strong>{" "}
                    estudante(s) na turma com atendimento educacional especializado.
                  </span>
                </div>
              )}

              {Array.isArray(analiseConflito.conflitos) &&
                analiseConflito.conflitos.length > 0 && (
                  <ul className="divide-y divide-[var(--border-subtle)] rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface)]">
                    {analiseConflito.conflitos.map((conflito, idx) => (
                      <li
                        key={`${conflito.codigo || "c"}-${idx}`}
                        className="p-3 flex flex-col sm:flex-row sm:items-start sm:justify-between gap-2 text-xs"
                      >
                        <div className="space-y-0.5">
                          <p className="font-semibold text-[var(--text-primary)]">
                            {conflito.mensagem}
                          </p>
                          <p className="text-[var(--text-muted)]">
                            {formatarCategoriaConflito(conflito.categoria)}
                            {conflito.norma_referencia
                              ? ` · ${conflito.norma_referencia}`
                              : ""}
                            {conflito.qtd_alunos_afetados > 0
                              ? ` · ${conflito.qtd_alunos_afetados} aluno(s) impactado(s)`
                              : ""}
                          </p>
                        </div>
                        <span
                          className={`inline-flex items-center px-2 py-0.5 rounded-md border text-[11px] font-semibold whitespace-nowrap self-start ${
                            conflito.severidade === "CRITICA"
                              ? "bg-[var(--color-danger-soft)] text-[var(--text-primary)] border-[var(--color-danger)]"
                              : "bg-[var(--color-warning-soft)] text-[var(--text-primary)] border-[var(--color-warning)]"
                          }`}
                        >
                          {ROTULOS_SEVERIDADE[conflito.severidade] || "Atenção"}
                        </span>
                      </li>
                    ))}
                  </ul>
                )}

              {analiseConflito.possui_conflito && (
                <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
                  <p className="text-xs text-[var(--text-secondary)]">
                    Deseja alinhar a data com docentes e representantes antes de confirmar?
                  </p>
                  <button
                    type="button"
                    onClick={handleAlternarPainelNegociacao}
                    className="min-h-[38px] px-3.5 py-1.5 rounded-lg border border-[var(--color-warning)] bg-[var(--color-warning-soft)] hover:bg-[var(--bg-surface-hover)] text-[var(--text-primary)] text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer transition-colors"
                  >
                    <MessageSquarePlus className="w-3.5 h-3.5 shrink-0 text-[var(--color-warning)]" aria-hidden="true" />
                    <span>Abrir Negociação</span>
                  </button>
                </div>
              )}
            </div>
          ) : null}
        </div>

        {/* Painel de Melhores Datas Sugeridas */}
        {(erroSugestoes || sugestoesDatas) && (
          <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-4 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <CalendarCheck2 className="w-4 h-4 text-[var(--color-primary)]" aria-hidden="true" />
                <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                  Melhores datas ranqueadas (0–100)
                </h3>
              </div>
              {sugestoesDatas && (
                <span className="text-xs text-[var(--text-muted)] font-mono tabular-nums">
                  Ideais: {sugestoesDatas.total_opcoes_verde ?? 0} · Com atenção:{" "}
                  {sugestoesDatas.total_opcoes_amarelo ?? 0}
                </span>
              )}
            </div>

            {erroSugestoes && (
              <p className="text-xs font-medium text-[var(--color-danger)]">{erroSugestoes}</p>
            )}

            {sugestoesDatas &&
              Array.isArray(sugestoesDatas.opcoes) &&
              (sugestoesDatas.opcoes.length === 0 ? (
                <p className="text-xs text-[var(--text-secondary)]">
                  Nenhuma data disponível na janela analisada.
                </p>
              ) : (
                <div className="divide-y divide-[var(--border-subtle)] border border-[var(--border-subtle)] rounded-xl">
                  {sugestoesDatas.opcoes.map((opcao, idx) => (
                    <div
                      key={`${opcao.data}-${opcao.faixa_horario_id}-${idx}`}
                      className="p-3 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3"
                    >
                      <div className="space-y-0.5">
                        <div className="flex flex-wrap items-center gap-2 text-xs">
                          <span className="font-mono tabular-nums font-semibold text-[var(--text-primary)]">
                            {formatarDataBr(opcao.data)} (
                            {ROTULOS_DIA_SEMANA[opcao.dia_semana] || opcao.dia_semana})
                          </span>
                          <span aria-hidden="true" className="text-[var(--text-muted)]">·</span>
                          <span className="font-mono tabular-nums text-[var(--text-secondary)]">
                            {opcao.faixa_horario_codigo}{" "}
                            {opcao.hora_inicio
                              ? `(${formatarHoraCurta(opcao.hora_inicio)}–${formatarHoraCurta(
                                  opcao.hora_fim
                                )})`
                              : ""}
                          </span>
                          <span
                            className={`px-2 py-0.5 rounded-md border text-[11px] font-semibold ${
                              opcao.classificacao === "VERDE"
                                ? "bg-[var(--color-success-soft)] text-[var(--text-primary)] border-[var(--color-success)]"
                                : "bg-[var(--color-warning-soft)] text-[var(--text-primary)] border-[var(--color-warning)]"
                            }`}
                          >
                            {ROTULOS_CLASSIFICACAO[opcao.classificacao] || "Disponível"} ·{" "}
                            {opcao.score}/100
                          </span>
                          {opcao.eh_sabado_referencia && (
                            <span className="text-[var(--color-primary)] font-medium">
                              Sábado letivo
                            </span>
                          )}
                        </div>
                        {Array.isArray(opcao.motivos) && opcao.motivos.length > 0 && (
                          <p className="text-xs text-[var(--text-muted)]">
                            {opcao.motivos.join(" · ")}
                          </p>
                        )}
                      </div>

                      <button
                        type="button"
                        onClick={() => handleAplicarSlotSugerido(opcao)}
                        className="min-h-[36px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-semibold text-[var(--text-primary)] whitespace-nowrap shrink-0 cursor-pointer transition-colors"
                      >
                        Aplicar data e faixa
                      </button>
                    </div>
                  ))}
                </div>
              ))}
          </div>
        )}

        {/* Ações principais do formulário */}
        <div className="pt-4 border-t border-[var(--border-subtle)] flex flex-col-reverse sm:flex-row sm:items-center sm:justify-between gap-3">
          <button
            type="button"
            onClick={handleAlternarPainelNegociacao}
            className="min-h-[42px] px-4 py-2 rounded-lg border border-[var(--color-warning)] bg-[var(--bg-surface)] hover:bg-[var(--color-warning-soft)] text-[var(--text-primary)] text-sm font-medium inline-flex items-center justify-center gap-2 whitespace-nowrap cursor-pointer transition-colors"
          >
            <MessageSquarePlus className="w-4 h-4 shrink-0 text-[var(--color-warning)]" aria-hidden="true" />
            <span>
              {mostrarPainelNegociacao ? "Ocultar negociação" : "Abrir Negociação"}
            </span>
          </button>

          <div className="flex flex-col-reverse sm:flex-row sm:items-center gap-2.5">
            {onCancelar && (
              <button
                type="button"
                onClick={handleCancelar}
                disabled={enviando}
                className="min-h-[42px] px-4 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-sm font-medium text-[var(--text-primary)] whitespace-nowrap cursor-pointer transition-colors"
              >
                Cancelar
              </button>
            )}

            <button
              type="submit"
              disabled={enviando}
              className="min-h-[42px] px-5 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center justify-center gap-2 whitespace-nowrap cursor-pointer transition-colors"
            >
              {enviando ? (
                <>
                  <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />
                  <span>Salvando...</span>
                </>
              ) : (
                <>
                  <Save className="w-4 h-4" aria-hidden="true" />
                  <span>{formulario.id ? "Atualizar evento" : "Salvar evento"}</span>
                </>
              )}
            </button>
          </div>
        </div>
      </form>

      {/* Painel contextualizado de Abertura de Negociação */}
      {mostrarPainelNegociacao && (
        <form
          onSubmit={handleAbrirNegociacao}
          noValidate
          className="rounded-xl border border-[var(--color-warning)] bg-[var(--color-warning-soft)] p-4 space-y-4"
        >
          <div className="flex items-start gap-2.5">
            <AlertTriangle
              className="w-4 h-4 text-[var(--color-warning)] shrink-0 mt-0.5"
              aria-hidden="true"
            />
            <div>
              <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                Abrir negociação de conflito
              </h3>
              <p className="text-xs text-[var(--text-secondary)]">
                O evento será colocado em alinhamento e uma conversa será aberta na Central de Mediação.
              </p>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <div className="md:col-span-2">
              <label
                htmlFor="negociacao-motivo"
                className="block text-xs font-medium text-[var(--text-primary)] mb-1"
              >
                Motivo do conflito <span className="text-[var(--color-danger)]">*</span>
              </label>
              <input
                id="negociacao-motivo"
                type="text"
                required
                value={motivoConflito}
                onChange={(e) => setMotivoConflito(e.target.value)}
                placeholder="Ex.: Sobreposição de prova presencial com outra disciplina da mesma turma"
                className={obterClasseInput("motivo_conflito")}
              />
              {errosCampos.motivo_conflito && (
                <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                  {errosCampos.motivo_conflito}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="negociacao-nova-data"
                className="block text-xs font-medium text-[var(--text-primary)] mb-1"
              >
                Nova data proposta (opcional)
              </label>
              <input
                id="negociacao-nova-data"
                type="date"
                value={novaDataProposta}
                onChange={(e) => setNovaDataProposta(e.target.value)}
                className={`${obterClasseInput("nova_data_proposta")} font-mono tabular-nums`}
              />
            </div>
          </div>

          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              onClick={() => setMostrarPainelNegociacao(false)}
              disabled={abrindoNegociacao}
              className="min-h-[40px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] cursor-pointer transition-colors"
            >
              Fechar
            </button>
            <button
              type="submit"
              disabled={abrindoNegociacao}
              className="min-h-[40px] px-4 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-xs font-semibold inline-flex items-center gap-2 whitespace-nowrap cursor-pointer transition-colors"
            >
              {abrindoNegociacao ? (
                <>
                  <Loader2 className="w-3.5 h-3.5 animate-spin" aria-hidden="true" />
                  <span>Abrindo negociação...</span>
                </>
              ) : (
                <>
                  <MessageSquarePlus className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>Confirmar abertura de negociação</span>
                </>
              )}
            </button>
          </div>
        </form>
      )}
    </section>
  );
}
