import { useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  BookOpen,
  CalendarClock,
  CalendarDays,
  CheckCircle2,
  ClipboardCheck,
  Clock,
  Loader2,
  RotateCcw,
  Save,
  Sparkles,
  Trash2,
} from "lucide-react";
import { useAuth } from "./AuthContext.jsx";
import {
  listarMinhasMatriculas,
  listarMinhasOfertasDisciplina,
  sanitizarMensagemErro,
} from "../services/api.js";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

function normalizarListaOfertasEstudante(bruto) {
  const itens = Array.isArray(bruto)
    ? bruto
    : Array.isArray(bruto?.content)
    ? bruto.content
    : [];
  const vistos = new Set();
  const resultado = [];

  itens.forEach((item) => {
    const ofertaDisciplinaId =
      item?.ofertaDisciplinaId ??
      item?.oferta_disciplina_id ??
      item?.ofertaId ??
      item?.id;
    if (ofertaDisciplinaId === undefined || ofertaDisciplinaId === null) {
      return;
    }
    const chave = String(ofertaDisciplinaId);
    if (vistos.has(chave)) {
      return;
    }
    vistos.add(chave);

    const codigoDisciplina = String(
      item?.codigoDisciplina ??
        item?.codigo_disciplina ??
        item?.disciplinaCodigo ??
        item?.disciplina_codigo ??
        item?.disciplinaSigla ??
        item?.disciplina_sigla ??
        item?.sigla ??
        ""
    ).trim();

    const nomeDisciplina = String(
      item?.nomeDisciplina ??
        item?.nome_disciplina ??
        item?.disciplinaNome ??
        item?.disciplina_nome ??
        item?.nome ??
        ""
    ).trim();

    const diarioSuap = String(
      item?.diarioSuap ?? item?.diario_suap ?? item?.codigoDiarioSuap ?? ""
    ).trim();

    const rotulo =
      codigoDisciplina && nomeDisciplina
        ? `${codigoDisciplina} — ${nomeDisciplina}`
        : nomeDisciplina
        ? nomeDisciplina
        : diarioSuap
        ? `Diário ${diarioSuap}`
        : `Disciplina #${ofertaDisciplinaId}`;

    resultado.push({
      ofertaDisciplinaId,
      codigoDisciplina,
      nomeDisciplina,
      diarioSuap,
      rotulo,
    });
  });

  return resultado;
}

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

const ROTULOS_PRIORIDADE = {
  ALTA: "Alta",
  MEDIA: "Média",
  BAIXA: "Baixa",
};

const ROTULOS_TIPO_MATERIAL = {
  PDF: "PDF",
  SLIDE: "Slide",
  SLIDES: "Slides",
  LISTA_EXERCICIOS: "Lista de exercícios",
  ATIVIDADE: "Atividade",
  PROVA_ANTERIOR: "Prova anterior",
  RESUMO: "Resumo",
  LINK: "Link",
  VIDEO: "Vídeo",
  OUTRO: "Material",
};

const ROTULOS_TIPO_QUESTAO = {
  OBJETIVA: "Objetiva",
  DISCURSIVA: "Discursiva",
  MULTIPLA_ESCOLHA: "Múltipla escolha",
  VERDADEIRO_FALSO: "Verdadeiro ou Falso",
};

const ROTULOS_DIFICULDADE = {
  FACIL: "Fácil",
  MEDIO: "Médio",
  MEDIA: "Média",
  DIFICIL: "Difícil",
};

function formatarPrioridade(valor) {
  return ROTULOS_PRIORIDADE[valor] || "Média";
}

const TONS_FALLBACK_DISCIPLINA = [
  "royal",
  "emerald",
  "purple",
  "amber",
  "pink",
  "indigo",
  "teal",
];

function normalizarChaveDisciplina(texto) {
  return String(texto || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .trim()
    .toUpperCase();
}

function resolverTomCorDisciplina(chaveDisciplina) {
  const norm = normalizarChaveDisciplina(chaveDisciplina);
  if (!norm) {
    return "slate";
  }
  if (norm.includes("PRG04") || norm.includes("PROGRAMACAO WEB")) {
    return "royal";
  }
  if (norm.includes("SGT04")) {
    return "emerald";
  }
  if (norm.includes("SGT05")) {
    return "purple";
  }
  if (norm.includes("DIV06")) {
    return "amber";
  }
  if (norm.includes("ECS01")) {
    return "pink";
  }
  if (norm.includes("ENGENHARIA DE SOFTWARE") || norm.includes("ESW")) {
    return "indigo";
  }

  let hash = 0;
  for (let i = 0; i < norm.length; i += 1) {
    hash = (hash * 31 + norm.charCodeAt(i)) >>> 0;
  }
  return TONS_FALLBACK_DISCIPLINA[hash % TONS_FALLBACK_DISCIPLINA.length];
}

function formatarDiaSemanaCurtoComData(dataIso) {
  if (!dataIso) {
    return "Data a definir";
  }
  const [anoStr, mesStr, diaStr] = String(dataIso).split("-");
  const data = new Date(Number(anoStr), Number(mesStr) - 1, Number(diaStr));
  if (Number.isNaN(data.getTime())) {
    return dataIso;
  }
  const diaSemana = new Intl.DateTimeFormat("pt-BR", {
    weekday: "long",
  }).format(data);
  const diaSemanaCap = diaSemana
    ? diaSemana.charAt(0).toUpperCase() + diaSemana.slice(1)
    : "";
  const dd = String(data.getDate()).padStart(2, "0");
  const mm = String(data.getMonth() + 1).padStart(2, "0");
  return `${diaSemanaCap} · ${dd}/${mm}`;
}

function extrairPrioridadeDaDescricao(descricao) {
  const match = String(descricao || "").match(/Prioridade:\s*(ALTA|MEDIA|MÉDIA|BAIXA)/i);
  if (!match) {
    return null;
  }
  const val = normalizarChaveDisciplina(match[1]);
  if (val === "ALTA" || val === "MEDIA" || val === "BAIXA") {
    return val;
  }
  return null;
}

function resolverMetadadosDisciplinaBloco(bloco, ofertasPorId) {
  const oferta =
    bloco?.oferta_disciplina_id != null
      ? ofertasPorId.get(String(bloco.oferta_disciplina_id))
      : null;

  if (oferta) {
    const rotulo =
      oferta.codigoDisciplina && oferta.nomeDisciplina
        ? `${oferta.codigoDisciplina} · ${oferta.nomeDisciplina}`
        : oferta.nomeDisciplina || oferta.codigoDisciplina || oferta.rotulo;
    return {
      rotulo,
      chaveCor: `${oferta.codigoDisciplina} ${oferta.nomeDisciplina}`,
    };
  }

  const nomeDireto = String(bloco?.disciplina_nome || "").trim();
  if (nomeDireto) {
    return { rotulo: nomeDireto, chaveCor: nomeDireto };
  }

  const titulo = String(bloco?.titulo || "").trim();
  const matchCodigo = titulo.match(/\b([A-Z]{2,4}\d{2,3})\b/i);
  if (matchCodigo) {
    const codigo = matchCodigo[1].toUpperCase();
    return { rotulo: codigo, chaveCor: codigo };
  }

  if (/engenharia de software/i.test(titulo)) {
    return {
      rotulo: "Engenharia de Software",
      chaveCor: "Engenharia de Software",
    };
  }

  return { rotulo: "Estudo Geral", chaveCor: titulo || "ESTUDO_GERAL" };
}

function obterClasseTagPrioridade(prioridade) {
  const norm = normalizarChaveDisciplina(prioridade);
  if (norm === "ALTA") {
    return "sincronif-priority-alta";
  }
  if (norm === "BAIXA") {
    return "sincronif-priority-baixa";
  }
  return "sincronif-priority-media";
}

function formatarTipoMaterial(valor) {
  if (!valor) return "Material";
  if (ROTULOS_TIPO_MATERIAL[valor]) return ROTULOS_TIPO_MATERIAL[valor];
  return String(valor)
    .toLowerCase()
    .split("_")
    .map((p) => (p ? p[0].toUpperCase() + p.slice(1) : ""))
    .join(" ");
}

function formatarTipoQuestao(valor) {
  return ROTULOS_TIPO_QUESTAO[valor] || "Objetiva";
}

function formatarDificuldade(valor) {
  return ROTULOS_DIFICULDADE[valor] || "Médio";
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
    mensagem: sanitizarMensagemErro(
      corpo?.message || corpo?.error,
      response.status
    ),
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
        const promessaOfertas = (async () => {
          try {
            const minhasMatriculas = await listarMinhasMatriculas();
            const normalizadas = normalizarListaOfertasEstudante(minhasMatriculas);
            if (normalizadas.length > 0) {
              return normalizadas;
            }
          } catch {
            // Fallback para /ofertas-disciplina/minhas
          }

          try {
            const minhasOfertas = await listarMinhasOfertasDisciplina();
            const normalizadas = normalizarListaOfertasEstudante(minhasOfertas);
            if (normalizadas.length > 0) {
              return normalizadas;
            }
          } catch {
            // Fallback para /ofertas-disciplina/findall
          }

          const respFallback = await fetch(
            `${API_BASE_URL}/ofertas-disciplina/findall?size=50`,
            {
              method: "GET",
              headers: montarHeaders(),
            }
          );
          if (respFallback.ok) {
            const dataFallback = await respFallback.json();
            return normalizarListaOfertasEstudante(dataFallback);
          }
          return [];
        })();

        const [listaOfertas, respBlocosSalvos] = await Promise.all([
          promessaOfertas,
          fetch(
            `${API_BASE_URL}/eventos-pessoais/findall?categoria=PLANO_ESTUDO_IA&size=50`,
            {
              method: "GET",
              headers: montarHeaders(),
            }
          ),
        ]);

        if (ativo) {
          setOfertas(listaOfertas);
          if (listaOfertas.length > 0) {
            setOfertaId(String(listaOfertas[0].ofertaDisciplinaId));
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
                prioridade:
                  extrairPrioridadeDaDescricao(ev.descricao) || "MEDIA",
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
          ? `Plano gerado e salvo na sua agenda pessoal (${blocos.length} bloco(s) editáveis).`
          : `Prévia gerada com ${blocos.length} bloco(s). Edite e salve os blocos desejados na sua agenda pessoal.`
      );
    } catch {
      setErroGeral(
        "Não foi possível gerar o plano de estudos semanal agora. Tente novamente em alguns instantes."
      );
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
      setMensagemSucesso(
        `Bloco "${bloco.titulo}" salvo na sua agenda pessoal.`
      );
    } catch {
      setErroGeral(
        "Não foi possível salvar o bloco na sua agenda pessoal agora. Tente novamente em alguns instantes."
      );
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
        setErroGeral(
          "Não foi possível remover o bloco da sua agenda pessoal agora. Tente novamente em alguns instantes."
        );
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
        ofertaId: "Selecione uma disciplina para gerar o guia de revisão.",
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
        abaAtiva === "RESUMO"
          ? `Resumo ancorado gerado com ${dados.total_materiais_rag_utilizados ?? 0} material(is) da disciplina.`
          : `Simulado interativo gerado com ${
              Array.isArray(dados.simulado) ? dados.simulado.length : 0
            } questão(ões) ancorada(s) nos materiais da disciplina.`
      );
    } catch {
      setErroGeral(
        abaAtiva === "RESUMO"
          ? "Não foi possível gerar o resumo ancorado agora. Tente novamente em alguns instantes."
          : "Não foi possível gerar o simulado interativo agora. Tente novamente em alguns instantes."
      );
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

  const ofertasPorId = useMemo(() => {
    const mapa = new Map();
    ofertas.forEach((oferta) => {
      if (oferta?.ofertaDisciplinaId !== undefined && oferta?.ofertaDisciplinaId !== null) {
        mapa.set(String(oferta.ofertaDisciplinaId), oferta);
      }
    });
    return mapa;
  }, [ofertas]);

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
      <header className="flex flex-col gap-3 border-b border-[var(--border-subtle)] pb-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <div className="flex items-center gap-2 text-xs font-medium uppercase tracking-wider text-[var(--color-primary)]">
            <Sparkles className="h-4 w-4" />
            <span>Companheiro de Estudos · Plano, Revisão e Simulado</span>
          </div>
          <h2 className="mt-1 text-xl font-bold tracking-tight text-[var(--text-primary)]">
            Plano Semanal, Resumo Ancorado e Simulado
          </h2>
        </div>

        <nav
          aria-label="Módulos do Companheiro de Estudos"
          className="inline-flex rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] p-1"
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

      {abaAtiva === "PLANO" && (
        <div className="space-y-6">
          <form
            onSubmit={handleGerarPlanoSubmit}
            className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]"
          >
            <div className="flex items-center gap-2 text-[var(--color-primary)]">
              <CalendarClock className="h-5 w-5" />
              <h3 className="text-base font-semibold text-[var(--text-primary)]">
                Gerar Plano de Estudos Semanal
              </h3>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label
                  htmlFor="plano-inicio"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Início da Semana
                </label>
                <input
                  id="plano-inicio"
                  name="data_inicio_semana"
                  type="date"
                  value={formPlano.data_inicio_semana}
                  onChange={handleFormPlanoChange}
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="plano-dias"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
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
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="plano-meta"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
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
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>
            </div>

            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div>
                <label
                  htmlFor="plano-janelas"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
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
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="plano-foco"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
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
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-4 border-t border-[var(--border-subtle)] pt-4">
              <div className="flex flex-wrap gap-4 text-xs text-[var(--text-secondary)]">
                <label className="inline-flex items-center gap-2 cursor-pointer">
                  <input
                    type="checkbox"
                    name="salvar_na_camada_4"
                    checked={formPlano.salvar_na_camada_4}
                    onChange={handleFormPlanoChange}
                    className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                  />
                  <span>Salvar na agenda pessoal</span>
                </label>
                <label className="inline-flex items-center gap-2 cursor-pointer">
                  <input
                    type="checkbox"
                    name="substituir_blocos_ia_semana"
                    checked={formPlano.substituir_blocos_ia_semana}
                    onChange={handleFormPlanoChange}
                    className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                  />
                  <span>Substituir blocos de IA anteriores desta semana</span>
                </label>
              </div>

              <button
                type="submit"
                disabled={gerandoPlano}
                className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-5 text-sm font-semibold text-[var(--text-on-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 cursor-pointer transition-colors"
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
            <div className="space-y-2 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)]">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h4 className="text-sm font-semibold text-[var(--text-primary)]">
                  Estratégia da Semana
                </h4>
                <span className="font-mono text-xs tabular-nums text-[var(--text-secondary)]">
                  {resumoPlano.data_inicio_semana} a{" "}
                  {resumoPlano.data_fim_semana} ·{" "}
                  {resumoPlano.total_horas_planejadas}h planejadas ·{" "}
                  {resumoPlano.provas_e_prazos_considerados} provas/prazos
                </span>
              </div>
              {resumoPlano.resumo_estrategia && (
                <p className="text-sm leading-relaxed text-[var(--text-secondary)]">
                  {resumoPlano.resumo_estrategia}
                </p>
              )}
              {Array.isArray(resumoPlano.alertas_logistica) &&
                resumoPlano.alertas_logistica.length > 0 && (
                  <ul className="rounded-lg border border-[var(--color-warning)] bg-[var(--color-warning-soft)] list-disc pl-7 pr-3 py-2 text-xs text-[var(--text-primary)]">
                    {resumoPlano.alertas_logistica.map((alerta, idx) => (
                      <li key={`alerta-log-${idx}`}>{alerta}</li>
                    ))}
                  </ul>
                )}
            </div>
          )}

          <div className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)]">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[var(--border-subtle)] pb-3">
              <h3 className="text-base font-semibold text-[var(--text-primary)]">
                Blocos de Estudo Editáveis
              </h3>
              <span className="font-mono text-xs tabular-nums text-[var(--text-muted)]">
                {blocosPlano.length} bloco(s)
              </span>
            </div>

            {blocosPlano.length === 0 ? (
              <p className="rounded-xl border border-dashed border-[var(--border-subtle)] py-8 text-center text-sm text-[var(--text-muted)]">
                Gere um plano semanal acima para criar blocos editáveis na sua
                agenda pessoal.
              </p>
            ) : (
              <div className="space-y-4">
                {blocosPlano.map((bloco) => {
                  const metaDisciplina = resolverMetadadosDisciplinaBloco(
                    bloco,
                    ofertasPorId
                  );
                  const tomDisciplina = resolverTomCorDisciplina(
                    metaDisciplina.chaveCor
                  );
                  const rotuloDiaData = formatarDiaSemanaCurtoComData(
                    bloco.data_evento
                  );
                  const faixaHora =
                    bloco.hora_inicio && bloco.hora_fim
                      ? `${bloco.hora_inicio} – ${bloco.hora_fim}`
                      : bloco.hora_inicio || "";
                  const classePrioridade = obterClasseTagPrioridade(
                    bloco.prioridade
                  );

                  return (
                    <article
                      key={bloco.localKey}
                      data-study-tone={tomDisciplina}
                      className={`sincronif-study-card overflow-hidden rounded-xl transition-colors ${
                        bloco.concluido ? "opacity-80" : ""
                      }`}
                    >
                      {/* Cabeçalho tintado do card com Dia da Semana + Data + Horário, Disciplina e Prioridade */}
                      <div className="sincronif-study-card-header flex flex-wrap items-center justify-between gap-2.5 px-4 py-2.5">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 py-1 text-xs font-bold text-[var(--text-primary)] shadow-2xs">
                            <CalendarDays
                              aria-hidden="true"
                              className="h-3.5 w-3.5 shrink-0 text-[var(--color-primary)]"
                            />
                            <span>{rotuloDiaData}</span>
                          </span>

                          {faixaHora && (
                            <span className="inline-flex items-center gap-1 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)]/85 px-2 py-1 font-mono text-xs font-semibold tabular-nums text-[var(--text-secondary)]">
                              <Clock
                                aria-hidden="true"
                                className="h-3.5 w-3.5 shrink-0 text-[var(--text-muted)]"
                              />
                              <span>{faixaHora}</span>
                            </span>
                          )}

                          <span className="sincronif-study-discipline-pill inline-flex max-w-full items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-bold leading-none">
                            <BookOpen
                              aria-hidden="true"
                              className="h-3.5 w-3.5 shrink-0"
                            />
                            <span className="truncate">
                              {metaDisciplina.rotulo}
                            </span>
                          </span>
                        </div>

                        <span
                          className={`inline-flex shrink-0 items-center whitespace-nowrap rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${classePrioridade}`}
                        >
                          Prioridade {formatarPrioridade(bloco.prioridade)}
                        </span>
                      </div>

                      {/* Corpo editável do bloco */}
                      <div className="space-y-3 p-4">
                        <div className="grid grid-cols-1 gap-3 md:grid-cols-12">
                          <div className="md:col-span-5">
                            <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-[var(--text-muted)]">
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
                              className="min-h-[40px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 text-sm font-medium text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                            />
                          </div>

                          <div className="md:col-span-3">
                            <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-[var(--text-muted)]">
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
                              className="min-h-[40px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                            />
                          </div>

                          <div className="md:col-span-2">
                            <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-[var(--text-muted)]">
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
                              className="min-h-[40px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                            />
                          </div>

                          <div className="md:col-span-2">
                            <label className="mb-1 block text-[11px] font-medium uppercase tracking-wide text-[var(--text-muted)]">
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
                              className="min-h-[40px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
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
                              className="min-h-[38px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 text-xs text-[var(--text-secondary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                            />
                          </div>

                          <div className="flex items-center justify-between gap-2 md:col-span-4 md:justify-end">
                            <label className="inline-flex items-center gap-1.5 text-xs text-[var(--text-secondary)] cursor-pointer">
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
                                className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                              />
                              <span>Concluído</span>
                            </label>

                            <button
                              type="button"
                              onClick={() => handleSalvarBlocoCamada4(bloco)}
                              disabled={salvandoBlocoKey === bloco.localKey}
                              className="inline-flex min-h-[38px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-3 text-xs font-semibold text-[var(--text-on-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 cursor-pointer transition-colors"
                            >
                              {salvandoBlocoKey === bloco.localKey ? (
                                <Loader2 className="h-3.5 w-3.5 animate-spin" />
                              ) : (
                                <Save className="h-3.5 w-3.5" />
                              )}
                              <span>
                                {bloco.evento_pessoal_id
                                  ? "Salvar edição"
                                  : "Salvar na agenda"}
                              </span>
                            </button>

                            <button
                              type="button"
                              onClick={() => handleRemoverBloco(bloco)}
                              aria-label={`Remover bloco ${bloco.titulo}`}
                              className="inline-flex min-h-[38px] items-center justify-center rounded-lg px-2 text-[var(--text-muted)] hover:bg-[var(--color-danger-soft)] hover:text-[var(--color-danger)] cursor-pointer transition-colors"
                            >
                              <Trash2 className="h-4 w-4" />
                            </button>
                          </div>
                        </div>

                        {bloco.motivo_agendamento && (
                          <p className="text-xs text-[var(--text-muted)]">
                            {bloco.motivo_agendamento}
                          </p>
                        )}
                      </div>
                    </article>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      )}

      {(abaAtiva === "RESUMO" || abaAtiva === "SIMULADO") && (
        <form
          onSubmit={handleGerarGuiaSubmit}
          className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]"
        >
          <div className="flex items-center gap-2 text-[var(--color-primary)]">
            <BookOpen className="h-5 w-5" />
            <h3 className="text-base font-semibold text-[var(--text-primary)]">
              {abaAtiva === "RESUMO"
                ? "Gerar Resumo Ancorado com Materiais da Turma"
                : "Gerar Simulado Interativo com Materiais da Turma"}
            </h3>
          </div>

          <div className="grid grid-cols-1 gap-4 md:grid-cols-12">
            <div
              className={
                abaAtiva === "RESUMO" ? "md:col-span-6" : "md:col-span-5"
              }
            >
              <label
                htmlFor="guia-oferta"
                className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
              >
                Disciplina / Oferta
              </label>
              <select
                id="guia-oferta"
                value={ofertaId}
                onChange={(e) => setOfertaId(e.target.value)}
                disabled={carregandoOfertas || gerandoGuia}
                className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
              >
                {carregandoOfertas ? (
                  <option value="">Carregando disciplinas...</option>
                ) : ofertas.length === 0 ? (
                  <option value="">Nenhuma disciplina matriculada</option>
                ) : (
                  ofertas.map((oferta) => (
                    <option
                      key={oferta.ofertaDisciplinaId}
                      value={oferta.ofertaDisciplinaId}
                    >
                      {oferta.rotulo}
                    </option>
                  ))
                )}
              </select>
              {errosCampos.ofertaId && (
                <p className="mt-1 text-xs text-[var(--color-danger)]">
                  {errosCampos.ofertaId}
                </p>
              )}
            </div>

            <div
              className={
                abaAtiva === "RESUMO" ? "md:col-span-6" : "md:col-span-5"
              }
            >
              <label
                htmlFor="guia-topico"
                className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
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
                className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
              />
            </div>

            {abaAtiva === "SIMULADO" && (
              <div className="md:col-span-2">
                <label
                  htmlFor="guia-questoes"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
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
                  className="min-h-[44px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>
            )}
          </div>

          <div className="flex justify-end border-t border-[var(--border-subtle)] pt-4">
            <button
              type="submit"
              disabled={gerandoGuia}
              className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-5 text-sm font-semibold text-[var(--text-on-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 cursor-pointer transition-colors"
            >
              {gerandoGuia ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  <span>
                    {abaAtiva === "RESUMO"
                      ? "Gerando resumo ancorado..."
                      : "Gerando simulado interativo..."}
                  </span>
                </>
              ) : (
                <>
                  <BookOpen className="h-4 w-4" />
                  <span>
                    {abaAtiva === "RESUMO"
                      ? "Gerar Resumo Ancorado"
                      : "Gerar Simulado Interativo"}
                  </span>
                </>
              )}
            </button>
          </div>
        </form>
      )}

      {abaAtiva === "RESUMO" && !guiaRevisao && (
        <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]">
          <p className="rounded-xl border border-dashed border-[var(--border-subtle)] py-10 text-center text-sm text-[var(--text-muted)]">
            Selecione uma disciplina acima e clique em &ldquo;Gerar Resumo
            Ancorado&rdquo; para criar uma síntese baseada nos materiais da
            turma.
          </p>
        </div>
      )}

      {abaAtiva === "RESUMO" && guiaRevisao && (
        <div className="space-y-6">
          <article className="space-y-4 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]">
            <div className="flex flex-wrap items-start justify-between gap-2 border-b border-[var(--border-subtle)] pb-3">
              <div>
                <h3 className="text-base font-bold text-[var(--text-primary)]">
                  {guiaRevisao.disciplina_codigo
                    ? `${guiaRevisao.disciplina_codigo} · `
                    : ""}
                  {guiaRevisao.disciplina_nome}
                </h3>
                <p className="text-xs text-[var(--text-muted)]">
                  Docente: {guiaRevisao.docente_nome || "—"} · Foco:{" "}
                  {guiaRevisao.topico_foco || "Ementa completa"}
                </p>
              </div>
              <span className="font-mono text-xs tabular-nums text-[var(--color-primary)] font-semibold">
                {guiaRevisao.total_materiais_rag_utilizados ?? 0} material(is) utilizado(s)
              </span>
            </div>

            <p className="text-sm leading-relaxed text-[var(--text-secondary)]">
              {guiaRevisao.resumo_geral}
            </p>

            {Array.isArray(guiaRevisao.topicos_chave) &&
              guiaRevisao.topicos_chave.length > 0 && (
                <div className="space-y-4 border-t border-[var(--border-subtle)] pt-4">
                  <h4 className="text-sm font-semibold text-[var(--text-primary)]">
                    Tópicos-Chave Ancorados
                  </h4>
                  <div className="divide-y divide-[var(--border-subtle)]">
                    {guiaRevisao.topicos_chave.map((topico, index) => (
                      <div key={`topico-${index}`} className="py-3">
                        <div className="flex flex-wrap items-baseline justify-between gap-2">
                          <h5 className="text-sm font-semibold text-[var(--color-primary)]">
                            {topico.titulo}
                          </h5>
                          {topico.referencia_material && (
                            <span className="font-mono text-[11px] text-[var(--text-muted)]">
                              Fonte: {topico.referencia_material}
                            </span>
                          )}
                        </div>
                        <p className="mt-1 text-sm text-[var(--text-secondary)]">
                          {topico.sintese}
                        </p>
                        {Array.isArray(topico.pontos_criticos) &&
                          topico.pontos_criticos.length > 0 && (
                            <ul className="mt-2 list-disc space-y-0.5 pl-5 text-xs text-[var(--text-secondary)]">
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
              <div className="space-y-3 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)] lg:col-span-6">
                <h4 className="text-sm font-semibold text-[var(--text-primary)]">
                  Perfil Avaliativo e Estilo Docente
                </h4>
                <p className="text-sm text-[var(--text-secondary)]">
                  {guiaRevisao.estilo_docente.perfil_avaliativo}
                </p>
                {guiaRevisao.estilo_docente.enfase_teoria_vs_pratica && (
                  <p className="text-xs text-[var(--text-secondary)]">
                    <span className="font-semibold text-[var(--text-primary)]">
                      Ênfase:
                    </span>{" "}
                    {guiaRevisao.estilo_docente.enfase_teoria_vs_pratica}
                  </p>
                )}
                {Array.isArray(guiaRevisao.estilo_docente.padroes_cobranca) &&
                  guiaRevisao.estilo_docente.padroes_cobranca.length > 0 && (
                    <div>
                      <p className="text-xs font-semibold text-[var(--text-primary)]">
                        Padrões de cobrança observados:
                      </p>
                      <ul className="mt-1 list-disc space-y-0.5 pl-5 text-xs text-[var(--text-secondary)]">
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

            <div className="space-y-3 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)] lg:col-span-6">
              <h4 className="text-sm font-semibold text-[var(--text-primary)]">
                Dicas Práticas e Materiais Consultados
              </h4>

              {Array.isArray(guiaRevisao.dicas_estudo) &&
                guiaRevisao.dicas_estudo.length > 0 && (
                  <ul className="list-disc space-y-1 pl-5 text-xs text-[var(--text-secondary)]">
                    {guiaRevisao.dicas_estudo.map((dica, idx) => (
                      <li key={`dica-${idx}`}>{dica}</li>
                    ))}
                  </ul>
                )}

              {Array.isArray(guiaRevisao.materiais_referenciados) &&
                guiaRevisao.materiais_referenciados.length > 0 && (
                  <div className="border-t border-[var(--border-subtle)] pt-3">
                    <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-[var(--text-muted)]">
                      Materiais da disciplina utilizados
                    </p>
                    <ul className="divide-y divide-[var(--border-subtle)] text-xs">
                      {guiaRevisao.materiais_referenciados.map((mat) => (
                        <li
                          key={mat.material_id}
                          className="flex items-center justify-between gap-2 py-1.5"
                        >
                          <span className="truncate font-medium text-[var(--text-primary)]">
                            {mat.titulo}
                          </span>
                          <span className="shrink-0 font-mono tabular-nums text-[var(--text-muted)]">
                            {formatarTipoMaterial(mat.tipo_material)}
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
        <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]">
          {!guiaRevisao || questoesSimulado.length === 0 ? (
            <p className="rounded-xl border border-dashed border-[var(--border-subtle)] py-10 text-center text-sm text-[var(--text-muted)]">
              Selecione uma disciplina acima e clique em &ldquo;Gerar Simulado
              Interativo&rdquo; para praticar questões ancoradas nos materiais
              da turma.
            </p>
          ) : (
            <form onSubmit={handleCorrigirSimuladoSubmit} className="space-y-6">
              <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[var(--border-subtle)] pb-4">
                <div>
                  <h3 className="text-base font-semibold text-[var(--text-primary)]">
                    Simulado Interativo · {guiaRevisao.disciplina_nome}
                  </h3>
                  <p className="text-xs text-[var(--text-muted)]">
                    Responda às questões e clique em &ldquo;Corrigir
                    Simulado&rdquo; para conferir o gabarito comentado.
                  </p>
                </div>

                {simuladoCorrigido && (
                  <div className="font-mono text-sm font-bold tabular-nums text-[var(--color-primary)]">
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
                      className="space-y-3 border-b border-[var(--border-subtle)] pb-6 last:border-b-0 last:pb-0"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-[var(--text-muted)]">
                        <span className="font-mono font-semibold text-[var(--color-primary)]">
                          Questão {questao.numero}
                        </span>
                        <span className="font-mono">
                          {formatarTipoQuestao(questao.tipo)} ·{" "}
                          {formatarDificuldade(questao.nivel_dificuldade)}
                          {questao.topico_relacionado
                            ? ` · ${questao.topico_relacionado}`
                            : ""}
                        </span>
                      </div>

                      <p className="text-sm font-medium leading-relaxed text-[var(--text-primary)]">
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
                              "border-[var(--border-subtle)] bg-[var(--bg-surface)] text-[var(--text-primary)] hover:border-[var(--border-strong)] hover:bg-[var(--bg-surface-hover)]";
                            if (ehCorreta) {
                              estiloBotao =
                                "border-[var(--color-success)] bg-[var(--color-success-soft)] text-[var(--text-primary)] font-medium";
                            } else if (marcadaErrada) {
                              estiloBotao =
                                "border-[var(--color-danger)] bg-[var(--color-danger-soft)] text-[var(--text-primary)]";
                            } else if (selecionada) {
                              estiloBotao =
                                "border-[var(--color-primary)] bg-[var(--color-sage-soft)] text-[var(--text-primary)] font-medium";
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
                                className={`flex min-h-[44px] w-full items-center justify-between gap-3 rounded-lg border px-3.5 py-2.5 text-left text-sm transition-colors cursor-pointer ${estiloBotao}`}
                              >
                                <span>{alt}</span>
                                {ehCorreta && (
                                  <span className="shrink-0 font-mono text-xs font-semibold text-[var(--color-success)]">
                                    Gabarito
                                  </span>
                                )}
                                {marcadaErrada && (
                                  <span className="shrink-0 font-mono text-xs font-semibold text-[var(--color-danger)]">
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
                          className="w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 py-2 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none disabled:bg-[var(--bg-surface-muted)]"
                        />
                      )}

                      {simuladoCorrigido && (
                        <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] px-4 py-3 text-xs text-[var(--text-secondary)]">
                          <p className="font-semibold text-[var(--text-primary)]">
                            {temAlternativas
                              ? acertou
                                ? "Resultado: Correta"
                                : "Resultado: Incorreta"
                              : "Autoavaliação"}
                            {" · "}Gabarito:{" "}
                            <span className="font-mono text-[var(--color-primary)]">
                              {questao.gabarito}
                            </span>
                          </p>
                          {questao.justificativa && (
                            <p className="mt-1 leading-relaxed text-[var(--text-secondary)]">
                              {questao.justificativa}
                            </p>
                          )}
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>

              <div className="flex flex-wrap items-center justify-end gap-3 border-t border-[var(--border-subtle)] pt-4">
                {simuladoCorrigido ? (
                  <button
                    type="button"
                    onClick={handleReiniciarSimulado}
                    className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-4 text-sm font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] cursor-pointer transition-colors"
                  >
                    <RotateCcw className="h-4 w-4" />
                    <span>Refazer Simulado</span>
                  </button>
                ) : (
                  <button
                    type="submit"
                    className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-5 text-sm font-semibold text-[var(--text-on-primary)] hover:bg-[var(--color-primary-hover)] cursor-pointer transition-colors"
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
