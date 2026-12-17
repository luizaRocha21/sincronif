import { useCallback, useEffect, useState } from "react";
import {
  AlertCircle,
  CalendarPlus,
  CheckCircle2,
  FileSpreadsheet,
  Plus,
  RefreshCw,
  Search,
  Trash2,
  Upload,
} from "lucide-react";
import ConfirmDeleteModal from "./ConfirmDeleteModal.jsx";
import {
  excluirCurso,
  excluirFaixaHorario,
  excluirMandatoDa,
  excluirOfertaDisciplina,
  gerarSessoesOferta,
  importarMatriculasLoteArquivo,
  importarMatriculasLoteTexto,
  listarCursos,
  listarDisciplinas,
  listarDocentes,
  listarFaixasHorario,
  listarMandatosDa,
  listarModalidades,
  listarOfertasDisciplina,
  listarPerfisEstudante,
  listarPeriodosLetivos,
  listarTurmasBase,
  salvarCurso,
  salvarFaixaHorario,
  salvarMandatoDa,
  salvarOfertaDisciplina,
  traduzirHorarioSuap,
} from "../services/api.js";

const ABAS_ADMIN = [
  { id: "cursos", rotulo: "Cursos" },
  { id: "horarios", rotulo: "De-Para de Horários" },
  { id: "ofertas", rotulo: "Ofertas" },
  { id: "mandatos", rotulo: "Mandatos do DA" },
  { id: "csv", rotulo: "Upload CSV Matrículas" },
];

const TURNOS = ["MATUTINO", "VESPERTINO", "NOTURNO", "INTEGRAL"];
const ROTULOS_TURNO = {
  MATUTINO: "Matutino",
  VESPERTINO: "Vespertino",
  NOTURNO: "Noturno",
  INTEGRAL: "Integral",
};
function formatarTurno(turno) {
  return ROTULOS_TURNO[turno] || "Não informado";
}

const MAX_CSV_BYTES = 2 * 1024 * 1024;
const EXEMPLO_CSV =
  "diario_suap,matricula_suap,nome,email\nADS-2026-1-BD01,2024101001,Maria Silva,maria.silva@ifba.edu.br";

function formatarHora(valor) {
  if (!valor) {
    return "--:--";
  }
  return String(valor).slice(0, 5);
}

/**
 * Painel Administrativo Institucional do SincronIF (IFBA Campus Irecê).
 * Abas: Cursos, De-Para de Horários (com tradutor SUAP), Ofertas (com geração de sessões),
 * Mandatos do DA (vigência automática) e Upload transacional de CSV de matrículas.
 */
export default function PainelAdminInstitucional() {
  const [abaAtiva, setAbaAtiva] = useState("cursos");
  const [carregando, setCarregando] = useState(true);
  const [enviando, setEnviando] = useState(false);
  const [erroGeral, setErroGeral] = useState("");
  const [errosCampos, setErrosCampos] = useState({});
  const [mensagemSucesso, setMensagemSucesso] = useState("");
  const [itemParaExcluir, setItemParaExcluir] = useState(null);
  const [excluindoItem, setExcluindoItem] = useState(false);

  // Dados institucionais carregados da API
  const [modalidades, setModalidades] = useState([]);
  const [cursos, setCursos] = useState([]);
  const [faixas, setFaixas] = useState([]);
  const [periodos, setPeriodos] = useState([]);
  const [disciplinas, setDisciplinas] = useState([]);
  const [turmasBase, setTurmasBase] = useState([]);
  const [docentes, setDocentes] = useState([]);
  const [ofertas, setOfertas] = useState([]);
  const [estudantes, setEstudantes] = useState([]);
  const [mandatos, setMandatos] = useState([]);

  // Formulário: Cursos
  const [cursoForm, setCursoForm] = useState({
    modalidadeId: "",
    codigo: "",
    sigla: "",
    nome: "",
    turnoPadrao: "NOTURNO",
    totalPeriodos: "6",
    cargaHorariaTotal: "2400",
    corTemaHex: "#566134",
  });

  // Formulário: De-Para de Horários + Tradutor SUAP
  const [faixaForm, setFaixaForm] = useState({
    codigo: "",
    turno: "NOTURNO",
    ordem: "1",
    horaInicio: "17:20",
    horaFim: "18:50",
    quantidadeTempos: "2",
    descricao: "",
  });
  const [suapCodigo, setSuapCodigo] = useState("N12");
  const [suapTurno, setSuapTurno] = useState("NOTURNO");
  const [resultadoTraducao, setResultadoTraducao] = useState(null);

  // Formulário: Ofertas
  const [ofertaForm, setOfertaForm] = useState({
    cursoId: "",
    periodoLetivoId: "",
    disciplinaId: "",
    turmaBaseId: "",
    docenteResponsavelId: "",
    diarioSuap: "",
    salaPadrao: "",
    vagasTotais: "40",
  });
  const [gerandoOfertaId, setGerandoOfertaId] = useState(null);

  // Formulário: Mandatos do DA
  const [mandatoForm, setMandatoForm] = useState({
    perfilEstudanteId: "",
    cursoId: "",
    nomeGestao: "",
    cargo: "",
    dataInicio: "",
    dataFim: "",
  });

  // Formulário: Upload CSV de Matrículas
  const [arquivoCsv, setArquivoCsv] = useState(null);
  const [csvTexto, setCsvTexto] = useState("");
  const [resumoImportacao, setResumoImportacao] = useState(null);

  const carregarDadosInstitucionais = useCallback(async () => {
    setCarregando(true);
    setErroGeral("");
    try {
      const [
        modalidadesResp,
        cursosResp,
        faixasResp,
        periodosResp,
        disciplinasResp,
        turmasResp,
        docentesResp,
        ofertasResp,
        estudantesResp,
        mandatosResp,
      ] = await Promise.all([
        listarModalidades({ size: 50 }).catch(() => ({ content: [] })),
        listarCursos({ size: 50 }),
        listarFaixasHorario({ size: 50 }),
        listarPeriodosLetivos({ size: 50 }).catch(() => ({ content: [] })),
        listarDisciplinas({ size: 100 }).catch(() => ({ content: [] })),
        listarTurmasBase({ size: 100 }).catch(() => ({ content: [] })),
        listarDocentes({ size: 100 }).catch(() => ({ content: [] })),
        listarOfertasDisciplina({ size: 100 }).catch(() => ({ content: [] })),
        listarPerfisEstudante({ size: 100 }).catch(() => ({ content: [] })),
        listarMandatosDa({ size: 50 }).catch(() => ({ content: [] })),
      ]);

      setModalidades(Array.isArray(modalidadesResp?.content) ? modalidadesResp.content : []);
      setCursos(Array.isArray(cursosResp?.content) ? cursosResp.content : []);
      setFaixas(Array.isArray(faixasResp?.content) ? faixasResp.content : []);
      setPeriodos(Array.isArray(periodosResp?.content) ? periodosResp.content : []);
      setDisciplinas(Array.isArray(disciplinasResp?.content) ? disciplinasResp.content : []);
      setTurmasBase(Array.isArray(turmasResp?.content) ? turmasResp.content : []);
      setDocentes(Array.isArray(docentesResp?.content) ? docentesResp.content : []);
      setOfertas(Array.isArray(ofertasResp?.content) ? ofertasResp.content : []);
      setEstudantes(Array.isArray(estudantesResp?.content) ? estudantesResp.content : []);
      setMandatos(Array.isArray(mandatosResp?.content) ? mandatosResp.content : []);
    } catch (erro) {
      setErroGeral(
        erro?.message ||
          "Não foi possível carregar os cadastros institucionais agora."
      );
    } finally {
      setCarregando(false);
    }
  }, []);

  useEffect(() => {
    carregarDadosInstitucionais();
  }, [carregarDadosInstitucionais]);

  function limparMensagens() {
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
  }

  function handleTrocarAba(novaAba) {
    limparMensagens();
    setAbaAtiva(novaAba);
  }

  function tratarErroApi(erro, fallback) {
    if (erro?.status === 400 && erro?.fields && Object.keys(erro.fields).length > 0) {
      setErrosCampos(erro.fields);
    }
    setErroGeral(erro?.message || fallback);
  }

  // --- Handlers: Cursos ---
  function handleAlterarCursoCampo(event) {
    const { name, value } = event.target;
    setCursoForm((anterior) => ({ ...anterior, [name]: value }));
    if (errosCampos[name]) {
      setErrosCampos((anterior) => ({ ...anterior, [name]: "" }));
    }
  }

  async function handleSalvarCurso(event) {
    event.preventDefault();
    limparMensagens();
    setEnviando(true);
    try {
      await salvarCurso({
        modalidadeId: cursoForm.modalidadeId ? Number(cursoForm.modalidadeId) : null,
        codigo: cursoForm.codigo.trim(),
        sigla: cursoForm.sigla.trim().toUpperCase(),
        nome: cursoForm.nome.trim(),
        turnoPadrao: cursoForm.turnoPadrao,
        totalPeriodos: Number(cursoForm.totalPeriodos) || 6,
        cargaHorariaTotal: Number(cursoForm.cargaHorariaTotal) || 2400,
        corTemaHex: cursoForm.corTemaHex || "#566134",
        ativo: true,
      });
      setMensagemSucesso(`Curso "${cursoForm.sigla.toUpperCase()}" cadastrado com sucesso.`);
      setCursoForm({
        modalidadeId: "",
        codigo: "",
        sigla: "",
        nome: "",
        turnoPadrao: "NOTURNO",
        totalPeriodos: "6",
        cargaHorariaTotal: "2400",
        corTemaHex: "#566134",
      });
      await carregarDadosInstitucionais();
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível salvar o curso.");
    } finally {
      setEnviando(false);
    }
  }

  async function handleConfirmarExclusaoItem() {
    if (!itemParaExcluir) {
      return;
    }
    setExcluindoItem(true);
    limparMensagens();
    try {
      if (itemParaExcluir.tipo === "CURSO") {
        await excluirCurso(itemParaExcluir.id);
        setMensagemSucesso(`Curso "${itemParaExcluir.rotulo}" removido com sucesso.`);
      } else if (itemParaExcluir.tipo === "FAIXA") {
        await excluirFaixaHorario(itemParaExcluir.id);
        setMensagemSucesso(`Faixa de horário "${itemParaExcluir.rotulo}" removida.`);
      } else if (itemParaExcluir.tipo === "OFERTA") {
        await excluirOfertaDisciplina(itemParaExcluir.id);
        setMensagemSucesso(`Oferta "${itemParaExcluir.rotulo}" removida.`);
      } else if (itemParaExcluir.tipo === "MANDATO") {
        await excluirMandatoDa(itemParaExcluir.id);
        setMensagemSucesso(`Mandato "${itemParaExcluir.rotulo}" removido.`);
      }
      setItemParaExcluir(null);
      await carregarDadosInstitucionais();
    } catch (erro) {
      const mensagemFallback =
        itemParaExcluir.tipo === "CURSO"
          ? "Não foi possível remover o curso."
          : itemParaExcluir.tipo === "FAIXA"
          ? "Não foi possível remover a faixa de horário."
          : itemParaExcluir.tipo === "OFERTA"
          ? "Não foi possível remover a oferta."
          : "Não foi possível remover o mandato do DA.";
      tratarErroApi(erro, mensagemFallback);
    } finally {
      setExcluindoItem(false);
    }
  }

  // --- Handlers: De-Para de Horários ---
  function handleAlterarFaixaCampo(event) {
    const { name, value } = event.target;
    setFaixaForm((anterior) => ({ ...anterior, [name]: value }));
    if (errosCampos[name]) {
      setErrosCampos((anterior) => ({ ...anterior, [name]: "" }));
    }
  }

  async function handleSalvarFaixa(event) {
    event.preventDefault();
    limparMensagens();
    setEnviando(true);
    try {
      await salvarFaixaHorario({
        codigo: faixaForm.codigo.trim().toUpperCase(),
        turno: faixaForm.turno,
        ordem: Number(faixaForm.ordem) || 1,
        horaInicio: faixaForm.horaInicio,
        horaFim: faixaForm.horaFim,
        quantidadeTempos: Number(faixaForm.quantidadeTempos) || 2,
        descricao: faixaForm.descricao.trim() || null,
        ativa: true,
      });
      setMensagemSucesso(
        `Faixa de horário "${faixaForm.codigo.toUpperCase()}" salva com sucesso.`
      );
      setFaixaForm({
        codigo: "",
        turno: "NOTURNO",
        ordem: "1",
        horaInicio: "17:20",
        horaFim: "18:50",
        quantidadeTempos: "2",
        descricao: "",
      });
      await carregarDadosInstitucionais();
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível salvar a faixa de horário.");
    } finally {
      setEnviando(false);
    }
  }

  async function handleTraduzirSuap(event) {
    event.preventDefault();
    limparMensagens();
    setResultadoTraducao(null);
    try {
      const resposta = await traduzirHorarioSuap(suapCodigo.trim(), suapTurno);
      setResultadoTraducao(resposta);
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível traduzir o código SUAP informado.");
    }
  }



  // --- Handlers: Ofertas ---
  function handleAlterarOfertaCampo(event) {
    const { name, value } = event.target;
    setOfertaForm((anterior) => ({ ...anterior, [name]: value }));
    if (errosCampos[name]) {
      setErrosCampos((anterior) => ({ ...anterior, [name]: "" }));
    }
  }

  async function handleSalvarOferta(event) {
    event.preventDefault();
    limparMensagens();
    setEnviando(true);
    try {
      await salvarOfertaDisciplina({
        curso_id: ofertaForm.cursoId ? Number(ofertaForm.cursoId) : null,
        periodo_letivo_id: ofertaForm.periodoLetivoId
          ? Number(ofertaForm.periodoLetivoId)
          : null,
        disciplina_id: ofertaForm.disciplinaId ? Number(ofertaForm.disciplinaId) : null,
        turma_base_id: ofertaForm.turmaBaseId ? Number(ofertaForm.turmaBaseId) : null,
        docente_responsavel_id: ofertaForm.docenteResponsavelId
          ? Number(ofertaForm.docenteResponsavelId)
          : null,
        diario_suap: ofertaForm.diarioSuap.trim(),
        sala_padrao: ofertaForm.salaPadrao.trim() || null,
        vagas_totais: Number(ofertaForm.vagasTotais) || 40,
        ativa: true,
      });
      setMensagemSucesso(
        `Oferta "${ofertaForm.diarioSuap.trim()}" cadastrada com sucesso.`
      );
      setOfertaForm({
        cursoId: "",
        periodoLetivoId: "",
        disciplinaId: "",
        turmaBaseId: "",
        docenteResponsavelId: "",
        diarioSuap: "",
        salaPadrao: "",
        vagasTotais: "40",
      });
      await carregarDadosInstitucionais();
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível salvar a oferta de disciplina.");
    } finally {
      setEnviando(false);
    }
  }

  async function handleGerarSessoesOferta(ofertaId) {
    limparMensagens();
    setGerandoOfertaId(ofertaId);
    try {
      const resposta = await gerarSessoesOferta(ofertaId);
      setMensagemSucesso(
        `Oferta #${ofertaId}: ${resposta?.total_sessoes_geradas ?? 0} aula(s) gerada(s) (${resposta?.total_sessoes_ignoradas_existentes ?? 0} já existente(s)).`
      );
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível gerar as aulas para esta oferta.");
    } finally {
      setGerandoOfertaId(null);
    }
  }



  // --- Handlers: Mandatos do DA ---
  function handleAlterarMandatoCampo(event) {
    const { name, value } = event.target;
    setMandatoForm((anterior) => ({ ...anterior, [name]: value }));
    if (errosCampos[name]) {
      setErrosCampos((anterior) => ({ ...anterior, [name]: "" }));
    }
  }

  async function handleSalvarMandato(event) {
    event.preventDefault();
    limparMensagens();
    setEnviando(true);
    try {
      await salvarMandatoDa({
        perfilEstudanteId: mandatoForm.perfilEstudanteId
          ? Number(mandatoForm.perfilEstudanteId)
          : null,
        cursoId: mandatoForm.cursoId ? Number(mandatoForm.cursoId) : null,
        nomeGestao: mandatoForm.nomeGestao.trim(),
        cargo: mandatoForm.cargo.trim(),
        dataInicio: mandatoForm.dataInicio,
        dataFim: mandatoForm.dataFim,
        ativo: true,
      });
      setMensagemSucesso("Mandato do Diretório Acadêmico registrado com sucesso.");
      setMandatoForm({
        perfilEstudanteId: "",
        cursoId: "",
        nomeGestao: "",
        cargo: "",
        dataInicio: "",
        dataFim: "",
      });
      await carregarDadosInstitucionais();
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível registrar o mandato do DA.");
    } finally {
      setEnviando(false);
    }
  }



  // --- Handlers: Upload CSV de Matrículas ---
  function handleSelecionarArquivoCsv(event) {
    limparMensagens();
    setResumoImportacao(null);
    const arquivo = event.target.files?.[0] || null;
    if (arquivo && arquivo.size > MAX_CSV_BYTES) {
      setErroGeral("O arquivo CSV excede o limite máximo permitido de 2 MB.");
      setArquivoCsv(null);
      return;
    }
    setArquivoCsv(arquivo);
  }

  function handleAlterarCsvTexto(event) {
    setCsvTexto(event.target.value);
    if (erroGeral) {
      setErroGeral("");
    }
  }

  function handleInserirExemploCsv() {
    setCsvTexto(EXEMPLO_CSV);
    setArquivoCsv(null);
  }

  async function handleImportarCsv(event) {
    event.preventDefault();
    limparMensagens();
    setResumoImportacao(null);

    if (!arquivoCsv && !csvTexto.trim()) {
      setErroGeral(
        "Selecione um arquivo .csv ou cole o conteúdo no formato diario_suap,matricula_suap,nome,email."
      );
      return;
    }

    setEnviando(true);
    try {
      const resultado = arquivoCsv
        ? await importarMatriculasLoteArquivo(arquivoCsv)
        : await importarMatriculasLoteTexto(csvTexto);

      setResumoImportacao(resultado);
      setMensagemSucesso(
        `Importação concluída: ${resultado?.total_matriculas_criadas ?? 0} matrícula(s) criada(s).`
      );
      setArquivoCsv(null);
    } catch (erro) {
      tratarErroApi(
        erro,
        "A importação não pôde ser concluída e nenhuma alteração foi aplicada. Verifique o arquivo e tente novamente."
      );
    } finally {
      setEnviando(false);
    }
  }

  return (
    <section className="space-y-6" aria-label="Painel administrativo institucional">
      {/* Navegação por abas segmentadas */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div
          role="tablist"
          aria-label="Módulos institucionais"
          className="inline-flex items-center p-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] overflow-x-auto max-w-full"
        >
          {ABAS_ADMIN.map((aba) => {
            const ativa = abaAtiva === aba.id;
            return (
              <button
                key={aba.id}
                type="button"
                role="tab"
                aria-selected={ativa}
                onClick={() => handleTrocarAba(aba.id)}
                className={`min-h-[40px] px-3.5 py-1.5 rounded-lg text-sm font-medium transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer ${
                  ativa
                    ? "bg-[var(--bg-surface)] text-[var(--text-primary)] shadow-[var(--shadow-surface)]"
                    : "text-[var(--text-muted)] hover:text-[var(--text-primary)]"
                }`}
              >
                {aba.rotulo}
              </button>
            );
          })}
        </div>

        <button
          type="button"
          onClick={carregarDadosInstitucionais}
          disabled={carregando}
          className="min-h-[40px] px-3.5 py-2 rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-60 text-sm font-medium text-[var(--text-primary)] inline-flex items-center gap-2 self-start whitespace-nowrap shrink-0 cursor-pointer transition-colors"
        >
          <RefreshCw
            className={`w-4 h-4 shrink-0 ${carregando ? "animate-spin" : ""}`}
            aria-hidden="true"
          />
          <span>Atualizar</span>
        </button>
      </div>

      {mensagemSucesso && (
        <div
          role="status"
          className="rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center gap-2.5"
        >
          <CheckCircle2 className="w-4 h-4 shrink-0 text-[var(--color-success)]" aria-hidden="true" />
          <span>{mensagemSucesso}</span>
        </div>
      )}

      {erroGeral && (
        <div
          role="alert"
          className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-start gap-2.5"
        >
          <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-[var(--color-danger)]" aria-hidden="true" />
          <span>{erroGeral}</span>
        </div>
      )}

      {/* ABA 1: CURSOS */}
      {abaAtiva === "cursos" && (
        <div className="space-y-6">
          <form
            onSubmit={handleSalvarCurso}
            noValidate
            className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 space-y-4 shadow-[var(--shadow-surface)]"
          >
            <h2 className="text-base font-bold text-[var(--text-primary)]">Cadastrar Curso</h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
              <div>
                <label htmlFor="curso-modalidade" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Modalidade
                </label>
                <select
                  id="curso-modalidade"
                  name="modalidadeId"
                  value={cursoForm.modalidadeId}
                  onChange={handleAlterarCursoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  <option value="">Selecione...</option>
                  {modalidades.map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.nome || m.codigo}
                    </option>
                  ))}
                </select>
                {errosCampos.modalidadeId && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">{errosCampos.modalidadeId}</p>
                )}
              </div>

              <div>
                <label htmlFor="curso-codigo" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Código
                </label>
                <input
                  id="curso-codigo"
                  name="codigo"
                  type="text"
                  value={cursoForm.codigo}
                  onChange={handleAlterarCursoCampo}
                  placeholder="Ex.: CST-ADS"
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
                {errosCampos.codigo && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">{errosCampos.codigo}</p>
                )}
              </div>

              <div>
                <label htmlFor="curso-sigla" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Sigla única
                </label>
                <input
                  id="curso-sigla"
                  name="sigla"
                  type="text"
                  value={cursoForm.sigla}
                  onChange={handleAlterarCursoCampo}
                  placeholder="Ex.: ADS ou MIND"
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
                {errosCampos.sigla && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">{errosCampos.sigla}</p>
                )}
              </div>

              <div>
                <label htmlFor="curso-turno" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Turno padrão
                </label>
                <select
                  id="curso-turno"
                  name="turnoPadrao"
                  value={cursoForm.turnoPadrao}
                  onChange={handleAlterarCursoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  {TURNOS.map((t) => (
                    <option key={t} value={t}>
                      {formatarTurno(t)}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              <div className="sm:col-span-2">
                <label htmlFor="curso-nome" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Nome completo do curso
                </label>
                <input
                  id="curso-nome"
                  name="nome"
                  type="text"
                  value={cursoForm.nome}
                  onChange={handleAlterarCursoCampo}
                  placeholder="Ex.: Análise e Desenvolvimento de Sistemas"
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
                {errosCampos.nome && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">{errosCampos.nome}</p>
                )}
              </div>

              <div className="flex items-end">
                <button
                  type="submit"
                  disabled={enviando}
                  className="w-full min-h-[42px] px-4 py-2 rounded-xl bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] disabled:opacity-60 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center justify-center gap-2 whitespace-nowrap cursor-pointer transition-colors"
                >
                  <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
                  <span>{enviando ? "Salvando..." : "Salvar curso"}</span>
                </button>
              </div>
            </div>
          </form>

          <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl overflow-x-auto shadow-[var(--shadow-surface)]">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-muted)]">
                  <th className="py-3 px-4">Sigla</th>
                  <th className="py-3 px-4">Nome</th>
                  <th className="py-3 px-4">Código</th>
                  <th className="py-3 px-4">Turno</th>
                  <th className="py-3 px-4 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--border-subtle)] text-sm">
                {cursos.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="py-6 px-4 text-center text-[var(--text-muted)]">
                      Nenhum curso cadastrado até o momento.
                    </td>
                  </tr>
                ) : (
                  cursos.map((curso) => (
                    <tr key={curso.id} className="hover:bg-[var(--bg-surface-hover)] transition-colors">
                      <td className="py-3 px-4 font-semibold text-[var(--color-primary)]">
                        {curso.sigla}
                      </td>
                      <td className="py-3 px-4 text-[var(--text-primary)]">{curso.nome}</td>
                      <td className="py-3 px-4 font-mono tabular-nums text-[var(--text-secondary)]">
                        {curso.codigo}
                      </td>
                      <td className="py-3 px-4 text-[var(--text-secondary)]">{formatarTurno(curso.turnoPadrao)}</td>
                      <td className="py-3 px-4 text-right">
                        <button
                          type="button"
                          onClick={() =>
                            setItemParaExcluir({
                              tipo: "CURSO",
                              id: curso.id,
                              tituloModal: "Excluir curso",
                              mensagemModal:
                                "Tem certeza que deseja excluir este curso? Esta ação não poderá ser desfeita.",
                              rotulo: [curso.sigla, curso.nome]
                                .filter(Boolean)
                                .join(" — "),
                            })
                          }
                          aria-label={`Excluir curso ${curso.sigla}`}
                          className="min-h-[36px] px-2.5 py-1 rounded-lg text-xs font-medium text-[var(--color-danger)] hover:bg-[var(--color-danger-soft)] inline-flex items-center gap-1 cursor-pointer transition-colors"
                        >
                          <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
                          <span>Excluir</span>
                        </button>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* ABA 2: DE-PARA DE HORÁRIOS */}
      {abaAtiva === "horarios" && (
        <div className="space-y-6">
          {/* Tradutor SUAP rápido */}
          <form
            onSubmit={handleTraduzirSuap}
            className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 space-y-4 shadow-[var(--shadow-surface)]"
          >
            <div>
              <h2 className="text-base font-bold text-[var(--text-primary)]">
                Tradutor de Código SUAP
              </h2>
              <p className="text-xs text-[var(--text-secondary)]">
                Consulte o mapeamento oficial de códigos do SUAP (ex.: N12, N34, N56).
              </p>
            </div>
            <div className="flex flex-col sm:flex-row items-stretch sm:items-end gap-3">
              <div className="flex-1">
                <label htmlFor="suap-codigo" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Código SUAP
                </label>
                <input
                  id="suap-codigo"
                  type="text"
                  value={suapCodigo}
                  onChange={(e) => setSuapCodigo(e.target.value)}
                  placeholder="Ex.: N12"
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] font-mono text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>
              <div className="sm:w-44">
                <label htmlFor="suap-turno" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Turno
                </label>
                <select
                  id="suap-turno"
                  value={suapTurno}
                  onChange={(e) => setSuapTurno(e.target.value)}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  {TURNOS.map((t) => (
                    <option key={t} value={t}>
                      {formatarTurno(t)}
                    </option>
                  ))}
                </select>
              </div>
              <button
                type="submit"
                className="min-h-[42px] px-4 py-2 rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-sm font-semibold text-[var(--text-primary)] inline-flex items-center justify-center gap-2 whitespace-nowrap cursor-pointer transition-colors"
              >
                <Search className="w-4 h-4 shrink-0" aria-hidden="true" />
                <span>Traduzir SUAP</span>
              </button>
            </div>

            {resultadoTraducao && (
              <div className="rounded-xl bg-[var(--bg-surface-muted)] border border-[var(--border-subtle)] px-4 py-3 text-sm text-[var(--text-primary)] flex flex-wrap items-center gap-3">
                <span className="font-mono font-semibold text-[var(--color-primary)]">
                  {resultadoTraducao.codigo}
                </span>
                <span aria-hidden="true" className="text-[var(--text-muted)]">·</span>
                <span className="font-mono tabular-nums font-semibold">
                  {formatarHora(resultadoTraducao.horaInicio)}–
                  {formatarHora(resultadoTraducao.horaFim)}
                </span>
                <span aria-hidden="true" className="text-[var(--text-muted)]">·</span>
                <span>{formatarTurno(resultadoTraducao.turno)}</span>
                {resultadoTraducao.descricao && (
                  <>
                    <span aria-hidden="true" className="text-[var(--text-muted)]">·</span>
                    <span className="text-[var(--text-secondary)]">{resultadoTraducao.descricao}</span>
                  </>
                )}
              </div>
            )}
          </form>

          {/* Cadastro de Faixa Horária */}
          <form
            onSubmit={handleSalvarFaixa}
            noValidate
            className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 space-y-4 shadow-[var(--shadow-surface)]"
          >
            <h2 className="text-base font-bold text-[var(--text-primary)]">
              Nova Faixa de Horário do Campus
            </h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4">
              <div>
                <label htmlFor="faixa-codigo" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Código SUAP
                </label>
                <input
                  id="faixa-codigo"
                  name="codigo"
                  type="text"
                  value={faixaForm.codigo}
                  onChange={handleAlterarFaixaCampo}
                  placeholder="N12"
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] font-mono text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
                {errosCampos.codigo && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">{errosCampos.codigo}</p>
                )}
              </div>

              <div>
                <label htmlFor="faixa-turno" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Turno
                </label>
                <select
                  id="faixa-turno"
                  name="turno"
                  value={faixaForm.turno}
                  onChange={handleAlterarFaixaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  {TURNOS.map((t) => (
                    <option key={t} value={t}>
                      {formatarTurno(t)}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="faixa-inicio" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Hora início
                </label>
                <input
                  id="faixa-inicio"
                  name="horaInicio"
                  type="time"
                  value={faixaForm.horaInicio}
                  onChange={handleAlterarFaixaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] font-mono tabular-nums text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="faixa-fim" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Hora término
                </label>
                <input
                  id="faixa-fim"
                  name="horaFim"
                  type="time"
                  value={faixaForm.horaFim}
                  onChange={handleAlterarFaixaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] font-mono tabular-nums text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div className="flex items-end">
                <button
                  type="submit"
                  disabled={enviando}
                  className="w-full min-h-[42px] px-4 py-2 rounded-xl bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] disabled:opacity-60 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center justify-center gap-2 whitespace-nowrap cursor-pointer transition-colors"
                >
                  <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
                  <span>Salvar faixa</span>
                </button>
              </div>
            </div>
          </form>

          <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl overflow-x-auto shadow-[var(--shadow-surface)]">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-muted)]">
                  <th className="py-3 px-4">Código</th>
                  <th className="py-3 px-4">Turno</th>
                  <th className="py-3 px-4">Intervalo</th>
                  <th className="py-3 px-4">Ordem</th>
                  <th className="py-3 px-4 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--border-subtle)] text-sm">
                {faixas.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="py-6 px-4 text-center text-[var(--text-muted)]">
                      Nenhuma faixa de horário cadastrada.
                    </td>
                  </tr>
                ) : (
                  faixas.map((faixa) => (
                    <tr key={faixa.id} className="hover:bg-[var(--bg-surface-hover)] transition-colors">
                      <td className="py-3 px-4 font-mono font-semibold text-[var(--color-primary)]">
                        {faixa.codigo}
                      </td>
                      <td className="py-3 px-4 text-[var(--text-secondary)]">{formatarTurno(faixa.turno)}</td>
                      <td className="py-3 px-4 font-mono tabular-nums text-[var(--text-primary)]">
                        {formatarHora(faixa.horaInicio)}–{formatarHora(faixa.horaFim)}
                      </td>
                      <td className="py-3 px-4 font-mono tabular-nums text-[var(--text-secondary)]">
                        {faixa.ordem}
                      </td>
                      <td className="py-3 px-4 text-right">
                        <button
                          type="button"
                          onClick={() =>
                            setItemParaExcluir({
                              tipo: "FAIXA",
                              id: faixa.id,
                              tituloModal: "Excluir faixa de horário",
                              mensagemModal:
                                "Tem certeza que deseja excluir esta faixa de horário do campus? Esta ação não poderá ser desfeita.",
                              rotulo: `${faixa.codigo} (${formatarHora(
                                faixa.horaInicio
                              )}–${formatarHora(faixa.horaFim)})`,
                            })
                          }
                          className="min-h-[36px] px-2.5 py-1 rounded-lg text-xs font-medium text-[var(--color-danger)] hover:bg-[var(--color-danger-soft)] inline-flex items-center gap-1 cursor-pointer transition-colors"
                        >
                          <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
                          <span>Excluir</span>
                        </button>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* ABA 3: OFERTAS */}
      {abaAtiva === "ofertas" && (
        <div className="space-y-6">
          <form
            onSubmit={handleSalvarOferta}
            noValidate
            className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 space-y-4 shadow-[var(--shadow-surface)]"
          >
            <h2 className="text-base font-bold text-[var(--text-primary)]">
              Nova Oferta de Disciplina
            </h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
              <div>
                <label htmlFor="oferta-curso" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Curso
                </label>
                <select
                  id="oferta-curso"
                  name="cursoId"
                  value={ofertaForm.cursoId}
                  onChange={handleAlterarOfertaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  <option value="">Selecione...</option>
                  {cursos.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.sigla} — {c.nome}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="oferta-periodo" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Período letivo
                </label>
                <select
                  id="oferta-periodo"
                  name="periodoLetivoId"
                  value={ofertaForm.periodoLetivoId}
                  onChange={handleAlterarOfertaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  <option value="">Selecione...</option>
                  {periodos.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.codigo}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="oferta-disciplina" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Disciplina
                </label>
                <select
                  id="oferta-disciplina"
                  name="disciplinaId"
                  value={ofertaForm.disciplinaId}
                  onChange={handleAlterarOfertaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  <option value="">Selecione...</option>
                  {disciplinas.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.sigla} — {d.nome}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="oferta-docente" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Docente responsável
                </label>
                <select
                  id="oferta-docente"
                  name="docenteResponsavelId"
                  value={ofertaForm.docenteResponsavelId}
                  onChange={handleAlterarOfertaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  <option value="">Selecione...</option>
                  {docentes.map((doc) => (
                    <option key={doc.id} value={doc.id}>
                      Docente #{doc.id} {doc.siape ? `(SIAPE ${doc.siape})` : ""}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
              <div>
                <label htmlFor="oferta-diario" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Diário SUAP
                </label>
                <input
                  id="oferta-diario"
                  name="diarioSuap"
                  type="text"
                  value={ofertaForm.diarioSuap}
                  onChange={handleAlterarOfertaCampo}
                  placeholder="Ex.: ADS-2026-1-BD01"
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] font-mono text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="oferta-turma" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Turma base (opcional)
                </label>
                <select
                  id="oferta-turma"
                  name="turmaBaseId"
                  value={ofertaForm.turmaBaseId}
                  onChange={handleAlterarOfertaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  <option value="">Sem turma base (optativa / mista)</option>
                  {turmasBase.map((t) => (
                    <option key={t.id} value={t.id}>
                      {t.codigo} — {t.nome}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="oferta-sala" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Sala padrão
                </label>
                <input
                  id="oferta-sala"
                  name="salaPadrao"
                  type="text"
                  value={ofertaForm.salaPadrao}
                  onChange={handleAlterarOfertaCampo}
                  placeholder="Ex.: Lab Info 02"
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div className="flex items-end">
                <button
                  type="submit"
                  disabled={enviando}
                  className="w-full min-h-[42px] px-4 py-2 rounded-xl bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] disabled:opacity-60 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center justify-center gap-2 whitespace-nowrap cursor-pointer transition-colors"
                >
                  <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
                  <span>Salvar oferta</span>
                </button>
              </div>
            </div>
          </form>

          <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl overflow-x-auto shadow-[var(--shadow-surface)]">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-muted)]">
                  <th className="py-3 px-4">Diário SUAP</th>
                  <th className="py-3 px-4">Sala</th>
                  <th className="py-3 px-4">Vagas</th>
                  <th className="py-3 px-4 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--border-subtle)] text-sm">
                {ofertas.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="py-6 px-4 text-center text-[var(--text-muted)]">
                      Nenhuma oferta de disciplina cadastrada.
                    </td>
                  </tr>
                ) : (
                  ofertas.map((oferta) => (
                    <tr key={oferta.id} className="hover:bg-[var(--bg-surface-hover)] transition-colors">
                      <td className="py-3 px-4 font-mono font-semibold text-[var(--text-primary)]">
                        {oferta.diario_suap}
                      </td>
                      <td className="py-3 px-4 text-[var(--text-secondary)]">
                        {oferta.sala_padrao || "—"}
                      </td>
                      <td className="py-3 px-4 font-mono tabular-nums text-[var(--text-secondary)]">
                        {oferta.vagas_totais ?? 40}
                      </td>
                      <td className="py-3 px-4 text-right">
                        <div className="inline-flex items-center gap-2">
                          <button
                            type="button"
                            disabled={gerandoOfertaId === oferta.id}
                            onClick={() => handleGerarSessoesOferta(oferta.id)}
                            className="min-h-[36px] px-3 py-1 rounded-lg border border-[var(--color-primary)] bg-[var(--bg-surface)] text-xs font-semibold text-[var(--color-primary)] hover:bg-[var(--color-sage-soft)] hover:text-[var(--text-primary)] disabled:opacity-60 inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer transition-colors"
                          >
                            <CalendarPlus className="w-3.5 h-3.5" aria-hidden="true" />
                            <span>
                              {gerandoOfertaId === oferta.id
                                ? "Gerando..."
                                : "Gerar aulas"}
                            </span>
                          </button>
                          <button
                            type="button"
                            onClick={() =>
                              setItemParaExcluir({
                                tipo: "OFERTA",
                                id: oferta.id,
                                tituloModal: "Excluir oferta de disciplina",
                                mensagemModal:
                                  "Tem certeza que deseja excluir esta oferta de disciplina? Esta ação não poderá ser desfeita.",
                                rotulo: oferta.diario_suap || `Oferta #${oferta.id}`,
                              })
                            }
                            className="min-h-[36px] px-2.5 py-1 rounded-lg text-xs font-medium text-[var(--color-danger)] hover:bg-[var(--color-danger-soft)] inline-flex items-center gap-1 cursor-pointer transition-colors"
                          >
                            <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
                            <span>Excluir</span>
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* ABA 4: MANDATOS DO DA */}
      {abaAtiva === "mandatos" && (
        <div className="space-y-6">
          <form
            onSubmit={handleSalvarMandato}
            noValidate
            className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 space-y-4 shadow-[var(--shadow-surface)]"
          >
            <div>
              <h2 className="text-base font-bold text-[var(--text-primary)]">
                Registrar Mandato do Diretório Acadêmico (DA)
              </h2>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
              <div>
                <label htmlFor="mandato-estudante" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Perfil estudantil
                </label>
                <select
                  id="mandato-estudante"
                  name="perfilEstudanteId"
                  value={mandatoForm.perfilEstudanteId}
                  onChange={handleAlterarMandatoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  <option value="">Selecione...</option>
                  {estudantes.map((e) => (
                    <option key={e.id} value={e.id}>
                      Matrícula {e.matriculaSuap}
                    </option>
                  ))}
                </select>
                {errosCampos.perfilEstudanteId && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.perfilEstudanteId}
                  </p>
                )}
              </div>

              <div>
                <label htmlFor="mandato-curso" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Curso representado
                </label>
                <select
                  id="mandato-curso"
                  name="cursoId"
                  value={mandatoForm.cursoId}
                  onChange={handleAlterarMandatoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  <option value="">Selecione...</option>
                  {cursos.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.sigla} — {c.nome}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="mandato-gestao" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Nome da gestão
                </label>
                <input
                  id="mandato-gestao"
                  name="nomeGestao"
                  type="text"
                  value={mandatoForm.nomeGestao}
                  onChange={handleAlterarMandatoCampo}
                  placeholder="Ex.: Gestão Integra ADS 2026"
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="mandato-cargo" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Cargo
                </label>
                <input
                  id="mandato-cargo"
                  name="cargo"
                  type="text"
                  value={mandatoForm.cargo}
                  onChange={handleAlterarMandatoCampo}
                  placeholder="Ex.: Coordenação Acadêmica"
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="mandato-inicio" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Data de início
                </label>
                <input
                  id="mandato-inicio"
                  name="dataInicio"
                  type="date"
                  value={mandatoForm.dataInicio}
                  onChange={handleAlterarMandatoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] font-mono tabular-nums text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="mandato-fim" className="block text-xs font-medium text-[var(--text-secondary)] mb-1">
                  Data de término
                </label>
                <input
                  id="mandato-fim"
                  name="dataFim"
                  type="date"
                  value={mandatoForm.dataFim}
                  onChange={handleAlterarMandatoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-xl border border-[var(--border-strong)] font-mono tabular-nums text-sm bg-[var(--bg-surface)] text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>
            </div>

            <div className="flex justify-end">
              <button
                type="submit"
                disabled={enviando}
                className="min-h-[42px] px-4 py-2 rounded-xl bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] disabled:opacity-60 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center gap-2 whitespace-nowrap cursor-pointer transition-colors"
              >
                <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
                <span>Registrar mandato</span>
              </button>
            </div>
          </form>

          <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl overflow-x-auto shadow-[var(--shadow-surface)]">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-muted)]">
                  <th className="py-3 px-4">Gestão</th>
                  <th className="py-3 px-4">Cargo</th>
                  <th className="py-3 px-4">Vigência</th>
                  <th className="py-3 px-4">Situação</th>
                  <th className="py-3 px-4 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--border-subtle)] text-sm">
                {mandatos.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="py-6 px-4 text-center text-[var(--text-muted)]">
                      Nenhum mandato do DA registrado.
                    </td>
                  </tr>
                ) : (
                  mandatos.map((mandato) => (
                    <tr key={mandato.id} className="hover:bg-[var(--bg-surface-hover)] transition-colors">
                      <td className="py-3 px-4 font-semibold text-[var(--text-primary)]">
                        {mandato.nomeGestao}
                      </td>
                      <td className="py-3 px-4 text-[var(--text-secondary)]">{mandato.cargo}</td>
                      <td className="py-3 px-4 font-mono tabular-nums text-[var(--text-secondary)]">
                        {mandato.dataInicio} até {mandato.dataFim}
                      </td>
                      <td className="py-3 px-4">
                        <span
                          className={`text-xs font-semibold ${
                            mandato.vigente ? "text-[var(--color-success)]" : "text-[var(--text-muted)]"
                          }`}
                        >
                          {mandato.vigente ? "Vigente" : "Expirado / Inativo"}
                        </span>
                      </td>
                      <td className="py-3 px-4 text-right">
                        <button
                          type="button"
                          onClick={() =>
                            setItemParaExcluir({
                              tipo: "MANDATO",
                              id: mandato.id,
                              tituloModal: "Excluir mandato do DA",
                              mensagemModal:
                                "Tem certeza que deseja excluir este mandato do Diretório Acadêmico? Esta ação não poderá ser desfeita.",
                              rotulo: [mandato.nomeGestao, mandato.cargo]
                                .filter(Boolean)
                                .join(" · "),
                            })
                          }
                          className="min-h-[36px] px-2.5 py-1 rounded-lg text-xs font-medium text-[var(--color-danger)] hover:bg-[var(--color-danger-soft)] inline-flex items-center gap-1 cursor-pointer transition-colors"
                        >
                          <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
                          <span>Excluir</span>
                        </button>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* ABA 5: UPLOAD DE CSV DE MATRÍCULAS */}
      {abaAtiva === "csv" && (
        <div className="space-y-6">
          <form
            onSubmit={handleImportarCsv}
            noValidate
            className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 space-y-5 shadow-[var(--shadow-surface)]"
          >
            <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-3">
              <div>
                <h2 className="text-base font-bold text-[var(--text-primary)]">
                  Importação em Lote de Matrículas (CSV SUAP)
                </h2>
                <p className="mt-1 text-xs sm:text-sm text-[var(--text-secondary)]">
                  Envie um arquivo <span className="font-mono">.csv</span> (até 2 MB) ou
                  cole os registros no formato{" "}
                  <span className="font-mono text-[var(--text-primary)]">
                    diario_suap,matricula_suap,nome,email
                  </span>
                  .
                </p>
              </div>
              <button
                type="button"
                onClick={handleInserirExemploCsv}
                className="min-h-[38px] px-3 py-1.5 rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-semibold text-[var(--text-primary)] whitespace-nowrap shrink-0 cursor-pointer transition-colors"
              >
                Inserir modelo CSV
              </button>
            </div>

            <div>
              <label
                htmlFor="csv-arquivo-matriculas"
                className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5"
              >
                Arquivo CSV
              </label>
              <div className="flex flex-col sm:flex-row sm:items-center gap-3">
                <input
                  id="csv-arquivo-matriculas"
                  type="file"
                  accept=".csv,text/csv"
                  onChange={handleSelecionarArquivoCsv}
                  className="block w-full text-sm text-[var(--text-secondary)] file:mr-3 file:py-2 file:px-4 file:rounded-xl file:border file:border-[var(--border-strong)] file:text-xs file:font-semibold file:bg-[var(--color-sage-soft)] file:text-[var(--text-primary)] hover:file:bg-[var(--bg-surface-hover)] cursor-pointer"
                />
                {arquivoCsv && (
                  <span className="text-xs font-mono text-[var(--text-muted)] whitespace-nowrap">
                    {arquivoCsv.name} ({Math.ceil(arquivoCsv.size / 1024)} KB)
                  </span>
                )}
              </div>
            </div>

            <div>
              <label
                htmlFor="csv-conteudo-texto"
                className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5"
              >
                Ou cole o conteúdo CSV diretamente
              </label>
              <textarea
                id="csv-conteudo-texto"
                rows={6}
                value={csvTexto}
                onChange={handleAlterarCsvTexto}
                placeholder={EXEMPLO_CSV}
                className="w-full p-3.5 rounded-xl border border-[var(--border-strong)] font-mono text-xs sm:text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] bg-[var(--bg-surface)] focus:outline-none focus:border-[var(--color-primary)]"
              />
            </div>

            <div className="flex justify-end">
              <button
                type="submit"
                disabled={enviando}
                className="min-h-[44px] px-5 py-2.5 rounded-xl bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] disabled:opacity-60 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center gap-2 whitespace-nowrap cursor-pointer transition-colors"
              >
                <Upload className="w-4 h-4 shrink-0" aria-hidden="true" />
                <span>{enviando ? "Importando lote..." : "Importar lote CSV"}</span>
              </button>
            </div>
          </form>

          {resumoImportacao && (
            <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 shadow-[var(--shadow-surface)]">
              <div className="flex items-center gap-2 mb-4">
                <FileSpreadsheet
                  className="w-5 h-5 text-[var(--color-primary)]"
                  aria-hidden="true"
                />
                <h3 className="text-base font-bold text-[var(--text-primary)]">
                  Resumo da Importação
                </h3>
              </div>
              <div className="grid grid-cols-2 sm:grid-cols-5 gap-4">
                <div>
                  <p className="text-xs text-[var(--text-muted)]">Linhas lidas</p>
                  <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-[var(--text-primary)]">
                    {resumoImportacao.total_linhas_processadas ?? 0}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[var(--text-muted)]">Matrículas criadas</p>
                  <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-[var(--color-success)]">
                    {resumoImportacao.total_matriculas_criadas ?? 0}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[var(--text-muted)]">Já existentes</p>
                  <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-[var(--text-secondary)]">
                    {resumoImportacao.total_matriculas_ja_existentes ?? 0}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[var(--text-muted)]">Contas criadas</p>
                  <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-[var(--text-primary)]">
                    {resumoImportacao.total_usuarios_provisionados ?? 0}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[var(--text-muted)]">Perfis criados</p>
                  <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-[var(--text-primary)]">
                    {resumoImportacao.total_perfis_estudante_provisionados ?? 0}
                  </p>
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      <ConfirmDeleteModal
        isOpen={Boolean(itemParaExcluir)}
        title={itemParaExcluir?.tituloModal || "Confirmar exclusão"}
        message={
          itemParaExcluir?.mensagemModal ||
          "Esta ação não poderá ser desfeita. Deseja realmente excluir este item?"
        }
        itemName={itemParaExcluir?.rotulo || ""}
        confirmLabel="Excluir"
        loading={excluindoItem}
        onConfirm={handleConfirmarExclusaoItem}
        onCancel={() => {
          if (!excluindoItem) {
            setItemParaExcluir(null);
          }
        }}
      />
    </section>
  );
}
