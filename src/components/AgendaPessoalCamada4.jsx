import { useEffect, useState } from "react";
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  GraduationCap,
  Loader2,
  Plus,
  Trash2,
} from "lucide-react";
import { useAuth } from "./AuthContext.jsx";
import ConfirmDeleteModal from "./ConfirmDeleteModal.jsx";
import {
  alterarConcluidoEventoPessoal,
  listarDocentes,
  listarDocentesAtivos,
  sanitizarMensagemErro,
  verificarSessaoExpiradaResposta,
} from "../services/api.js";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

const OPCAO_ORIENTADOR_EXTERNO = "__EXTERNO__";

const CATEGORIAS_EVENTO = [
  { value: "GERAL", label: "Compromisso Geral" },
  { value: "ESTUDO", label: "Sessão de Estudo" },
  { value: "PLANO_ESTUDO_IA", label: "Plano de Estudos IA" },
  { value: "MARCO_TCC", label: "Marco de TCC" },
  { value: "ATIVIDADE_COMPLEMENTAR", label: "Atividade Complementar (100h)" },
];

const ROTULOS_MARCO_TCC = {
  CARTA_ACEITE: "Carta de Aceite",
  PLANO_TCC: "Plano de TCC",
  VERSAO_PRELIMINAR: "Versão Preliminar",
  DEFESA: "Defesa",
  ENTREGA_FINAL: "Entrega Final",
};

function formatarCodigoMarcoTcc(codigo) {
  if (!codigo) return "";
  if (ROTULOS_MARCO_TCC[codigo]) return ROTULOS_MARCO_TCC[codigo];
  return String(codigo)
    .toLowerCase()
    .split("_")
    .map((p) => (p ? p[0].toUpperCase() + p.slice(1) : ""))
    .join(" ");
}

function rotuloCategoria(categoria) {
  const encontrado = CATEGORIAS_EVENTO.find((c) => c.value === categoria);
  return encontrado ? encontrado.label : "Compromisso Geral";
}

function formatarHoraCurta(hora) {
  return hora ? String(hora).slice(0, 5) : "";
}

function hojeIso() {
  return new Date().toISOString().slice(0, 10);
}

function formatarNomeOrientador(docente) {
  const nome = String(
    docente?.nomeCompleto || docente?.nome_completo || docente?.nome || ""
  ).trim();
  if (!nome) {
    return "";
  }
  return /^prof\.?\s/i.test(nome) ? nome : `Prof. ${nome}`;
}

function normalizarListaDocentes(bruto) {
  const itens = Array.isArray(bruto)
    ? bruto
    : Array.isArray(bruto?.content)
    ? bruto.content
    : [];
  const vistos = new Set();
  const resultado = [];

  itens.forEach((doc, idx) => {
    const rotulo = formatarNomeOrientador(doc);
    if (!rotulo) {
      return;
    }
    const chaveNormalizada = rotulo.toLowerCase();
    if (vistos.has(chaveNormalizada)) {
      return;
    }
    vistos.add(chaveNormalizada);
    resultado.push({
      id: doc?.id ?? `doc-${idx}`,
      rotulo,
    });
  });

  return resultado.sort((a, b) => a.rotulo.localeCompare(b.rotulo, "pt-BR"));
}

async function extrairRespostaErro(response) {
  verificarSessaoExpiradaResposta(response);
  const texto = await response.text();
  let corpo = null;
  try {
    corpo = texto ? JSON.parse(texto) : null;
  } catch {
    corpo = null;
  }

  return {
    status: response.status,
    mensagem: sanitizarMensagemErro(
      corpo?.message || corpo?.error,
      response.status
    ),
    fields:
      corpo?.fields && typeof corpo.fields === "object" ? corpo.fields : {},
  };
}

export default function AgendaPessoalCamada4() {
  const { token } = useAuth();

  const [abaAtiva, setAbaAtiva] = useState("ROTINA");
  const [erroGeral, setErroGeral] = useState("");
  const [errosCampos, setErrosCampos] = useState({});
  const [mensagemSucesso, setMensagemSucesso] = useState("");

  const [eventos, setEventos] = useState([]);
  const [carregandoEventos, setCarregandoEventos] = useState(true);
  const [filtroCategoria, setFiltroCategoria] = useState("");

  const [novoEvento, setNovoEvento] = useState({
    categoria: "ESTUDO",
    titulo: "",
    descricao: "",
    data_evento: hojeIso(),
    hora_inicio: "19:00",
    hora_fim: "20:30",
    carga_horaria_horas: "",
    lembrete_minutos_antes: 30,
  });
  const [salvandoEvento, setSalvandoEvento] = useState(false);

  const [periodosLetivos, setPeriodosLetivos] = useState([]);
  const [periodoTccId, setPeriodoTccId] = useState("");
  const [docentes, setDocentes] = useState([]);
  const [carregandoDocentes, setCarregandoDocentes] = useState(true);
  const [orientadorSelecao, setOrientadorSelecao] = useState("");
  const [orientadorExterno, setOrientadorExterno] = useState("");
  const [formTcc, setFormTcc] = useState({
    titulo_tcc: "",
    data_defesa_prevista: "",
    data_entrega_final: "",
    sobrescrever_existentes: false,
  });
  const [gerandoTcc, setGerandoTcc] = useState(false);
  const [resultadoTcc, setResultadoTcc] = useState(null);

  const [formMarcoManual, setFormMarcoManual] = useState({
    titulo: "",
    data_evento: hojeIso(),
    descricao: "",
  });
  const [salvandoMarcoManual, setSalvandoMarcoManual] = useState(false);
  const [itemParaExcluir, setItemParaExcluir] = useState(null);
  const [excluindoItem, setExcluindoItem] = useState(false);

  function montarHeaders(comJson = false) {
    const headers = { Accept: "application/json" };
    if (comJson) {
      headers["Content-Type"] = "application/json";
    }
    if (token) {
      headers.Authorization = `Bearer ${token}`;
    }
    return headers;
  }

  async function carregarEventos(categoriaSelecionada = filtroCategoria) {
    setCarregandoEventos(true);
    try {
      const params = new URLSearchParams({ size: "60" });
      if (categoriaSelecionada) {
        params.set("categoria", categoriaSelecionada);
      }
      const response = await fetch(
        `${API_BASE_URL}/eventos-pessoais/findall?${params.toString()}`,
        { method: "GET", headers: montarHeaders() }
      );
      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        return;
      }
      const data = await response.json();
      setEventos(Array.isArray(data?.content) ? data.content : []);
    } catch {
      setErroGeral(
        "Não foi possível carregar sua agenda pessoal agora. Tente novamente em alguns instantes."
      );
    } finally {
      setCarregandoEventos(false);
    }
  }

  useEffect(() => {
    let ativo = true;

    async function inicializarDados() {
      setCarregandoDocentes(true);
      await carregarEventos("");

      try {
        const respPeriodos = await fetch(
          `${API_BASE_URL}/periodos-letivos/findall?size=30`,
          { method: "GET", headers: montarHeaders() }
        );
        if (!respPeriodos.ok) {
          verificarSessaoExpiradaResposta(respPeriodos);
        } else if (ativo) {
          const data = await respPeriodos.json();
          const lista = Array.isArray(data?.content) ? data.content : [];
          setPeriodosLetivos(lista);
          if (lista.length > 0) {
            const ativoPeriodo = lista.find((p) => p.emAndamento) || lista[0];
            setPeriodoTccId(String(ativoPeriodo.id));
          }
        }
      } catch {
        // Lista de períodos opcional até seleção na aba de TCC.
      }

      try {
        let listaDocentes = [];
        try {
          const respostaAtivos = await listarDocentesAtivos();
          listaDocentes = normalizarListaDocentes(respostaAtivos);
        } catch {
          listaDocentes = [];
        }

        if (listaDocentes.length === 0) {
          try {
            const respostaFallback = await listarDocentes({ size: 100 });
            listaDocentes = normalizarListaDocentes(respostaFallback);
          } catch {
            listaDocentes = [];
          }
        }

        if (ativo) {
          setDocentes(listaDocentes);
        }
      } finally {
        if (ativo) {
          setCarregandoDocentes(false);
        }
      }
    }

    inicializarDados();

    return () => {
      ativo = false;
    };
  }, [token]);

  function handleSelecionarAba(novaAba) {
    setAbaAtiva(novaAba);
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
    if (novaAba === "TCC" && filtroCategoria && filtroCategoria !== "MARCO_TCC") {
      setFiltroCategoria("");
      carregarEventos("");
    }
  }

  function handleFiltroCategoriaChange(event) {
    const valor = event.target.value;
    setFiltroCategoria(valor);
    carregarEventos(valor);
  }

  function handleNovoEventoChange(event) {
    const { name, value } = event.target;
    setNovoEvento((prev) => ({ ...prev, [name]: value }));
    setErrosCampos((prev) => ({ ...prev, [name]: "" }));
  }

  async function handleCriarEventoSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
    setSalvandoEvento(true);

    try {
      const payload = {
        categoria: novoEvento.categoria,
        titulo: novoEvento.titulo.trim(),
        descricao: novoEvento.descricao.trim() || null,
        data_evento: novoEvento.data_evento,
        hora_inicio: novoEvento.hora_inicio || null,
        hora_fim: novoEvento.hora_fim || null,
        carga_horaria_horas:
          novoEvento.carga_horaria_horas !== ""
            ? Number(novoEvento.carga_horaria_horas)
            : null,
        lembrete_minutos_antes: Number(novoEvento.lembrete_minutos_antes || 0),
        concluido: false,
      };

      const response = await fetch(`${API_BASE_URL}/eventos-pessoais/save`, {
        method: "POST",
        headers: montarHeaders(true),
        body: JSON.stringify(payload),
      });

      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }

      setNovoEvento((prev) => ({
        ...prev,
        titulo: "",
        descricao: "",
        carga_horaria_horas: "",
      }));
      setMensagemSucesso("Compromisso salvo na sua agenda pessoal.");
      await carregarEventos(filtroCategoria);
    } catch {
      setErroGeral(
        "Não foi possível salvar o compromisso pessoal agora. Tente novamente em alguns instantes."
      );
    } finally {
      setSalvandoEvento(false);
    }
  }

  async function handleAlternarConclusaoEvento(item) {
    setErroGeral("");
    setErrosCampos({});
    try {
      await alterarConcluidoEventoPessoal(item.id, !item.concluido);
      await carregarEventos(abaAtiva === "TCC" ? "" : filtroCategoria);
    } catch (erro) {
      setErroGeral(
        erro?.message ||
          "Não foi possível atualizar o status do compromisso agora. Tente novamente em alguns instantes."
      );
      if (erro?.fields) {
        setErrosCampos(erro.fields);
      }
    }
  }

  async function handleConfirmarExclusaoEvento() {
    if (!itemParaExcluir) {
      return;
    }
    setExcluindoItem(true);
    setErroGeral("");
    try {
      const response = await fetch(
        `${API_BASE_URL}/eventos-pessoais/delete/${itemParaExcluir.id}`,
        { method: "DELETE", headers: montarHeaders() }
      );
      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        return;
      }
      setItemParaExcluir(null);
      setMensagemSucesso("Evento removido da agenda pessoal.");
      await carregarEventos(abaAtiva === "TCC" ? "" : filtroCategoria);
    } catch {
      setErroGeral(
        "Não foi possível remover o compromisso pessoal agora. Tente novamente em alguns instantes."
      );
    } finally {
      setExcluindoItem(false);
    }
  }

  function handleFormTccChange(event) {
    const { name, value, type, checked } = event.target;
    setFormTcc((prev) => ({
      ...prev,
      [name]: type === "checkbox" ? checked : value,
    }));
    setErrosCampos((prev) => ({ ...prev, [name]: "" }));
  }

  function handleOrientadorSelectChange(event) {
    const valor = event.target.value;
    setOrientadorSelecao(valor);
    if (valor !== OPCAO_ORIENTADOR_EXTERNO) {
      setOrientadorExterno("");
    }
    setErrosCampos((prev) => ({ ...prev, orientador_nome: "" }));
  }

  function handleOrientadorExternoChange(event) {
    setOrientadorExterno(event.target.value);
    setErrosCampos((prev) => ({ ...prev, orientador_nome: "" }));
  }

  async function handleGerarMarcosTccSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");

    if (!periodoTccId) {
      setErrosCampos({
        periodoLetivoId: "Selecione um período letivo para gerar os marcos.",
      });
      return;
    }

    const orientadorFinal =
      orientadorSelecao === OPCAO_ORIENTADOR_EXTERNO
        ? orientadorExterno.trim()
        : orientadorSelecao.trim();

    setGerandoTcc(true);
    try {
      const payload = {
        titulo_tcc: formTcc.titulo_tcc.trim() || null,
        orientador_nome: orientadorFinal || null,
        data_defesa_prevista: formTcc.data_defesa_prevista || null,
        data_entrega_final: formTcc.data_entrega_final || null,
        sobrescrever_existentes: Boolean(formTcc.sobrescrever_existentes),
      };

      const response = await fetch(
        `${API_BASE_URL}/eventos-pessoais/gerar-marcos-tcc/${periodoTccId}`,
        {
          method: "POST",
          headers: montarHeaders(true),
          body: JSON.stringify(payload),
        }
      );

      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }

      const dados = await response.json();
      setResultadoTcc(dados);
      setMensagemSucesso(
        `Marcos de TCC sincronizados para ${dados.periodo_letivo_codigo}: ${dados.total_criados} criado(s), ${dados.total_atualizados} atualizado(s).`
      );
      setFiltroCategoria("");
      await carregarEventos("");
    } catch {
      setErroGeral(
        "Não foi possível gerar os marcos de TCC agora. Tente novamente em alguns instantes."
      );
    } finally {
      setGerandoTcc(false);
    }
  }

  function handleFormMarcoManualChange(event) {
    const { name, value } = event.target;
    setFormMarcoManual((prev) => ({ ...prev, [name]: value }));
    setErrosCampos((prev) => ({ ...prev, [name]: "" }));
  }

  async function handleAdicionarMarcoManualSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");

    if (!formMarcoManual.titulo.trim()) {
      setErrosCampos({
        titulo: "Informe o título do marco de TCC.",
      });
      return;
    }

    setSalvandoMarcoManual(true);
    try {
      const payload = {
        categoria: "MARCO_TCC",
        titulo: formMarcoManual.titulo.trim(),
        descricao: formMarcoManual.descricao.trim() || null,
        data_evento: formMarcoManual.data_evento,
        periodo_letivo_id: periodoTccId ? Number(periodoTccId) : null,
        lembrete_minutos_antes: 0,
        concluido: false,
      };

      const response = await fetch(`${API_BASE_URL}/eventos-pessoais/save`, {
        method: "POST",
        headers: montarHeaders(true),
        body: JSON.stringify(payload),
      });

      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }

      setFormMarcoManual((prev) => ({
        ...prev,
        titulo: "",
        descricao: "",
      }));
      setMensagemSucesso("Marco de TCC adicionado ao seu cronograma.");
      setFiltroCategoria("");
      await carregarEventos("");
    } catch {
      setErroGeral(
        "Não foi possível adicionar o marco de TCC agora. Tente novamente em alguns instantes."
      );
    } finally {
      setSalvandoMarcoManual(false);
    }
  }

  const marcosTccLista = eventos.filter((e) => e.categoria === "MARCO_TCC");

  return (
    <section className="space-y-6">
      <header className="flex flex-col gap-3 border-b border-[var(--border-subtle)] pb-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <div className="flex items-center gap-2 text-xs font-medium uppercase tracking-wider text-[var(--color-primary)]">
            <Clock className="h-4 w-4" />
            <span>Agenda Pessoal</span>
          </div>
          <h2 className="mt-1 text-xl font-bold tracking-tight text-[var(--text-primary)]">
            Agenda Pessoal e TCC
          </h2>
        </div>

        <nav
          aria-label="Seções da Agenda Pessoal"
          className="inline-flex rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] p-1"
        >
          {[
            { id: "ROTINA", label: "Agenda Pessoal" },
            { id: "TCC", label: "Marcos TCC" },
          ].map((aba) => (
            <button
              key={aba.id}
              type="button"
              onClick={() => handleSelecionarAba(aba.id)}
              className={`min-h-[38px] shrink-0 whitespace-nowrap rounded-lg px-3 text-xs font-semibold transition-colors cursor-pointer ${
                abaAtiva === aba.id
                  ? "bg-[var(--bg-surface)] text-[var(--color-primary)] shadow-[var(--shadow-surface)]"
                  : "text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              }`}
            >
              {aba.label}
            </button>
          ))}
        </nav>
      </header>

      {erroGeral && (
        <div
          role="alert"
          className="flex items-start gap-3 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)]"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-danger)]" />
          <div className="space-y-1">
            <p className="font-medium">{erroGeral}</p>
            {Object.keys(errosCampos).length > 0 && (
              <ul className="list-disc pl-4 text-xs text-[var(--text-secondary)]">
                {Object.entries(errosCampos).map(([campo, detalhe]) =>
                  detalhe ? (
                    <li key={campo}>
                      <span className="font-mono font-semibold">{campo}:</span>{" "}
                      {detalhe}
                    </li>
                  ) : null
                )}
              </ul>
            )}
          </div>
        </div>
      )}

      {mensagemSucesso && (
        <div
          role="status"
          className="flex items-start gap-3 rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)]"
        >
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-success)]" />
          <p className="font-medium">{mensagemSucesso}</p>
        </div>
      )}

      {abaAtiva === "ROTINA" && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <form
              onSubmit={handleCriarEventoSubmit}
              className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)] lg:col-span-5"
            >
              <div>
                <h3 className="text-base font-semibold text-[var(--text-primary)]">
                  Novo Compromisso Pessoal
                </h3>
              </div>

              <div>
                <label
                  htmlFor="evt-categoria"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Categoria
                </label>
                <select
                  id="evt-categoria"
                  name="categoria"
                  value={novoEvento.categoria}
                  onChange={handleNovoEventoChange}
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  {CATEGORIAS_EVENTO.map((cat) => (
                    <option key={cat.value} value={cat.value}>
                      {cat.label}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label
                  htmlFor="evt-titulo"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Título
                </label>
                <input
                  id="evt-titulo"
                  name="titulo"
                  type="text"
                  required
                  value={novoEvento.titulo}
                  onChange={handleNovoEventoChange}
                  placeholder="Ex.: Revisar lista de Banco de Dados"
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
                {errosCampos.titulo && (
                  <p className="mt-1 text-xs text-[var(--color-danger)]">
                    {errosCampos.titulo}
                  </p>
                )}
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <div>
                  <label
                    htmlFor="evt-data"
                    className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                  >
                    Data
                  </label>
                  <input
                    id="evt-data"
                    name="data_evento"
                    type="date"
                    required
                    value={novoEvento.data_evento}
                    onChange={handleNovoEventoChange}
                    className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                  />
                </div>
                <div>
                  <label
                    htmlFor="evt-inicio"
                    className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                  >
                    Início
                  </label>
                  <input
                    id="evt-inicio"
                    name="hora_inicio"
                    type="time"
                    value={novoEvento.hora_inicio}
                    onChange={handleNovoEventoChange}
                    className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                  />
                </div>
                <div>
                  <label
                    htmlFor="evt-fim"
                    className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                  >
                    Fim
                  </label>
                  <input
                    id="evt-fim"
                    name="hora_fim"
                    type="time"
                    value={novoEvento.hora_fim}
                    onChange={handleNovoEventoChange}
                    className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                  />
                </div>
              </div>

              <div>
                <label
                  htmlFor="evt-descricao"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Observações
                </label>
                <textarea
                  id="evt-descricao"
                  name="descricao"
                  rows={2}
                  value={novoEvento.descricao}
                  onChange={handleNovoEventoChange}
                  placeholder="Detalhes ou material de apoio..."
                  className="w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-2 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <button
                type="submit"
                disabled={salvandoEvento}
                className="inline-flex min-h-[44px] w-full items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-4 text-sm font-semibold text-[var(--text-on-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 cursor-pointer transition-colors"
              >
                {salvandoEvento ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Salvando...</span>
                  </>
                ) : (
                  <>
                    <Plus className="h-4 w-4" />
                    <span>Adicionar à agenda pessoal</span>
                  </>
                )}
              </button>
            </form>

            <div className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)] lg:col-span-7">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[var(--border-subtle)] pb-3">
                <h3 className="text-base font-semibold text-[var(--text-primary)]">
                  Compromissos Privados
                </h3>
                <select
                  aria-label="Filtrar por categoria"
                  value={filtroCategoria}
                  onChange={handleFiltroCategoriaChange}
                  className="min-h-[38px] rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 text-xs text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  <option value="">Todas as categorias</option>
                  {CATEGORIAS_EVENTO.map((cat) => (
                    <option key={cat.value} value={cat.value}>
                      {cat.label}
                    </option>
                  ))}
                </select>
              </div>

              {carregandoEventos ? (
                <div className="flex items-center justify-center gap-2 py-10 text-sm text-[var(--text-muted)]">
                  <Loader2 className="h-4 w-4 animate-spin text-[var(--color-primary)]" />
                  <span>Carregando agenda pessoal...</span>
                </div>
              ) : eventos.length === 0 ? (
                <p className="rounded-xl border border-dashed border-[var(--border-subtle)] py-8 text-center text-sm text-[var(--text-muted)]">
                  Nenhum evento pessoal encontrado para o filtro selecionado.
                </p>
              ) : (
                <ul className="divide-y divide-[var(--border-subtle)]">
                  {eventos.map((item) => (
                    <li
                      key={item.id}
                      className="flex items-start justify-between gap-3 py-3"
                    >
                      <div className="flex items-start gap-3">
                        <input
                          type="checkbox"
                          checked={Boolean(item.concluido)}
                          onChange={() => handleAlternarConclusaoEvento(item)}
                          aria-label={`Marcar ${item.titulo} como concluído`}
                          className="mt-1 h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                        />
                        <div>
                          <p
                            className={`text-sm font-semibold ${
                              item.concluido
                                ? "text-[var(--text-muted)] line-through"
                                : "text-[var(--text-primary)]"
                            }`}
                          >
                            {item.titulo}
                          </p>
                          <p className="mt-0.5 font-mono text-xs tabular-nums text-[var(--text-muted)]">
                            {item.data_evento}
                            {item.hora_inicio
                              ? ` · ${formatarHoraCurta(item.hora_inicio)}${
                                  item.hora_fim
                                    ? `–${formatarHoraCurta(item.hora_fim)}`
                                    : ""
                                }`
                              : ""}
                            {" · "}
                            {rotuloCategoria(item.categoria)}
                            {item.carga_horaria_horas != null
                              ? ` · ${item.carga_horaria_horas}h`
                              : ""}
                          </p>
                          {item.descricao && (
                            <p className="mt-1 text-xs text-[var(--text-secondary)]">
                              {item.descricao}
                            </p>
                          )}
                        </div>
                      </div>

                      <button
                        type="button"
                        onClick={() => setItemParaExcluir(item)}
                        aria-label={`Excluir ${item.titulo}`}
                        className="inline-flex min-h-[36px] shrink-0 items-center justify-center rounded-lg px-2 text-[var(--text-muted)] hover:bg-[var(--color-danger-soft)] hover:text-[var(--color-danger)] cursor-pointer transition-colors"
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        </div>
      )}

      {abaAtiva === "TCC" && (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <div className="space-y-6 lg:col-span-5">
            <form
              onSubmit={handleGerarMarcosTccSubmit}
              className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)]"
            >
              <div className="flex items-center gap-2 text-[var(--color-primary)]">
                <GraduationCap className="h-5 w-5" />
                <h3 className="text-base font-semibold text-[var(--text-primary)]">
                  Gerar Marcos de TCC
                </h3>
              </div>

              <div>
                <label
                  htmlFor="tcc-periodo"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Período Letivo de Referência
                </label>
                <select
                  id="tcc-periodo"
                  value={periodoTccId}
                  onChange={(e) => setPeriodoTccId(e.target.value)}
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  {periodosLetivos.length === 0 ? (
                    <option value="">Nenhum período cadastrado</option>
                  ) : (
                    periodosLetivos.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.codigo} ({p.dataInicio} a {p.dataFim})
                      </option>
                    ))
                  )}
                </select>
                {errosCampos.periodoLetivoId && (
                  <p className="mt-1 text-xs text-[var(--color-danger)]">
                    {errosCampos.periodoLetivoId}
                  </p>
                )}
              </div>

              <div>
                <label
                  htmlFor="tcc-titulo"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Título do TCC (opcional)
                </label>
                <input
                  id="tcc-titulo"
                  name="titulo_tcc"
                  type="text"
                  value={formTcc.titulo_tcc}
                  onChange={handleFormTccChange}
                  placeholder="Ex.: Gestão Acadêmica Inteligente no IFBA"
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div className="space-y-2.5">
                <div>
                  <label
                    htmlFor="tcc-orientador"
                    className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                  >
                    Orientador(a) (opcional)
                  </label>
                  <select
                    id="tcc-orientador"
                    value={orientadorSelecao}
                    onChange={handleOrientadorSelectChange}
                    disabled={carregandoDocentes}
                    className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                  >
                    <option value="">
                      {carregandoDocentes
                        ? "Carregando docentes..."
                        : "Selecionar orientador(a)..."}
                    </option>
                    {docentes.map((docente) => (
                      <option key={docente.id} value={docente.rotulo}>
                        {docente.rotulo}
                      </option>
                    ))}
                    <option value={OPCAO_ORIENTADOR_EXTERNO}>
                      Outro / Professor externo (digitar nome)
                    </option>
                  </select>
                </div>

                {orientadorSelecao === OPCAO_ORIENTADOR_EXTERNO && (
                  <div>
                    <label
                      htmlFor="tcc-orientador-externo"
                      className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                    >
                      Nome do(a) orientador(a) externo(a)
                    </label>
                    <input
                      id="tcc-orientador-externo"
                      type="text"
                      value={orientadorExterno}
                      onChange={handleOrientadorExternoChange}
                      placeholder="Ex.: Prof. Dr. Nome Sobrenome"
                      className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                    />
                  </div>
                )}
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div>
                  <label
                    htmlFor="tcc-defesa"
                    className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                  >
                    Data Prevista da Defesa
                  </label>
                  <input
                    id="tcc-defesa"
                    name="data_defesa_prevista"
                    type="date"
                    value={formTcc.data_defesa_prevista}
                    onChange={handleFormTccChange}
                    className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                  />
                </div>
                <div>
                  <label
                    htmlFor="tcc-entrega"
                    className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                  >
                    Data da Entrega Final
                  </label>
                  <input
                    id="tcc-entrega"
                    name="data_entrega_final"
                    type="date"
                    value={formTcc.data_entrega_final}
                    onChange={handleFormTccChange}
                    className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                  />
                </div>
              </div>

              <label className="inline-flex items-center gap-2 text-xs text-[var(--text-secondary)] cursor-pointer">
                <input
                  type="checkbox"
                  name="sobrescrever_existentes"
                  checked={formTcc.sobrescrever_existentes}
                  onChange={handleFormTccChange}
                  className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                />
                <span>
                  Recalcular e sobrescrever marcos já existentes no período
                </span>
              </label>

              <button
                type="submit"
                disabled={gerandoTcc}
                className="inline-flex min-h-[44px] w-full items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-4 text-sm font-semibold text-[var(--text-on-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 cursor-pointer transition-colors"
              >
                {gerandoTcc ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Gerando marcos...</span>
                  </>
                ) : (
                  <>
                    <GraduationCap className="h-4 w-4" />
                    <span>Gerar Cronograma de TCC</span>
                  </>
                )}
              </button>
            </form>

            <form
              onSubmit={handleAdicionarMarcoManualSubmit}
              className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)]"
            >
              <div className="flex items-center gap-2 text-[var(--color-primary)]">
                <Plus className="h-5 w-5" />
                <h3 className="text-base font-semibold text-[var(--text-primary)]">
                  Adicionar Marco Manual de TCC
                </h3>
              </div>

              <div>
                <label
                  htmlFor="tcc-manual-titulo"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Título do marco
                </label>
                <input
                  id="tcc-manual-titulo"
                  name="titulo"
                  type="text"
                  required
                  value={formMarcoManual.titulo}
                  onChange={handleFormMarcoManualChange}
                  placeholder="Ex.: Reunião de revisão do Capítulo 2"
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="tcc-manual-data"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Data / Prazo
                </label>
                <input
                  id="tcc-manual-data"
                  name="data_evento"
                  type="date"
                  required
                  value={formMarcoManual.data_evento}
                  onChange={handleFormMarcoManualChange}
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="tcc-manual-obs"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Observação (opcional)
                </label>
                <textarea
                  id="tcc-manual-obs"
                  name="descricao"
                  rows={2}
                  value={formMarcoManual.descricao}
                  onChange={handleFormMarcoManualChange}
                  placeholder="Anotações da orientação ou pendências..."
                  className="w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-2 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <button
                type="submit"
                disabled={salvandoMarcoManual}
                className="inline-flex min-h-[44px] w-full items-center justify-center gap-2 whitespace-nowrap rounded-lg border border-[var(--color-primary)] bg-[var(--bg-surface)] px-4 text-sm font-semibold text-[var(--color-primary)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-60 cursor-pointer transition-colors"
              >
                {salvandoMarcoManual ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Adicionando marco...</span>
                  </>
                ) : (
                  <span>+ Adicionar marco</span>
                )}
              </button>
            </form>
          </div>

          <div className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)] lg:col-span-7">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[var(--border-subtle)] pb-3">
              <h3 className="text-base font-semibold text-[var(--text-primary)]">
                Cronograma de Marcos de TCC
              </h3>
              {resultadoTcc && (
                <span className="font-mono text-xs tabular-nums text-[var(--text-muted)]">
                  Defesa ref.: {resultadoTcc.data_defesa_referencia}
                </span>
              )}
            </div>

            {marcosTccLista.length === 0 ? (
              <p className="rounded-xl border border-dashed border-[var(--border-subtle)] py-8 text-center text-sm text-[var(--text-muted)]">
                Nenhum marco de TCC cadastrado ainda. Gere os prazos pelo
                período letivo ou adicione um marco manual ao lado.
              </p>
            ) : (
              <ol className="divide-y divide-[var(--border-subtle)]">
                {marcosTccLista.map((marco) => (
                  <li
                    key={marco.id}
                    className="flex items-start justify-between gap-3 py-3.5"
                  >
                    <div className="flex items-start gap-3">
                      <input
                        type="checkbox"
                        checked={Boolean(marco.concluido)}
                        onChange={() => handleAlternarConclusaoEvento(marco)}
                        aria-label={`Concluir ${marco.titulo}`}
                        className="mt-1 h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                      />
                      <div>
                        <p
                          className={`text-sm font-semibold ${
                            marco.concluido
                              ? "text-[var(--text-muted)] line-through"
                              : "text-[var(--text-primary)]"
                          }`}
                        >
                          {marco.titulo}
                        </p>
                        <p className="mt-0.5 font-mono text-xs tabular-nums text-[var(--color-primary)]">
                          Prazo: {marco.data_evento}
                          {marco.codigo_marco_tcc
                            ? ` · ${formatarCodigoMarcoTcc(marco.codigo_marco_tcc)}`
                            : ""}
                          {" · "}
                          {marco.concluido ? "Entregue" : "Pendente"}
                        </p>
                        {marco.descricao && (
                          <p className="mt-1 text-xs text-[var(--text-secondary)]">
                            {marco.descricao}
                          </p>
                        )}
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() => setItemParaExcluir(marco)}
                      aria-label={`Remover marco ${marco.titulo}`}
                      className="inline-flex min-h-[36px] shrink-0 items-center justify-center rounded-lg px-2 text-[var(--text-muted)] hover:bg-[var(--color-danger-soft)] hover:text-[var(--color-danger)] cursor-pointer transition-colors"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </li>
                ))}
              </ol>
            )}
          </div>
        </div>
      )}

      <ConfirmDeleteModal
        isOpen={Boolean(itemParaExcluir)}
        title={
          itemParaExcluir?.categoria === "MARCO_TCC"
            ? "Excluir marco de TCC"
            : "Excluir compromisso pessoal"
        }
        message={
          itemParaExcluir?.categoria === "MARCO_TCC"
            ? "Tem certeza que deseja excluir este marco do seu cronograma de TCC? Esta ação não poderá ser desfeita."
            : "Tem certeza que deseja excluir este compromisso da sua agenda pessoal? Esta ação não poderá ser desfeita."
        }
        itemName={itemParaExcluir?.titulo || ""}
        confirmLabel="Excluir"
        loading={excluindoItem}
        onConfirm={handleConfirmarExclusaoEvento}
        onCancel={() => {
          if (!excluindoItem) {
            setItemParaExcluir(null);
          }
        }}
      />
    </section>
  );
}
