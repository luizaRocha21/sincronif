import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  Award,
  CheckCircle2,
  Edit3,
  Loader2,
  Plus,
  RefreshCw,
  Save,
  Trash2,
  X,
} from "lucide-react";
import { useAuth } from "./AuthContext.jsx";
import {
  obterTokenAutenticacao,
  sanitizarMensagemErro,
} from "../services/api.js";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

const ESTADO_FORM_INICIAL = {
  id: null,
  publico_alvo_da: "",
  titulo: "",
  descricao: "",
  data_evento: "",
  faixa_horario_id: "",
  local_evento: "",
  status: "PREVISTO",
  impacta_outros_horarios: false,
};

const ROTULOS_TIPO_EVENTO = {
  EVENTO_ESTUDANTIL: "Evento estudantil",
  EVENTO_CURSO: "Evento do curso",
  PROVA_PRESENCIAL: "Prova presencial",
  AVALIACAO: "Avaliação",
  ENTREGA_TRABALHO: "Entrega de trabalho",
  SEMINARIO: "Seminário",
  DEFESA_TCC: "Defesa de TCC",
  PALESTRA: "Palestra",
  REUNIAO: "Reunião",
  ATIVIDADE_EXTENSAO: "Atividade de extensão",
  OUTRO: "Evento do curso",
};

const ROTULOS_STATUS_EVENTO = {
  PREVISTO: "Previsto",
  CONFIRMADO: "Confirmado",
  EM_ALINHAMENTO: "Em alinhamento",
  REMARCADO: "Remarcado",
  CANCELADO: "Cancelado",
};

const MAPA_CHAVES_CAMPO = {
  dataEvento: "data_evento",
  faixaHorarioId: "faixa_horario_id",
  localEvento: "local_evento",
  tipoEvento: "tipo_evento",
  cursoId: "curso_id",
};

function normalizarErrosCampos(fields) {
  if (!fields || typeof fields !== "object") {
    return {};
  }
  const mapa = {};
  Object.entries(fields).forEach(([chave, msg]) => {
    const snake = MAPA_CHAVES_CAMPO[chave] || chave;
    mapa[snake] = msg;
    mapa[chave] = msg;
  });
  return mapa;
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

function formatarHoraCurta(valor) {
  if (!valor) {
    return "";
  }
  return String(valor).slice(0, 5);
}

/**
 * Módulo de Gestão do Diretório Acadêmico (DA).
 * Exibido exclusivamente quando o usuário autenticado possui MandatoDA ativo/vigente,
 * permitindo CRUD completo de eventos estudantis na Camada 2B (GERAL_CURSO) do seu curso.
 */
export default function ModuloGestaoDA({
  mandatoAtivoProp = null,
  token = null,
}) {
  const auth = useAuth();
  const cursosMandatoAuth = useMemo(() => {
    return Array.isArray(auth?.usuario?.mandatosDaVigentesCursos)
      ? auth.usuario.mandatosDaVigentesCursos
      : [];
  }, [auth?.usuario?.mandatosDaVigentesCursos]);

  const [mandatosVigentes, setMandatosVigentes] = useState([]);
  const [verificandoMandato, setVerificandoMandato] = useState(
    !mandatoAtivoProp && cursosMandatoAuth.length === 0
  );

  const [cursos, setCursos] = useState([]);
  const [faixas, setFaixas] = useState([]);
  const [cursoSelecionadoId, setCursoSelecionadoId] = useState(() => {
    if (mandatoAtivoProp?.cursoId) {
      return String(mandatoAtivoProp.cursoId);
    }
    if (cursosMandatoAuth.length > 0) {
      return String(cursosMandatoAuth[0]);
    }
    return "";
  });

  const [eventosCamada2B, setEventosCamada2B] = useState([]);
  const [carregandoEventos, setCarregandoEventos] = useState(false);
  const [erro, setErro] = useState("");
  const [avisoSucesso, setAvisoSucesso] = useState("");

  // Estado do formulário CRUD
  const [mostrarFormulario, setMostrarFormulario] = useState(false);
  const [formulario, setFormulario] = useState(ESTADO_FORM_INICIAL);
  const [errosCampos, setErrosCampos] = useState({});
  const [salvando, setSalvando] = useState(false);
  const [eventoEmExclusaoId, setEventoEmExclusaoId] = useState(null);
  const [excluindoId, setExcluindoId] = useState(null);

  // Verifica mandatos vigentes na API quando usuário tem sessão ativa
  useEffect(() => {
    if (mandatoAtivoProp) {
      setMandatosVigentes([mandatoAtivoProp]);
      setCursoSelecionadoId(String(mandatoAtivoProp.cursoId));
      setVerificandoMandato(false);
      return;
    }

    if (cursosMandatoAuth.length === 0) {
      setMandatosVigentes([]);
      setVerificandoMandato(false);
      return;
    }

    let ativo = true;
    async function carregarMandatosECatalogos() {
      setVerificandoMandato(true);
      const headers = montarHeaders(token, false);
      const [mandatosRes, cursosRes, faixasRes] = await Promise.allSettled([
        fetch(`${API_BASE_URL}/mandatos-da/findall?size=50`, { headers }).then(
          (r) => (r.ok ? r.json() : { content: [] })
        ),
        fetch(`${API_BASE_URL}/cursos/findall?size=50`, { headers }).then((r) =>
          r.ok ? r.json() : { content: [] }
        ),
        fetch(`${API_BASE_URL}/faixas-horario/findall?size=50`, {
          headers,
        }).then((r) => (r.ok ? r.json() : { content: [] })),
      ]);

      if (!ativo) {
        return;
      }

      if (mandatosRes.status === "fulfilled") {
        const lista = Array.isArray(mandatosRes.value?.content)
          ? mandatosRes.value.content
          : [];
        const filtrados = lista.filter(
          (m) =>
            Boolean(m.ativo) &&
            Boolean(m.vigente) &&
            cursosMandatoAuth.some((id) => Number(id) === Number(m.cursoId))
        );
        setMandatosVigentes(filtrados);
      }

      if (cursosRes.status === "fulfilled") {
        setCursos(
          Array.isArray(cursosRes.value?.content) ? cursosRes.value.content : []
        );
      }

      if (faixasRes.status === "fulfilled") {
        setFaixas(
          Array.isArray(faixasRes.value?.content) ? faixasRes.value.content : []
        );
      }

      setCursoSelecionadoId((atual) =>
        atual ? atual : String(cursosMandatoAuth[0])
      );
      setVerificandoMandato(false);
    }

    carregarMandatosECatalogos();
    return () => {
      ativo = false;
    };
  }, [cursosMandatoAuth, mandatoAtivoProp, token]);

  const possuiMandatoAtivo = useMemo(() => {
    if (mandatoAtivoProp) {
      return Boolean(mandatoAtivoProp.ativo && mandatoAtivoProp.vigente !== false);
    }
    return cursosMandatoAuth.length > 0;
  }, [cursosMandatoAuth.length, mandatoAtivoProp]);

  const cursosPermitidosDa = useMemo(() => {
    if (mandatoAtivoProp?.cursoId) {
      return [Number(mandatoAtivoProp.cursoId)];
    }
    return cursosMandatoAuth.map((id) => Number(id));
  }, [cursosMandatoAuth, mandatoAtivoProp]);

  const mandatoDoCursoAtual = useMemo(() => {
    return (
      mandatosVigentes.find(
        (m) => String(m.cursoId) === String(cursoSelecionadoId)
      ) || null
    );
  }, [cursoSelecionadoId, mandatosVigentes]);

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

    if (cursoSelecionadoId && !idsAdicionados.has(String(cursoSelecionadoId))) {
      lista.push({
        valor: String(cursoSelecionadoId),
        rotulo: `DA do Curso #${cursoSelecionadoId}`,
      });
    }

    lista.push({
      valor: "CONJUNTO",
      rotulo: "Evento Conjunto · DA ADS + MIND",
    });

    return lista;
  }, [cursos, cursoSelecionadoId]);

  const carregarEventosCamada2B = useCallback(async () => {
    if (!possuiMandatoAtivo || !cursoSelecionadoId) {
      return;
    }
    setCarregandoEventos(true);
    setErro("");

    try {
      const resposta = await fetch(
        `${API_BASE_URL}/eventos-academicos/camada-2b/${encodeURIComponent(
          cursoSelecionadoId
        )}?size=100`,
        {
          method: "GET",
          headers: montarHeaders(token, false),
        }
      );
      const data = await resposta.json().catch(() => null);
      if (!resposta.ok) {
        throw new Error(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
      }
      setEventosCamada2B(Array.isArray(data?.content) ? data.content : []);
    } catch (err) {
      setErro(
        sanitizarMensagemErro(
          err?.message || "Não foi possível carregar os eventos estudantis do curso."
        )
      );
    } finally {
      setCarregandoEventos(false);
    }
  }, [cursoSelecionadoId, possuiMandatoAtivo, token]);

  useEffect(() => {
    carregarEventosCamada2B();
  }, [carregarEventosCamada2B]);

  // Exibido SOMENTE quando há MandatoDA ativo/vigente
  if (!verificandoMandato && !possuiMandatoAtivo) {
    return null;
  }

  function handleAlterarCurso(event) {
    setCursoSelecionadoId(event.target.value);
    setMostrarFormulario(false);
    setFormulario(ESTADO_FORM_INICIAL);
    setAvisoSucesso("");
    setErro("");
  }

  function handleChange(event) {
    const { name, value, type, checked } = event.target;
    setFormulario((anterior) => ({
      ...anterior,
      [name]: type === "checkbox" ? checked : value,
    }));
    if (errosCampos[name]) {
      setErrosCampos((anterior) => {
        const proximo = { ...anterior };
        delete proximo[name];
        return proximo;
      });
    }
  }

  function handleNovoEventoDa() {
    setFormulario({
      ...ESTADO_FORM_INICIAL,
      publico_alvo_da: cursoSelecionadoId ? String(cursoSelecionadoId) : "CONJUNTO",
    });
    setErrosCampos({});
    setErro("");
    setAvisoSucesso("");
    setMostrarFormulario(true);
  }

  function handleEditarEventoDa(evento) {
    setFormulario({
      id: evento.id,
      publico_alvo_da:
        evento.curso_id === null || evento.curso_id === undefined
          ? "CONJUNTO"
          : String(evento.curso_id),
      titulo: evento.titulo || "",
      descricao: evento.descricao || "",
      data_evento: evento.data_evento || "",
      faixa_horario_id: evento.faixa_horario_id
        ? String(evento.faixa_horario_id)
        : "",
      local_evento: evento.local_evento || "",
      status: evento.status || "PREVISTO",
      impacta_outros_horarios: Boolean(evento.impacta_outros_horarios),
    });
    setErrosCampos({});
    setErro("");
    setAvisoSucesso("");
    setMostrarFormulario(true);
  }

  function handleCancelarFormulario() {
    setMostrarFormulario(false);
    setFormulario(ESTADO_FORM_INICIAL);
    setErrosCampos({});
  }

  async function handleSalvarEventoDa(event) {
    event.preventDefault();
    setErro("");
    setAvisoSucesso("");
    setErrosCampos({});
    setSalvando(true);

    const editando = Boolean(formulario.id);
    const endpoint = editando
      ? "/eventos-academicos/update"
      : "/eventos-academicos/save";
    const metodo = editando ? "PUT" : "POST";
    const ehEventoConjunto = formulario.publico_alvo_da === "CONJUNTO";
    const cursoIdDestino = ehEventoConjunto
      ? null
      : Number(formulario.publico_alvo_da || cursoSelecionadoId);

    const payload = {
      ...(editando ? { id: formulario.id } : {}),
      curso_id: cursoIdDestino,
      camada: "GERAL_CURSO",
      tipo_evento: "EVENTO_ESTUDANTIL",
      status: formulario.status || "PREVISTO",
      titulo: formulario.titulo.trim(),
      descricao: formulario.descricao.trim() || null,
      data_evento: formulario.data_evento || null,
      faixa_horario_id: formulario.faixa_horario_id
        ? Number(formulario.faixa_horario_id)
        : null,
      local_evento: formulario.local_evento.trim() || null,
      impacta_outros_horarios: Boolean(formulario.impacta_outros_horarios),
    };

    try {
      const resposta = await fetch(`${API_BASE_URL}${endpoint}`, {
        method: metodo,
        headers: montarHeaders(token, true),
        body: JSON.stringify(payload),
      });

      if (resposta.status === 204) {
        setAvisoSucesso(
          `Evento estudantil "${payload.titulo}" atualizado na agenda do curso.`
        );
        handleCancelarFormulario();
        await carregarEventosCamada2B();
        return;
      }

      const data = await resposta.json().catch(() => null);
      if (resposta.status === 400) {
        const campos = normalizarErrosCampos(data?.fields);
        if (Object.keys(campos).length > 0) {
          setErrosCampos(campos);
        }
        throw new Error(
          data?.error ||
            data?.message ||
            "Revise os campos destacados antes de salvar."
        );
      }

      if (!resposta.ok) {
        throw new Error(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
      }

      setAvisoSucesso(
        `Evento estudantil "${data?.titulo || payload.titulo}" publicado nos eventos do curso.`
      );
      handleCancelarFormulario();
      await carregarEventosCamada2B();
    } catch (err) {
      setErro(
        sanitizarMensagemErro(
          err?.message || "Não foi possível salvar o evento estudantil."
        )
      );
    } finally {
      setSalvando(false);
    }
  }

  async function handleConfirmarExclusao(eventoId) {
    setExcluindoId(eventoId);
    setErro("");
    setAvisoSucesso("");

    try {
      const resposta = await fetch(
        `${API_BASE_URL}/eventos-academicos/delete/${encodeURIComponent(
          eventoId
        )}`,
        {
          method: "DELETE",
          headers: montarHeaders(token, false),
        }
      );

      if (resposta.status !== 204 && !resposta.ok) {
        const data = await resposta.json().catch(() => null);
        throw new Error(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
      }

      setEventoEmExclusaoId(null);
      setAvisoSucesso("Evento estudantil removido da agenda do curso.");
      await carregarEventosCamada2B();
    } catch (err) {
      setErro(
        sanitizarMensagemErro(
          err?.message || "Não foi possível excluir o evento estudantil."
        )
      );
    } finally {
      setExcluindoId(null);
    }
  }

  function obterNomeCurso(cursoId) {
    if (cursoId === null || cursoId === undefined || cursoId === "") {
      return "DA Conjunto (ADS + MIND)";
    }
    const encontrado = cursos.find((c) => Number(c.id) === Number(cursoId));
    return encontrado
      ? `${encontrado.sigla} — ${encontrado.nome}`
      : `Curso #${cursoId}`;
  }

  function obterRotuloOrigemEventoDa(evento) {
    if (evento.propagado_camada_2b) {
      return "Avaliação / Disciplina";
    }
    if (
      evento.camada === "GERAL_CURSO" &&
      evento.tipo_evento === "EVENTO_ESTUDANTIL"
    ) {
      if (evento.curso_id === null || evento.curso_id === undefined) {
        return "DA Conjunto (ADS + MIND)";
      }
      const curso = cursos.find((c) => Number(c.id) === Number(evento.curso_id));
      const sigla = curso?.sigla || curso?.codigo;
      return sigla ? `DA de ${sigla}` : "Evento estudantil";
    }
    return ROTULOS_TIPO_EVENTO[evento.tipo_evento] || "Evento do curso";
  }

  return (
    <section
      aria-label="Módulo de Gestão do Diretório Acadêmico"
      className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 space-y-6 shadow-[var(--shadow-surface)]"
    >
      {/* Cabeçalho com identificação do MandatoDA vigente */}
      <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4 pb-5 border-b border-[var(--border-subtle)]">
        <div>
          <div className="flex flex-wrap items-center gap-2 text-xs text-[var(--color-primary)] font-medium">
            <Award className="w-4 h-4 shrink-0" aria-hidden="true" />
            <span>Mandato DA vigente</span>
            {mandatoDoCursoAtual?.nomeGestao && (
              <>
                <span aria-hidden="true">·</span>
                <span>{mandatoDoCursoAtual.nomeGestao}</span>
              </>
            )}
            {mandatoDoCursoAtual?.cargo && (
              <>
                <span aria-hidden="true">·</span>
                <span>{mandatoDoCursoAtual.cargo}</span>
              </>
            )}
            {mandatoDoCursoAtual?.dataFim && (
              <>
                <span aria-hidden="true">·</span>
                <span className="font-mono tabular-nums">
                  até {formatarDataBr(mandatoDoCursoAtual.dataFim)}
                </span>
              </>
            )}
          </div>
          <h2 className="mt-1 text-lg sm:text-xl font-semibold text-[var(--text-primary)] tracking-tight">
            Gestão do Diretório Acadêmico
          </h2>
          <p className="mt-1 text-sm text-[var(--text-secondary)]">
            Publique, edite e gerencie eventos estudantis diretamente na agenda do seu curso.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          {cursosPermitidosDa.length > 1 && (
            <select
              aria-label="Selecionar curso do mandato DA"
              value={cursoSelecionadoId}
              onChange={handleAlterarCurso}
              className="min-h-[40px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] focus:outline-none focus:border-[var(--color-primary)]"
            >
              {cursosPermitidosDa.map((id) => (
                <option key={id} value={id}>
                  {obterNomeCurso(id)}
                </option>
              ))}
            </select>
          )}

          <button
            type="button"
            onClick={carregarEventosCamada2B}
            disabled={carregandoEventos}
            className="min-h-[40px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer transition-colors"
          >
            <RefreshCw
              className={`w-3.5 h-3.5 ${
                carregandoEventos ? "animate-spin" : ""
              }`}
              aria-hidden="true"
            />
            <span>Atualizar</span>
          </button>

          <button
            type="button"
            onClick={handleNovoEventoDa}
            className="min-h-[40px] px-4 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center gap-2 whitespace-nowrap cursor-pointer transition-colors"
          >
            <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
            <span>Novo evento estudantil</span>
          </button>
        </div>
      </div>

      {avisoSucesso && (
        <div
          role="status"
          className="rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center gap-2"
        >
          <CheckCircle2 className="w-4 h-4 shrink-0 text-[var(--color-success)]" aria-hidden="true" />
          <span>{avisoSucesso}</span>
        </div>
      )}

      {erro && (
        <div
          role="alert"
          className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center gap-2"
        >
          <AlertCircle className="w-4 h-4 shrink-0 text-[var(--color-danger)]" aria-hidden="true" />
          <span>{erro}</span>
        </div>
      )}

      {/* Formulário Create / Update na Camada 2B */}
      {mostrarFormulario && (
        <form
          onSubmit={handleSalvarEventoDa}
          noValidate
          className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] p-4 sm:p-5 space-y-4"
        >
          <div className="flex items-center justify-between gap-2">
            <h3 className="text-sm font-semibold text-[var(--text-primary)]">
              {formulario.id
                ? "Editar evento estudantil"
                : "Publicar evento estudantil"}
            </h3>
            <button
              type="button"
              onClick={handleCancelarFormulario}
              aria-label="Fechar formulário"
              className="p-1 text-[var(--text-muted)] hover:text-[var(--text-primary)] cursor-pointer transition-colors"
            >
              <X className="w-4 h-4" aria-hidden="true" />
            </button>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            <div className="md:col-span-2">
              <label
                htmlFor="da-titulo"
                className="block text-xs font-medium text-[var(--text-primary)] mb-1"
              >
                Título do evento <span className="text-[var(--color-danger)]">*</span>
              </label>
              <input
                id="da-titulo"
                name="titulo"
                type="text"
                required
                maxLength={180}
                value={formulario.titulo}
                onChange={handleChange}
                placeholder="Ex.: Assembleia Geral do DA / Semana Acadêmica"
                aria-invalid={Boolean(errosCampos.titulo)}
                className={`w-full min-h-[42px] px-3 py-2 rounded-lg border bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--color-primary)] ${
                  errosCampos.titulo ? "border-[var(--color-danger)]" : "border-[var(--border-subtle)]"
                }`}
              />
              {errosCampos.titulo && (
                <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                  {errosCampos.titulo}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="da-publico-alvo"
                className="block text-xs font-medium text-[var(--text-primary)] mb-1"
              >
                Público-alvo do evento (DA) <span className="text-[var(--color-danger)]">*</span>
              </label>
              <select
                id="da-publico-alvo"
                name="publico_alvo_da"
                value={formulario.publico_alvo_da}
                onChange={handleChange}
                aria-invalid={Boolean(errosCampos.curso_id)}
                className={`w-full min-h-[42px] px-3 py-2 rounded-lg border bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] focus:outline-none focus:border-[var(--color-primary)] ${
                  errosCampos.curso_id ? "border-[var(--color-danger)]" : "border-[var(--border-subtle)]"
                }`}
              >
                {opcoesPublicoAlvoDa.map((opcao) => (
                  <option key={opcao.valor} value={opcao.valor}>
                    {opcao.rotulo}
                  </option>
                ))}
              </select>
              {errosCampos.curso_id && (
                <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                  {errosCampos.curso_id}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="da-data"
                className="block text-xs font-medium text-[var(--text-primary)] mb-1"
              >
                Data do evento <span className="text-[var(--color-danger)]">*</span>
              </label>
              <input
                id="da-data"
                name="data_evento"
                type="date"
                required
                value={formulario.data_evento}
                onChange={handleChange}
                aria-invalid={Boolean(errosCampos.data_evento)}
                className={`w-full min-h-[42px] px-3 py-2 rounded-lg border bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] font-mono tabular-nums focus:outline-none focus:border-[var(--color-primary)] ${
                  errosCampos.data_evento ? "border-[var(--color-danger)]" : "border-[var(--border-subtle)]"
                }`}
              />
              {errosCampos.data_evento && (
                <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                  {errosCampos.data_evento}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="da-faixa"
                className="block text-xs font-medium text-[var(--text-primary)] mb-1"
              >
                Faixa de horário (opcional)
              </label>
              <select
                id="da-faixa"
                name="faixa_horario_id"
                value={formulario.faixa_horario_id}
                onChange={handleChange}
                className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] focus:outline-none focus:border-[var(--color-primary)]"
              >
                <option value="">Dia inteiro / livre</option>
                {faixas.map((faixa) => (
                  <option key={faixa.id} value={faixa.id}>
                    {faixa.codigoSuap || `Faixa #${faixa.id}`} (
                    {formatarHoraCurta(faixa.horaInicio)}–
                    {formatarHoraCurta(faixa.horaFim)})
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label
                htmlFor="da-local"
                className="block text-xs font-medium text-[var(--text-primary)] mb-1"
              >
                Local
              </label>
              <input
                id="da-local"
                name="local_evento"
                type="text"
                maxLength={120}
                value={formulario.local_evento}
                onChange={handleChange}
                placeholder="Ex.: Auditório do Campus"
                className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--color-primary)]"
              />
            </div>

            <div className="md:col-span-2">
              <label
                htmlFor="da-descricao"
                className="block text-xs font-medium text-[var(--text-primary)] mb-1"
              >
                Descrição / Pauta
              </label>
              <input
                id="da-descricao"
                name="descricao"
                type="text"
                value={formulario.descricao}
                onChange={handleChange}
                placeholder="Pauta, palestrantes ou orientações para os estudantes"
                className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--color-primary)]"
              />
            </div>

            <div>
              <label
                htmlFor="da-status"
                className="block text-xs font-medium text-[var(--text-primary)] mb-1"
              >
                Status
              </label>
              <select
                id="da-status"
                name="status"
                value={formulario.status}
                onChange={handleChange}
                className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] focus:outline-none focus:border-[var(--color-primary)]"
              >
                <option value="PREVISTO">Previsto</option>
                <option value="CONFIRMADO">Confirmado</option>
                <option value="EM_ALINHAMENTO">Em alinhamento</option>
                <option value="REMARCADO">Remarcado</option>
                <option value="CANCELADO">Cancelado</option>
              </select>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 pt-2">
            <label className="inline-flex items-center gap-2 text-xs text-[var(--text-secondary)] cursor-pointer">
              <input
                type="checkbox"
                name="impacta_outros_horarios"
                checked={formulario.impacta_outros_horarios}
                onChange={handleChange}
                className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
              />
              <span>Sinalizar impacto em outros horários do curso</span>
            </label>

            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={handleCancelarFormulario}
                disabled={salvando}
                className="min-h-[40px] px-4 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] cursor-pointer transition-colors"
              >
                Cancelar
              </button>
              <button
                type="submit"
                disabled={salvando}
                className="min-h-[40px] px-4 py-2 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-xs font-semibold inline-flex items-center gap-1.5 cursor-pointer transition-colors"
              >
                {salvando ? (
                  <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />
                ) : (
                  <Save className="w-4 h-4" aria-hidden="true" />
                )}
                <span>{formulario.id ? "Salvar alterações" : "Publicar evento"}</span>
              </button>
            </div>
          </div>
        </form>
      )}

      {/* Listagem de eventos do curso */}
      <div className="space-y-3">
        <div className="flex items-center justify-between gap-2 text-xs text-[var(--text-secondary)]">
          <span className="font-semibold text-[var(--text-primary)]">
            Eventos do Curso — {obterNomeCurso(cursoSelecionadoId)}
          </span>
          <span className="font-mono tabular-nums">
            {eventosCamada2B.length} evento(s)
          </span>
        </div>

        {carregandoEventos || verificandoMandato ? (
          <div className="border border-[var(--border-subtle)] rounded-xl p-4 space-y-3 animate-pulse">
            {[1, 2, 3].map((idx) => (
              <div key={idx} className="h-12 bg-[var(--bg-surface-muted)] rounded-lg" />
            ))}
          </div>
        ) : eventosCamada2B.length === 0 ? (
          <div className="border border-[var(--border-subtle)] rounded-xl p-8 text-center space-y-2">
            <p className="text-sm font-medium text-[var(--text-primary)]">
              Nenhum evento estudantil publicado para este curso.
            </p>
            <p className="text-xs text-[var(--text-muted)]">
              Use &ldquo;Novo evento estudantil&rdquo; para divulgar atividades do Diretório Acadêmico.
            </p>
          </div>
        ) : (
          <div className="border border-[var(--border-subtle)] rounded-xl overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-[var(--bg-surface-muted)] border-b border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-secondary)]">
                  <th className="py-3 px-4">Data</th>
                  <th className="py-3 px-4">Evento</th>
                  <th className="py-3 px-4">Origem / Tipo</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4 text-right">Ações DA</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--border-subtle)] text-sm">
                {eventosCamada2B.map((evento) => {
                  const ehEventoEstudantilDa =
                    evento.camada === "GERAL_CURSO" &&
                    evento.tipo_evento === "EVENTO_ESTUDANTIL";
                  const confirmandoExclusao = eventoEmExclusaoId === evento.id;

                  return (
                    <tr key={evento.id} className="hover:bg-[var(--bg-surface-hover)] transition-colors">
                      <td className="py-3 px-4 font-mono tabular-nums text-xs text-[var(--text-secondary)] whitespace-nowrap">
                        {formatarDataBr(evento.data_evento)}
                      </td>
                      <td className="py-3 px-4">
                        <p className="font-medium text-[var(--text-primary)]">
                          {evento.titulo}
                        </p>
                        {(evento.local_evento || evento.descricao) && (
                          <p className="text-xs text-[var(--text-muted)]">
                            {[evento.local_evento, evento.descricao]
                              .filter(Boolean)
                              .join(" · ")}
                          </p>
                        )}
                      </td>
                      <td className="py-3 px-4 text-xs text-[var(--text-secondary)] whitespace-nowrap">
                        {obterRotuloOrigemEventoDa(evento)}
                      </td>
                      <td className="py-3 px-4 text-xs whitespace-nowrap">
                        <span className="inline-flex items-center px-2 py-0.5 rounded-md border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] text-[var(--text-primary)] font-medium">
                          {ROTULOS_STATUS_EVENTO[evento.status] || "Previsto"}
                        </span>
                      </td>
                      <td className="py-3 px-4 text-right whitespace-nowrap">
                        {ehEventoEstudantilDa ? (
                          confirmandoExclusao ? (
                            <div className="inline-flex items-center gap-1.5">
                              <button
                                type="button"
                                onClick={() => setEventoEmExclusaoId(null)}
                                className="min-h-[32px] px-2.5 py-1 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs text-[var(--text-primary)] cursor-pointer transition-colors"
                              >
                                Cancelar
                              </button>
                              <button
                                type="button"
                                disabled={excluindoId === evento.id}
                                onClick={() => handleConfirmarExclusao(evento.id)}
                                className="min-h-[32px] px-2.5 py-1 rounded-lg bg-[var(--color-danger)] hover:opacity-90 text-[var(--text-on-primary)] text-xs font-semibold cursor-pointer transition-opacity"
                              >
                                {excluindoId === evento.id
                                  ? "Excluindo..."
                                  : "Confirmar"}
                              </button>
                            </div>
                          ) : (
                            <div className="inline-flex items-center gap-2">
                              <button
                                type="button"
                                onClick={() => handleEditarEventoDa(evento)}
                                className="min-h-[34px] px-2.5 py-1 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] inline-flex items-center gap-1 cursor-pointer transition-colors"
                              >
                                <Edit3 className="w-3.5 h-3.5" aria-hidden="true" />
                                <span>Editar</span>
                              </button>
                              <button
                                type="button"
                                onClick={() => setEventoEmExclusaoId(evento.id)}
                                className="min-h-[34px] px-2.5 py-1 rounded-lg border border-[var(--color-danger)] bg-[var(--bg-surface)] hover:bg-[var(--color-danger-soft)] text-xs font-medium text-[var(--color-danger)] inline-flex items-center gap-1 cursor-pointer transition-colors"
                              >
                                <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
                                <span>Excluir</span>
                              </button>
                            </div>
                          )
                        ) : (
                          <span className="text-xs text-[var(--text-muted)]">
                            Somente leitura
                          </span>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </section>
  );
}
