import { useEffect, useState } from "react";
import {
  AlertCircle,
  Award,
  CheckCircle2,
  Clock,
  GraduationCap,
  Loader2,
  Plus,
  Trash2,
} from "lucide-react";
import { useAuth } from "./AuthContext.jsx";
import MinhaRotinaForm from "./MinhaRotinaForm.jsx";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

const CATEGORIAS_EVENTO = [
  { value: "GERAL", label: "Compromisso Geral" },
  { value: "ESTUDO", label: "Sessão de Estudo" },
  { value: "PLANO_ESTUDO_IA", label: "Plano de Estudos IA" },
  { value: "MARCO_TCC", label: "Marco de TCC" },
  { value: "ESTAGIO", label: "Estágio (200h)" },
  { value: "ATIVIDADE_COMPLEMENTAR", label: "Atividade Complementar (100h)" },
];

function rotuloCategoria(categoria) {
  const encontrado = CATEGORIAS_EVENTO.find((c) => c.value === categoria);
  return encontrado ? encontrado.label : categoria || "Geral";
}

function formatarHoraCurta(hora) {
  return hora ? String(hora).slice(0, 5) : "";
}

function hojeIso() {
  return new Date().toISOString().slice(0, 10);
}

async function extrairRespostaErro(response) {
  const texto = await response.text();
  let corpo = null;
  try {
    corpo = texto ? JSON.parse(texto) : null;
  } catch {
    corpo = null;
  }

  return {
    status: response.status,
    mensagem:
      corpo?.message ||
      corpo?.error ||
      `Falha ao comunicar com o servidor (HTTP ${response.status}).`,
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
  const [formTcc, setFormTcc] = useState({
    titulo_tcc: "",
    orientador_nome: "",
    data_defesa_prevista: "",
    data_entrega_final: "",
    sobrescrever_existentes: false,
  });
  const [gerandoTcc, setGerandoTcc] = useState(false);
  const [resultadoTcc, setResultadoTcc] = useState(null);

  const [progresso, setProgresso] = useState(null);
  const [carregandoProgresso, setCarregandoProgresso] = useState(true);
  const [formHoras, setFormHoras] = useState({
    categoria: "ESTAGIO",
    titulo: "",
    descricao: "",
    data_evento: hojeIso(),
    carga_horaria_horas: "4",
    concluido: true,
  });
  const [salvandoHoras, setSalvandoHoras] = useState(false);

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
      setErroGeral("Não foi possível carregar sua agenda pessoal (Camada 4).");
    } finally {
      setCarregandoEventos(false);
    }
  }

  async function carregarProgressoComplementar() {
    setCarregandoProgresso(true);
    try {
      const response = await fetch(
        `${API_BASE_URL}/eventos-pessoais/progresso-complementar`,
        { method: "GET", headers: montarHeaders() }
      );
      if (!response.ok) {
        return;
      }
      const data = await response.json();
      setProgresso(data);
    } catch {
      // Silencia falha parcial quando ainda não autenticado.
    } finally {
      setCarregandoProgresso(false);
    }
  }

  useEffect(() => {
    let ativo = true;

    async function inicializarDados() {
      await Promise.all([
        carregarEventos(""),
        carregarProgressoComplementar(),
      ]);
      try {
        const respPeriodos = await fetch(
          `${API_BASE_URL}/periodos-letivos/findall?size=30`,
          { method: "GET", headers: montarHeaders() }
        );
        if (respPeriodos.ok && ativo) {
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
      setMensagemSucesso("Compromisso salvo na sua Camada 4.");
      await Promise.all([
        carregarEventos(filtroCategoria),
        carregarProgressoComplementar(),
      ]);
    } catch {
      setErroGeral("Erro de rede ao salvar compromisso pessoal.");
    } finally {
      setSalvandoEvento(false);
    }
  }

  async function handleAlternarConclusaoEvento(item) {
    setErroGeral("");
    setErrosCampos({});
    try {
      const response = await fetch(`${API_BASE_URL}/eventos-pessoais/update`, {
        method: "PUT",
        headers: montarHeaders(true),
        body: JSON.stringify({
          id: item.id,
          periodo_letivo_id: item.periodo_letivo_id || null,
          oferta_disciplina_id: item.oferta_disciplina_id || null,
          categoria: item.categoria,
          titulo: item.titulo,
          descricao: item.descricao || null,
          data_evento: item.data_evento,
          hora_inicio: item.hora_inicio || null,
          hora_fim: item.hora_fim || null,
          carga_horaria_horas: item.carga_horaria_horas ?? null,
          lembrete_minutos_antes: item.lembrete_minutos_antes ?? 30,
          concluido: !item.concluido,
        }),
      });
      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }
      await Promise.all([
        carregarEventos(filtroCategoria),
        carregarProgressoComplementar(),
      ]);
    } catch {
      setErroGeral("Erro de rede ao atualizar status do evento.");
    }
  }

  async function handleExcluirEvento(id) {
    setErroGeral("");
    try {
      const response = await fetch(
        `${API_BASE_URL}/eventos-pessoais/delete/${id}`,
        { method: "DELETE", headers: montarHeaders() }
      );
      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        return;
      }
      setMensagemSucesso("Evento removido da agenda pessoal.");
      await Promise.all([
        carregarEventos(filtroCategoria),
        carregarProgressoComplementar(),
      ]);
    } catch {
      setErroGeral("Erro de rede ao excluir evento pessoal.");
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

    setGerandoTcc(true);
    try {
      const payload = {
        titulo_tcc: formTcc.titulo_tcc.trim() || null,
        orientador_nome: formTcc.orientador_nome.trim() || null,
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
      await carregarEventos(filtroCategoria);
    } catch {
      setErroGeral("Erro de rede ao gerar marcos de TCC.");
    } finally {
      setGerandoTcc(false);
    }
  }

  function handleFormHorasChange(event) {
    const { name, value, type, checked } = event.target;
    setFormHoras((prev) => ({
      ...prev,
      [name]: type === "checkbox" ? checked : value,
    }));
    setErrosCampos((prev) => ({ ...prev, [name]: "" }));
  }

  async function handleRegistrarHorasSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
    setSalvandoHoras(true);

    try {
      const response = await fetch(`${API_BASE_URL}/eventos-pessoais/save`, {
        method: "POST",
        headers: montarHeaders(true),
        body: JSON.stringify({
          categoria: formHoras.categoria,
          titulo: formHoras.titulo.trim(),
          descricao: formHoras.descricao.trim() || null,
          data_evento: formHoras.data_evento,
          carga_horaria_horas: Number(formHoras.carga_horaria_horas),
          concluido: Boolean(formHoras.concluido),
          lembrete_minutos_antes: 0,
        }),
      });

      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }

      setFormHoras((prev) => ({
        ...prev,
        titulo: "",
        descricao: "",
      }));
      setMensagemSucesso("Carga horária registrada no seu progresso.");
      await Promise.all([
        carregarProgressoComplementar(),
        carregarEventos(filtroCategoria),
      ]);
    } catch {
      setErroGeral("Erro de rede ao registrar horas complementares/estágio.");
    } finally {
      setSalvandoHoras(false);
    }
  }

  const marcosTccLista = eventos.filter((e) => e.categoria === "MARCO_TCC");
  const registrosHorasLista = eventos.filter(
    (e) =>
      e.categoria === "ESTAGIO" || e.categoria === "ATIVIDADE_COMPLEMENTAR"
  );

  const estagio = progresso?.estagio || {
    meta_horas: 200,
    horas_concluidas: 0,
    horas_planejadas_pendentes: 0,
    horas_restantes: 200,
    percentual_concluido: 0,
    meta_atingida: false,
  };

  const atividades = progresso?.atividades_complementares || {
    meta_horas: 100,
    horas_concluidas: 0,
    horas_planejadas_pendentes: 0,
    horas_restantes: 100,
    percentual_concluido: 0,
    meta_atingida: false,
  };

  return (
    <section className="space-y-6">
      <header className="flex flex-col gap-3 border-b border-slate-200 pb-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <div className="flex items-center gap-2 text-xs font-medium uppercase tracking-wider text-[#1B5E3A]">
            <Clock className="h-4 w-4" />
            <span>Camada 4 · Agenda Privada Isolada por Usuário</span>
          </div>
          <h2 className="mt-1 text-xl font-bold tracking-tight text-slate-900">
            Agenda Pessoal, TCC e Horas Complementares
          </h2>
        </div>

        <nav
          aria-label="Seções da Camada 4"
          className="inline-flex rounded-lg border border-slate-200 bg-slate-100 p-1"
        >
          {[
            { id: "ROTINA", label: "Rotina & Agenda" },
            { id: "TCC", label: "Marcos TCC" },
            { id: "PROGRESSO", label: "Estágio 200h & AC 100h" },
          ].map((aba) => (
            <button
              key={aba.id}
              type="button"
              onClick={() => handleSelecionarAba(aba.id)}
              className={`min-h-[38px] shrink-0 whitespace-nowrap rounded-md px-3 text-xs font-semibold transition-colors ${
                abaAtiva === aba.id
                  ? "bg-white text-[#1B5E3A] shadow-xs"
                  : "text-slate-600 hover:text-slate-900"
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
          className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
          <div className="space-y-1">
            <p className="font-medium">{erroGeral}</p>
            {Object.keys(errosCampos).length > 0 && (
              <ul className="list-disc pl-4 text-xs text-red-700">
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
          className="flex items-start gap-3 rounded-xl border border-emerald-200 bg-[#EEF5F1] px-4 py-3 text-sm text-[#103A24]"
        >
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[#1B5E3A]" />
          <p className="font-medium">{mensagemSucesso}</p>
        </div>
      )}

      {abaAtiva === "ROTINA" && (
        <div className="space-y-6">
          <MinhaRotinaForm />

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <form
              onSubmit={handleCriarEventoSubmit}
              className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 lg:col-span-5"
            >
              <div>
                <h3 className="text-base font-semibold text-slate-900">
                  Novo Compromisso Pessoal
                </h3>
                <p className="text-xs text-slate-500">
                  Visível apenas para você na Camada 4.
                </p>
              </div>

              <div>
                <label
                  htmlFor="evt-categoria"
                  className="mb-1 block text-xs font-medium text-slate-600"
                >
                  Categoria
                </label>
                <select
                  id="evt-categoria"
                  name="categoria"
                  value={novoEvento.categoria}
                  onChange={handleNovoEventoChange}
                  className="min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-3 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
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
                  className="mb-1 block text-xs font-medium text-slate-600"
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
                  className="min-h-[44px] w-full rounded-lg border border-slate-300 px-3 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                />
                {errosCampos.titulo && (
                  <p className="mt-1 text-xs text-red-600">
                    {errosCampos.titulo}
                  </p>
                )}
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <div>
                  <label
                    htmlFor="evt-data"
                    className="mb-1 block text-xs font-medium text-slate-600"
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
                    className="min-h-[44px] w-full rounded-lg border border-slate-300 px-2.5 font-mono text-xs tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                  />
                </div>
                <div>
                  <label
                    htmlFor="evt-inicio"
                    className="mb-1 block text-xs font-medium text-slate-600"
                  >
                    Início
                  </label>
                  <input
                    id="evt-inicio"
                    name="hora_inicio"
                    type="time"
                    value={novoEvento.hora_inicio}
                    onChange={handleNovoEventoChange}
                    className="min-h-[44px] w-full rounded-lg border border-slate-300 px-2.5 font-mono text-xs tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                  />
                </div>
                <div>
                  <label
                    htmlFor="evt-fim"
                    className="mb-1 block text-xs font-medium text-slate-600"
                  >
                    Fim
                  </label>
                  <input
                    id="evt-fim"
                    name="hora_fim"
                    type="time"
                    value={novoEvento.hora_fim}
                    onChange={handleNovoEventoChange}
                    className="min-h-[44px] w-full rounded-lg border border-slate-300 px-2.5 font-mono text-xs tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                  />
                </div>
              </div>

              <div>
                <label
                  htmlFor="evt-descricao"
                  className="mb-1 block text-xs font-medium text-slate-600"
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
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                />
              </div>

              <button
                type="submit"
                disabled={salvandoEvento}
                className="inline-flex min-h-[44px] w-full items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[#1B5E3A] px-4 text-sm font-semibold text-white hover:bg-[#154B2E] disabled:opacity-60"
              >
                {salvandoEvento ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Salvando...</span>
                  </>
                ) : (
                  <>
                    <Plus className="h-4 w-4" />
                    <span>Adicionar à Camada 4</span>
                  </>
                )}
              </button>
            </form>

            <div className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 lg:col-span-7">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
                <h3 className="text-base font-semibold text-slate-900">
                  Compromissos Privados
                </h3>
                <select
                  aria-label="Filtrar por categoria"
                  value={filtroCategoria}
                  onChange={handleFiltroCategoriaChange}
                  className="min-h-[38px] rounded-lg border border-slate-300 bg-white px-2.5 text-xs text-slate-800 focus:border-[#1B5E3A] focus:outline-none"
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
                <div className="flex items-center justify-center gap-2 py-10 text-sm text-slate-500">
                  <Loader2 className="h-4 w-4 animate-spin text-[#1B5E3A]" />
                  <span>Carregando agenda pessoal...</span>
                </div>
              ) : eventos.length === 0 ? (
                <p className="rounded-lg border border-dashed border-slate-200 py-8 text-center text-sm text-slate-500">
                  Nenhum evento pessoal encontrado para o filtro selecionado.
                </p>
              ) : (
                <ul className="divide-y divide-slate-100">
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
                          className="mt-1 h-4 w-4 rounded border-slate-300 text-[#1B5E3A]"
                        />
                        <div>
                          <p
                            className={`text-sm font-semibold ${
                              item.concluido
                                ? "text-slate-400 line-through"
                                : "text-slate-900"
                            }`}
                          >
                            {item.titulo}
                          </p>
                          <p className="mt-0.5 font-mono text-xs tabular-nums text-slate-500">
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
                            <p className="mt-1 text-xs text-slate-600">
                              {item.descricao}
                            </p>
                          )}
                        </div>
                      </div>

                      <button
                        type="button"
                        onClick={() => handleExcluirEvento(item.id)}
                        aria-label={`Excluir ${item.titulo}`}
                        className="inline-flex min-h-[36px] shrink-0 items-center justify-center rounded-md px-2 text-slate-400 hover:bg-red-50 hover:text-red-600"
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
          <form
            onSubmit={handleGerarMarcosTccSubmit}
            className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 lg:col-span-5"
          >
            <div className="flex items-center gap-2 text-[#1B5E3A]">
              <GraduationCap className="h-5 w-5" />
              <h3 className="text-base font-semibold text-slate-900">
                Gerar Marcos Automáticos de TCC
              </h3>
            </div>
            <p className="text-xs text-slate-500">
              Calcula automaticamente Carta de Aceite (+15d do início), Plano de
              TCC (+30d), Versão Preliminar (-15d da defesa) e Entrega Final.
            </p>

            <div>
              <label
                htmlFor="tcc-periodo"
                className="mb-1 block text-xs font-medium text-slate-600"
              >
                Período Letivo de Referência
              </label>
              <select
                id="tcc-periodo"
                value={periodoTccId}
                onChange={(e) => setPeriodoTccId(e.target.value)}
                className="min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-3 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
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
                <p className="mt-1 text-xs text-red-600">
                  {errosCampos.periodoLetivoId}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="tcc-titulo"
                className="mb-1 block text-xs font-medium text-slate-600"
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
                className="min-h-[44px] w-full rounded-lg border border-slate-300 px-3 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
              />
            </div>

            <div>
              <label
                htmlFor="tcc-orientador"
                className="mb-1 block text-xs font-medium text-slate-600"
              >
                Orientador(a) (opcional)
              </label>
              <input
                id="tcc-orientador"
                name="orientador_nome"
                type="text"
                value={formTcc.orientador_nome}
                onChange={handleFormTccChange}
                placeholder="Prof. Dr. ..."
                className="min-h-[44px] w-full rounded-lg border border-slate-300 px-3 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
              />
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div>
                <label
                  htmlFor="tcc-defesa"
                  className="mb-1 block text-xs font-medium text-slate-600"
                >
                  Data Prevista da Defesa
                </label>
                <input
                  id="tcc-defesa"
                  name="data_defesa_prevista"
                  type="date"
                  value={formTcc.data_defesa_prevista}
                  onChange={handleFormTccChange}
                  className="min-h-[44px] w-full rounded-lg border border-slate-300 px-2.5 font-mono text-xs tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                />
              </div>
              <div>
                <label
                  htmlFor="tcc-entrega"
                  className="mb-1 block text-xs font-medium text-slate-600"
                >
                  Data da Entrega Final
                </label>
                <input
                  id="tcc-entrega"
                  name="data_entrega_final"
                  type="date"
                  value={formTcc.data_entrega_final}
                  onChange={handleFormTccChange}
                  className="min-h-[44px] w-full rounded-lg border border-slate-300 px-2.5 font-mono text-xs tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                />
              </div>
            </div>

            <label className="inline-flex items-center gap-2 text-xs text-slate-700">
              <input
                type="checkbox"
                name="sobrescrever_existentes"
                checked={formTcc.sobrescrever_existentes}
                onChange={handleFormTccChange}
                className="h-4 w-4 rounded border-slate-300 text-[#1B5E3A]"
              />
              <span>Recalcular e sobrescrever marcos já existentes no período</span>
            </label>

            <button
              type="submit"
              disabled={gerandoTcc}
              className="inline-flex min-h-[44px] w-full items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[#1B5E3A] px-4 text-sm font-semibold text-white hover:bg-[#154B2E] disabled:opacity-60"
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

          <div className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 lg:col-span-7">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
              <h3 className="text-base font-semibold text-slate-900">
                Cronograma de Marcos de TCC
              </h3>
              {resultadoTcc && (
                <span className="font-mono text-xs tabular-nums text-slate-500">
                  Defesa ref.: {resultadoTcc.data_defesa_referencia}
                </span>
              )}
            </div>

            {marcosTccLista.length === 0 ? (
              <p className="rounded-lg border border-dashed border-slate-200 py-8 text-center text-sm text-slate-500">
                Nenhum marco de TCC gerado ainda. Selecione o período letivo ao
                lado para criar os 4 prazos regulamentares.
              </p>
            ) : (
              <ol className="divide-y divide-slate-100">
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
                        className="mt-1 h-4 w-4 rounded border-slate-300 text-[#1B5E3A]"
                      />
                      <div>
                        <p
                          className={`text-sm font-semibold ${
                            marco.concluido
                              ? "text-slate-400 line-through"
                              : "text-slate-900"
                          }`}
                        >
                          {marco.titulo}
                        </p>
                        <p className="mt-0.5 font-mono text-xs tabular-nums text-[#1B5E3A]">
                          Prazo: {marco.data_evento}
                          {marco.codigo_marco_tcc
                            ? ` · ${marco.codigo_marco_tcc}`
                            : ""}
                          {" · "}
                          {marco.concluido ? "Entregue" : "Pendente"}
                        </p>
                        {marco.descricao && (
                          <p className="mt-1 text-xs text-slate-600">
                            {marco.descricao}
                          </p>
                        )}
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() => handleExcluirEvento(marco.id)}
                      aria-label={`Remover marco ${marco.titulo}`}
                      className="inline-flex min-h-[36px] shrink-0 items-center justify-center rounded-md px-2 text-slate-400 hover:bg-red-50 hover:text-red-600"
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

      {abaAtiva === "PROGRESSO" && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            {[
              {
                titulo: "Estágio Supervisionado",
                subtitulo: "Meta curricular padrão · 200h",
                dados: estagio,
              },
              {
                titulo: "Atividades Complementares",
                subtitulo: "Meta curricular padrão · 100h",
                dados: atividades,
              },
            ].map((bloco) => {
              const pct = Math.min(
                100,
                Math.max(0, Number(bloco.dados.percentual_concluido || 0))
              );
              return (
                <div
                  key={bloco.titulo}
                  className="rounded-xl border border-slate-200 bg-white p-5"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h3 className="text-base font-semibold text-slate-900">
                        {bloco.titulo}
                      </h3>
                      <p className="text-xs text-slate-500">
                        {bloco.subtitulo}
                      </p>
                    </div>
                    <span className="font-mono text-lg font-bold tabular-nums text-[#1B5E3A]">
                      {pct.toFixed(1)}%
                    </span>
                  </div>

                  <div className="mt-4 h-2.5 w-full overflow-hidden rounded-full bg-slate-100">
                    <div
                      className="h-full rounded-full bg-[#1B5E3A] transition-all"
                      style={{ width: `${pct}%` }}
                    />
                  </div>

                  <div className="mt-3 flex flex-wrap items-center justify-between gap-2 font-mono text-xs tabular-nums text-slate-600">
                    <span>
                      Concluídas: {bloco.dados.horas_concluidas}h /{" "}
                      {bloco.dados.meta_horas}h
                    </span>
                    <span>
                      Pendentes: {bloco.dados.horas_planejadas_pendentes}h ·
                      Restam: {bloco.dados.horas_restantes}h
                    </span>
                  </div>

                  <p className="mt-2 text-xs font-medium text-slate-700">
                    Status:{" "}
                    <span className="text-[#1B5E3A]">
                      {bloco.dados.meta_atingida
                        ? "Meta integralizada"
                        : carregandoProgresso
                          ? "Atualizando..."
                          : "Em andamento"}
                    </span>
                  </p>
                </div>
              );
            })}
          </div>

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <form
              onSubmit={handleRegistrarHorasSubmit}
              className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 lg:col-span-5"
            >
              <div className="flex items-center gap-2 text-[#1B5E3A]">
                <Award className="h-5 w-5" />
                <h3 className="text-base font-semibold text-slate-900">
                  Lançar Horas de Estágio ou AC
                </h3>
              </div>

              <div>
                <label
                  htmlFor="horas-categoria"
                  className="mb-1 block text-xs font-medium text-slate-600"
                >
                  Tipo de Carga Horária
                </label>
                <select
                  id="horas-categoria"
                  name="categoria"
                  value={formHoras.categoria}
                  onChange={handleFormHorasChange}
                  className="min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-3 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                >
                  <option value="ESTAGIO">Estágio Supervisionado (200h)</option>
                  <option value="ATIVIDADE_COMPLEMENTAR">
                    Atividade Complementar (100h)
                  </option>
                </select>
              </div>

              <div>
                <label
                  htmlFor="horas-titulo"
                  className="mb-1 block text-xs font-medium text-slate-600"
                >
                  Descrição da Atividade / Relatório
                </label>
                <input
                  id="horas-titulo"
                  name="titulo"
                  type="text"
                  required
                  value={formHoras.titulo}
                  onChange={handleFormHorasChange}
                  placeholder="Ex.: Semana Acadêmica IFBA / Relatório Mensal"
                  className="min-h-[44px] w-full rounded-lg border border-slate-300 px-3 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                />
                {errosCampos.titulo && (
                  <p className="mt-1 text-xs text-red-600">
                    {errosCampos.titulo}
                  </p>
                )}
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label
                    htmlFor="horas-data"
                    className="mb-1 block text-xs font-medium text-slate-600"
                  >
                    Data
                  </label>
                  <input
                    id="horas-data"
                    name="data_evento"
                    type="date"
                    required
                    value={formHoras.data_evento}
                    onChange={handleFormHorasChange}
                    className="min-h-[44px] w-full rounded-lg border border-slate-300 px-2.5 font-mono text-xs tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                  />
                </div>
                <div>
                  <label
                    htmlFor="horas-qtd"
                    className="mb-1 block text-xs font-medium text-slate-600"
                  >
                    Carga Horária (h)
                  </label>
                  <input
                    id="horas-qtd"
                    name="carga_horaria_horas"
                    type="number"
                    step="0.5"
                    min="0.5"
                    max="999"
                    required
                    value={formHoras.carga_horaria_horas}
                    onChange={handleFormHorasChange}
                    className="min-h-[44px] w-full rounded-lg border border-slate-300 px-2.5 font-mono text-sm tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                  />
                  {errosCampos.cargaHorariaHoras && (
                    <p className="mt-1 text-xs text-red-600">
                      {errosCampos.cargaHorariaHoras}
                    </p>
                  )}
                </div>
              </div>

              <label className="inline-flex items-center gap-2 text-xs text-slate-700">
                <input
                  type="checkbox"
                  name="concluido"
                  checked={formHoras.concluido}
                  onChange={handleFormHorasChange}
                  className="h-4 w-4 rounded border-slate-300 text-[#1B5E3A]"
                />
                <span>Já concluída e comprovada (contabiliza imediatamente)</span>
              </label>

              <button
                type="submit"
                disabled={salvandoHoras}
                className="inline-flex min-h-[44px] w-full items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[#1B5E3A] px-4 text-sm font-semibold text-white hover:bg-[#154B2E] disabled:opacity-60"
              >
                {salvandoHoras ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Registrando...</span>
                  </>
                ) : (
                  <>
                    <Plus className="h-4 w-4" />
                    <span>Registrar Horas</span>
                  </>
                )}
              </button>
            </form>

            <div className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 lg:col-span-7">
              <div className="flex items-center justify-between border-b border-slate-100 pb-3">
                <h3 className="text-base font-semibold text-slate-900">
                  Histórico de Lançamentos
                </h3>
                <span className="font-mono text-xs tabular-nums text-slate-500">
                  {registrosHorasLista.length} registro(s)
                </span>
              </div>

              {registrosHorasLista.length === 0 ? (
                <p className="rounded-lg border border-dashed border-slate-200 py-8 text-center text-sm text-slate-500">
                  Nenhum registro de Estágio ou Atividade Complementar lançado.
                </p>
              ) : (
                <ul className="divide-y divide-slate-100">
                  {registrosHorasLista.map((reg) => (
                    <li
                      key={reg.id}
                      className="flex items-start justify-between gap-3 py-3"
                    >
                      <div className="flex items-start gap-3">
                        <input
                          type="checkbox"
                          checked={Boolean(reg.concluido)}
                          onChange={() => handleAlternarConclusaoEvento(reg)}
                          aria-label={`Alternar conclusão de ${reg.titulo}`}
                          className="mt-1 h-4 w-4 rounded border-slate-300 text-[#1B5E3A]"
                        />
                        <div>
                          <p className="text-sm font-semibold text-slate-900">
                            {reg.titulo}
                          </p>
                          <p className="mt-0.5 font-mono text-xs tabular-nums text-slate-500">
                            {reg.data_evento} · {rotuloCategoria(reg.categoria)}{" "}
                            · {reg.carga_horaria_horas ?? 0}h ·{" "}
                            {reg.concluido ? "Validada" : "Planejada"}
                          </p>
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => handleExcluirEvento(reg.id)}
                        aria-label={`Excluir registro ${reg.titulo}`}
                        className="inline-flex min-h-[36px] shrink-0 items-center justify-center rounded-md px-2 text-slate-400 hover:bg-red-50 hover:text-red-600"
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
    </section>
  );
}
