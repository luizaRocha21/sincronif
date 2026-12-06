import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertTriangle,
  Calendar,
  ChevronLeft,
  ChevronRight,
  Clock,
  Eye,
  EyeOff,
  Lock,
  Plus,
  RefreshCw,
  Users,
} from "lucide-react";
import { obterTokenAutenticacao } from "../services/api.js";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

const DIAS_SEMANA_CABECALHO = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];

const MESES_PT_BR = [
  "Janeiro",
  "Fevereiro",
  "Março",
  "Abril",
  "Maio",
  "Junho",
  "Julho",
  "Agosto",
  "Setembro",
  "Outubro",
  "Novembro",
  "Dezembro",
];

const CONFIG_CAMADAS = [
  {
    id: "CAMADA_1",
    codigo: "1",
    nome: "Camada 1 · Institucional",
    descricao: "Feriados, recessos, sábados de referência e eventos do campus",
    classeAtiva: "border-slate-900 bg-slate-900 text-white",
    classeEtiqueta: "bg-slate-100 text-slate-800 border-slate-200",
  },
  {
    id: "CAMADA_2A",
    codigo: "2A",
    nome: "Camada 2A · Aulas",
    descricao: "Sessões diárias de aula, confirmações e reposições",
    classeAtiva: "border-[#1B5E3A] bg-[#1B5E3A] text-white",
    classeEtiqueta: "bg-[#EEF5F1] text-[#14482C] border-[#1B5E3A]/25",
  },
  {
    id: "CAMADA_2B",
    codigo: "2B",
    nome: "Camada 2B · Geral do Curso",
    descricao: "Eventos do curso, DA e provas propagadas automaticamente",
    classeAtiva: "border-teal-800 bg-teal-800 text-white",
    classeEtiqueta: "bg-teal-50 text-teal-900 border-teal-200",
  },
  {
    id: "CAMADA_3",
    codigo: "3",
    nome: "Camada 3 · Disciplina",
    descricao: "Provas presenciais, entregas, seminários e defesas",
    classeAtiva: "border-amber-700 bg-amber-700 text-white",
    classeEtiqueta: "bg-amber-50 text-amber-900 border-amber-200",
  },
  {
    id: "CAMADA_4",
    codigo: "4",
    nome: "Camada 4 · Pessoal",
    descricao: "Compromissos privados (visíveis apenas para você)",
    classeAtiva: "border-indigo-700 bg-indigo-700 text-white",
    classeEtiqueta: "bg-indigo-50 text-indigo-900 border-indigo-200",
  },
];

const BADGES_STATUS = {
  // StatusEventoAcademicoEnum
  PREVISTO: {
    texto: "Previsto",
    classe: "bg-slate-100 text-slate-700 border-slate-200",
  },
  EM_ALINHAMENTO: {
    texto: "Em alinhamento",
    classe: "bg-amber-50 text-amber-800 border-amber-200",
  },
  CONFIRMADO: {
    texto: "Confirmado",
    classe: "bg-[#EEF5F1] text-[#14482C] border-[#1B5E3A]/25",
  },
  REMARCADO: {
    texto: "Remarcado",
    classe: "bg-sky-50 text-sky-800 border-sky-200",
  },
  CANCELADO: {
    texto: "Cancelado",
    classe: "bg-red-50 text-red-700 border-red-200",
  },
  // StatusSessaoAulaEnum
  PENDENTE: {
    texto: "Pendente",
    classe: "bg-amber-50 text-amber-800 border-amber-200",
  },
  CONFIRMADA: {
    texto: "Confirmada",
    classe: "bg-[#EEF5F1] text-[#14482C] border-[#1B5E3A]/25",
  },
  NEGADA: {
    texto: "Negada",
    classe: "bg-red-50 text-red-700 border-red-200",
  },
  ASSINCRONA: {
    texto: "Assíncrona",
    classe: "bg-slate-100 text-slate-700 border-slate-200",
  },
  REPOSICAO: {
    texto: "Reposição",
    classe: "bg-teal-50 text-teal-800 border-teal-200",
  },
  ANTECIPACAO: {
    texto: "Antecipação",
    classe: "bg-teal-50 text-teal-800 border-teal-200",
  },
  LIBERADA_ACORDO: {
    texto: "Liberada por acordo",
    classe: "bg-slate-100 text-slate-600 border-slate-200",
  },
  CANCELADA_DOCENTE: {
    texto: "Cancelada docente",
    classe: "bg-red-50 text-red-700 border-red-200",
  },
  CANCELADA_INSTITUCIONAL: {
    texto: "Cancelada campus",
    classe: "bg-red-50 text-red-700 border-red-200",
  },
  // Camada 1 / Camada 4
  FERIADO: {
    texto: "Feriado",
    classe: "bg-red-50 text-red-700 border-red-200",
  },
  RECESSO: {
    texto: "Recesso",
    classe: "bg-slate-100 text-slate-700 border-slate-200",
  },
  SABADO_REFERENCIA: {
    texto: "Sábado letivo",
    classe: "bg-sky-50 text-sky-800 border-sky-200",
  },
  INSTITUCIONAL: {
    texto: "Institucional",
    classe: "bg-slate-100 text-slate-700 border-slate-200",
  },
  PRIVADO: {
    texto: "Privado",
    classe: "bg-indigo-50 text-indigo-800 border-indigo-200",
  },
};

function formatarDataIso(ano, mesZeroBase, dia) {
  const mes = String(mesZeroBase + 1).padStart(2, "0");
  const diaPad = String(dia).padStart(2, "0");
  return `${ano}-${mes}-${diaPad}`;
}

function obterHojeIso() {
  const agora = new Date();
  return formatarDataIso(agora.getFullYear(), agora.getMonth(), agora.getDate());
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

function construirGradeMensal(ano, mesZeroBase) {
  const primeiroDia = new Date(ano, mesZeroBase, 1);
  const ultimoDia = new Date(ano, mesZeroBase + 1, 0);
  const deslocamentoInicial = primeiroDia.getDay();
  const totalDiasMes = ultimoDia.getDate();

  const celulas = [];
  for (let i = 0; i < deslocamentoInicial; i += 1) {
    celulas.push(null);
  }
  for (let dia = 1; dia <= totalDiasMes; dia += 1) {
    celulas.push({
      dia,
      dataIso: formatarDataIso(ano, mesZeroBase, dia),
    });
  }
  while (celulas.length % 7 !== 0) {
    celulas.push(null);
  }
  return celulas;
}

async function buscarListaPaginada(endpoint, token) {
  const headers = { Accept: "application/json" };
  const jwt = token || obterTokenAutenticacao();
  if (jwt) {
    headers.Authorization = `Bearer ${jwt}`;
  }
  const resposta = await fetch(`${API_BASE_URL}${endpoint}`, {
    method: "GET",
    headers,
  });
  if (!resposta.ok) {
    const corpo = await resposta.json().catch(() => null);
    throw new Error(
      corpo?.error || corpo?.message || `Erro HTTP ${resposta.status} em ${endpoint}`
    );
  }
  const data = await resposta.json();
  return Array.isArray(data?.content) ? data.content : Array.isArray(data) ? data : [];
}

/**
 * Calendário acadêmico unificado em quatro camadas do SincronIF:
 * Camada 1 (Institucional), Camada 2A (Sessões de Aula), Camada 2B (Geral do Curso +
 * provas propagadas), Camada 3 (Disciplina) e Camada 4 (Compromissos Pessoais privados),
 * com toggles individuais por camada e badges de status.
 */
export default function CalendarioQuatroCamadas({
  cursoIdInicial = "",
  token = null,
  compromissosPessoaisIniciais = [],
  onSelecionarEvento,
  onNovoEvento,
  onAbrirVisibilidadeCruzada,
}) {
  const hojeIso = useMemo(() => obterHojeIso(), []);
  const dataAtual = useMemo(() => new Date(), []);

  const [anoVisivel, setAnoVisivel] = useState(dataAtual.getFullYear());
  const [mesVisivel, setMesVisivel] = useState(dataAtual.getMonth());
  const [dataSelecionada, setDataSelecionada] = useState(hojeIso);
  const [cursoSelecionadoId, setCursoSelecionadoId] = useState(
    cursoIdInicial ? String(cursoIdInicial) : ""
  );
  const [modoVisualizacao, setModoVisualizacao] = useState("GRADE");
  const [filtroStatus, setFiltroStatus] = useState("TODOS");

  const [camadasAtivas, setCamadasAtivas] = useState({
    CAMADA_1: true,
    CAMADA_2A: true,
    CAMADA_2B: true,
    CAMADA_3: true,
    CAMADA_4: true,
  });

  const [cursos, setCursos] = useState([]);
  const [faixas, setFaixas] = useState([]);
  const [diasBase, setDiasBase] = useState([]);
  const [sabadosReferencia, setSabadosReferencia] = useState([]);
  const [eventosCampus, setEventosCampus] = useState([]);
  const [sessoesAula, setSessoesAula] = useState([]);
  const [eventosCamada2B, setEventosCamada2B] = useState([]);
  const [eventosCamada3, setEventosCamada3] = useState([]);
  const [compromissosPessoais, setCompromissosPessoais] = useState(
    Array.isArray(compromissosPessoaisIniciais) ? compromissosPessoaisIniciais : []
  );

  const [carregando, setCarregando] = useState(true);
  const [erroCarga, setErroCarga] = useState("");

  // Formulário rápido local para registrar compromisso privado na Camada 4
  const [exibirFormPessoal, setExibirFormPessoal] = useState(false);
  const [tituloPessoal, setTituloPessoal] = useState("");
  const [horaInicioPessoal, setHoraInicioPessoal] = useState("18:00");
  const [horaFimPessoal, setHoraFimPessoal] = useState("19:00");

  const janelaMes = useMemo(() => {
    const ultimoDiaMes = new Date(anoVisivel, mesVisivel + 1, 0).getDate();
    return {
      dataInicio: formatarDataIso(anoVisivel, mesVisivel, 1),
      dataFim: formatarDataIso(anoVisivel, mesVisivel, ultimoDiaMes),
    };
  }, [anoVisivel, mesVisivel]);

  const carregarDadosCalendario = useCallback(async () => {
    setCarregando(true);
    setErroCarga("");

    const qsCurso = cursoSelecionadoId
      ? `&cursoId=${encodeURIComponent(cursoSelecionadoId)}`
      : "";
    const qsJanela = `&dataInicio=${encodeURIComponent(
      janelaMes.dataInicio
    )}&dataFim=${encodeURIComponent(janelaMes.dataFim)}`;

    const endpoint2B = cursoSelecionadoId
      ? `/eventos-academicos/camada-2b/${encodeURIComponent(
          cursoSelecionadoId
        )}?size=200${qsJanela}`
      : `/eventos-academicos/findall?camada=GERAL_CURSO&size=200${qsJanela}`;

    const resultados = await Promise.allSettled([
      buscarListaPaginada("/cursos/findall?size=50", token),
      buscarListaPaginada("/faixas-horario/findall?size=50", token),
      buscarListaPaginada("/dias-calendario-base/findall?size=200", token),
      buscarListaPaginada("/sabados-referencia/findall?size=100", token),
      buscarListaPaginada(
        "/eventos-academicos/findall?camada=GERAL_CAMPUS&size=200",
        token
      ),
      buscarListaPaginada(`/sessoes-aula/findall?size=200${qsCurso}`, token),
      buscarListaPaginada(endpoint2B, token),
      buscarListaPaginada(
        `/eventos-academicos/findall?camada=DISCIPLINA&size=200${qsCurso}`,
        token
      ),
    ]);

    const falhas = [];
    const extrair = (idx, fallback = []) => {
      const res = resultados[idx];
      if (res.status === "fulfilled") {
        return res.value;
      }
      falhas.push(res.reason?.message || "Falha ao consultar API");
      return fallback;
    };

    setCursos(extrair(0));
    setFaixas(extrair(1));
    setDiasBase(extrair(2));
    setSabadosReferencia(extrair(3));
    setEventosCampus(extrair(4));
    setSessoesAula(extrair(5));
    setEventosCamada2B(extrair(6));
    setEventosCamada3(extrair(7));

    if (falhas.length === resultados.length) {
      setErroCarga(
        `Não foi possível carregar o calendário a partir de ${API_BASE_URL}. Verifique a conexão com a API.`
      );
    } else if (falhas.length > 0) {
      setErroCarga(
        `Algumas camadas não puderam ser carregadas (${falhas[0]}). Exibindo os dados disponíveis.`
      );
    }

    setCarregando(false);
  }, [cursoSelecionadoId, janelaMes.dataFim, janelaMes.dataInicio, token]);

  useEffect(() => {
    carregarDadosCalendario();
  }, [carregarDadosCalendario]);

  const mapaFaixas = useMemo(() => {
    const mapa = new Map();
    faixas.forEach((faixa) => mapa.set(faixa.id, faixa));
    return mapa;
  }, [faixas]);

  const itensUnificados = useMemo(() => {
    const lista = [];

    if (camadasAtivas.CAMADA_1) {
      diasBase.forEach((dia) => {
        if (!dia?.dataReferencia) {
          return;
        }
        lista.push({
          chave: `c1-dia-${dia.id}`,
          camadaId: "CAMADA_1",
          camadaCodigo: "1",
          data: dia.dataReferencia,
          titulo: dia.titulo || dia.tipoDia || "Dia do calendário base",
          subtitulo: dia.descricao || (dia.ehDiaLetivo ? "Dia letivo" : "Sem aula letiva"),
          status: dia.tipoDia || "INSTITUCIONAL",
          horario: "",
          propagado2b: false,
          possuiConflito: false,
          minutosExtensao: 0,
          origem: dia,
        });
      });

      sabadosReferencia.forEach((sabado) => {
        if (!sabado?.dataSabado) {
          return;
        }
        lista.push({
          chave: `c1-sabado-${sabado.id}`,
          camadaId: "CAMADA_1",
          camadaCodigo: "1",
          data: sabado.dataSabado,
          titulo: `Sábado de referência (${sabado.diaSemanaReferencia || "Letivo"})`,
          subtitulo: sabado.observacao || "Sábado letivo institucional",
          status: "SABADO_REFERENCIA",
          horario: "",
          propagado2b: false,
          possuiConflito: false,
          minutosExtensao: 0,
          origem: sabado,
        });
      });

      eventosCampus.forEach((evento) => {
        if (!evento?.data_evento) {
          return;
        }
        const faixa = mapaFaixas.get(evento.faixa_horario_id);
        lista.push({
          chave: `c1-ev-${evento.id}`,
          camadaId: "CAMADA_1",
          camadaCodigo: "1",
          data: evento.data_evento,
          titulo: evento.titulo,
          subtitulo: evento.local_evento || evento.tipo_evento,
          status: evento.status || "PREVISTO",
          horario: faixa
            ? `${formatarHoraCurta(faixa.horaInicio)}–${formatarHoraCurta(faixa.horaFim)}`
            : "",
          propagado2b: false,
          possuiConflito: Boolean(evento.possui_conflito_detectado),
          minutosExtensao: evento.minutos_extensao_prova || 0,
          origem: evento,
          ehEventoAcademico: true,
        });
      });
    }

    if (camadasAtivas.CAMADA_2A) {
      sessoesAula.forEach((sessao) => {
        if (!sessao?.data_aula) {
          return;
        }
        const faixa = mapaFaixas.get(sessao.faixa_horario_id);
        lista.push({
          chave: `c2a-sessao-${sessao.id}`,
          camadaId: "CAMADA_2A",
          camadaCodigo: "2A",
          data: sessao.data_aula,
          titulo:
            sessao.conteudo_programatico || `Aula · Oferta #${sessao.oferta_disciplina_id}`,
          subtitulo: sessao.sala_utilizada
            ? `Sala ${sessao.sala_utilizada}`
            : `Sessão #${sessao.id}`,
          status: sessao.status || "PENDENTE",
          horario: faixa
            ? `${formatarHoraCurta(faixa.horaInicio)}–${formatarHoraCurta(faixa.horaFim)}`
            : "",
          propagado2b: false,
          possuiConflito: false,
          minutosExtensao: 0,
          origem: sessao,
        });
      });
    }

    if (camadasAtivas.CAMADA_2B) {
      eventosCamada2B.forEach((evento) => {
        if (!evento?.data_evento) {
          return;
        }
        const faixa = mapaFaixas.get(evento.faixa_horario_id);
        lista.push({
          chave: `c2b-ev-${evento.id}`,
          camadaId: "CAMADA_2B",
          camadaCodigo: "2B",
          data: evento.data_evento,
          titulo: evento.titulo,
          subtitulo: evento.local_evento || evento.tipo_evento,
          status: evento.status || "PREVISTO",
          horario: faixa
            ? `${formatarHoraCurta(faixa.horaInicio)}–${formatarHoraCurta(faixa.horaFim)}`
            : "",
          propagado2b: Boolean(evento.propagado_camada_2b),
          possuiConflito: Boolean(evento.possui_conflito_detectado),
          minutosExtensao: evento.minutos_extensao_prova || 0,
          origem: evento,
          ehEventoAcademico: true,
        });
      });
    }

    if (camadasAtivas.CAMADA_3) {
      eventosCamada3.forEach((evento) => {
        if (!evento?.data_evento) {
          return;
        }
        const faixa = mapaFaixas.get(evento.faixa_horario_id);
        lista.push({
          chave: `c3-ev-${evento.id}`,
          camadaId: "CAMADA_3",
          camadaCodigo: "3",
          data: evento.data_evento,
          titulo: evento.titulo,
          subtitulo: evento.local_evento || evento.tipo_evento,
          status: evento.status || "PREVISTO",
          horario: faixa
            ? `${formatarHoraCurta(faixa.horaInicio)}–${formatarHoraCurta(faixa.horaFim)}`
            : "",
          propagado2b: Boolean(evento.propagado_camada_2b),
          possuiConflito: Boolean(evento.possui_conflito_detectado),
          minutosExtensao: evento.minutos_extensao_prova || 0,
          origem: evento,
          ehEventoAcademico: true,
        });
      });
    }

    if (camadasAtivas.CAMADA_4) {
      compromissosPessoais.forEach((item) => {
        if (!item?.data) {
          return;
        }
        lista.push({
          chave: `c4-${item.id}`,
          camadaId: "CAMADA_4",
          camadaCodigo: "4",
          data: item.data,
          titulo: item.titulo,
          subtitulo: "Compromisso privado (Camada 4)",
          status: "PRIVADO",
          horario:
            item.horaInicio && item.horaFim
              ? `${formatarHoraCurta(item.horaInicio)}–${formatarHoraCurta(item.horaFim)}`
              : "",
          propagado2b: false,
          possuiConflito: false,
          minutosExtensao: 0,
          origem: item,
        });
      });
    }

    return lista
      .filter((item) => {
        if (filtroStatus === "TODOS") {
          return true;
        }
        return item.status === filtroStatus;
      })
      .sort((a, b) => {
        const cmpData = String(a.data).localeCompare(String(b.data));
        if (cmpData !== 0) {
          return cmpData;
        }
        return String(a.horario).localeCompare(String(b.horario));
      });
  }, [
    camadasAtivas,
    compromissosPessoais,
    diasBase,
    eventosCamada2B,
    eventosCamada3,
    eventosCampus,
    filtroStatus,
    mapaFaixas,
    sabadosReferencia,
    sessoesAula,
  ]);

  const itensPorData = useMemo(() => {
    const mapa = new Map();
    itensUnificados.forEach((item) => {
      if (!mapa.has(item.data)) {
        mapa.set(item.data, []);
      }
      mapa.get(item.data).push(item);
    });
    return mapa;
  }, [itensUnificados]);

  const itensDoMes = useMemo(() => {
    return itensUnificados.filter(
      (item) =>
        item.data >= janelaMes.dataInicio && item.data <= janelaMes.dataFim
    );
  }, [itensUnificados, janelaMes.dataFim, janelaMes.dataInicio]);

  const celulasMes = useMemo(
    () => construirGradeMensal(anoVisivel, mesVisivel),
    [anoVisivel, mesVisivel]
  );

  const itensDiaSelecionado = useMemo(
    () => itensPorData.get(dataSelecionada) || [],
    [dataSelecionada, itensPorData]
  );

  function handleAlternarCamada(camadaId) {
    setCamadasAtivas((anterior) => ({
      ...anterior,
      [camadaId]: !anterior[camadaId],
    }));
  }

  function handleMesAnterior() {
    if (mesVisivel === 0) {
      setAnoVisivel((ano) => ano - 1);
      setMesVisivel(11);
    } else {
      setMesVisivel((mes) => mes - 1);
    }
  }

  function handleProximoMes() {
    if (mesVisivel === 11) {
      setAnoVisivel((ano) => ano + 1);
      setMesVisivel(0);
    } else {
      setMesVisivel((mes) => mes + 1);
    }
  }

  function handleIrParaHoje() {
    const agora = new Date();
    setAnoVisivel(agora.getFullYear());
    setMesVisivel(agora.getMonth());
    setDataSelecionada(hojeIso);
  }

  function handleAlterarCurso(event) {
    setCursoSelecionadoId(event.target.value);
  }

  function handleAlterarFiltroStatus(event) {
    setFiltroStatus(event.target.value);
  }

  function handleSelecionarDia(dataIso) {
    setDataSelecionada(dataIso);
  }

  function handleAdicionarCompromissoPessoal(event) {
    event.preventDefault();
    const tituloLimpo = tituloPessoal.trim();
    if (!tituloLimpo) {
      return;
    }
    const novoItem = {
      id: Date.now(),
      data: dataSelecionada,
      titulo: tituloLimpo,
      horaInicio: horaInicioPessoal,
      horaFim: horaFimPessoal,
    };
    setCompromissosPessoais((anterior) => [...anterior, novoItem]);
    setTituloPessoal("");
    setExibirFormPessoal(false);
    setCamadasAtivas((anterior) => ({ ...anterior, CAMADA_4: true }));
  }

  function handleCliqueItem(item) {
    if (onSelecionarEvento && item.ehEventoAcademico) {
      onSelecionarEvento(item.origem);
    }
  }

  function renderizarBadgeStatus(status) {
    const config = BADGES_STATUS[status] || {
      texto: status || "Indefinido",
      classe: "bg-slate-100 text-slate-700 border-slate-200",
    };
    return (
      <span
        className={`inline-flex items-center px-2 py-0.5 rounded-md border text-[11px] font-medium whitespace-nowrap ${config.classe}`}
      >
        {config.texto}
      </span>
    );
  }

  return (
    <section
      aria-label="Calendário acadêmico de quatro camadas"
      className="bg-white border border-slate-200 rounded-xl p-5 sm:p-6 space-y-6"
    >
      {/* Cabeçalho e controles principais */}
      <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4 pb-5 border-b border-slate-200">
        <div>
          <h2 className="text-lg sm:text-xl font-semibold text-slate-900 tracking-tight">
            Calendário em Quatro Camadas
          </h2>
          <p className="mt-1 text-sm text-slate-600">
            Ative ou oculte camadas institucionais, de curso, disciplina e agenda pessoal.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <select
            aria-label="Filtrar por curso"
            value={cursoSelecionadoId}
            onChange={handleAlterarCurso}
            className="min-h-[40px] px-3 py-2 rounded-lg border border-slate-300 bg-white text-sm text-slate-800 focus:outline-none focus:border-[#1B5E3A]"
          >
            <option value="">Todos os cursos</option>
            {cursos.map((curso) => (
              <option key={curso.id} value={curso.id}>
                {curso.sigla} — {curso.nome}
              </option>
            ))}
          </select>

          <select
            aria-label="Filtrar por status"
            value={filtroStatus}
            onChange={handleAlterarFiltroStatus}
            className="min-h-[40px] px-3 py-2 rounded-lg border border-slate-300 bg-white text-sm text-slate-800 focus:outline-none focus:border-[#1B5E3A]"
          >
            <option value="TODOS">Todos os status</option>
            <option value="PREVISTO">Previsto</option>
            <option value="EM_ALINHAMENTO">Em alinhamento</option>
            <option value="CONFIRMADO">Confirmado</option>
            <option value="REMARCADO">Remarcado</option>
            <option value="CANCELADO">Cancelado</option>
            <option value="CONFIRMADA">Aula confirmada</option>
            <option value="REPOSICAO">Reposição</option>
          </select>

          <div
            role="tablist"
            aria-label="Modo de visualização"
            className="inline-flex items-center p-1 rounded-lg bg-slate-100"
          >
            <button
              type="button"
              role="tab"
              aria-selected={modoVisualizacao === "GRADE"}
              onClick={() => setModoVisualizacao("GRADE")}
              className={`min-h-[36px] px-3 py-1 rounded-md text-xs font-medium whitespace-nowrap cursor-pointer ${
                modoVisualizacao === "GRADE"
                  ? "bg-white text-slate-900 shadow-xs"
                  : "text-slate-600 hover:text-slate-900"
              }`}
            >
              Grade mensal
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={modoVisualizacao === "LISTA"}
              onClick={() => setModoVisualizacao("LISTA")}
              className={`min-h-[36px] px-3 py-1 rounded-md text-xs font-medium whitespace-nowrap cursor-pointer ${
                modoVisualizacao === "LISTA"
                  ? "bg-white text-slate-900 shadow-xs"
                  : "text-slate-600 hover:text-slate-900"
              }`}
            >
              Lista do mês
            </button>
          </div>

          <button
            type="button"
            onClick={carregarDadosCalendario}
            disabled={carregando}
            className="min-h-[40px] px-3.5 py-2 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 disabled:opacity-60 text-sm font-medium text-slate-700 inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <RefreshCw
              className={`w-4 h-4 shrink-0 ${carregando ? "animate-spin" : ""}`}
              aria-hidden="true"
            />
            <span>Atualizar</span>
          </button>

          {onNovoEvento && (
            <button
              type="button"
              onClick={() => onNovoEvento(dataSelecionada)}
              className="min-h-[40px] px-4 py-2 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] text-white text-sm font-semibold inline-flex items-center gap-2 whitespace-nowrap shrink-0 cursor-pointer"
            >
              <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
              <span>Novo evento</span>
            </button>
          )}
        </div>
      </div>

      {/* Toggles das Camadas 1, 2A, 2B, 3 e 4 */}
      <div className="space-y-2">
        <div className="flex items-center justify-between gap-2">
          <span className="text-xs font-medium text-slate-600">
            Camadas visíveis
          </span>
          <span className="text-xs text-slate-500 font-mono tabular-nums">
            {itensDoMes.length} registro(s) em {MESES_PT_BR[mesVisivel]}/{anoVisivel}
          </span>
        </div>

        <div
          role="group"
          aria-label="Alternar visibilidade das camadas do calendário"
          className="flex flex-wrap items-center gap-2"
        >
          {CONFIG_CAMADAS.map((camada) => {
            const ativa = camadasAtivas[camada.id];
            return (
              <button
                key={camada.id}
                type="button"
                aria-pressed={ativa}
                title={camada.descricao}
                onClick={() => handleAlternarCamada(camada.id)}
                className={`min-h-[40px] px-3.5 py-2 rounded-lg border text-xs sm:text-sm font-medium inline-flex items-center gap-2 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer ${
                  ativa
                    ? camada.classeAtiva
                    : "border-slate-300 bg-white text-slate-600 hover:bg-slate-50"
                }`}
              >
                {ativa ? (
                  <Eye className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                ) : (
                  <EyeOff className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                )}
                <span>{camada.nome}</span>
              </button>
            );
          })}
        </div>
      </div>

      {erroCarga && (
        <div
          role="alert"
          className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900 flex items-center justify-between gap-3"
        >
          <div className="flex items-center gap-2.5">
            <AlertTriangle className="w-4 h-4 shrink-0 text-amber-700" aria-hidden="true" />
            <span>{erroCarga}</span>
          </div>
          <button
            type="button"
            onClick={carregarDadosCalendario}
            className="text-xs font-semibold underline whitespace-nowrap shrink-0 cursor-pointer"
          >
            Tentar novamente
          </button>
        </div>
      )}

      {/* Navegação mensal */}
      <div className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={handleMesAnterior}
            aria-label="Mês anterior"
            className="min-h-[40px] min-w-[40px] rounded-lg border border-slate-300 bg-white hover:bg-slate-50 inline-flex items-center justify-center text-slate-700 cursor-pointer"
          >
            <ChevronLeft className="w-4 h-4" aria-hidden="true" />
          </button>
          <button
            type="button"
            onClick={handleIrParaHoje}
            className="min-h-[40px] px-3.5 py-2 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 whitespace-nowrap cursor-pointer"
          >
            Hoje
          </button>
          <button
            type="button"
            onClick={handleProximoMes}
            aria-label="Próximo mês"
            className="min-h-[40px] min-w-[40px] rounded-lg border border-slate-300 bg-white hover:bg-slate-50 inline-flex items-center justify-center text-slate-700 cursor-pointer"
          >
            <ChevronRight className="w-4 h-4" aria-hidden="true" />
          </button>
        </div>

        <h3 className="text-base sm:text-lg font-semibold text-slate-900 tabular-nums">
          {MESES_PT_BR[mesVisivel]} de {anoVisivel}
        </h3>
      </div>

      {/* Conteúdo principal: Grade Mensal + Painel Lateral do Dia OU Lista Cronológica */}
      {modoVisualizacao === "GRADE" ? (
        <div className="grid grid-cols-1 xl:grid-cols-12 gap-6 items-start">
          {/* Grade 7 colunas */}
          <div className="xl:col-span-8 border border-slate-200 rounded-lg overflow-hidden">
            <div className="grid grid-cols-7 bg-[#F7F9F8] border-b border-slate-200">
              {DIAS_SEMANA_CABECALHO.map((diaSemana) => (
                <div
                  key={diaSemana}
                  className="py-2.5 text-center text-xs font-semibold text-slate-600"
                >
                  {diaSemana}
                </div>
              ))}
            </div>

            {carregando ? (
              <div className="grid grid-cols-7 divide-x divide-y divide-slate-200 animate-pulse">
                {Array.from({ length: 35 }).map((_, idx) => (
                  <div key={idx} className="min-h-[92px] p-2 bg-white space-y-2">
                    <div className="h-3.5 w-6 bg-slate-200 rounded" />
                    <div className="h-3 w-full bg-slate-100 rounded" />
                  </div>
                ))}
              </div>
            ) : (
              <div className="grid grid-cols-7 bg-slate-200 gap-px">
                {celulasMes.map((celula, idx) => {
                  if (!celula) {
                    return <div key={`vazio-${idx}`} className="min-h-[96px] bg-slate-50/70" />;
                  }
                  const itensDoDia = itensPorData.get(celula.dataIso) || [];
                  const selecionado = celula.dataIso === dataSelecionada;
                  const ehHoje = celula.dataIso === hojeIso;

                  return (
                    <button
                      key={celula.dataIso}
                      type="button"
                      onClick={() => handleSelecionarDia(celula.dataIso)}
                      className={`min-h-[96px] p-2 text-left flex flex-col justify-between transition-colors duration-150 cursor-pointer ${
                        selecionado
                          ? "bg-[#EEF5F1]"
                          : "bg-white hover:bg-slate-50"
                      }`}
                    >
                      <div className="flex items-center justify-between gap-1 w-full">
                        <span
                          className={`text-xs font-mono tabular-nums font-semibold ${
                            ehHoje
                              ? "text-[#1B5E3A] underline underline-offset-4"
                              : "text-slate-700"
                          }`}
                        >
                          {celula.dia}
                        </span>
                        {itensDoDia.length > 0 && (
                          <span className="text-[11px] font-mono tabular-nums text-slate-500">
                            {itensDoDia.length}
                          </span>
                        )}
                      </div>

                      <div className="mt-1.5 space-y-1 w-full">
                        {itensDoDia.slice(0, 2).map((item) => {
                          const cfgCamada = CONFIG_CAMADAS.find(
                            (c) => c.id === item.camadaId
                          );
                          return (
                            <div
                              key={item.chave}
                              className={`px-1.5 py-0.5 rounded border text-[11px] truncate ${
                                cfgCamada?.classeEtiqueta ||
                                "bg-slate-100 text-slate-800 border-slate-200"
                              }`}
                            >
                              <span className="font-mono font-semibold mr-1">
                                C{item.camadaCodigo}
                              </span>
                              {item.titulo}
                            </div>
                          );
                        })}
                        {itensDoDia.length > 2 && (
                          <p className="text-[11px] text-slate-500 font-medium">
                            +{itensDoDia.length - 2} mais
                          </p>
                        )}
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </div>

          {/* Painel do dia selecionado */}
          <aside className="xl:col-span-4 border border-slate-200 rounded-lg p-4 bg-[#F7F9F8] space-y-4">
            <div className="flex items-start justify-between gap-2 pb-3 border-b border-slate-200">
              <div>
                <p className="text-xs font-medium text-slate-500">Agenda do dia</p>
                <h4 className="text-base font-semibold text-slate-900 font-mono tabular-nums">
                  {formatarDataBr(dataSelecionada)}
                </h4>
              </div>
              <button
                type="button"
                onClick={() => setExibirFormPessoal((v) => !v)}
                className="min-h-[36px] px-2.5 py-1.5 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 text-xs font-medium text-slate-700 inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
              >
                <Lock className="w-3.5 h-3.5 text-indigo-700" aria-hidden="true" />
                <span>+ Camada 4</span>
              </button>
            </div>

            {exibirFormPessoal && (
              <form
                onSubmit={handleAdicionarCompromissoPessoal}
                className="p-3 rounded-lg border border-indigo-200 bg-white space-y-3"
              >
                <p className="text-xs font-semibold text-indigo-900">
                  Compromisso privado (Camada 4 — visível apenas para você)
                </p>
                <div>
                  <label
                    htmlFor="c4-titulo"
                    className="block text-xs font-medium text-slate-700 mb-1"
                  >
                    Título
                  </label>
                  <input
                    id="c4-titulo"
                    type="text"
                    required
                    value={tituloPessoal}
                    onChange={(e) => setTituloPessoal(e.target.value)}
                    placeholder="Ex.: Reunião externa / Estudo pessoal"
                    className="w-full min-h-[38px] px-3 py-1.5 rounded-lg border border-slate-300 text-xs text-slate-900"
                  />
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <div>
                    <label
                      htmlFor="c4-inicio"
                      className="block text-xs font-medium text-slate-700 mb-1"
                    >
                      Início
                    </label>
                    <input
                      id="c4-inicio"
                      type="time"
                      value={horaInicioPessoal}
                      onChange={(e) => setHoraInicioPessoal(e.target.value)}
                      className="w-full min-h-[38px] px-2.5 py-1.5 rounded-lg border border-slate-300 text-xs font-mono tabular-nums"
                    />
                  </div>
                  <div>
                    <label
                      htmlFor="c4-fim"
                      className="block text-xs font-medium text-slate-700 mb-1"
                    >
                      Fim
                    </label>
                    <input
                      id="c4-fim"
                      type="time"
                      value={horaFimPessoal}
                      onChange={(e) => setHoraFimPessoal(e.target.value)}
                      className="w-full min-h-[38px] px-2.5 py-1.5 rounded-lg border border-slate-300 text-xs font-mono tabular-nums"
                    />
                  </div>
                </div>
                <div className="flex items-center justify-end gap-2">
                  <button
                    type="button"
                    onClick={() => setExibirFormPessoal(false)}
                    className="min-h-[36px] px-3 py-1.5 rounded-lg border border-slate-300 text-xs font-medium text-slate-700 cursor-pointer"
                  >
                    Cancelar
                  </button>
                  <button
                    type="submit"
                    className="min-h-[36px] px-3 py-1.5 rounded-lg bg-indigo-700 hover:bg-indigo-800 text-white text-xs font-semibold cursor-pointer"
                  >
                    Salvar privado
                  </button>
                </div>
              </form>
            )}

            {itensDiaSelecionado.length === 0 ? (
              <div className="py-8 text-center space-y-2">
                <Calendar className="w-5 h-5 mx-auto text-slate-400" aria-hidden="true" />
                <p className="text-sm font-medium text-slate-700">
                  Sem registros para as camadas ativas nesta data.
                </p>
                <p className="text-xs text-slate-500">
                  Ative outras camadas acima ou selecione outro dia no calendário.
                </p>
              </div>
            ) : (
              <ul className="divide-y divide-slate-200 bg-white border border-slate-200 rounded-lg">
                {itensDiaSelecionado.map((item) => (
                  <li key={item.chave} className="p-3.5 space-y-2">
                    <div className="flex items-start justify-between gap-2">
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-center gap-1.5 text-[11px] text-slate-500">
                          <span className="font-mono font-semibold text-slate-800">
                            Camada {item.camadaCodigo}
                          </span>
                          {item.horario && (
                            <>
                              <span aria-hidden="true">·</span>
                              <span className="font-mono tabular-nums inline-flex items-center gap-1">
                                <Clock className="w-3 h-3" aria-hidden="true" />
                                {item.horario}
                              </span>
                            </>
                          )}
                          {item.propagado2b && (
                            <>
                              <span aria-hidden="true">·</span>
                              <span className="text-teal-800 font-medium">
                                Propagado p/ 2B
                              </span>
                            </>
                          )}
                        </div>

                        <button
                          type="button"
                          onClick={() => handleCliqueItem(item)}
                          className="mt-1 text-left text-sm font-semibold text-slate-900 hover:text-[#1B5E3A] cursor-pointer"
                        >
                          {item.titulo}
                        </button>
                        {item.subtitulo && (
                          <p className="text-xs text-slate-600">{item.subtitulo}</p>
                        )}
                      </div>

                      {renderizarBadgeStatus(item.status)}
                    </div>

                    {(item.possuiConflito || item.minutosExtensao > 0) && (
                      <div className="flex flex-wrap items-center gap-2 text-xs">
                        {item.possuiConflito && (
                          <span className="text-amber-800 font-medium inline-flex items-center gap-1">
                            <AlertTriangle className="w-3.5 h-3.5" aria-hidden="true" />
                            Conflito detectado
                          </span>
                        )}
                        {item.minutosExtensao > 0 && (
                          <span className="font-mono tabular-nums text-[#1B5E3A] font-semibold">
                            Prova estendida (+{item.minutosExtensao} min)
                          </span>
                        )}
                      </div>
                    )}

                    {item.ehEventoAcademico &&
                      onAbrirVisibilidadeCruzada &&
                      (item.camadaId === "CAMADA_2B" || item.camadaId === "CAMADA_3") && (
                        <div className="pt-1">
                          <button
                            type="button"
                            onClick={() => onAbrirVisibilidadeCruzada(item.origem)}
                            className="text-xs font-semibold text-[#1B5E3A] hover:underline inline-flex items-center gap-1.5 cursor-pointer"
                          >
                            <Users className="w-3.5 h-3.5" aria-hidden="true" />
                            <span>Ver alunos impactados (RF14)</span>
                          </button>
                        </div>
                      )}
                  </li>
                ))}
              </ul>
            )}
          </aside>
        </div>
      ) : (
        /* Modo Lista Cronológica do Mês */
        <div className="border border-slate-200 rounded-lg overflow-x-auto">
          {itensDoMes.length === 0 ? (
            <div className="p-8 text-center text-sm text-slate-600">
              Nenhum evento ou sessão encontrado neste mês para as camadas selecionadas.
            </div>
          ) : (
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-[#F7F9F8] border-b border-slate-200 text-xs font-semibold text-slate-600">
                  <th className="py-3 px-4">Data</th>
                  <th className="py-3 px-4">Camada</th>
                  <th className="py-3 px-4">Evento / Sessão</th>
                  <th className="py-3 px-4">Horário</th>
                  <th className="py-3 px-4 text-right">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 text-sm">
                {itensDoMes.map((item) => (
                  <tr
                    key={item.chave}
                    className="hover:bg-slate-50 transition-colors"
                  >
                    <td className="py-3 px-4 font-mono tabular-nums text-xs text-slate-700 whitespace-nowrap">
                      {formatarDataBr(item.data)}
                    </td>
                    <td className="py-3 px-4 text-xs font-mono font-semibold text-slate-700 whitespace-nowrap">
                      Camada {item.camadaCodigo}
                    </td>
                    <td className="py-3 px-4">
                      <button
                        type="button"
                        onClick={() => handleCliqueItem(item)}
                        className="font-medium text-slate-900 hover:text-[#1B5E3A] text-left cursor-pointer"
                      >
                        {item.titulo}
                      </button>
                      {item.subtitulo && (
                        <p className="text-xs text-slate-500">{item.subtitulo}</p>
                      )}
                    </td>
                    <td className="py-3 px-4 font-mono tabular-nums text-xs text-slate-600 whitespace-nowrap">
                      {item.horario || "—"}
                    </td>
                    <td className="py-3 px-4 text-right whitespace-nowrap">
                      {renderizarBadgeStatus(item.status)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}
    </section>
  );
}
