import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  BookOpen,
  Bus,
  CheckCircle2,
  Clock,
  ExternalLink,
  FileText,
  Loader2,
  MapPin,
  Plus,
  RefreshCw,
  Send,
  Trash2,
  Users,
} from "lucide-react";
import {
  listarAlunosOfertaDocente,
  listarCursos,
  listarDisciplinas,
  listarMateriaisOfertaDocente,
  listarMinhasOfertasDisciplina,
  listarOfertasDisciplina,
  publicarMaterialOfertaDocente,
  removerMaterialDocente,
} from "../services/api.js";

const TIPOS_MATERIAL_OPCOES = [
  { valor: "SLIDE", rotulo: "Slides" },
  { valor: "MATERIAL_APOIO", rotulo: "Apostila / Material de Apoio" },
  { valor: "LISTA_EXERCICIO", rotulo: "Lista de Exercícios" },
  { valor: "ATIVIDADE", rotulo: "Atividade" },
  { valor: "AVISO", rotulo: "Aviso" },
  { valor: "PLANO_ENSINO", rotulo: "Plano de Ensino" },
  { valor: "EMENTA", rotulo: "Ementa" },
];

const ROTULOS_TIPO_MATERIAL = TIPOS_MATERIAL_OPCOES.reduce((acc, item) => {
  acc[item.valor] = item.rotulo;
  return acc;
}, {});

function extrairLista(resposta) {
  if (Array.isArray(resposta)) {
    return resposta;
  }
  if (Array.isArray(resposta?.content)) {
    return resposta.content;
  }
  return [];
}

function obterDataHojeIso() {
  const agora = new Date();
  const ano = agora.getFullYear();
  const mes = String(agora.getMonth() + 1).padStart(2, "0");
  const dia = String(agora.getDate()).padStart(2, "0");
  return `${ano}-${mes}-${dia}`;
}

function formatarHoraCurta(valor) {
  if (!valor) {
    return "--:--";
  }
  return String(valor).slice(0, 5);
}

function formatarDataHoraBr(valor) {
  if (!valor) {
    return "Recém-publicado";
  }
  const data = new Date(valor);
  if (Number.isNaN(data.getTime())) {
    return String(valor).slice(0, 10);
  }
  return new Intl.DateTimeFormat("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(data);
}

function sanitizarUrlHttp(url) {
  const texto = String(url || "").trim();
  if (!texto) {
    return "";
  }
  try {
    const parsed = new URL(texto);
    if (parsed.protocol === "http:" || parsed.protocol === "https:") {
      return parsed.toString();
    }
    return "";
  } catch {
    return "";
  }
}

/**
 * Painel exclusivo do perfil DOCENTE para gestão de Turmas & Materiais:
 * - Seleção restrita às ofertas ativas do professor autenticado;
 * - Publicação e remoção de materiais didáticos (indexados na base de estudos da turma);
 * - Consulta de estudantes matriculados e horários de deslocamento por turma.
 */
export default function GestaoTurmasMateriaisDocente() {
  const [carregandoOfertas, setCarregandoOfertas] = useState(true);
  const [erroOfertas, setErroOfertas] = useState("");
  const [ofertas, setOfertas] = useState([]);
  const [disciplinas, setDisciplinas] = useState([]);
  const [cursos, setCursos] = useState([]);
  const [ofertaSelecionadaId, setOfertaSelecionadaId] = useState("");

  // Materiais da turma selecionada
  const [materiais, setMateriais] = useState([]);
  const [carregandoMateriais, setCarregandoMateriais] = useState(false);
  const [erroMateriais, setErroMateriais] = useState("");
  const [confirmandoExclusaoId, setConfirmandoExclusaoId] = useState(null);
  const [excluindoMaterialId, setExcluindoMaterialId] = useState(null);

  // Formulário de publicação de material
  const [tituloMaterial, setTituloMaterial] = useState("");
  const [tipoMaterial, setTipoMaterial] = useState("SLIDE");
  const [urlOriginal, setUrlOriginal] = useState("");
  const [conteudoExtraido, setConteudoExtraido] = useState("");
  const [publicandoMaterial, setPublicandoMaterial] = useState(false);
  const [errosCamposForm, setErrosCamposForm] = useState({});
  const [erroForm, setErroForm] = useState("");
  const [avisoSucesso, setAvisoSucesso] = useState("");

  // Estudantes matriculados e deslocamento da turma selecionada
  const [dataReferenciaAlunos, setDataReferenciaAlunos] = useState(obterDataHojeIso);
  const [dadosAlunosOferta, setDadosAlunosOferta] = useState(null);
  const [carregandoAlunos, setCarregandoAlunos] = useState(false);
  const [erroAlunos, setErroAlunos] = useState("");

  const carregarTurmasDocente = useCallback(async () => {
    setCarregandoOfertas(true);
    setErroOfertas("");
    try {
      const [ofertasResp, disciplinasResp, cursosResp] = await Promise.all([
        listarMinhasOfertasDisciplina().catch(() =>
          listarOfertasDisciplina({ size: 100 })
        ),
        listarDisciplinas({ size: 100 }),
        listarCursos({ size: 50 }),
      ]);

      const listaOfertas = extrairLista(ofertasResp);
      setOfertas(listaOfertas);
      setDisciplinas(extrairLista(disciplinasResp));
      setCursos(extrairLista(cursosResp));

      setOfertaSelecionadaId((atual) => {
        if (atual && listaOfertas.some((o) => String(o.id) === String(atual))) {
          return atual;
        }
        return listaOfertas[0]?.id ? String(listaOfertas[0].id) : "";
      });
    } catch (erro) {
      setErroOfertas(
        erro?.message || "Não foi possível carregar as suas turmas ativas."
      );
    } finally {
      setCarregandoOfertas(false);
    }
  }, []);

  useEffect(() => {
    carregarTurmasDocente();
  }, [carregarTurmasDocente]);

  const mapaDisciplinas = useMemo(() => {
    const mapa = new Map();
    disciplinas.forEach((d) => mapa.set(d.id, d));
    return mapa;
  }, [disciplinas]);

  const mapaCursos = useMemo(() => {
    const mapa = new Map();
    cursos.forEach((c) => mapa.set(c.id, c));
    return mapa;
  }, [cursos]);

  const ofertasEnriquecidas = useMemo(() => {
    return ofertas.map((oferta) => {
      const disciplina = mapaDisciplinas.get(oferta.disciplina_id);
      const curso = mapaCursos.get(oferta.curso_id);
      const siglaDisciplina = disciplina?.sigla || oferta.codigo_oferta || `Oferta #${oferta.id}`;
      const nomeDisciplina = disciplina?.nome || "Disciplina vinculada";
      return {
        ...oferta,
        siglaDisciplina,
        nomeDisciplina,
        rotuloCompleto: `${siglaDisciplina} — ${nomeDisciplina}`,
        cursoSigla: curso?.sigla || "",
        cursoNome: curso?.nome || "",
      };
    });
  }, [ofertas, mapaDisciplinas, mapaCursos]);

  const ofertaSelecionada = useMemo(() => {
    return (
      ofertasEnriquecidas.find(
        (item) => String(item.id) === String(ofertaSelecionadaId)
      ) || null
    );
  }, [ofertasEnriquecidas, ofertaSelecionadaId]);

  const carregarMateriaisDaTurma = useCallback(async (ofertaId) => {
    if (!ofertaId) {
      setMateriais([]);
      return;
    }
    setCarregandoMateriais(true);
    setErroMateriais("");
    try {
      const lista = await listarMateriaisOfertaDocente(ofertaId);
      setMateriais(extrairLista(lista));
    } catch (erro) {
      setErroMateriais(
        erro?.message || "Não foi possível carregar os materiais publicados nesta turma."
      );
    } finally {
      setCarregandoMateriais(false);
    }
  }, []);

  const carregarAlunosDaTurma = useCallback(async (ofertaId, dataRef) => {
    if (!ofertaId) {
      setDadosAlunosOferta(null);
      return;
    }
    setCarregandoAlunos(true);
    setErroAlunos("");
    try {
      const resposta = await listarAlunosOfertaDocente(ofertaId, dataRef);
      setDadosAlunosOferta(resposta || null);
    } catch (erro) {
      setErroAlunos(
        erro?.message ||
          "Não foi possível carregar os estudantes matriculados nesta turma."
      );
    } finally {
      setCarregandoAlunos(false);
    }
  }, []);

  useEffect(() => {
    if (!ofertaSelecionadaId) {
      setMateriais([]);
      setDadosAlunosOferta(null);
      return;
    }
    setConfirmandoExclusaoId(null);
    carregarMateriaisDaTurma(ofertaSelecionadaId);
    carregarAlunosDaTurma(ofertaSelecionadaId, dataReferenciaAlunos);
  }, [
    ofertaSelecionadaId,
    dataReferenciaAlunos,
    carregarMateriaisDaTurma,
    carregarAlunosDaTurma,
  ]);

  function handleSelecionarOferta(novaOfertaId) {
    setOfertaSelecionadaId(String(novaOfertaId));
    setAvisoSucesso("");
    setErroForm("");
    setErrosCamposForm({});
  }

  function handleAtualizarTurmaAtual() {
    if (!ofertaSelecionadaId) {
      carregarTurmasDocente();
      return;
    }
    setAvisoSucesso("");
    carregarMateriaisDaTurma(ofertaSelecionadaId);
    carregarAlunosDaTurma(ofertaSelecionadaId, dataReferenciaAlunos);
  }

  async function handlePublicarMaterial(event) {
    event.preventDefault();
    if (!ofertaSelecionadaId) {
      setErroForm("Selecione uma turma antes de publicar o material.");
      return;
    }

    const tituloLimpo = tituloMaterial.trim();
    const conteudoLimpo = conteudoExtraido.trim();
    const urlLimpa = urlOriginal.trim();
    const novosErros = {};

    if (!tituloLimpo) {
      novosErros.titulo = "Informe o título do material.";
    }
    if (!conteudoLimpo) {
      novosErros.conteudoExtraido = "Informe o conteúdo ou resumo do material.";
    }
    if (urlLimpa && !sanitizarUrlHttp(urlLimpa)) {
      novosErros.urlOriginal =
        "Informe um link válido iniciando com http:// ou https://.";
    }

    if (Object.keys(novosErros).length > 0) {
      setErrosCamposForm(novosErros);
      setErroForm("Revise os campos destacados antes de publicar.");
      return;
    }

    setPublicandoMaterial(true);
    setErroForm("");
    setErrosCamposForm({});
    setAvisoSucesso("");

    try {
      const payload = {
        titulo: tituloLimpo,
        tipoMaterial,
        conteudoExtraido: conteudoLimpo,
      };
      if (urlLimpa) {
        payload.urlOriginal = urlLimpa;
      }

      await publicarMaterialOfertaDocente(ofertaSelecionadaId, payload);

      setTituloMaterial("");
      setTipoMaterial("SLIDE");
      setUrlOriginal("");
      setConteudoExtraido("");
      setAvisoSucesso(
        "Material publicado com sucesso. O conteúdo já está disponível na base de estudos da turma (Resumo Ancorado e Simulado)."
      );
      await carregarMateriaisDaTurma(ofertaSelecionadaId);
    } catch (erro) {
      if (erro?.fields && typeof erro.fields === "object") {
        setErrosCamposForm(erro.fields);
      }
      setErroForm(
        erro?.message || "Não foi possível publicar o material nesta turma."
      );
    } finally {
      setPublicandoMaterial(false);
    }
  }

  async function handleConfirmarRemocaoMaterial(materialId) {
    setExcluindoMaterialId(materialId);
    setErroMateriais("");
    setAvisoSucesso("");
    try {
      await removerMaterialDocente(materialId);
      setMateriais((anterior) => anterior.filter((item) => item.id !== materialId));
      setConfirmandoExclusaoId(null);
      setAvisoSucesso("Material removido da turma com sucesso.");
    } catch (erro) {
      setErroMateriais(
        erro?.message || "Não foi possível remover o material selecionado."
      );
    } finally {
      setExcluindoMaterialId(null);
    }
  }

  const listaAlunos = Array.isArray(dadosAlunosOferta?.alunos)
    ? dadosAlunosOferta.alunos
    : [];

  return (
    <section
      className="space-y-6"
      aria-label="Gestão de Turmas e Materiais do Docente"
    >
      {/* Seletor superior restrito às ofertas ativas do professor */}
      <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 shadow-[var(--shadow-surface)] space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div>
            <h2 className="text-lg font-bold text-[var(--text-primary)]">
              Minhas Turmas &amp; Materiais
            </h2>
            <p className="text-sm text-[var(--text-secondary)]">
              Publique materiais que alimentam o estudo dos estudantes e consulte os horários de deslocamento de cada turma.
            </p>
          </div>

          <button
            type="button"
            onClick={handleAtualizarTurmaAtual}
            disabled={carregandoOfertas || carregandoMateriais || carregandoAlunos}
            className="min-h-[40px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] disabled:opacity-60 text-sm font-medium text-[var(--text-primary)] inline-flex items-center gap-2 whitespace-nowrap shrink-0 self-start sm:self-auto cursor-pointer transition-colors"
          >
            <RefreshCw
              className={`w-4 h-4 shrink-0 ${
                carregandoOfertas || carregandoMateriais || carregandoAlunos
                  ? "animate-spin"
                  : ""
              }`}
              aria-hidden="true"
            />
            <span>Atualizar</span>
          </button>
        </div>

        {carregandoOfertas ? (
          <div className="flex items-center gap-2 py-2 text-sm text-[var(--text-secondary)]">
            <Loader2 className="w-4 h-4 animate-spin text-[var(--color-primary)]" aria-hidden="true" />
            <span>Carregando suas turmas ativas...</span>
          </div>
        ) : erroOfertas ? (
          <div
            role="alert"
            className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center justify-between gap-3"
          >
            <div className="flex items-center gap-2">
              <AlertCircle className="w-4 h-4 shrink-0 text-[var(--color-danger)]" aria-hidden="true" />
              <span>{erroOfertas}</span>
            </div>
            <button
              type="button"
              onClick={carregarTurmasDocente}
              className="text-xs font-semibold text-[var(--color-danger)] underline whitespace-nowrap shrink-0 cursor-pointer"
            >
              Tentar novamente
            </button>
          </div>
        ) : ofertasEnriquecidas.length === 0 ? (
          <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] p-5 text-sm text-[var(--text-secondary)]">
            Nenhuma oferta de disciplina ativa está vinculada ao seu perfil docente no momento.
          </div>
        ) : (
          <div className="space-y-3">
            <div
              role="tablist"
              aria-label="Selecionar turma do docente"
              className="flex flex-wrap gap-2"
            >
              {ofertasEnriquecidas.map((oferta) => {
                const selecionada = String(oferta.id) === String(ofertaSelecionadaId);
                return (
                  <button
                    key={oferta.id}
                    type="button"
                    role="tab"
                    aria-selected={selecionada}
                    onClick={() => handleSelecionarOferta(oferta.id)}
                    className={`min-h-[42px] px-4 py-2 rounded-xl border text-sm text-left transition-colors cursor-pointer ${
                      selecionada
                        ? "border-[var(--color-primary)] bg-[var(--color-primary)] text-[var(--text-on-primary)] font-semibold"
                        : "border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] text-[var(--text-primary)] hover:bg-[var(--bg-surface-hover)] font-medium"
                    }`}
                  >
                    <span>{oferta.rotuloCompleto}</span>
                    {oferta.cursoSigla && (
                      <span
                        className={`ml-2 text-xs ${
                          selecionada
                            ? "text-[var(--text-on-primary)]/90"
                            : "text-[var(--text-muted)]"
                        }`}
                      >
                        · {oferta.cursoSigla}
                      </span>
                    )}
                  </button>
                );
              })}
            </div>

            {ofertaSelecionada && (
              <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-[var(--text-secondary)] pt-1">
                {ofertaSelecionada.cursoSigla && (
                  <span className="font-semibold text-[var(--color-primary)]">
                    {ofertaSelecionada.cursoSigla}
                    {ofertaSelecionada.cursoNome ? ` — ${ofertaSelecionada.cursoNome}` : ""}
                  </span>
                )}
                {ofertaSelecionada.diario_suap && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span className="font-mono tabular-nums">
                      Diário SUAP {ofertaSelecionada.diario_suap}
                    </span>
                  </>
                )}
                {ofertaSelecionada.sala_padrao && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span>Sala {ofertaSelecionada.sala_padrao}</span>
                  </>
                )}
              </div>
            )}
          </div>
        )}
      </div>

      {avisoSucesso && (
        <div
          role="status"
          className="rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center gap-2.5"
        >
          <CheckCircle2 className="w-4 h-4 shrink-0 text-[var(--color-success)]" aria-hidden="true" />
          <span>{avisoSucesso}</span>
        </div>
      )}

      {ofertaSelecionada && (
        <>
          {/* Grade principal: Publicar Material + Materiais Publicados */}
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
            {/* Formulário Publicar Material de Aula */}
            <div className="lg:col-span-5 bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 shadow-[var(--shadow-surface)]">
              <div className="flex items-center gap-2.5 pb-4 border-b border-[var(--border-subtle)]">
                <Plus className="w-5 h-5 text-[var(--color-primary)] shrink-0" aria-hidden="true" />
                <div>
                  <h3 className="text-base font-bold text-[var(--text-primary)]">
                    Publicar Material de Aula
                  </h3>
                  <p className="text-xs text-[var(--text-muted)]">
                    Turma: {ofertaSelecionada.rotuloCompleto}
                  </p>
                </div>
              </div>

              {erroForm && (
                <div
                  role="alert"
                  className="mt-4 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-3.5 py-2.5 text-xs sm:text-sm text-[var(--text-primary)] flex items-start gap-2"
                >
                  <AlertCircle className="w-4 h-4 shrink-0 text-[var(--color-danger)] mt-0.5" aria-hidden="true" />
                  <span>{erroForm}</span>
                </div>
              )}

              <form onSubmit={handlePublicarMaterial} className="mt-4 space-y-4" noValidate>
                <div>
                  <label
                    htmlFor="docente-material-titulo"
                    className="block text-xs font-semibold text-[var(--text-secondary)] mb-1.5"
                  >
                    Título do material *
                  </label>
                  <input
                    id="docente-material-titulo"
                    type="text"
                    value={tituloMaterial}
                    onChange={(event) => {
                      setTituloMaterial(event.target.value);
                      if (errosCamposForm.titulo) {
                        setErrosCamposForm((prev) => ({ ...prev, titulo: "" }));
                      }
                    }}
                    placeholder="Ex.: Aula 06 — Arquitetura REST e DTOs com Spring Boot"
                    maxLength={255}
                    className="w-full min-h-[42px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)]"
                  />
                  {errosCamposForm.titulo && (
                    <p className="mt-1 text-xs text-[var(--color-danger)]">
                      {errosCamposForm.titulo}
                    </p>
                  )}
                </div>

                <div>
                  <label
                    htmlFor="docente-material-tipo"
                    className="block text-xs font-semibold text-[var(--text-secondary)] mb-1.5"
                  >
                    Tipo de material
                  </label>
                  <select
                    id="docente-material-tipo"
                    value={tipoMaterial}
                    onChange={(event) => setTipoMaterial(event.target.value)}
                    className="w-full min-h-[42px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] focus:border-[var(--color-primary)]"
                  >
                    {TIPOS_MATERIAL_OPCOES.map((opcao) => (
                      <option key={opcao.valor} value={opcao.valor}>
                        {opcao.rotulo}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label
                    htmlFor="docente-material-url"
                    className="block text-xs font-semibold text-[var(--text-secondary)] mb-1.5"
                  >
                    Link do Classroom / Drive (opcional)
                  </label>
                  <input
                    id="docente-material-url"
                    type="url"
                    value={urlOriginal}
                    onChange={(event) => {
                      setUrlOriginal(event.target.value);
                      if (errosCamposForm.urlOriginal || errosCamposForm.url_original) {
                        setErrosCamposForm((prev) => ({
                          ...prev,
                          urlOriginal: "",
                          url_original: "",
                        }));
                      }
                    }}
                    placeholder="https://classroom.google.com/... ou https://drive.google.com/..."
                    maxLength={2048}
                    className="w-full min-h-[42px] px-3.5 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)]"
                  />
                  {(errosCamposForm.urlOriginal || errosCamposForm.url_original) && (
                    <p className="mt-1 text-xs text-[var(--color-danger)]">
                      {errosCamposForm.urlOriginal || errosCamposForm.url_original}
                    </p>
                  )}
                </div>

                <div>
                  <label
                    htmlFor="docente-material-conteudo"
                    className="block text-xs font-semibold text-[var(--text-secondary)] mb-1.5"
                  >
                    Conteúdo / Resumo do material *
                  </label>
                  <textarea
                    id="docente-material-conteudo"
                    rows={6}
                    value={conteudoExtraido}
                    onChange={(event) => {
                      setConteudoExtraido(event.target.value);
                      if (
                        errosCamposForm.conteudoExtraido ||
                        errosCamposForm.conteudo_extraido
                      ) {
                        setErrosCamposForm((prev) => ({
                          ...prev,
                          conteudoExtraido: "",
                          conteudo_extraido: "",
                        }));
                      }
                    }}
                    placeholder="Cole os tópicos principais, conceitos, enunciados ou resumo da aula. Este conteúdo será usado como referência para os estudantes no Resumo Ancorado e Simulado Interativo."
                    className="w-full px-3.5 py-2.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] resize-y"
                  />
                  {(errosCamposForm.conteudoExtraido ||
                    errosCamposForm.conteudo_extraido) && (
                    <p className="mt-1 text-xs text-[var(--color-danger)]">
                      {errosCamposForm.conteudoExtraido ||
                        errosCamposForm.conteudo_extraido}
                    </p>
                  )}
                </div>

                <button
                  type="submit"
                  disabled={publicandoMaterial}
                  className="w-full min-h-[44px] px-4 py-2.5 rounded-xl bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] disabled:opacity-60 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center justify-center gap-2 transition-colors cursor-pointer"
                >
                  {publicandoMaterial ? (
                    <>
                      <Loader2 className="w-4 h-4 animate-spin shrink-0" aria-hidden="true" />
                      <span>Publicando material...</span>
                    </>
                  ) : (
                    <>
                      <Send className="w-4 h-4 shrink-0" aria-hidden="true" />
                      <span>Publicar na turma</span>
                    </>
                  )}
                </button>
              </form>
            </div>

            {/* Lista de Materiais Publicados na Turma */}
            <div className="lg:col-span-7 bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 shadow-[var(--shadow-surface)]">
              <div className="flex items-baseline justify-between gap-3 pb-4 border-b border-[var(--border-subtle)]">
                <div className="flex items-center gap-2.5">
                  <BookOpen
                    className="w-5 h-5 text-[var(--color-primary)] shrink-0"
                    aria-hidden="true"
                  />
                  <div>
                    <h3 className="text-base font-bold text-[var(--text-primary)]">
                      Materiais Publicados na Turma
                    </h3>
                    <p className="text-xs text-[var(--text-muted)]">
                      Disponíveis para consulta e estudo ancorado dos alunos matriculados.
                    </p>
                  </div>
                </div>
                <span className="text-xs font-mono tabular-nums text-[var(--text-muted)] whitespace-nowrap">
                  {materiais.length} {materiais.length === 1 ? "item" : "itens"}
                </span>
              </div>

              {erroMateriais && (
                <div
                  role="alert"
                  className="mt-4 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-3.5 py-2.5 text-xs sm:text-sm text-[var(--text-primary)] flex items-center justify-between gap-3"
                >
                  <span>{erroMateriais}</span>
                  <button
                    type="button"
                    onClick={() => carregarMateriaisDaTurma(ofertaSelecionadaId)}
                    className="text-xs font-semibold text-[var(--color-danger)] underline whitespace-nowrap shrink-0 cursor-pointer"
                  >
                    Recarregar
                  </button>
                </div>
              )}

              {carregandoMateriais ? (
                <div className="py-8 flex items-center justify-center gap-2 text-sm text-[var(--text-secondary)]">
                  <Loader2 className="w-4 h-4 animate-spin text-[var(--color-primary)]" aria-hidden="true" />
                  <span>Carregando materiais publicados...</span>
                </div>
              ) : materiais.length === 0 ? (
                <div className="py-10 text-center space-y-1.5">
                  <FileText
                    className="w-8 h-8 mx-auto text-[var(--text-muted)]"
                    aria-hidden="true"
                  />
                  <p className="text-sm font-medium text-[var(--text-primary)]">
                    Nenhum material publicado nesta turma ainda.
                  </p>
                  <p className="text-xs text-[var(--text-muted)]">
                    Utilize o formulário ao lado para publicar slides, apostilas, listas ou avisos.
                  </p>
                </div>
              ) : (
                <ul className="mt-4 divide-y divide-[var(--border-subtle)]">
                  {materiais.map((material) => {
                    const tipoCodigo =
                      material.tipo_material || material.tipoMaterial || "MATERIAL_APOIO";
                    const tipoRotulo =
                      ROTULOS_TIPO_MATERIAL[tipoCodigo] || tipoCodigo;
                    const conteudo =
                      material.conteudo_extraido ||
                      material.conteudoExtraido ||
                      material.resumo_ia ||
                      material.resumoIa ||
                      "";
                    const urlSegura = sanitizarUrlHttp(
                      material.url_original || material.urlOriginal
                    );
                    const dataPublicacao =
                      material.data_publicacao_origem ||
                      material.dataPublicacaoOrigem ||
                      material.sincronizado_em ||
                      material.sincronizadoEm;
                    const confirmando = confirmandoExclusaoId === material.id;
                    const excluindo = excluindoMaterialId === material.id;

                    return (
                      <li key={material.id} className="py-4 first:pt-1 last:pb-1 space-y-2">
                        <div className="flex items-start justify-between gap-3">
                          <div className="min-w-0 space-y-1">
                            <div className="flex flex-wrap items-center gap-2 text-xs text-[var(--text-muted)]">
                              <span className="font-semibold text-[var(--color-primary)]">
                                {tipoRotulo}
                              </span>
                              <span aria-hidden="true">·</span>
                              <span className="font-mono tabular-nums">
                                {formatarDataHoraBr(dataPublicacao)}
                              </span>
                            </div>
                            <h4 className="text-sm sm:text-base font-semibold text-[var(--text-primary)]">
                              {material.titulo}
                            </h4>
                          </div>

                          <div className="shrink-0 flex items-center gap-1.5">
                            {confirmando ? (
                              <>
                                <button
                                  type="button"
                                  disabled={excluindo}
                                  onClick={() =>
                                    handleConfirmarRemocaoMaterial(material.id)
                                  }
                                  className="min-h-[34px] px-2.5 py-1 rounded-lg bg-[var(--color-danger)] text-white text-xs font-semibold whitespace-nowrap cursor-pointer disabled:opacity-60"
                                >
                                  {excluindo ? "Removendo..." : "Confirmar"}
                                </button>
                                <button
                                  type="button"
                                  disabled={excluindo}
                                  onClick={() => setConfirmandoExclusaoId(null)}
                                  className="min-h-[34px] px-2.5 py-1 rounded-lg border border-[var(--border-subtle)] text-xs font-medium text-[var(--text-secondary)] hover:bg-[var(--bg-surface-hover)] whitespace-nowrap cursor-pointer"
                                >
                                  Cancelar
                                </button>
                              </>
                            ) : (
                              <button
                                type="button"
                                onClick={() => setConfirmandoExclusaoId(material.id)}
                                aria-label={`Remover material ${material.titulo}`}
                                className="min-h-[36px] min-w-[36px] p-2 rounded-lg border border-[var(--border-subtle)] text-[var(--text-muted)] hover:text-[var(--color-danger)] hover:border-[var(--color-danger)] hover:bg-[var(--color-danger-soft)] transition-colors cursor-pointer inline-flex items-center justify-center"
                              >
                                <Trash2 className="w-4 h-4" aria-hidden="true" />
                              </button>
                            )}
                          </div>
                        </div>

                        {conteudo && (
                          <p className="text-xs sm:text-sm text-[var(--text-secondary)] whitespace-pre-line line-clamp-3">
                            {conteudo}
                          </p>
                        )}

                        {urlSegura && (
                          <div className="pt-0.5">
                            <a
                              href={urlSegura}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="inline-flex items-center gap-1.5 text-xs font-semibold text-[var(--color-primary)] hover:underline"
                            >
                              <ExternalLink className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                              <span>Abrir link original no Classroom / Drive</span>
                            </a>
                          </div>
                        )}
                      </li>
                    );
                  })}
                </ul>
              )}
            </div>
          </div>

          {/* Seção Estudantes Matriculados & Horários de Deslocamento */}
          <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6 shadow-[var(--shadow-surface)] space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 pb-4 border-b border-[var(--border-subtle)]">
              <div className="flex items-center gap-2.5">
                <Users
                  className="w-5 h-5 text-[var(--color-primary)] shrink-0"
                  aria-hidden="true"
                />
                <div>
                  <h3 className="text-base font-bold text-[var(--text-primary)]">
                    Estudantes Matriculados &amp; Horários de Deslocamento
                  </h3>
                  <p className="text-xs text-[var(--text-muted)]">
                    Horários de saída de casa, tempo de trajeto e transporte dos estudantes de{" "}
                    {ofertaSelecionada.rotuloCompleto}.
                  </p>
                </div>
              </div>

              <div className="flex items-center gap-2 shrink-0">
                <label
                  htmlFor="docente-data-alunos"
                  className="text-xs font-medium text-[var(--text-muted)] whitespace-nowrap"
                >
                  Referência de Aula Única
                </label>
                <input
                  id="docente-data-alunos"
                  type="date"
                  value={dataReferenciaAlunos}
                  onChange={(event) => setDataReferenciaAlunos(event.target.value)}
                  className="min-h-[38px] px-3 py-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-xs sm:text-sm font-mono tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)]"
                />
              </div>
            </div>

            {dadosAlunosOferta && !carregandoAlunos && !erroAlunos && (
              <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
                <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] px-4 py-3">
                  <p className="text-xs text-[var(--text-muted)]">Matriculados</p>
                  <p className="mt-1 text-xl font-bold font-mono tabular-nums text-[var(--text-primary)]">
                    {dadosAlunosOferta.qtdAlunosTotal ?? listaAlunos.length}
                  </p>
                </div>
                <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] px-4 py-3">
                  <p className="text-xs text-[var(--text-muted)]">Transporte intermunicipal</p>
                  <p className="mt-1 text-xl font-bold font-mono tabular-nums text-[var(--color-primary)]">
                    {dadosAlunosOferta.qtdAlunosDeslocamento ?? 0}
                  </p>
                </div>
                <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] px-4 py-3">
                  <p className="text-xs text-[var(--text-muted)]">Menor saída de casa</p>
                  <p className="mt-1 text-xl font-bold font-mono tabular-nums text-[var(--text-primary)]">
                    {formatarHoraCurta(dadosAlunosOferta.menorHorarioSaida)}
                  </p>
                </div>
                <div className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] px-4 py-3">
                  <p className="text-xs text-[var(--text-muted)]">Aula única na data</p>
                  <p className="mt-1 text-xl font-bold font-mono tabular-nums text-[var(--text-primary)]">
                    {dadosAlunosOferta.qtdAlunosAulaUnica ?? 0}
                  </p>
                </div>
              </div>
            )}

            {erroAlunos ? (
              <div
                role="alert"
                className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center justify-between gap-3"
              >
                <span>{erroAlunos}</span>
                <button
                  type="button"
                  onClick={() =>
                    carregarAlunosDaTurma(ofertaSelecionadaId, dataReferenciaAlunos)
                  }
                  className="text-xs font-semibold text-[var(--color-danger)] underline whitespace-nowrap shrink-0 cursor-pointer"
                >
                  Tentar novamente
                </button>
              </div>
            ) : carregandoAlunos ? (
              <div className="py-8 flex items-center justify-center gap-2 text-sm text-[var(--text-secondary)]">
                <Loader2 className="w-4 h-4 animate-spin text-[var(--color-primary)]" aria-hidden="true" />
                <span>Carregando estudantes matriculados...</span>
              </div>
            ) : listaAlunos.length === 0 ? (
              <div className="py-8 text-center text-sm text-[var(--text-muted)]">
                Nenhum estudante matriculado nesta oferta até o momento.
              </div>
            ) : (
              <div className="rounded-xl border border-[var(--border-subtle)] overflow-x-auto">
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="bg-[var(--bg-surface-muted)] border-b border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-secondary)]">
                      <th className="py-3 px-4">Nome</th>
                      <th className="py-3 px-4">Cidade</th>
                      <th className="py-3 px-4">Saída de casa</th>
                      <th className="py-3 px-4">Tempo de deslocamento</th>
                      <th className="py-3 px-4">Meio de transporte</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--border-subtle)] text-sm">
                    {listaAlunos.map((aluno) => (
                      <tr
                        key={aluno.perfilEstudanteId || aluno.usuarioId || aluno.nome}
                        className="hover:bg-[var(--bg-surface-hover)] transition-colors"
                      >
                        <td className="py-3 px-4 font-medium text-[var(--text-primary)]">
                          <div className="flex flex-wrap items-center gap-2">
                            <span>{aluno.nome || "Estudante"}</span>
                            {aluno.aulaUnicaHoje && (
                              <span className="inline-flex items-center px-2 py-0.5 rounded-md border border-[var(--color-warning)] bg-[var(--color-warning-soft)] text-[11px] font-semibold text-[var(--text-primary)] whitespace-nowrap">
                                Aula única
                              </span>
                            )}
                          </div>
                        </td>
                        <td className="py-3 px-4 text-[var(--text-secondary)] whitespace-nowrap">
                          <span className="inline-flex items-center gap-1.5">
                            <MapPin
                              className="w-3.5 h-3.5 text-[var(--text-muted)] shrink-0"
                              aria-hidden="true"
                            />
                            {aluno.cidadeResidencia || "Não informada"}
                          </span>
                        </td>
                        <td className="py-3 px-4 font-mono tabular-nums font-semibold text-[var(--text-primary)] whitespace-nowrap">
                          <span className="inline-flex items-center gap-1.5">
                            <Clock
                              className="w-3.5 h-3.5 text-[var(--color-primary)] shrink-0"
                              aria-hidden="true"
                            />
                            {formatarHoraCurta(aluno.horarioSaidaCasa)}
                          </span>
                        </td>
                        <td className="py-3 px-4 font-mono tabular-nums text-[var(--text-secondary)] whitespace-nowrap">
                          {aluno.tempoMedioDeslocamentoMin != null
                            ? `${aluno.tempoMedioDeslocamentoMin} min`
                            : "—"}
                        </td>
                        <td className="py-3 px-4 text-[var(--text-secondary)] whitespace-nowrap">
                          <span className="inline-flex items-center gap-1.5">
                            <Bus
                              className="w-3.5 h-3.5 text-[var(--text-muted)] shrink-0"
                              aria-hidden="true"
                            />
                            <span>
                              {aluno.meioTransporte ||
                                (aluno.utilizaTransporteIntermunicipal
                                  ? "Transporte intermunicipal"
                                  : "Deslocamento local")}
                            </span>
                            {aluno.utilizaTransporteIntermunicipal &&
                              aluno.meioTransporte &&
                              !String(aluno.meioTransporte)
                                .toLowerCase()
                                .includes("intermunicipal") && (
                                <span className="text-xs font-semibold text-[var(--color-primary)]">
                                  · Intermunicipal
                                </span>
                              )}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </section>
  );
}
