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
const MAX_CSV_BYTES = 2 * 1024 * 1024;
const EXEMPLO_CSV =
  "diario_suap,matricula_suap,nome,email\nADS-2026-1-PRG04,2024101001,Maria Silva,maria.silva@ifba.edu.br";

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
    corTemaHex: "#1B5E3A",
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
          "Não foi possível carregar os cadastros institucionais da API."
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
        corTemaHex: cursoForm.corTemaHex || "#1B5E3A",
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
        corTemaHex: "#1B5E3A",
      });
      await carregarDadosInstitucionais();
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível salvar o curso.");
    } finally {
      setEnviando(false);
    }
  }

  async function handleExcluirCurso(id) {
    limparMensagens();
    try {
      await excluirCurso(id);
      setMensagemSucesso(`Curso #${id} removido com sucesso.`);
      await carregarDadosInstitucionais();
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível remover o curso.");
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

  async function handleExcluirFaixa(id) {
    limparMensagens();
    try {
      await excluirFaixaHorario(id);
      setMensagemSucesso(`Faixa de horário #${id} removida.`);
      await carregarDadosInstitucionais();
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível remover a faixa de horário.");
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
        `Oferta #${ofertaId}: ${resposta?.total_sessoes_geradas ?? 0} sessão(ões) gerada(s) (${resposta?.total_sessoes_ignoradas_existentes ?? 0} já existente(s)).`
      );
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível gerar as sessões para esta oferta.");
    } finally {
      setGerandoOfertaId(null);
    }
  }

  async function handleExcluirOferta(id) {
    limparMensagens();
    try {
      await excluirOfertaDisciplina(id);
      setMensagemSucesso(`Oferta #${id} removida.`);
      await carregarDadosInstitucionais();
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível remover a oferta.");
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

  async function handleExcluirMandato(id) {
    limparMensagens();
    try {
      await excluirMandatoDa(id);
      setMensagemSucesso(`Mandato #${id} removido.`);
      await carregarDadosInstitucionais();
    } catch (erro) {
      tratarErroApi(erro, "Não foi possível remover o mandato do DA.");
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
        "A importação falhou e foi revertida integralmente (rollback transacional)."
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
          className="inline-flex items-center p-1 rounded-lg bg-slate-200/70 overflow-x-auto max-w-full"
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
                className={`min-h-[40px] px-3.5 py-1.5 rounded-md text-sm font-medium transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer ${
                  ativa
                    ? "bg-white text-slate-900 shadow-xs"
                    : "text-slate-600 hover:text-slate-900"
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
          className="min-h-[40px] px-3.5 py-2 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 disabled:opacity-60 text-sm font-medium text-slate-700 inline-flex items-center gap-2 self-start whitespace-nowrap shrink-0 cursor-pointer"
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
          className="rounded-lg border border-[#1B5E3A]/30 bg-[#EEF5F1] px-4 py-3 text-sm text-[#14482C] flex items-center gap-2.5"
        >
          <CheckCircle2 className="w-4 h-4 shrink-0 text-[#1B5E3A]" aria-hidden="true" />
          <span>{mensagemSucesso}</span>
        </div>
      )}

      {erroGeral && (
        <div
          role="alert"
          className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800 flex items-start gap-2.5"
        >
          <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-red-600" aria-hidden="true" />
          <span>{erroGeral}</span>
        </div>
      )}

      {/* ABA 1: CURSOS */}
      {abaAtiva === "cursos" && (
        <div className="space-y-6">
          <form
            onSubmit={handleSalvarCurso}
            noValidate
            className="bg-white border border-slate-200 rounded-xl p-5 sm:p-6 space-y-4"
          >
            <h2 className="text-base font-bold text-slate-900">Cadastrar Curso</h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
              <div>
                <label htmlFor="curso-modalidade" className="block text-xs font-medium text-slate-700 mb-1">
                  Modalidade
                </label>
                <select
                  id="curso-modalidade"
                  name="modalidadeId"
                  value={cursoForm.modalidadeId}
                  onChange={handleAlterarCursoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
                >
                  <option value="">Selecione...</option>
                  {modalidades.map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.nome || m.codigo}
                    </option>
                  ))}
                </select>
                {errosCampos.modalidadeId && (
                  <p className="mt-1 text-xs text-red-700">{errosCampos.modalidadeId}</p>
                )}
              </div>

              <div>
                <label htmlFor="curso-codigo" className="block text-xs font-medium text-slate-700 mb-1">
                  Código
                </label>
                <input
                  id="curso-codigo"
                  name="codigo"
                  type="text"
                  value={cursoForm.codigo}
                  onChange={handleAlterarCursoCampo}
                  placeholder="Ex.: CST-ADS"
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
                />
                {errosCampos.codigo && (
                  <p className="mt-1 text-xs text-red-700">{errosCampos.codigo}</p>
                )}
              </div>

              <div>
                <label htmlFor="curso-sigla" className="block text-xs font-medium text-slate-700 mb-1">
                  Sigla única
                </label>
                <input
                  id="curso-sigla"
                  name="sigla"
                  type="text"
                  value={cursoForm.sigla}
                  onChange={handleAlterarCursoCampo}
                  placeholder="Ex.: ADS ou MIND"
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
                />
                {errosCampos.sigla && (
                  <p className="mt-1 text-xs text-red-700">{errosCampos.sigla}</p>
                )}
              </div>

              <div>
                <label htmlFor="curso-turno" className="block text-xs font-medium text-slate-700 mb-1">
                  Turno padrão
                </label>
                <select
                  id="curso-turno"
                  name="turnoPadrao"
                  value={cursoForm.turnoPadrao}
                  onChange={handleAlterarCursoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
                >
                  {TURNOS.map((t) => (
                    <option key={t} value={t}>
                      {t}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              <div className="sm:col-span-2">
                <label htmlFor="curso-nome" className="block text-xs font-medium text-slate-700 mb-1">
                  Nome completo do curso
                </label>
                <input
                  id="curso-nome"
                  name="nome"
                  type="text"
                  value={cursoForm.nome}
                  onChange={handleAlterarCursoCampo}
                  placeholder="Ex.: Análise e Desenvolvimento de Sistemas"
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
                />
                {errosCampos.nome && (
                  <p className="mt-1 text-xs text-red-700">{errosCampos.nome}</p>
                )}
              </div>

              <div className="flex items-end">
                <button
                  type="submit"
                  disabled={enviando}
                  className="w-full min-h-[42px] px-4 py-2 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] disabled:opacity-60 text-white text-sm font-semibold inline-flex items-center justify-center gap-2 whitespace-nowrap cursor-pointer"
                >
                  <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
                  <span>{enviando ? "Salvando..." : "Salvar curso"}</span>
                </button>
              </div>
            </div>
          </form>

          <div className="bg-white border border-slate-200 rounded-xl overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 text-xs font-semibold text-slate-600">
                  <th className="py-3 px-4">Sigla</th>
                  <th className="py-3 px-4">Nome</th>
                  <th className="py-3 px-4">Código</th>
                  <th className="py-3 px-4">Turno</th>
                  <th className="py-3 px-4 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {cursos.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="py-6 px-4 text-center text-slate-500">
                      Nenhum curso cadastrado até o momento.
                    </td>
                  </tr>
                ) : (
                  cursos.map((curso) => (
                    <tr key={curso.id} className="hover:bg-slate-50">
                      <td className="py-3 px-4 font-semibold text-[#1B5E3A]">
                        {curso.sigla}
                      </td>
                      <td className="py-3 px-4 text-slate-900">{curso.nome}</td>
                      <td className="py-3 px-4 font-mono tabular-nums text-slate-600">
                        {curso.codigo}
                      </td>
                      <td className="py-3 px-4 text-slate-600">{curso.turnoPadrao}</td>
                      <td className="py-3 px-4 text-right">
                        <button
                          type="button"
                          onClick={() => handleExcluirCurso(curso.id)}
                          aria-label={`Excluir curso ${curso.sigla}`}
                          className="min-h-[36px] px-2.5 py-1 rounded-md text-xs font-medium text-red-700 hover:bg-red-50 inline-flex items-center gap-1 cursor-pointer"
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
            className="bg-white border border-slate-200 rounded-xl p-5 sm:p-6 space-y-4"
          >
            <div>
              <h2 className="text-base font-bold text-slate-900">
                Tradutor de Código SUAP
              </h2>
              <p className="text-xs text-slate-600">
                Consulte o mapeamento oficial de códigos do SUAP (ex.: N12, N34, N56).
              </p>
            </div>
            <div className="flex flex-col sm:flex-row items-stretch sm:items-end gap-3">
              <div className="flex-1">
                <label htmlFor="suap-codigo" className="block text-xs font-medium text-slate-700 mb-1">
                  Código SUAP
                </label>
                <input
                  id="suap-codigo"
                  type="text"
                  value={suapCodigo}
                  onChange={(e) => setSuapCodigo(e.target.value)}
                  placeholder="Ex.: N12"
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 font-mono text-sm bg-white"
                />
              </div>
              <div className="sm:w-44">
                <label htmlFor="suap-turno" className="block text-xs font-medium text-slate-700 mb-1">
                  Turno
                </label>
                <select
                  id="suap-turno"
                  value={suapTurno}
                  onChange={(e) => setSuapTurno(e.target.value)}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
                >
                  {TURNOS.map((t) => (
                    <option key={t} value={t}>
                      {t}
                    </option>
                  ))}
                </select>
              </div>
              <button
                type="submit"
                className="min-h-[42px] px-4 py-2 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 text-sm font-semibold text-slate-800 inline-flex items-center justify-center gap-2 whitespace-nowrap cursor-pointer"
              >
                <Search className="w-4 h-4 shrink-0" aria-hidden="true" />
                <span>Traduzir SUAP</span>
              </button>
            </div>

            {resultadoTraducao && (
              <div className="rounded-lg bg-[#F7F9F8] border border-slate-200 px-4 py-3 text-sm text-slate-800 flex flex-wrap items-center gap-3">
                <span className="font-mono font-semibold text-[#1B5E3A]">
                  {resultadoTraducao.codigo}
                </span>
                <span aria-hidden="true">·</span>
                <span className="font-mono tabular-nums font-semibold">
                  {formatarHora(resultadoTraducao.horaInicio)}–
                  {formatarHora(resultadoTraducao.horaFim)}
                </span>
                <span aria-hidden="true">·</span>
                <span>{resultadoTraducao.turno}</span>
                {resultadoTraducao.descricao && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span className="text-slate-600">{resultadoTraducao.descricao}</span>
                  </>
                )}
              </div>
            )}
          </form>

          {/* Cadastro de Faixa Horária */}
          <form
            onSubmit={handleSalvarFaixa}
            noValidate
            className="bg-white border border-slate-200 rounded-xl p-5 sm:p-6 space-y-4"
          >
            <h2 className="text-base font-bold text-slate-900">
              Nova Faixa de Horário do Campus
            </h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4">
              <div>
                <label htmlFor="faixa-codigo" className="block text-xs font-medium text-slate-700 mb-1">
                  Código SUAP
                </label>
                <input
                  id="faixa-codigo"
                  name="codigo"
                  type="text"
                  value={faixaForm.codigo}
                  onChange={handleAlterarFaixaCampo}
                  placeholder="N12"
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 font-mono text-sm bg-white"
                />
                {errosCampos.codigo && (
                  <p className="mt-1 text-xs text-red-700">{errosCampos.codigo}</p>
                )}
              </div>

              <div>
                <label htmlFor="faixa-turno" className="block text-xs font-medium text-slate-700 mb-1">
                  Turno
                </label>
                <select
                  id="faixa-turno"
                  name="turno"
                  value={faixaForm.turno}
                  onChange={handleAlterarFaixaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
                >
                  {TURNOS.map((t) => (
                    <option key={t} value={t}>
                      {t}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="faixa-inicio" className="block text-xs font-medium text-slate-700 mb-1">
                  Hora início
                </label>
                <input
                  id="faixa-inicio"
                  name="horaInicio"
                  type="time"
                  value={faixaForm.horaInicio}
                  onChange={handleAlterarFaixaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 font-mono tabular-nums text-sm bg-white"
                />
              </div>

              <div>
                <label htmlFor="faixa-fim" className="block text-xs font-medium text-slate-700 mb-1">
                  Hora término
                </label>
                <input
                  id="faixa-fim"
                  name="horaFim"
                  type="time"
                  value={faixaForm.horaFim}
                  onChange={handleAlterarFaixaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 font-mono tabular-nums text-sm bg-white"
                />
              </div>

              <div className="flex items-end">
                <button
                  type="submit"
                  disabled={enviando}
                  className="w-full min-h-[42px] px-4 py-2 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] disabled:opacity-60 text-white text-sm font-semibold inline-flex items-center justify-center gap-2 whitespace-nowrap cursor-pointer"
                >
                  <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
                  <span>Salvar faixa</span>
                </button>
              </div>
            </div>
          </form>

          <div className="bg-white border border-slate-200 rounded-xl overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 text-xs font-semibold text-slate-600">
                  <th className="py-3 px-4">Código</th>
                  <th className="py-3 px-4">Turno</th>
                  <th className="py-3 px-4">Intervalo</th>
                  <th className="py-3 px-4">Ordem</th>
                  <th className="py-3 px-4 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {faixas.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="py-6 px-4 text-center text-slate-500">
                      Nenhuma faixa de horário cadastrada.
                    </td>
                  </tr>
                ) : (
                  faixas.map((faixa) => (
                    <tr key={faixa.id} className="hover:bg-slate-50">
                      <td className="py-3 px-4 font-mono font-semibold text-[#1B5E3A]">
                        {faixa.codigo}
                      </td>
                      <td className="py-3 px-4 text-slate-700">{faixa.turno}</td>
                      <td className="py-3 px-4 font-mono tabular-nums text-slate-900">
                        {formatarHora(faixa.horaInicio)}–{formatarHora(faixa.horaFim)}
                      </td>
                      <td className="py-3 px-4 font-mono tabular-nums text-slate-600">
                        {faixa.ordem}
                      </td>
                      <td className="py-3 px-4 text-right">
                        <button
                          type="button"
                          onClick={() => handleExcluirFaixa(faixa.id)}
                          className="min-h-[36px] px-2.5 py-1 rounded-md text-xs font-medium text-red-700 hover:bg-red-50 inline-flex items-center gap-1 cursor-pointer"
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
            className="bg-white border border-slate-200 rounded-xl p-5 sm:p-6 space-y-4"
          >
            <h2 className="text-base font-bold text-slate-900">
              Nova Oferta de Disciplina
            </h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
              <div>
                <label htmlFor="oferta-curso" className="block text-xs font-medium text-slate-700 mb-1">
                  Curso
                </label>
                <select
                  id="oferta-curso"
                  name="cursoId"
                  value={ofertaForm.cursoId}
                  onChange={handleAlterarOfertaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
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
                <label htmlFor="oferta-periodo" className="block text-xs font-medium text-slate-700 mb-1">
                  Período letivo
                </label>
                <select
                  id="oferta-periodo"
                  name="periodoLetivoId"
                  value={ofertaForm.periodoLetivoId}
                  onChange={handleAlterarOfertaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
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
                <label htmlFor="oferta-disciplina" className="block text-xs font-medium text-slate-700 mb-1">
                  Disciplina
                </label>
                <select
                  id="oferta-disciplina"
                  name="disciplinaId"
                  value={ofertaForm.disciplinaId}
                  onChange={handleAlterarOfertaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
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
                <label htmlFor="oferta-docente" className="block text-xs font-medium text-slate-700 mb-1">
                  Docente responsável
                </label>
                <select
                  id="oferta-docente"
                  name="docenteResponsavelId"
                  value={ofertaForm.docenteResponsavelId}
                  onChange={handleAlterarOfertaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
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
                <label htmlFor="oferta-diario" className="block text-xs font-medium text-slate-700 mb-1">
                  Diário SUAP
                </label>
                <input
                  id="oferta-diario"
                  name="diarioSuap"
                  type="text"
                  value={ofertaForm.diarioSuap}
                  onChange={handleAlterarOfertaCampo}
                  placeholder="Ex.: ADS-2026-1-PRG04"
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 font-mono text-sm bg-white"
                />
              </div>

              <div>
                <label htmlFor="oferta-turma" className="block text-xs font-medium text-slate-700 mb-1">
                  Turma base (opcional)
                </label>
                <select
                  id="oferta-turma"
                  name="turmaBaseId"
                  value={ofertaForm.turmaBaseId}
                  onChange={handleAlterarOfertaCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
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
                <label htmlFor="oferta-sala" className="block text-xs font-medium text-slate-700 mb-1">
                  Sala padrão
                </label>
                <input
                  id="oferta-sala"
                  name="salaPadrao"
                  type="text"
                  value={ofertaForm.salaPadrao}
                  onChange={handleAlterarOfertaCampo}
                  placeholder="Ex.: Lab Info 02"
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
                />
              </div>

              <div className="flex items-end">
                <button
                  type="submit"
                  disabled={enviando}
                  className="w-full min-h-[42px] px-4 py-2 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] disabled:opacity-60 text-white text-sm font-semibold inline-flex items-center justify-center gap-2 whitespace-nowrap cursor-pointer"
                >
                  <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
                  <span>Salvar oferta</span>
                </button>
              </div>
            </div>
          </form>

          <div className="bg-white border border-slate-200 rounded-xl overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 text-xs font-semibold text-slate-600">
                  <th className="py-3 px-4">Diário SUAP</th>
                  <th className="py-3 px-4">Sala</th>
                  <th className="py-3 px-4">Vagas</th>
                  <th className="py-3 px-4 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {ofertas.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="py-6 px-4 text-center text-slate-500">
                      Nenhuma oferta de disciplina cadastrada.
                    </td>
                  </tr>
                ) : (
                  ofertas.map((oferta) => (
                    <tr key={oferta.id} className="hover:bg-slate-50">
                      <td className="py-3 px-4 font-mono font-semibold text-slate-900">
                        {oferta.diario_suap}
                      </td>
                      <td className="py-3 px-4 text-slate-600">
                        {oferta.sala_padrao || "—"}
                      </td>
                      <td className="py-3 px-4 font-mono tabular-nums text-slate-600">
                        {oferta.vagas_totais ?? 40}
                      </td>
                      <td className="py-3 px-4 text-right">
                        <div className="inline-flex items-center gap-2">
                          <button
                            type="button"
                            disabled={gerandoOfertaId === oferta.id}
                            onClick={() => handleGerarSessoesOferta(oferta.id)}
                            className="min-h-[36px] px-3 py-1 rounded-md border border-[#1B5E3A]/40 text-xs font-semibold text-[#1B5E3A] hover:bg-[#EEF5F1] disabled:opacity-60 inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
                          >
                            <CalendarPlus className="w-3.5 h-3.5" aria-hidden="true" />
                            <span>
                              {gerandoOfertaId === oferta.id
                                ? "Gerando..."
                                : "Gerar sessões"}
                            </span>
                          </button>
                          <button
                            type="button"
                            onClick={() => handleExcluirOferta(oferta.id)}
                            className="min-h-[36px] px-2.5 py-1 rounded-md text-xs font-medium text-red-700 hover:bg-red-50 inline-flex items-center gap-1 cursor-pointer"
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
            className="bg-white border border-slate-200 rounded-xl p-5 sm:p-6 space-y-4"
          >
            <div>
              <h2 className="text-base font-bold text-slate-900">
                Registrar Mandato do Diretório Acadêmico (DA)
              </h2>
              <p className="text-xs text-slate-600">
                Concede permissão temporária vinculada ao perfil estudantil existente,
                com expiração automática na data de término (sem conta duplicada).
              </p>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
              <div>
                <label htmlFor="mandato-estudante" className="block text-xs font-medium text-slate-700 mb-1">
                  Perfil estudantil
                </label>
                <select
                  id="mandato-estudante"
                  name="perfilEstudanteId"
                  value={mandatoForm.perfilEstudanteId}
                  onChange={handleAlterarMandatoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
                >
                  <option value="">Selecione...</option>
                  {estudantes.map((e) => (
                    <option key={e.id} value={e.id}>
                      Matrícula {e.matriculaSuap} (ID #{e.id})
                    </option>
                  ))}
                </select>
                {errosCampos.perfilEstudanteId && (
                  <p className="mt-1 text-xs text-red-700">
                    {errosCampos.perfilEstudanteId}
                  </p>
                )}
              </div>

              <div>
                <label htmlFor="mandato-curso" className="block text-xs font-medium text-slate-700 mb-1">
                  Curso representado
                </label>
                <select
                  id="mandato-curso"
                  name="cursoId"
                  value={mandatoForm.cursoId}
                  onChange={handleAlterarMandatoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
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
                <label htmlFor="mandato-gestao" className="block text-xs font-medium text-slate-700 mb-1">
                  Nome da gestão
                </label>
                <input
                  id="mandato-gestao"
                  name="nomeGestao"
                  type="text"
                  value={mandatoForm.nomeGestao}
                  onChange={handleAlterarMandatoCampo}
                  placeholder="Ex.: Gestão Integra ADS 2026"
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
                />
              </div>

              <div>
                <label htmlFor="mandato-cargo" className="block text-xs font-medium text-slate-700 mb-1">
                  Cargo
                </label>
                <input
                  id="mandato-cargo"
                  name="cargo"
                  type="text"
                  value={mandatoForm.cargo}
                  onChange={handleAlterarMandatoCampo}
                  placeholder="Ex.: Coordenação Acadêmica"
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
                />
              </div>

              <div>
                <label htmlFor="mandato-inicio" className="block text-xs font-medium text-slate-700 mb-1">
                  Data de início
                </label>
                <input
                  id="mandato-inicio"
                  name="dataInicio"
                  type="date"
                  value={mandatoForm.dataInicio}
                  onChange={handleAlterarMandatoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 font-mono tabular-nums text-sm bg-white"
                />
              </div>

              <div>
                <label htmlFor="mandato-fim" className="block text-xs font-medium text-slate-700 mb-1">
                  Data de término
                </label>
                <input
                  id="mandato-fim"
                  name="dataFim"
                  type="date"
                  value={mandatoForm.dataFim}
                  onChange={handleAlterarMandatoCampo}
                  className="w-full min-h-[42px] px-3 py-2 rounded-lg border border-slate-300 font-mono tabular-nums text-sm bg-white"
                />
              </div>
            </div>

            <div className="flex justify-end">
              <button
                type="submit"
                disabled={enviando}
                className="min-h-[42px] px-4 py-2 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] disabled:opacity-60 text-white text-sm font-semibold inline-flex items-center gap-2 whitespace-nowrap cursor-pointer"
              >
                <Plus className="w-4 h-4 shrink-0" aria-hidden="true" />
                <span>Registrar mandato</span>
              </button>
            </div>
          </form>

          <div className="bg-white border border-slate-200 rounded-xl overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 text-xs font-semibold text-slate-600">
                  <th className="py-3 px-4">Gestão</th>
                  <th className="py-3 px-4">Cargo</th>
                  <th className="py-3 px-4">Vigência</th>
                  <th className="py-3 px-4">Situação</th>
                  <th className="py-3 px-4 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {mandatos.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="py-6 px-4 text-center text-slate-500">
                      Nenhum mandato do DA registrado.
                    </td>
                  </tr>
                ) : (
                  mandatos.map((mandato) => (
                    <tr key={mandato.id} className="hover:bg-slate-50">
                      <td className="py-3 px-4 font-semibold text-slate-900">
                        {mandato.nomeGestao}
                      </td>
                      <td className="py-3 px-4 text-slate-700">{mandato.cargo}</td>
                      <td className="py-3 px-4 font-mono tabular-nums text-slate-600">
                        {mandato.dataInicio} até {mandato.dataFim}
                      </td>
                      <td className="py-3 px-4">
                        <span
                          className={`text-xs font-semibold ${
                            mandato.vigente ? "text-[#1B5E3A]" : "text-slate-500"
                          }`}
                        >
                          {mandato.vigente ? "Vigente" : "Expirado / Inativo"}
                        </span>
                      </td>
                      <td className="py-3 px-4 text-right">
                        <button
                          type="button"
                          onClick={() => handleExcluirMandato(mandato.id)}
                          className="min-h-[36px] px-2.5 py-1 rounded-md text-xs font-medium text-red-700 hover:bg-red-50 inline-flex items-center gap-1 cursor-pointer"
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
            className="bg-white border border-slate-200 rounded-xl p-5 sm:p-6 space-y-5"
          >
            <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-3">
              <div>
                <h2 className="text-base font-bold text-slate-900">
                  Importação Transacional de Matrículas (CSV SUAP)
                </h2>
                <p className="mt-1 text-xs sm:text-sm text-slate-600">
                  Envie um arquivo <span className="font-mono">.csv</span> (até 2 MB) ou
                  cole os registros no formato{" "}
                  <span className="font-mono text-slate-800">
                    diario_suap,matricula_suap,nome,email
                  </span>
                  . Em caso de erro em qualquer linha, o lote inteiro sofre rollback.
                </p>
              </div>
              <button
                type="button"
                onClick={handleInserirExemploCsv}
                className="min-h-[38px] px-3 py-1.5 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 whitespace-nowrap shrink-0 cursor-pointer"
              >
                Inserir modelo CSV
              </button>
            </div>

            <div>
              <label
                htmlFor="csv-arquivo-matriculas"
                className="block text-xs font-medium text-slate-700 mb-1.5"
              >
                Arquivo CSV (UTF-8)
              </label>
              <div className="flex flex-col sm:flex-row sm:items-center gap-3">
                <input
                  id="csv-arquivo-matriculas"
                  type="file"
                  accept=".csv,text/csv"
                  onChange={handleSelecionarArquivoCsv}
                  className="block w-full text-sm text-slate-700 file:mr-3 file:py-2 file:px-4 file:rounded-lg file:border-0 file:text-xs file:font-semibold file:bg-[#EEF5F1] file:text-[#1B5E3A] hover:file:bg-[#dcebe2] cursor-pointer"
                />
                {arquivoCsv && (
                  <span className="text-xs font-mono text-slate-600 whitespace-nowrap">
                    {arquivoCsv.name} ({Math.ceil(arquivoCsv.size / 1024)} KB)
                  </span>
                )}
              </div>
            </div>

            <div>
              <label
                htmlFor="csv-conteudo-texto"
                className="block text-xs font-medium text-slate-700 mb-1.5"
              >
                Ou cole o conteúdo CSV diretamente
              </label>
              <textarea
                id="csv-conteudo-texto"
                rows={6}
                value={csvTexto}
                onChange={handleAlterarCsvTexto}
                placeholder={EXEMPLO_CSV}
                className="w-full p-3.5 rounded-lg border border-slate-300 font-mono text-xs sm:text-sm text-slate-900 bg-white focus:outline-none focus:border-[#1B5E3A] focus:ring-2 focus:ring-[#1B5E3A]/20"
              />
            </div>

            <div className="flex justify-end">
              <button
                type="submit"
                disabled={enviando}
                className="min-h-[44px] px-5 py-2.5 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] disabled:opacity-60 text-white text-sm font-semibold inline-flex items-center gap-2 whitespace-nowrap cursor-pointer"
              >
                <Upload className="w-4 h-4 shrink-0" aria-hidden="true" />
                <span>{enviando ? "Importando lote..." : "Importar lote CSV"}</span>
              </button>
            </div>
          </form>

          {resumoImportacao && (
            <div className="bg-white border border-slate-200 rounded-xl p-5 sm:p-6">
              <div className="flex items-center gap-2 mb-4">
                <FileSpreadsheet
                  className="w-5 h-5 text-[#1B5E3A]"
                  aria-hidden="true"
                />
                <h3 className="text-base font-bold text-slate-900">
                  Resumo da Importação
                </h3>
              </div>
              <div className="grid grid-cols-2 sm:grid-cols-5 gap-4">
                <div>
                  <p className="text-xs text-slate-500">Linhas lidas</p>
                  <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-slate-900">
                    {resumoImportacao.total_linhas_processadas ?? 0}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-slate-500">Matrículas criadas</p>
                  <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-[#1B5E3A]">
                    {resumoImportacao.total_matriculas_criadas ?? 0}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-slate-500">Já existentes</p>
                  <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-slate-700">
                    {resumoImportacao.total_matriculas_ja_existentes ?? 0}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-slate-500">Contas criadas</p>
                  <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-slate-900">
                    {resumoImportacao.total_usuarios_provisionados ?? 0}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-slate-500">Perfis criados</p>
                  <p className="mt-0.5 text-xl font-bold font-mono tabular-nums text-slate-900">
                    {resumoImportacao.total_perfis_estudante_provisionados ?? 0}
                  </p>
                </div>
              </div>
            </div>
          )}
        </div>
      )}
    </section>
  );
}
