import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  Clock,
  RefreshCw,
  Search,
  Users,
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

function formatarNomeDocenteExibicao(nomeBruto) {
  const limpo = String(nomeBruto || "").trim();
  if (!limpo) {
    return "";
  }
  if (/^prof\.?\s/i.test(limpo)) {
    return limpo;
  }
  return `Prof. ${limpo}`;
}

function formatarRotuloDocente(doc) {
  const nome =
    doc?.docenteNome ||
    doc?.docente_nome ||
    doc?.nomeCompleto ||
    doc?.nome_completo ||
    doc?.nomeExibicao ||
    doc?.nome_exibicao ||
    `Docente #${doc?.id ?? "—"}`;
  return doc?.siape ? `${nome} · SIAPE ${doc.siape}` : nome;
}

function formatarDisciplinaAluno(aluno) {
  const codigo = aluno?.disciplina_codigo || aluno?.disciplinaCodigo || "";
  const nome = aluno?.disciplina_nome || aluno?.disciplinaNome || "";
  if (codigo && nome) {
    return `${codigo} — ${nome}`;
  }
  if (nome || codigo) {
    return nome || codigo;
  }
  return aluno?.oferta_disciplina_docente_id != null
    ? `Oferta #${aluno.oferta_disciplina_docente_id}`
    : "—";
}

function formatarTurmaAluno(aluno) {
  const turmaNome = aluno?.turma_nome || aluno?.turmaNome || "";
  if (turmaNome) {
    return turmaNome;
  }
  const cursoSigla = aluno?.curso_sigla || aluno?.cursoSigla || "";
  if (cursoSigla) {
    return cursoSigla;
  }
  return aluno?.turma_base_id ? `Turma #${aluno.turma_base_id}` : "";
}

/**
 * Modal de Visibilidade Cruzada (RF14): lista filtrada dos estudantes vinculados
 * às turmas/ofertas de um docente impactados por um evento da Camada 2/2B,
 * utilizando projeção minimizada conforme a LGPD (sem cidade, transporte ou NAPNE).
 */
export default function ModalVisibilidadeCruzada({
  aberto = false,
  evento = null,
  eventoId = null,
  docenteId = null,
  token = null,
  onFechar,
}) {
  const { usuario } = useAuth();
  const idEventoResolvido = evento?.id ?? eventoId ?? null;

  const papelUsuario = String(
    usuario?.papelPrincipal || usuario?.papel_principal || ""
  )
    .trim()
    .toUpperCase();
  const ehPerfilDocente = papelUsuario === "DOCENTE";
  const podeSelecionarOutrosDocentes =
    papelUsuario === "ADMIN_CURSO" ||
    papelUsuario === "SUPER_ADMIN" ||
    papelUsuario === "COORDENACAO" ||
    papelUsuario === "ADMIN";

  const perfilDocenteSessaoId =
    usuario?.perfilDocenteId ??
    usuario?.perfil_docente_id ??
    usuario?.docenteId ??
    usuario?.docente_id ??
    null;

  const [docenteSelecionadoId, setDocenteSelecionadoId] = useState(() => {
    if (ehPerfilDocente) {
      return perfilDocenteSessaoId ? String(perfilDocenteSessaoId) : "";
    }
    return docenteId ? String(docenteId) : "";
  });
  const [docentes, setDocentes] = useState([]);
  const [dadosImpacto, setDadosImpacto] = useState(null);
  const [carregando, setCarregando] = useState(false);
  const [erro, setErro] = useState("");

  // Filtros locais
  const [termoBusca, setTermoBusca] = useState("");
  const [filtroSobreposicao, setFiltroSobreposicao] = useState("TODOS");
  const [filtroOfertaId, setFiltroOfertaId] = useState("TODAS");

  useEffect(() => {
    if (ehPerfilDocente) {
      if (perfilDocenteSessaoId) {
        setDocenteSelecionadoId(String(perfilDocenteSessaoId));
      }
      return;
    }
    if (docenteId) {
      setDocenteSelecionadoId(String(docenteId));
    }
  }, [docenteId, ehPerfilDocente, perfilDocenteSessaoId]);

  useEffect(() => {
    if (!aberto) {
      setErro("");
      setFiltroOfertaId("TODAS");
    }
  }, [aberto, idEventoResolvido]);

  // Fechamento acessível via tecla Escape
  useEffect(() => {
    if (!aberto) {
      return undefined;
    }
    function handleKeyDown(event) {
      if (event.key === "Escape" && onFechar) {
        onFechar();
      }
    }
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [aberto, onFechar]);

  // Resolve o docente autenticado (para DOCENTE) ou carrega o seletor de docentes (para COORDENACAO/ADMIN)
  useEffect(() => {
    if (!aberto) {
      return;
    }
    if (!ehPerfilDocente && (docenteId || !podeSelecionarOutrosDocentes)) {
      return;
    }
    if (ehPerfilDocente) {
      if (perfilDocenteSessaoId) {
        setDocenteSelecionadoId(String(perfilDocenteSessaoId));
        return;
      }
      if (docenteSelecionadoId) {
        return;
      }
    }
    let ativo = true;

    async function carregarDocentes() {
      const headers = { Accept: "application/json" };
      const jwt = token || obterTokenAutenticacao();
      if (jwt) {
        headers.Authorization = `Bearer ${jwt}`;
      }
      try {
        const res = await fetch(`${API_BASE_URL}/docentes/findall?size=100`, {
          method: "GET",
          headers,
        });
        if (!res.ok) {
          if (ativo && ehPerfilDocente && !docenteSelecionadoId) {
            setDocenteSelecionadoId(String(usuario?.id || "0"));
          }
          return;
        }
        const data = await res.json();
        const lista = Array.isArray(data?.content) ? data.content : [];
        if (ativo) {
          setDocentes(lista);
          if (ehPerfilDocente) {
            const proprioDocente = usuario?.id
              ? lista.find(
                  (d) =>
                    String(d.usuario_id ?? d.usuarioId ?? "") ===
                    String(usuario.id)
                )
              : null;
            setDocenteSelecionadoId(
              String(proprioDocente?.id || usuario?.id || "0")
            );
          } else if (!docenteSelecionadoId && lista.length > 0) {
            const proprioDocente = usuario?.id
              ? lista.find(
                  (d) =>
                    String(d.usuario_id ?? d.usuarioId ?? "") ===
                    String(usuario.id)
                )
              : null;
            setDocenteSelecionadoId(String((proprioDocente || lista[0]).id));
          }
        }
      } catch {
        if (ativo && ehPerfilDocente && !docenteSelecionadoId) {
          setDocenteSelecionadoId(String(usuario?.id || "0"));
        }
      }
    }

    carregarDocentes();
    return () => {
      ativo = false;
    };
  }, [
    aberto,
    docenteId,
    docenteSelecionadoId,
    ehPerfilDocente,
    perfilDocenteSessaoId,
    podeSelecionarOutrosDocentes,
    token,
    usuario?.id,
  ]);

  const carregarAlunosImpactados = useCallback(async () => {
    if (!aberto || !idEventoResolvido || !docenteSelecionadoId) {
      return;
    }
    setCarregando(true);
    setErro("");

    const headers = { Accept: "application/json" };
    const jwt = token || obterTokenAutenticacao();
    if (jwt) {
      headers.Authorization = `Bearer ${jwt}`;
    }

    try {
      const url = `${API_BASE_URL}/motor-conflito/eventos/${encodeURIComponent(
        idEventoResolvido
      )}/alunos-impactados/docente/${encodeURIComponent(docenteSelecionadoId)}`;

      const resposta = await fetch(url, { method: "GET", headers });
      const data = await resposta.json().catch(() => null);

      if (!resposta.ok) {
        throw new Error(
          sanitizarMensagemErro(data?.error || data?.message, resposta.status)
        );
      }

      setDadosImpacto(data);
    } catch (err) {
      setErro(
        sanitizarMensagemErro(
          err?.message ||
            "Não foi possível carregar a lista de estudantes impactados pelo evento."
        )
      );
      setDadosImpacto(null);
    } finally {
      setCarregando(false);
    }
  }, [aberto, docenteSelecionadoId, idEventoResolvido, token]);

  useEffect(() => {
    if (aberto && idEventoResolvido && docenteSelecionadoId) {
      carregarAlunosImpactados();
    }
  }, [aberto, carregarAlunosImpactados, docenteSelecionadoId, idEventoResolvido]);

  const listaBruta = useMemo(() => {
    return Array.isArray(dadosImpacto?.alunos_impactados)
      ? dadosImpacto.alunos_impactados
      : [];
  }, [dadosImpacto]);

  const ofertasPresentes = useMemo(() => {
    const mapa = new Map();
    listaBruta.forEach((aluno) => {
      if (
        aluno.oferta_disciplina_docente_id !== null &&
        aluno.oferta_disciplina_docente_id !== undefined
      ) {
        const idStr = String(aluno.oferta_disciplina_docente_id);
        if (!mapa.has(idStr)) {
          const discRotulo = formatarDisciplinaAluno(aluno);
          const turmaRotulo = formatarTurmaAluno(aluno);
          mapa.set(idStr, {
            id: idStr,
            rotulo: turmaRotulo ? `${discRotulo} · ${turmaRotulo}` : discRotulo,
          });
        }
      }
    });
    return Array.from(mapa.values());
  }, [listaBruta]);

  const alunosFiltrados = useMemo(() => {
    const busca = termoBusca.trim().toLowerCase();
    return listaBruta.filter((aluno) => {
      if (
        filtroSobreposicao === "MESMO_HORARIO" &&
        !Boolean(aluno.mesmo_horario_evento)
      ) {
        return false;
      }
      if (
        filtroSobreposicao === "MESMO_DIA" &&
        Boolean(aluno.mesmo_horario_evento)
      ) {
        return false;
      }
      if (
        filtroOfertaId !== "TODAS" &&
        String(aluno.oferta_disciplina_docente_id) !== filtroOfertaId
      ) {
        return false;
      }
      if (!busca) {
        return true;
      }
      const texto = [
        aluno.nome_completo,
        aluno.nome_exibicao,
        aluno.matricula_suap,
        aluno.faixa_horario_codigo,
        aluno.disciplina_codigo || aluno.disciplinaCodigo,
        aluno.disciplina_nome || aluno.disciplinaNome,
        aluno.turma_nome || aluno.turmaNome,
      ]
        .filter(Boolean)
        .join(" ")
        .toLowerCase();
      return texto.includes(busca);
    });
  }, [filtroOfertaId, filtroSobreposicao, listaBruta, termoBusca]);

  const proprioDocenteNaLista = useMemo(() => {
    if (!ehPerfilDocente || !usuario?.id || docentes.length === 0) {
      return null;
    }
    return (
      docentes.find(
        (d) => String(d.usuario_id ?? d.usuarioId ?? "") === String(usuario.id)
      ) || null
    );
  }, [docentes, ehPerfilDocente, usuario?.id]);

  function handleAlterarBusca(event) {
    setTermoBusca(event.target.value);
  }

  function handleAlterarDocente(event) {
    setDocenteSelecionadoId(event.target.value);
    setFiltroOfertaId("TODAS");
  }

  function handleAlterarFiltroOferta(event) {
    setFiltroOfertaId(event.target.value);
  }

  function handleCliqueFundo(event) {
    if (event.target === event.currentTarget && onFechar) {
      onFechar();
    }
  }

  if (!aberto) {
    return null;
  }

  const tituloEventoExibicao =
    dadosImpacto?.evento_titulo || evento?.titulo || `Evento #${idEventoResolvido ?? "—"}`;
  const dataEventoExibicao = dadosImpacto?.data_evento || evento?.data_evento || null;
  const abrangenciaImpacto =
    dadosImpacto?.abrangencia_impacto ||
    dadosImpacto?.abrangenciaImpacto ||
    evento?.abrangencia_impacto ||
    evento?.abrangenciaImpacto ||
    "";
  const todosAlunosCampus = Boolean(
    dadosImpacto?.todos_alunos_impactados ??
      dadosImpacto?.todosAlunosImpactados ??
      evento?.todos_alunos_impactados ??
      evento?.todosAlunosImpactados ??
      abrangenciaImpacto === "CAMPUS"
  );

  const nomeDocenteLogadoExibicao =
    dadosImpacto?.docente_nome ||
    dadosImpacto?.docenteNome ||
    proprioDocenteNaLista?.docenteNome ||
    proprioDocenteNaLista?.docente_nome ||
    formatarNomeDocenteExibicao(
      usuario?.nomeCompleto ||
        usuario?.nome_completo ||
        usuario?.nomeExibicao ||
        usuario?.nome_exibicao ||
        usuario?.nome ||
        "Docente autenticado"
    );

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="titulo-modal-visibilidade-cruzada"
      onClick={handleCliqueFundo}
      className="fixed inset-0 z-50 bg-[var(--bg-page)]/80 backdrop-blur-xs flex items-center justify-center p-4"
    >
      <div className="bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl w-full max-w-4xl max-h-[88vh] flex flex-col overflow-hidden shadow-[var(--shadow-popover)]">
        {/* Cabeçalho */}
        <div className="px-5 py-4 border-b border-[var(--border-subtle)] flex items-start justify-between gap-4">
          <div>
            <div className="flex flex-wrap items-center gap-2 text-xs text-[var(--text-muted)]">
              <span className="font-semibold text-[var(--color-primary)]">
                Estudantes Impactados
              </span>
              {dataEventoExibicao && (
                <>
                  <span aria-hidden="true">·</span>
                  <span className="font-mono tabular-nums">
                    {formatarDataBr(dataEventoExibicao)}
                  </span>
                </>
              )}
              <span aria-hidden="true">·</span>
              <span className="font-mono tabular-nums">
                {dadosImpacto?.total_alunos_impactados ?? listaBruta.length} estudante(s)
              </span>
              {todosAlunosCampus && (
                <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border border-[var(--color-warning)] bg-[var(--color-warning-soft)] text-[11px] font-semibold text-[var(--text-primary)] whitespace-nowrap">
                  <Users className="w-3 h-3 text-[var(--color-warning)]" aria-hidden="true" />
                  Impacto: Todos os alunos do campus
                </span>
              )}
            </div>
            <h2
              id="titulo-modal-visibilidade-cruzada"
              className="mt-1 text-lg font-semibold text-[var(--text-primary)]"
            >
              {tituloEventoExibicao}
            </h2>
          </div>

          <button
            type="button"
            onClick={onFechar}
            aria-label="Fechar modal de visibilidade cruzada"
            className="min-h-[40px] min-w-[40px] rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-[var(--text-primary)] inline-flex items-center justify-center shrink-0 cursor-pointer"
          >
            <X className="w-4 h-4" aria-hidden="true" />
          </button>
        </div>

        {/* Corpo com scroll interno */}
        <div className="p-5 space-y-4 overflow-y-auto flex-1">
          {/* Barra de filtros */}
          <div className="flex flex-col md:flex-row md:items-center gap-3">
            {ehPerfilDocente ? (
              <div
                aria-label={`Turmas do docente autenticado: ${nomeDocenteLogadoExibicao}`}
                className="inline-flex min-h-[40px] items-center gap-1.5 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] px-3 py-2 text-xs text-[var(--text-secondary)] whitespace-nowrap shrink-0"
              >
                <span className="font-semibold text-[var(--text-primary)]">
                  Suas turmas
                </span>
                <span aria-hidden="true">·</span>
                <span className="truncate max-w-[230px]">
                  {nomeDocenteLogadoExibicao}
                </span>
              </div>
            ) : (
              !docenteId &&
              podeSelecionarOutrosDocentes &&
              docentes.length > 0 && (
                <select
                  aria-label="Selecionar docente"
                  value={docenteSelecionadoId}
                  onChange={handleAlterarDocente}
                  className="min-h-[40px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)]"
                >
                  {docentes.map((doc) => (
                    <option key={doc.id} value={doc.id}>
                      {formatarRotuloDocente(doc)}
                    </option>
                  ))}
                </select>
              )
            )}

            <div className="relative flex-1">
              <Search
                className="w-4 h-4 text-[var(--text-muted)] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none"
                aria-hidden="true"
              />
              <input
                type="search"
                value={termoBusca}
                onChange={handleAlterarBusca}
                placeholder="Filtrar por nome, disciplina, matrícula ou horário..."
                className="w-full min-h-[40px] pl-9 pr-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)]"
              />
            </div>

            {ofertasPresentes.length > 1 && (
              <select
                aria-label="Filtrar por disciplina"
                value={filtroOfertaId}
                onChange={handleAlterarFiltroOferta}
                className="min-h-[40px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] text-sm text-[var(--text-primary)]"
              >
                <option value="TODAS">Todas as disciplinas</option>
                {ofertasPresentes.map((oferta) => (
                  <option key={oferta.id} value={oferta.id}>
                    {oferta.rotulo}
                  </option>
                ))}
              </select>
            )}

            <div
              role="group"
              aria-label="Filtrar por tipo de impacto"
              className="inline-flex items-center p-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] self-start"
            >
              {[
                { id: "TODOS", rotulo: "Todos" },
                { id: "MESMO_HORARIO", rotulo: "Mesmo horário" },
                { id: "MESMO_DIA", rotulo: "Outro horário" },
              ].map((tab) => (
                <button
                  key={tab.id}
                  type="button"
                  onClick={() => setFiltroSobreposicao(tab.id)}
                  className={`min-h-[34px] px-2.5 py-1 rounded-lg text-xs font-medium whitespace-nowrap cursor-pointer transition-colors ${
                    filtroSobreposicao === tab.id
                      ? "bg-[var(--color-primary)] text-[var(--text-on-primary)] font-semibold"
                      : "text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-surface)]"
                  }`}
                >
                  {tab.rotulo}
                </button>
              ))}
            </div>

            <button
              type="button"
              onClick={carregarAlunosImpactados}
              disabled={carregando}
              className="min-h-[40px] px-3 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-xs font-medium text-[var(--text-primary)] inline-flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
            >
              <RefreshCw
                className={`w-3.5 h-3.5 ${carregando ? "animate-spin" : ""}`}
                aria-hidden="true"
              />
              <span>Atualizar</span>
            </button>
          </div>

          {erro && (
            <div
              role="alert"
              className="rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center justify-between gap-3"
            >
              <div className="flex items-center gap-2">
                <AlertCircle className="w-4 h-4 shrink-0 text-[var(--color-danger)]" aria-hidden="true" />
                <span>{erro}</span>
              </div>
              <button
                type="button"
                onClick={carregarAlunosImpactados}
                className="text-xs font-semibold text-[var(--color-danger)] underline whitespace-nowrap cursor-pointer"
              >
                Tentar novamente
              </button>
            </div>
          )}

          {/* Tabela de estudantes impactados */}
          {carregando ? (
            <div className="border border-[var(--border-subtle)] rounded-xl p-4 space-y-3 animate-pulse">
              {[1, 2, 3, 4].map((idx) => (
                <div key={idx} className="h-9 bg-[var(--bg-surface-muted)] rounded" />
              ))}
            </div>
          ) : !docenteSelecionadoId ? (
            <div className="border border-[var(--border-subtle)] rounded-xl p-8 text-center text-sm text-[var(--text-muted)]">
              Informe ou selecione um perfil docente para listar os estudantes impactados.
            </div>
          ) : alunosFiltrados.length === 0 ? (
            <div className="border border-[var(--border-subtle)] rounded-xl p-8 text-center space-y-1.5">
              <Users className="w-5 h-5 mx-auto text-[var(--text-muted)]" aria-hidden="true" />
              <p className="text-sm font-medium text-[var(--text-primary)]">
                Nenhum estudante impactado encontrado para os filtros aplicados.
              </p>
              <p className="text-xs text-[var(--text-muted)]">
                Ajuste a busca ou limpe o filtro de horário para ver todos os vínculos.
              </p>
            </div>
          ) : (
            <div className="border border-[var(--border-subtle)] rounded-xl overflow-x-auto">
              <table className="w-full text-left border-collapse">
                <thead>
                  <tr className="bg-[var(--bg-surface-muted)] border-b border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-secondary)]">
                    <th className="py-2.5 px-4">Estudante</th>
                    <th className="py-2.5 px-4">Matrícula SUAP</th>
                    <th className="py-2.5 px-4">Oferta / Turma</th>
                    <th className="py-2.5 px-4">Faixa horária</th>
                    <th className="py-2.5 px-4 text-right">Sobreposição</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[var(--border-subtle)] text-sm">
                  {alunosFiltrados.map((aluno) => (
                    <tr
                      key={`${aluno.perfil_estudante_id}-${aluno.sessao_aula_docente_id || "o"}`}
                      className="hover:bg-[var(--bg-surface-hover)]"
                    >
                      <td className="py-2.5 px-4">
                        <p className="font-medium text-[var(--text-primary)]">
                          {aluno.nome_completo || aluno.nome_exibicao || "Estudante"}
                        </p>
                        {aluno.nome_exibicao &&
                          aluno.nome_exibicao !== aluno.nome_completo && (
                            <p className="text-xs text-[var(--text-muted)]">{aluno.nome_exibicao}</p>
                          )}
                      </td>
                      <td className="py-2.5 px-4 font-mono tabular-nums text-xs text-[var(--text-secondary)] whitespace-nowrap">
                        {aluno.matricula_suap || "—"}
                      </td>
                      <td className="py-2.5 px-4">
                        <p className="text-xs font-medium text-[var(--text-primary)]">
                          {formatarDisciplinaAluno(aluno)}
                        </p>
                        {formatarTurmaAluno(aluno) && (
                          <p className="text-[11px] text-[var(--text-muted)]">
                            {formatarTurmaAluno(aluno)}
                          </p>
                        )}
                      </td>
                      <td className="py-2.5 px-4 text-xs font-mono tabular-nums text-[var(--text-secondary)] whitespace-nowrap">
                        <span className="inline-flex items-center gap-1">
                          <Clock className="w-3.5 h-3.5 text-[var(--text-muted)]" aria-hidden="true" />
                          {aluno.faixa_horario_codigo || "No mesmo dia"}
                        </span>
                      </td>
                      <td className="py-2.5 px-4 text-right whitespace-nowrap">
                        <span
                          className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-md border text-[11px] font-semibold text-[var(--text-primary)] ${
                            aluno.mesmo_horario_evento
                              ? "bg-[var(--color-danger-soft)] border-[var(--color-danger)]"
                              : "bg-[var(--color-warning-soft)] border-[var(--color-warning)]"
                          }`}
                        >
                          <span
                            className={`w-1.5 h-1.5 rounded-full ${
                              aluno.mesmo_horario_evento
                                ? "bg-[var(--color-danger)]"
                                : "bg-[var(--color-warning)]"
                            }`}
                            aria-hidden="true"
                          />
                          {aluno.mesmo_horario_evento
                            ? "Mesmo horário"
                            : "Mesmo dia"}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        {/* Rodapé */}
        <div className="px-5 py-3.5 border-t border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] flex items-center justify-between gap-3">
          <span className="text-xs text-[var(--text-muted)] font-mono tabular-nums">
            Exibindo {alunosFiltrados.length} de {listaBruta.length} registro(s)
          </span>
          <button
            type="button"
            onClick={onFechar}
            className="min-h-[40px] px-4 py-2 rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] hover:bg-[var(--bg-surface-hover)] text-sm font-medium text-[var(--text-primary)] cursor-pointer"
          >
            Fechar
          </button>
        </div>
      </div>
    </div>
  );
}
