import { useEffect, useState } from "react";
import {
  AlertCircle,
  BookOpen,
  CalendarClock,
  CheckCircle2,
  ClipboardCheck,
  Loader2,
  RotateCcw,
  Save,
  Sparkles,
  Trash2,
} from "lucide-react";
import { useAuth } from "./AuthContext.jsx";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

function hojeIso() {
  return new Date().toISOString().slice(0, 10);
}

function formatarHoraCurta(hora) {
  return hora ? String(hora).slice(0, 5) : "";
}

function normalizarGabarito(texto) {
  return String(texto || "")
    .trim()
    .toUpperCase()
    .replace(/^([A-E])\s*[\)\.\-:]?.*$/, "$1");
}

function alternativaCorrespondeGabarito(alternativa, gabarito) {
  const alt = String(alternativa || "").trim();
  const gab = String(gabarito || "").trim();
  if (!alt || !gab) {
    return false;
  }
  if (alt.toUpperCase() === gab.toUpperCase()) {
    return true;
  }
  const letraAlt = normalizarGabarito(alt);
  const letraGab = normalizarGabarito(gab);
  return letraAlt.length === 1 && letraAlt === letraGab;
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
      `Falha ao comunicar com a API (HTTP ${response.status}).`,
    fields:
      corpo?.fields && typeof corpo.fields === "object" ? corpo.fields : {},
  };
}

export default function CompanheiroEstudosIA() {
  const { token } = useAuth();

  const [abaAtiva, setAbaAtiva] = useState("PLANO");
  const [erroGeral, setErroGeral] = useState("");
  const [errosCampos, setErrosCampos] = useState({});
  const [mensagemSucesso, setMensagemSucesso] = useState("");

  // Estado: Plano Semanal (Camada 4)
  const [formPlano, setFormPlano] = useState({
    data_inicio_semana: hojeIso(),
    dias_horizonte: 7,
    horas_meta_semanal: 12,
    janelas_estudo_preferenciais: "",
    foco_adicional: "",
    substituir_blocos_ia_semana: true,
    salvar_na_camada_4: true,
  });
  const [gerandoPlano, setGerandoPlano] = useState(false);
  const [salvandoBlocoKey, setSalvandoBlocoKey] = useState("");
  const [resumoPlano, setResumoPlano] = useState(null);
  const [blocosPlano, setBlocosPlano] = useState([]);

  // Estado: Resumo Ancorado (RAG) & Simulado
  const [ofertas, setOfertas] = useState([]);
  const [carregandoOfertas, setCarregandoOfertas] = useState(true);
  const [ofertaId, setOfertaId] = useState("");
  const [formGuia, setFormGuia] = useState({
    topico_foco: "",
    quantidade_questoes: 5,
    limite_materiais_rag: 8,
  });
  const [gerandoGuia, setGerandoGuia] = useState(false);
  const [guiaRevisao, setGuiaRevisao] = useState(null);

  // Estado: Simulado Interativo
  const [respostasSimulado, setRespostasSimulado] = useState({});
  const [simuladoCorrigido, setSimuladoCorrigido] = useState(false);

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

  useEffect(() => {
    let ativo = true;

    async function carregarInicial() {
      setCarregandoOfertas(true);
      try {
        const [respOfertas, respBlocosSalvos] = await Promise.all([
          fetch(`${API_BASE_URL}/ofertas-disciplina/findall?size=50`, {
            method: "GET",
            headers: montarHeaders(),
          }),
          fetch(
            `${API_BASE_URL}/eventos-pessoais/findall?categoria=PLANO_ESTUDO_IA&size=50`,
            {
              method: "GET",
              headers: montarHeaders(),
            }
          ),
        ]);

        if (ativo && respOfertas.ok) {
          const dataOfertas = await respOfertas.json();
          const listaOfertas = Array.isArray(dataOfertas?.content)
            ? dataOfertas.content
            : [];
          setOfertas(listaOfertas);
          if (listaOfertas.length > 0) {
            setOfertaId(String(listaOfertas[0].id));
          }
        }

        if (ativo && respBlocosSalvos.ok) {
          const dataBlocos = await respBlocosSalvos.json();
          const listaBlocos = Array.isArray(dataBlocos?.content)
            ? dataBlocos.content
            : [];
          if (listaBlocos.length > 0) {
            setBlocosPlano(
              listaBlocos.map((ev) => ({
                localKey: `salvo-${ev.id}`,
                evento_pessoal_id: ev.id,
                oferta_disciplina_id: ev.oferta_disciplina_id || null,
                disciplina_nome: "",
                titulo: ev.titulo || "",
                descricao: ev.descricao || "",
                data_evento: ev.data_evento || hojeIso(),
                hora_inicio: formatarHoraCurta(ev.hora_inicio),
                hora_fim: formatarHoraCurta(ev.hora_fim),
                carga_horaria_horas: ev.carga_horaria_horas ?? 1.5,
                prioridade: "MEDIA",
                motivo_agendamento: "",
                lembrete_minutos_antes: ev.lembrete_minutos_antes ?? 30,
                concluido: Boolean(ev.concluido),
                alterado: false,
              }))
            );
          }
        }
      } catch {
        // Silencia erro inicial para permitir uso após login.
      } finally {
        if (ativo) {
          setCarregandoOfertas(false);
        }
      }
    }

    carregarInicial();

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

  function handleFormPlanoChange(event) {
    const { name, value, type, checked } = event.target;
    setFormPlano((prev) => ({
      ...prev,
      [name]: type === "checkbox" ? checked : value,
    }));
    setErrosCampos((prev) => ({ ...prev, [name]: "" }));
  }

  async function handleGerarPlanoSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
    setGerandoPlano(true);

    try {
      const payload = {
        data_inicio_semana: formPlano.data_inicio_semana || null,
        dias_horizonte: Number(formPlano.dias_horizonte || 7),
        horas_meta_semanal: Number(formPlano.horas_meta_semanal || 12),
        janelas_estudo_preferenciais:
          formPlano.janelas_estudo_preferenciais.trim() || null,
        foco_adicional: formPlano.foco_adicional.trim() || null,
        substituir_blocos_ia_semana: Boolean(
          formPlano.substituir_blocos_ia_semana
        ),
        salvar_na_camada_4: Boolean(formPlano.salvar_na_camada_4),
      };

      const response = await fetch(`${API_BASE_URL}/ia/plano-estudos-semanal`, {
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

      const dados = await response.json();
      setResumoPlano(dados);
      const blocos = (Array.isArray(dados.blocos) ? dados.blocos : []).map(
        (bloco, idx) => ({
          localKey: `ia-${bloco.evento_pessoal_id || idx}-${Date.now()}`,
          evento_pessoal_id: bloco.evento_pessoal_id || null,
          oferta_disciplina_id: bloco.oferta_disciplina_id || null,
          disciplina_nome: bloco.disciplina_nome || "",
          titulo: bloco.titulo || "",
          descricao: bloco.descricao || "",
          data_evento: bloco.data_evento || hojeIso(),
          hora_inicio: formatarHoraCurta(bloco.hora_inicio),
          hora_fim: formatarHoraCurta(bloco.hora_fim),
          carga_horaria_horas: bloco.carga_horaria_horas ?? 1.5,
          prioridade: bloco.prioridade || "MEDIA",
          motivo_agendamento: bloco.motivo_agendamento || "",
          lembrete_minutos_antes: bloco.lembrete_minutos_antes ?? 30,
          concluido: Boolean(bloco.concluido),
          alterado: !bloco.evento_pessoal_id,
        })
      );
      setBlocosPlano(blocos);
      setMensagemSucesso(
        dados.salvo_na_camada_4
          ? `Plano gerado e salvo na Camada 4 (${blocos.length} bloco(s) editáveis).`
          : `Prévia gerada com ${blocos.length} bloco(s). Edite e salve os blocos desejados na Camada 4.`
      );
    } catch {
      setErroGeral("Erro de rede ao gerar plano de estudos semanal.");
    } finally {
      setGerandoPlano(false);
    }
  }

  function handleBlocoFieldChange(localKey, campo, valor) {
    setBlocosPlano((prev) =>
      prev.map((bloco) =>
        bloco.localKey === localKey
          ? { ...bloco, [campo]: valor, alterado: true }
          : bloco
      )
    );
  }

  async function handleSalvarBlocoCamada4(bloco) {
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
    setSalvandoBlocoKey(bloco.localKey);

    try {
      const jaExiste = Boolean(bloco.evento_pessoal_id);
      const endpoint = jaExiste
        ? `${API_BASE_URL}/eventos-pessoais/update`
        : `${API_BASE_URL}/eventos-pessoais/save`;

      const payload = {
        ...(jaExiste ? { id: bloco.evento_pessoal_id } : {}),
        oferta_disciplina_id: bloco.oferta_disciplina_id || null,
        categoria: "PLANO_ESTUDO_IA",
        titulo: bloco.titulo.trim(),
        descricao: bloco.descricao?.trim() || null,
        data_evento: bloco.data_evento,
        hora_inicio: bloco.hora_inicio || null,
        hora_fim: bloco.hora_fim || null,
        carga_horaria_horas:
          bloco.carga_horaria_horas !== ""
            ? Number(bloco.carga_horaria_horas)
            : null,
        lembrete_minutos_antes: Number(bloco.lembrete_minutos_antes ?? 30),
        concluido: Boolean(bloco.concluido),
      };

      const response = await fetch(endpoint, {
        method: jaExiste ? "PUT" : "POST",
        headers: montarHeaders(true),
        body: JSON.stringify(payload),
      });

      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }

      let idFinal = bloco.evento_pessoal_id;
      if (!jaExiste) {
        const criado = await response.json();
        idFinal = criado.id;
      }

      setBlocosPlano((prev) =>
        prev.map((item) =>
          item.localKey === bloco.localKey
            ? { ...item, evento_pessoal_id: idFinal, alterado: false }
            : item
        )
      );
      setMensagemSucesso(`Bloco "${bloco.titulo}" sincronizado na Camada 4.`);
    } catch {
      setErroGeral("Erro de rede ao salvar bloco na Camada 4.");
    } finally {
      setSalvandoBlocoKey("");
    }
  }

  async function handleRemoverBloco(bloco) {
    setErroGeral("");
    if (bloco.evento_pessoal_id) {
      try {
        const response = await fetch(
          `${API_BASE_URL}/eventos-pessoais/delete/${bloco.evento_pessoal_id}`,
          { method: "DELETE", headers: montarHeaders() }
        );
        if (!response.ok) {
          const erro = await extrairRespostaErro(response);
          setErroGeral(erro.mensagem);
          return;
        }
      } catch {
        setErroGeral("Erro de rede ao remover bloco da Camada 4.");
        return;
      }
    }
    setBlocosPlano((prev) =>
      prev.filter((item) => item.localKey !== bloco.localKey)
    );
  }

  function handleFormGuiaChange(event) {
    const { name, value } = event.target;
    setFormGuia((prev) => ({ ...prev, [name]: value }));
    setErrosCampos((prev) => ({ ...prev, [name]: "" }));
  }

  async function handleGerarGuiaSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");

    if (!ofertaId) {
      setErrosCampos({
        ofertaId: "Selecione uma disciplina/oferta para gerar o guia RAG.",
      });
      return;
    }

    setGerandoGuia(true);
    try {
      const payload = {
        topico_foco: formGuia.topico_foco.trim() || null,
        quantidade_questoes: Number(formGuia.quantidade_questoes || 5),
        limite_materiais_rag: Number(formGuia.limite_materiais_rag || 8),
      };

      const response = await fetch(
        `${API_BASE_URL}/ia/guia-revisao/${ofertaId}`,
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
      setGuiaRevisao(dados);
      setRespostasSimulado({});
      setSimuladoCorrigido(false);
      setMensagemSucesso(
        `Guia ancorado gerado com ${dados.total_materiais_rag_utilizados ?? 0} material(is) do Classroom e ${
          Array.isArray(dados.simulado) ? dados.simulado.length : 0
        } questão(ões) de simulado.`
      );
    } catch {
      setErroGeral("Erro de rede ao gerar guia de revisão via RAG.");
    } finally {
      setGerandoGuia(false);
    }
  }

  function handleSelecionarRespostaSimulado(numeroQuestao, valor) {
    if (simuladoCorrigido) {
      return;
    }
    setRespostasSimulado((prev) => ({
      ...prev,
      [numeroQuestao]: valor,
    }));
  }

  function handleCorrigirSimuladoSubmit(event) {
    event.preventDefault();
    setSimuladoCorrigido(true);
  }

  function handleReiniciarSimulado() {
    setRespostasSimulado({});
    setSimuladoCorrigido(false);
  }

  const questoesSimulado = Array.isArray(guiaRevisao?.simulado)
    ? guiaRevisao.simulado
    : [];
  const questoesObjetivas = questoesSimulado.filter(
    (q) => Array.isArray(q.alternativas) && q.alternativas.length > 0
  );
  const acertosObjetivas = simuladoCorrigido
    ? questoesObjetivas.filter((q) =>
        alternativaCorrespondeGabarito(
          respostasSimulado[q.numero],
          q.gabarito
        )
      ).length
    : 0;

  return (
    <section className="space-y-6">
      <header className="flex flex-col gap-3 border-b border-slate-200 pb-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <div className="flex items-center gap-2 text-xs font-medium uppercase tracking-wider text-[#1B5E3A]">
            <Sparkles className="h-4 w-4" />
            <span>Companheiro de Estudos IA · RAG pgvector & Camada 4</span>
          </div>
          <h2 className="mt-1 text-xl font-bold tracking-tight text-slate-900">
            Plano Semanal, Resumo Ancorado e Simulado
          </h2>
        </div>

        <nav
          aria-label="Módulos do Companheiro de Estudos"
          className="inline-flex rounded-lg border border-slate-200 bg-slate-100 p-1"
        >
          {[
            { id: "PLANO", label: "Plano Semanal" },
            { id: "RESUMO", label: "Resumo Ancorado" },
            { id: "SIMULADO", label: "Simulado Interativo" },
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

      {abaAtiva === "PLANO" && (
        <div className="space-y-6">
          <form
            onSubmit={handleGerarPlanoSubmit}
            className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 sm:p-6"
          >
            <div className="flex items-center gap-2 text-[#1B5E3A]">
              <CalendarClock className="h-5 w-5" />
              <h3 className="text-base font-semibold text-slate-900">
                Gerar Plano de Estudos Semanal
              </h3>
            </div>
            <p className="text-xs text-slate-500">
              Cruza provas, prazos do Classroom, marcos de TCC, sua rotina de
              transporte e janelas disponíveis para gerar blocos editáveis na
              Camada 4.
            </p>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label
                  htmlFor="plano-inicio"
                  className="mb-1 block text-xs font-medium text-slate-600"
                >
                  Início da Semana
                </label>
                <input
                  id="plano-inicio"
                  name="data_inicio_semana"
                  type="date"
                  value={formPlano.data_inicio_semana}
                  onChange={handleFormPlanoChange}
                  className="min-h-[44px] w-full rounded-lg border border-slate-300 px-3 font-mono text-sm tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="plano-dias"
                  className="mb-1 block text-xs font-medium text-slate-600"
                >
                  Horizonte (dias)
                </label>
                <input
                  id="plano-dias"
                  name="dias_horizonte"
                  type="number"
                  min={1}
                  max={14}
                  value={formPlano.dias_horizonte}
                  onChange={handleFormPlanoChange}
                  className="min-h-[44px] w-full rounded-lg border border-slate-300 px-3 font-mono text-sm tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="plano-meta"
                  className="mb-1 block text-xs font-medium text-slate-600"
                >
                  Meta Semanal (horas)
                </label>
                <input
                  id="plano-meta"
                  name="horas_meta_semanal"
                  type="number"
                  min={1}
                  max={70}
                  value={formPlano.horas_meta_semanal}
                  onChange={handleFormPlanoChange}
                  className="min-h-[44px] w-full rounded-lg border border-slate-300 px-3 font-mono text-sm tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                />
              </div>
            </div>

            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div>
                <label
                  htmlFor="plano-janelas"
                  className="mb-1 block text-xs font-medium text-slate-600"
                >
                  Janelas de Estudo Preferenciais (opcional)
                </label>
                <input
                  id="plano-janelas"
                  name="janelas_estudo_preferenciais"
                  type="text"
                  value={formPlano.janelas_estudo_preferenciais}
                  onChange={handleFormPlanoChange}
                  placeholder="Ex.: Terça e quinta 14h–16h, sábado manhã"
                  className="min-h-[44px] w-full rounded-lg border border-slate-300 px-3 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="plano-foco"
                  className="mb-1 block text-xs font-medium text-slate-600"
                >
                  Foco Adicional (opcional)
                </label>
                <input
                  id="plano-foco"
                  name="foco_adicional"
                  type="text"
                  value={formPlano.foco_adicional}
                  onChange={handleFormPlanoChange}
                  placeholder="Ex.: Priorizar prova de Engenharia de Software"
                  className="min-h-[44px] w-full rounded-lg border border-slate-300 px-3 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                />
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-4 border-t border-slate-100 pt-4">
              <div className="flex flex-wrap gap-4 text-xs text-slate-700">
                <label className="inline-flex items-center gap-2">
                  <input
                    type="checkbox"
                    name="salvar_na_camada_4"
                    checked={formPlano.salvar_na_camada_4}
                    onChange={handleFormPlanoChange}
                    className="h-4 w-4 rounded border-slate-300 text-[#1B5E3A]"
                  />
                  <span>Salvar automaticamente na Camada 4</span>
                </label>
                <label className="inline-flex items-center gap-2">
                  <input
                    type="checkbox"
                    name="substituir_blocos_ia_semana"
                    checked={formPlano.substituir_blocos_ia_semana}
                    onChange={handleFormPlanoChange}
                    className="h-4 w-4 rounded border-slate-300 text-[#1B5E3A]"
                  />
                  <span>Substituir blocos de IA anteriores desta semana</span>
                </label>
              </div>

              <button
                type="submit"
                disabled={gerandoPlano}
                className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[#1B5E3A] px-5 text-sm font-semibold text-white hover:bg-[#154B2E] disabled:opacity-60"
              >
                {gerandoPlano ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Montando plano...</span>
                  </>
                ) : (
                  <>
                    <Sparkles className="h-4 w-4" />
                    <span>Gerar Plano Semanal</span>
                  </>
                )}
              </button>
            </div>
          </form>

          {resumoPlano && (
            <div className="space-y-2 rounded-xl border border-slate-200 bg-white p-5">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h4 className="text-sm font-semibold text-slate-900">
                  Estratégia da Semana
                </h4>
                <span className="font-mono text-xs tabular-nums text-slate-600">
                  {resumoPlano.data_inicio_semana} a{" "}
                  {resumoPlano.data_fim_semana} ·{" "}
                  {resumoPlano.total_horas_planejadas}h planejadas ·{" "}
                  {resumoPlano.provas_e_prazos_considerados} provas/prazos
                </span>
              </div>
              {resumoPlano.resumo_estrategia && (
                <p className="text-sm leading-relaxed text-slate-700">
                  {resumoPlano.resumo_estrategia}
                </p>
              )}
              {Array.isArray(resumoPlano.alertas_logistica) &&
                resumoPlano.alertas_logistica.length > 0 && (
                  <ul className="list-disc pl-5 text-xs text-amber-800">
                    {resumoPlano.alertas_logistica.map((alerta, idx) => (
                      <li key={`alerta-log-${idx}`}>{alerta}</li>
                    ))}
                  </ul>
                )}
            </div>
          )}

          <div className="space-y-4 rounded-xl border border-slate-200 bg-white p-5">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
              <h3 className="text-base font-semibold text-slate-900">
                Blocos de Estudo Editáveis (Camada 4)
              </h3>
              <span className="font-mono text-xs tabular-nums text-slate-500">
                {blocosPlano.length} bloco(s)
              </span>
            </div>

            {blocosPlano.length === 0 ? (
              <p className="rounded-lg border border-dashed border-slate-200 py-8 text-center text-sm text-slate-500">
                Gere um plano semanal acima para criar blocos editáveis na sua
                Camada 4.
              </p>
            ) : (
              <div className="divide-y divide-slate-200">
                {blocosPlano.map((bloco) => (
                  <div key={bloco.localKey} className="space-y-3 py-4">
                    <div className="grid grid-cols-1 gap-3 md:grid-cols-12">
                      <div className="md:col-span-5">
                        <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-slate-500">
                          Título do Bloco
                        </label>
                        <input
                          type="text"
                          value={bloco.titulo}
                          onChange={(e) =>
                            handleBlocoFieldChange(
                              bloco.localKey,
                              "titulo",
                              e.target.value
                            )
                          }
                          className="min-h-[40px] w-full rounded-md border border-slate-300 px-2.5 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                        />
                      </div>

                      <div className="md:col-span-3">
                        <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-slate-500">
                          Data
                        </label>
                        <input
                          type="date"
                          value={bloco.data_evento}
                          onChange={(e) =>
                            handleBlocoFieldChange(
                              bloco.localKey,
                              "data_evento",
                              e.target.value
                            )
                          }
                          className="min-h-[40px] w-full rounded-md border border-slate-300 px-2.5 font-mono text-xs tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                        />
                      </div>

                      <div className="md:col-span-2">
                        <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-slate-500">
                          Início
                        </label>
                        <input
                          type="time"
                          value={bloco.hora_inicio}
                          onChange={(e) =>
                            handleBlocoFieldChange(
                              bloco.localKey,
                              "hora_inicio",
                              e.target.value
                            )
                          }
                          className="min-h-[40px] w-full rounded-md border border-slate-300 px-2.5 font-mono text-xs tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                        />
                      </div>

                      <div className="md:col-span-2">
                        <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-slate-500">
                          Fim
                        </label>
                        <input
                          type="time"
                          value={bloco.hora_fim}
                          onChange={(e) =>
                            handleBlocoFieldChange(
                              bloco.localKey,
                              "hora_fim",
                              e.target.value
                            )
                          }
                          className="min-h-[40px] w-full rounded-md border border-slate-300 px-2.5 font-mono text-xs tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
                        />
                      </div>
                    </div>

                    <div className="grid grid-cols-1 gap-3 md:grid-cols-12">
                      <div className="md:col-span-8">
                        <input
                          type="text"
                          value={bloco.descricao}
                          onChange={(e) =>
                            handleBlocoFieldChange(
                              bloco.localKey,
                              "descricao",
                              e.target.value
                            )
                          }
                          placeholder="Plano de estudo / foco do bloco"
                          className="min-h-[38px] w-full rounded-md border border-slate-200 px-2.5 text-xs text-slate-700 focus:border-[#1B5E3A] focus:outline-none"
                        />
                      </div>

                      <div className="flex items-center justify-between gap-2 md:col-span-4 md:justify-end">
                        <label className="inline-flex items-center gap-1.5 text-xs text-slate-700">
                          <input
                            type="checkbox"
                            checked={Boolean(bloco.concluido)}
                            onChange={(e) =>
                              handleBlocoFieldChange(
                                bloco.localKey,
                                "concluido",
                                e.target.checked
                              )
                            }
                            className="h-4 w-4 rounded border-slate-300 text-[#1B5E3A]"
                          />
                          <span>Concluído</span>
                        </label>

                        <button
                          type="button"
                          onClick={() => handleSalvarBlocoCamada4(bloco)}
                          disabled={salvandoBlocoKey === bloco.localKey}
                          className="inline-flex min-h-[38px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-md bg-[#1B5E3A] px-3 text-xs font-semibold text-white hover:bg-[#154B2E] disabled:opacity-60"
                        >
                          {salvandoBlocoKey === bloco.localKey ? (
                            <Loader2 className="h-3.5 w-3.5 animate-spin" />
                          ) : (
                            <Save className="h-3.5 w-3.5" />
                          )}
                          <span>
                            {bloco.evento_pessoal_id
                              ? "Salvar edição"
                              : "Salvar na Camada 4"}
                          </span>
                        </button>

                        <button
                          type="button"
                          onClick={() => handleRemoverBloco(bloco)}
                          aria-label={`Remover bloco ${bloco.titulo}`}
                          className="inline-flex min-h-[38px] items-center justify-center rounded-md px-2 text-slate-400 hover:bg-red-50 hover:text-red-600"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </div>

                    {(bloco.motivo_agendamento || bloco.disciplina_nome) && (
                      <p className="text-xs text-slate-500">
                        {bloco.disciplina_nome
                          ? `${bloco.disciplina_nome} · `
                          : ""}
                        Prioridade {bloco.prioridade}
                        {bloco.motivo_agendamento
                          ? ` · ${bloco.motivo_agendamento}`
                          : ""}
                      </p>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {(abaAtiva === "RESUMO" || abaAtiva === "SIMULADO") && (
        <form
          onSubmit={handleGerarGuiaSubmit}
          className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 sm:p-6"
        >
          <div className="flex items-center gap-2 text-[#1B5E3A]">
            <BookOpen className="h-5 w-5" />
            <h3 className="text-base font-semibold text-slate-900">
              Gerar Guia de Revisão Ancorado (RAG pgvector + Ementa)
            </h3>
          </div>

          <div className="grid grid-cols-1 gap-4 md:grid-cols-12">
            <div className="md:col-span-5">
              <label
                htmlFor="guia-oferta"
                className="mb-1 block text-xs font-medium text-slate-600"
              >
                Disciplina / Oferta
              </label>
              <select
                id="guia-oferta"
                value={ofertaId}
                onChange={(e) => setOfertaId(e.target.value)}
                disabled={carregandoOfertas || gerandoGuia}
                className="min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-3 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
              >
                {carregandoOfertas ? (
                  <option value="">Carregando ofertas...</option>
                ) : ofertas.length === 0 ? (
                  <option value="">Nenhuma oferta disponível</option>
                ) : (
                  ofertas.map((oferta) => (
                    <option key={oferta.id} value={oferta.id}>
                      {oferta.disciplinaNome ||
                        oferta.disciplina_nome ||
                        oferta.codigoDiarioSuap ||
                        `Oferta #${oferta.id}`}
                    </option>
                  ))
                )}
              </select>
              {errosCampos.ofertaId && (
                <p className="mt-1 text-xs text-red-600">
                  {errosCampos.ofertaId}
                </p>
              )}
            </div>

            <div className="md:col-span-5">
              <label
                htmlFor="guia-topico"
                className="mb-1 block text-xs font-medium text-slate-600"
              >
                Tópico de Foco (opcional)
              </label>
              <input
                id="guia-topico"
                name="topico_foco"
                type="text"
                value={formGuia.topico_foco}
                onChange={handleFormGuiaChange}
                placeholder="Ex.: Normalização e Transações ACID"
                className="min-h-[44px] w-full rounded-lg border border-slate-300 px-3 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
              />
            </div>

            <div className="md:col-span-2">
              <label
                htmlFor="guia-questoes"
                className="mb-1 block text-xs font-medium text-slate-600"
              >
                Questões
              </label>
              <input
                id="guia-questoes"
                name="quantidade_questoes"
                type="number"
                min={1}
                max={15}
                value={formGuia.quantidade_questoes}
                onChange={handleFormGuiaChange}
                className="min-h-[44px] w-full rounded-lg border border-slate-300 px-3 font-mono text-sm tabular-nums text-slate-900 focus:border-[#1B5E3A] focus:outline-none"
              />
            </div>
          </div>

          <div className="flex justify-end border-t border-slate-100 pt-4">
            <button
              type="submit"
              disabled={gerandoGuia}
              className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[#1B5E3A] px-5 text-sm font-semibold text-white hover:bg-[#154B2E] disabled:opacity-60"
            >
              {gerandoGuia ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  <span>Consultando materiais RAG...</span>
                </>
              ) : (
                <>
                  <BookOpen className="h-4 w-4" />
                  <span>Gerar Resumo & Simulado</span>
                </>
              )}
            </button>
          </div>
        </form>
      )}

      {abaAtiva === "RESUMO" && guiaRevisao && (
        <div className="space-y-6">
          <article className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 sm:p-6">
            <div className="flex flex-wrap items-start justify-between gap-2 border-b border-slate-100 pb-3">
              <div>
                <h3 className="text-base font-bold text-slate-900">
                  {guiaRevisao.disciplina_codigo
                    ? `${guiaRevisao.disciplina_codigo} · `
                    : ""}
                  {guiaRevisao.disciplina_nome}
                </h3>
                <p className="text-xs text-slate-500">
                  Docente: {guiaRevisao.docente_nome || "—"} · Foco:{" "}
                  {guiaRevisao.topico_foco || "Ementa completa"}
                </p>
              </div>
              <span className="font-mono text-xs tabular-nums text-[#1B5E3A]">
                {guiaRevisao.total_materiais_rag_utilizados ?? 0} materiais RAG
              </span>
            </div>

            <p className="text-sm leading-relaxed text-slate-700">
              {guiaRevisao.resumo_geral}
            </p>

            {Array.isArray(guiaRevisao.topicos_chave) &&
              guiaRevisao.topicos_chave.length > 0 && (
                <div className="space-y-4 border-t border-slate-100 pt-4">
                  <h4 className="text-sm font-semibold text-slate-900">
                    Tópicos-Chave Ancorados
                  </h4>
                  <div className="divide-y divide-slate-100">
                    {guiaRevisao.topicos_chave.map((topico, index) => (
                      <div key={`topico-${index}`} className="py-3">
                        <div className="flex flex-wrap items-baseline justify-between gap-2">
                          <h5 className="text-sm font-semibold text-[#103A24]">
                            {topico.titulo}
                          </h5>
                          {topico.referencia_material && (
                            <span className="font-mono text-[11px] text-slate-500">
                              Fonte: {topico.referencia_material}
                            </span>
                          )}
                        </div>
                        <p className="mt-1 text-sm text-slate-700">
                          {topico.sintese}
                        </p>
                        {Array.isArray(topico.pontos_criticos) &&
                          topico.pontos_criticos.length > 0 && (
                            <ul className="mt-2 list-disc space-y-0.5 pl-5 text-xs text-slate-600">
                              {topico.pontos_criticos.map((ponto, pIdx) => (
                                <li key={`ponto-${index}-${pIdx}`}>{ponto}</li>
                              ))}
                            </ul>
                          )}
                      </div>
                    ))}
                  </div>
                </div>
              )}
          </article>

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            {guiaRevisao.estilo_docente && (
              <div className="space-y-3 rounded-xl border border-slate-200 bg-white p-5 lg:col-span-6">
                <h4 className="text-sm font-semibold text-slate-900">
                  Perfil Avaliativo e Estilo Docente
                </h4>
                <p className="text-sm text-slate-700">
                  {guiaRevisao.estilo_docente.perfil_avaliativo}
                </p>
                {guiaRevisao.estilo_docente.enfase_teoria_vs_pratica && (
                  <p className="text-xs text-slate-600">
                    <span className="font-semibold text-slate-800">
                      Ênfase:
                    </span>{" "}
                    {guiaRevisao.estilo_docente.enfase_teoria_vs_pratica}
                  </p>
                )}
                {Array.isArray(guiaRevisao.estilo_docente.padroes_cobranca) &&
                  guiaRevisao.estilo_docente.padroes_cobranca.length > 0 && (
                    <div>
                      <p className="text-xs font-semibold text-slate-800">
                        Padrões de cobrança observados:
                      </p>
                      <ul className="mt-1 list-disc space-y-0.5 pl-5 text-xs text-slate-600">
                        {guiaRevisao.estilo_docente.padroes_cobranca.map(
                          (padrao, idx) => (
                            <li key={`padrao-${idx}`}>{padrao}</li>
                          )
                        )}
                      </ul>
                    </div>
                  )}
              </div>
            )}

            <div className="space-y-3 rounded-xl border border-slate-200 bg-white p-5 lg:col-span-6">
              <h4 className="text-sm font-semibold text-slate-900">
                Dicas Práticas e Fontes Recuperadas (pgvector)
              </h4>

              {Array.isArray(guiaRevisao.dicas_estudo) &&
                guiaRevisao.dicas_estudo.length > 0 && (
                  <ul className="list-disc space-y-1 pl-5 text-xs text-slate-700">
                    {guiaRevisao.dicas_estudo.map((dica, idx) => (
                      <li key={`dica-${idx}`}>{dica}</li>
                    ))}
                  </ul>
                )}

              {Array.isArray(guiaRevisao.materiais_referenciados) &&
                guiaRevisao.materiais_referenciados.length > 0 && (
                  <div className="border-t border-slate-100 pt-3">
                    <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-slate-500">
                      Materiais do Classroom utilizados
                    </p>
                    <ul className="divide-y divide-slate-100 text-xs">
                      {guiaRevisao.materiais_referenciados.map((mat) => (
                        <li
                          key={mat.material_id}
                          className="flex items-center justify-between gap-2 py-1.5"
                        >
                          <span className="truncate font-medium text-slate-800">
                            {mat.titulo}
                          </span>
                          <span className="shrink-0 font-mono tabular-nums text-slate-500">
                            {mat.tipo_material}
                            {mat.distancia_vetorial != null
                              ? ` · dist ${Number(
                                  mat.distancia_vetorial
                                ).toFixed(3)}`
                              : ""}
                          </span>
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
            </div>
          </div>
        </div>
      )}

      {abaAtiva === "SIMULADO" && (
        <div className="rounded-xl border border-slate-200 bg-white p-5 sm:p-6">
          {!guiaRevisao || questoesSimulado.length === 0 ? (
            <p className="rounded-lg border border-dashed border-slate-200 py-10 text-center text-sm text-slate-500">
              Selecione uma disciplina acima e clique em &ldquo;Gerar Resumo &
              Simulado&rdquo; para praticar questões ancoradas nos materiais da
              turma.
            </p>
          ) : (
            <form onSubmit={handleCorrigirSimuladoSubmit} className="space-y-6">
              <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 pb-4">
                <div>
                  <h3 className="text-base font-semibold text-slate-900">
                    Simulado Interativo · {guiaRevisao.disciplina_nome}
                  </h3>
                  <p className="text-xs text-slate-500">
                    Responda às questões e clique em &ldquo;Corrigir
                    Simulado&rdquo; para conferir o gabarito comentado.
                  </p>
                </div>

                {simuladoCorrigido && (
                  <div className="font-mono text-sm font-bold tabular-nums text-[#1B5E3A]">
                    Acertos objetivos: {acertosObjetivas}/
                    {questoesObjetivas.length}
                  </div>
                )}
              </div>

              <div className="space-y-6">
                {questoesSimulado.map((questao) => {
                  const temAlternativas =
                    Array.isArray(questao.alternativas) &&
                    questao.alternativas.length > 0;
                  const respostaUsuario =
                    respostasSimulado[questao.numero] || "";
                  const acertou =
                    simuladoCorrigido &&
                    temAlternativas &&
                    alternativaCorrespondeGabarito(
                      respostaUsuario,
                      questao.gabarito
                    );

                  return (
                    <div
                      key={questao.numero}
                      className="space-y-3 border-b border-slate-100 pb-6 last:border-b-0 last:pb-0"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-500">
                        <span className="font-mono font-semibold text-[#1B5E3A]">
                          Questão {questao.numero}
                        </span>
                        <span className="font-mono">
                          {questao.tipo || "OBJETIVA"} ·{" "}
                          {questao.nivel_dificuldade || "MEDIO"}
                          {questao.topico_relacionado
                            ? ` · ${questao.topico_relacionado}`
                            : ""}
                        </span>
                      </div>

                      <p className="text-sm font-medium leading-relaxed text-slate-900">
                        {questao.enunciado}
                      </p>

                      {temAlternativas ? (
                        <div className="space-y-2">
                          {questao.alternativas.map((alt, idx) => {
                            const selecionada = respostaUsuario === alt;
                            const ehCorreta =
                              simuladoCorrigido &&
                              alternativaCorrespondeGabarito(
                                alt,
                                questao.gabarito
                              );
                            const marcadaErrada =
                              simuladoCorrigido && selecionada && !ehCorreta;

                            let estiloBotao =
                              "border-slate-200 bg-white text-slate-800 hover:border-slate-300";
                            if (ehCorreta) {
                              estiloBotao =
                                "border-emerald-400 bg-[#EEF5F1] text-[#103A24] font-medium";
                            } else if (marcadaErrada) {
                              estiloBotao =
                                "border-red-300 bg-red-50 text-red-800";
                            } else if (selecionada) {
                              estiloBotao =
                                "border-[#1B5E3A] bg-[#EEF5F1]/60 text-slate-900 font-medium";
                            }

                            return (
                              <button
                                key={`q-${questao.numero}-alt-${idx}`}
                                type="button"
                                onClick={() =>
                                  handleSelecionarRespostaSimulado(
                                    questao.numero,
                                    alt
                                  )
                                }
                                className={`flex min-h-[44px] w-full items-center justify-between gap-3 rounded-lg border px-3.5 py-2.5 text-left text-sm transition-colors ${estiloBotao}`}
                              >
                                <span>{alt}</span>
                                {ehCorreta && (
                                  <span className="shrink-0 font-mono text-xs font-semibold text-[#1B5E3A]">
                                    Gabarito
                                  </span>
                                )}
                                {marcadaErrada && (
                                  <span className="shrink-0 font-mono text-xs font-semibold text-red-700">
                                    Sua escolha
                                  </span>
                                )}
                              </button>
                            );
                          })}
                        </div>
                      ) : (
                        <textarea
                          rows={3}
                          value={respostaUsuario}
                          disabled={simuladoCorrigido}
                          onChange={(e) =>
                            handleSelecionarRespostaSimulado(
                              questao.numero,
                              e.target.value
                            )
                          }
                          placeholder="Escreva sua resposta discursiva..."
                          className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-[#1B5E3A] focus:outline-none disabled:bg-slate-50"
                        />
                      )}

                      {simuladoCorrigido && (
                        <div className="rounded-lg border border-slate-200 bg-slate-50 px-4 py-3 text-xs text-slate-700">
                          <p className="font-semibold text-slate-900">
                            {temAlternativas
                              ? acertou
                                ? "Resultado: Correta"
                                : "Resultado: Incorreta"
                              : "Autoavaliação"}
                            {" · "}Gabarito:{" "}
                            <span className="font-mono text-[#1B5E3A]">
                              {questao.gabarito}
                            </span>
                          </p>
                          {questao.justificativa && (
                            <p className="mt-1 leading-relaxed text-slate-600">
                              {questao.justificativa}
                            </p>
                          )}
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>

              <div className="flex flex-wrap items-center justify-end gap-3 border-t border-slate-200 pt-4">
                {simuladoCorrigido ? (
                  <button
                    type="button"
                    onClick={handleReiniciarSimulado}
                    className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg border border-slate-300 bg-white px-4 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    <RotateCcw className="h-4 w-4" />
                    <span>Refazer Simulado</span>
                  </button>
                ) : (
                  <button
                    type="submit"
                    className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[#1B5E3A] px-5 text-sm font-semibold text-white hover:bg-[#154B2E]"
                  >
                    <ClipboardCheck className="h-4 w-4" />
                    <span>Corrigir Simulado</span>
                  </button>
                )}
              </div>
            </form>
          )}
        </div>
      )}
    </section>
  );
}
