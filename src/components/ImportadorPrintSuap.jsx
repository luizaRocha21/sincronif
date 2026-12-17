import { useEffect, useState } from "react";
import {
  AlertCircle,
  AlertTriangle,
  CheckCircle2,
  Clock,
  ImageUp,
  Loader2,
  ScanLine,
} from "lucide-react";
import { useAuth } from "./AuthContext.jsx";
import ConfirmDeleteModal from "./ConfirmDeleteModal.jsx";
import {
  sanitizarMensagemErro,
  verificarSessaoExpiradaResposta,
} from "../services/api.js";

const API_BASE_URL = (
  import.meta.env.VITE_API_URL || "http://localhost:8080"
).replace(/\/+$/, "");

const MAX_IMAGEM_BYTES = 10 * 1024 * 1024;

const FAIXAS_NOTURNO_PADRAO = [
  { codigo: "N12", horaInicio: "17:20", horaFim: "18:50", turno: "NOTURNO" },
  { codigo: "N34", horaInicio: "18:50", horaFim: "20:20", turno: "NOTURNO" },
  { codigo: "N56", horaInicio: "20:30", horaFim: "22:00", turno: "NOTURNO" },
];

const DIAS_SEMANA_GRADE = [
  { key: "SEGUNDA", label: "Seg" },
  { key: "TERCA", label: "Ter" },
  { key: "QUARTA", label: "Qua" },
  { key: "QUINTA", label: "Qui" },
  { key: "SEXTA", label: "Sex" },
  { key: "SABADO", label: "Sáb" },
];

function formatarHoraCurta(hora) {
  if (!hora) {
    return "";
  }
  return String(hora).slice(0, 5);
}

function formatarDiaSemanaCurto(diaEnum) {
  const encontrado = DIAS_SEMANA_GRADE.find(
    (d) => d.key === String(diaEnum || "").toUpperCase()
  );
  return encontrado ? encontrado.label : diaEnum || "";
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

export default function ImportadorPrintSuap({
  perfilEstudanteIdInicial = "",
  onConfirmado,
}) {
  const { token, usuario } = useAuth();

  const [faixasCampus, setFaixasCampus] = useState(FAIXAS_NOTURNO_PADRAO);
  const [arquivoImagem, setArquivoImagem] = useState(null);
  const [previewUrl, setPreviewUrl] = useState("");
  const [perfilEstudanteId, setPerfilEstudanteId] = useState(
    perfilEstudanteIdInicial ? String(perfilEstudanteIdInicial) : ""
  );

  const [extraindo, setExtraindo] = useState(false);
  const [confirmando, setConfirmando] = useState(false);
  const [confirmado, setConfirmado] = useState(false);

  const [erroGeral, setErroGeral] = useState("");
  const [errosCampos, setErrosCampos] = useState({});
  const [mensagemSucesso, setMensagemSucesso] = useState("");

  const [resultadoExtracao, setResultadoExtracao] = useState(null);
  const [itensRevisao, setItensRevisao] = useState([]);
  const [modalRemoverMatriculasAberto, setModalRemoverMatriculasAberto] =
    useState(false);

  const ehPerfilAdmin =
    usuario?.papel === "SUPER_ADMIN" || usuario?.papel === "ADMIN_CURSO";

  useEffect(() => {
    let ativo = true;

    async function carregarFaixasCampus() {
      try {
        const headers = { Accept: "application/json" };
        if (token) {
          headers.Authorization = `Bearer ${token}`;
        }
        const response = await fetch(
          `${API_BASE_URL}/faixas-horario/findall?size=50`,
          { method: "GET", headers }
        );
        if (!response.ok) {
          verificarSessaoExpiradaResposta(response);
          return;
        }
        const data = await response.json();
        const lista = Array.isArray(data?.content) ? data.content : [];
        if (ativo && lista.length > 0) {
          const noturnas = lista.filter(
            (f) =>
              String(f.turno || "").toUpperCase() === "NOTURNO" ||
              String(f.codigo || "").toUpperCase().startsWith("N")
          );
          const alvo = noturnas.length > 0 ? noturnas : lista;
          setFaixasCampus(
            alvo.map((f) => ({
              codigo: f.codigo,
              horaInicio: formatarHoraCurta(f.hora_inicio || f.horaInicio),
              horaFim: formatarHoraCurta(f.hora_fim || f.horaFim),
              turno: f.turno || "NOTURNO",
            }))
          );
        }
      } catch {
        // Mantém faixas oficiais 17:20-22:00 do IFBA Irecê como referência visual.
      }
    }

    carregarFaixasCampus();

    return () => {
      ativo = false;
    };
  }, [token]);

  useEffect(() => {
    if (!arquivoImagem) {
      setPreviewUrl("");
      return undefined;
    }
    const urlObjeto = URL.createObjectURL(arquivoImagem);
    setPreviewUrl(urlObjeto);
    return () => {
      URL.revokeObjectURL(urlObjeto);
    };
  }, [arquivoImagem]);

  function handleArquivoChange(event) {
    const selecionado = event.target.files?.[0] || null;
    setErroGeral("");
    setErrosCampos({});
    setConfirmado(false);

    if (!selecionado) {
      setArquivoImagem(null);
      return;
    }
    if (selecionado.size > MAX_IMAGEM_BYTES) {
      setArquivoImagem(null);
      setErrosCampos({
        arquivo: "A imagem do print do SUAP excede o limite de 10 MB.",
      });
      return;
    }
    setArquivoImagem(selecionado);
  }

  function handlePerfilIdChange(event) {
    setPerfilEstudanteId(event.target.value);
  }

  async function handleEnviarPrintSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
    setConfirmado(false);

    if (!arquivoImagem) {
      setErrosCampos({
        arquivo: "Selecione a captura de tela (PNG, JPEG ou WebP) do SUAP.",
      });
      return;
    }

    setExtraindo(true);
    try {
      const formData = new FormData();
      formData.append("arquivo", arquivoImagem);
      if (ehPerfilAdmin && perfilEstudanteId.trim()) {
        formData.append("perfilEstudanteId", perfilEstudanteId.trim());
      }

      const headers = { Accept: "application/json" };
      if (token) {
        headers.Authorization = `Bearer ${token}`;
      }

      const response = await fetch(`${API_BASE_URL}/ia/extrair-print-suap`, {
        method: "POST",
        headers,
        body: formData,
      });

      if (!response.ok) {
        verificarSessaoExpiradaResposta(response);
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }

      const dados = await response.json();
      setResultadoExtracao(dados);
      const listaItens = (Array.isArray(dados.itens) ? dados.itens : []).map(
        (item, index) => ({
          ...item,
          localKey: `${item.matricula_id || item.diario_suap || "item"}-${index}`,
          manterNaGrade: true,
          notificacaoPushAtiva: true,
        })
      );
      setItensRevisao(listaItens);
      if (listaItens.length === 0) {
        setErroGeral(
          "Não foi possível reconhecer disciplinas legíveis nesta imagem. Envie um print mais nítido do quadro de horários do SUAP."
        );
      } else {
        setMensagemSucesso(
          `Print do SUAP processado com ${listaItens.length} disciplina(s) reconhecida(s). Confira os horários corrigidos (17:20–22:00) e confirme sua grade.`
        );
      }
    } catch {
      setErroGeral(
        "Não foi possível enviar a imagem agora. Tente novamente em alguns instantes."
      );
    } finally {
      setExtraindo(false);
    }
  }

  function handleAlternarManterItem(localKey) {
    setItensRevisao((prev) =>
      prev.map((item) =>
        item.localKey === localKey
          ? { ...item, manterNaGrade: !item.manterNaGrade }
          : item
      )
    );
  }

  function handleAlternarPushItem(localKey) {
    setItensRevisao((prev) =>
      prev.map((item) =>
        item.localKey === localKey
          ? { ...item, notificacaoPushAtiva: !item.notificacaoPushAtiva }
          : item
      )
    );
  }

  const itensDesmarcadosComMatricula = itensRevisao.filter(
    (item) => !item.manterNaGrade && item.matricula_id
  );

  async function executarConfirmacaoGrade() {
    if (!resultadoExtracao) {
      return;
    }

    setErroGeral("");
    setErrosCampos({});
    setConfirmando(true);

    const headersJson = {
      "Content-Type": "application/json",
      Accept: "application/json",
    };
    if (token) {
      headersJson.Authorization = `Bearer ${token}`;
    }

    try {
      let removidas = 0;
      let atualizadas = 0;

      for (const item of itensRevisao) {
        if (!item.matricula_id) {
          continue;
        }

        if (!item.manterNaGrade) {
          const respDelete = await fetch(
            `${API_BASE_URL}/matriculas/delete/${item.matricula_id}`,
            {
              method: "DELETE",
              headers: headersJson,
            }
          );
          if (!respDelete.ok) {
            verificarSessaoExpiradaResposta(respDelete);
            const erro = await extrairRespostaErro(respDelete);
            setErroGeral(erro.mensagem);
            setErrosCampos(erro.fields);
            return;
          }
          removidas += 1;
          continue;
        }

        if (
          item.oferta_disciplina_id &&
          resultadoExtracao.perfil_estudante_id &&
          !item.notificacaoPushAtiva
        ) {
          const respPut = await fetch(`${API_BASE_URL}/matriculas/update`, {
            method: "PUT",
            headers: headersJson,
            body: JSON.stringify({
              id: item.matricula_id,
              oferta_disciplina_id: item.oferta_disciplina_id,
              perfil_estudante_id: resultadoExtracao.perfil_estudante_id,
              origem_matricula: item.origem_matricula || "PRINT_SUAP_LOCAL",
              status: "ATIVA",
              total_faltas: 0,
              percentual_frequencia: 100.0,
              notificacao_push_ativa: Boolean(item.notificacaoPushAtiva),
            }),
          });
          if (!respPut.ok) {
            verificarSessaoExpiradaResposta(respPut);
            const erro = await extrairRespostaErro(respPut);
            setErroGeral(erro.mensagem);
            setErrosCampos(erro.fields);
            return;
          }
          atualizadas += 1;
        }
      }

      const mantidos = itensRevisao.filter((item) => item.manterNaGrade);
      setItensRevisao(mantidos);
      setModalRemoverMatriculasAberto(false);
      setConfirmado(true);
      setMensagemSucesso(
        `Grade confirmada com ${mantidos.length} disciplina(s) no horário real 17:20–22:00${
          removidas > 0 ? ` (${removidas} removida(s))` : ""
        }${atualizadas > 0 ? ` · ${atualizadas} preferência(s) atualizada(s)` : ""}.`
      );

      if (typeof onConfirmado === "function") {
        onConfirmado({
          ...resultadoExtracao,
          itens: mantidos,
        });
      }
    } catch {
      setErroGeral(
        "Não foi possível confirmar sua grade agora. Tente novamente em alguns instantes."
      );
    } finally {
      setConfirmando(false);
    }
  }

  function handleConfirmarGradeSubmit(event) {
    event.preventDefault();
    if (!resultadoExtracao) {
      return;
    }
    if (itensDesmarcadosComMatricula.length > 0) {
      setModalRemoverMatriculasAberto(true);
      return;
    }
    executarConfirmacaoGrade();
  }

  const celulasGrade = {};
  const faixasExtrasMap = new Map();
  faixasCampus.forEach((f) => faixasExtrasMap.set(f.codigo, f));

  itensRevisao
    .filter((item) => item.manterNaGrade)
    .forEach((item) => {
      const horarios = Array.isArray(item.horarios_resolvidos)
        ? item.horarios_resolvidos
        : [];
      horarios.forEach((horario) => {
        const codigo = horario.codigo_faixa || "OUTRO";
        if (!faixasExtrasMap.has(codigo)) {
          faixasExtrasMap.set(codigo, {
            codigo,
            horaInicio: formatarHoraCurta(horario.hora_inicio),
            horaFim: formatarHoraCurta(horario.hora_fim),
            turno: horario.turno || "NOTURNO",
          });
        }
        const chave = `${codigo}_${horario.dia_semana}`;
        if (!celulasGrade[chave]) {
          celulasGrade[chave] = [];
        }
        celulasGrade[chave].push({
          disciplina: item.nome_disciplina || item.codigo_disciplina || "Diário",
          codigoDisciplina: item.codigo_disciplina || item.diario_suap || "",
          sala: horario.sala || item.sala || "",
          bruto: horario.horario_bruto_suap || "",
          horaInicio: formatarHoraCurta(horario.hora_inicio),
          horaFim: formatarHoraCurta(horario.hora_fim),
          mesclavel: Boolean(item.mesclavel),
        });
      });
    });

  const linhasGrade = Array.from(faixasExtrasMap.values());

  return (
    <section className="space-y-6">
      <header className="flex flex-col gap-1 border-b border-[var(--border-subtle)] pb-4">
        <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-[var(--color-primary)]">
          <Clock className="h-4 w-4" aria-hidden="true" />
          <span>Horário Real Campus Irecê · 17:20–22:00</span>
        </div>
        <h2 className="text-xl font-bold tracking-tight text-[var(--text-primary)]">
          Importador de Grade por Print do SUAP
        </h2>
        <p className="text-sm text-[var(--text-muted)]">
          Envie o print da sua grade no SUAP para conferir e confirmar seus horários.
        </p>
      </header>

      {erroGeral && (
        <div
          role="alert"
          className="flex items-start gap-3 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)]"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-danger)]" aria-hidden="true" />
          <div className="space-y-1">
            <p className="font-medium">{erroGeral}</p>
            {Object.keys(errosCampos).length > 0 && (
              <ul className="list-disc pl-4 text-xs text-[var(--text-secondary)]">
                {Object.entries(errosCampos).map(([campo, detalhe]) =>
                  detalhe ? (
                    <li key={campo}>
                      <span className="font-mono font-semibold text-[var(--text-primary)]">{campo}:</span>{" "}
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
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-success)]" aria-hidden="true" />
          <p className="font-medium">{mensagemSucesso}</p>
        </div>
      )}

      <form
        onSubmit={handleEnviarPrintSubmit}
        className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]"
      >
        <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="text-base font-semibold text-[var(--text-primary)]">
              1. Enviar Captura de Tela do SUAP
            </h3>
            <p className="text-xs text-[var(--text-muted)]">
              Faixas noturnas de referência:{" "}
              <span className="font-mono tabular-nums text-[var(--text-secondary)]">
                N12 17:20–18:50 · N34 18:50–20:20 · N56 20:30–22:00
              </span>
            </p>
          </div>
          <span className="font-mono text-xs tabular-nums text-[var(--text-muted)]">
            PNG, JPEG ou WebP · Máx. 10 MB
          </span>
        </div>

        <div className="grid grid-cols-1 gap-4 md:grid-cols-12">
          <div className={ehPerfilAdmin ? "md:col-span-8" : "md:col-span-12"}>
            <label
              htmlFor="print-suap-arquivo"
              className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-[var(--text-muted)]"
            >
              Imagem do Quadro de Horários (SUAP)
            </label>
            <label
              htmlFor="print-suap-arquivo"
              className="flex min-h-[48px] cursor-pointer items-center justify-between gap-3 rounded-xl border border-dashed border-[var(--border-strong)] bg-[var(--bg-surface-muted)] px-4 py-2.5 text-sm text-[var(--text-primary)] transition-colors hover:border-[var(--color-primary)] hover:bg-[var(--bg-surface-hover)]"
            >
              <span className="flex items-center gap-2 truncate">
                <ImageUp className="h-4 w-4 shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
                <span className="truncate">
                  {arquivoImagem
                    ? arquivoImagem.name
                    : "Selecionar imagem do print do SUAP..."}
                </span>
              </span>
              {arquivoImagem && (
                <span className="shrink-0 font-mono text-xs tabular-nums text-[var(--text-muted)]">
                  {(arquivoImagem.size / (1024 * 1024)).toFixed(2)} MB
                </span>
              )}
              <input
                id="print-suap-arquivo"
                type="file"
                accept="image/png,image/jpeg,image/webp"
                onChange={handleArquivoChange}
                disabled={extraindo}
                className="sr-only"
              />
            </label>
            {errosCampos.arquivo && (
              <p className="mt-1 text-xs text-[var(--color-danger)]">{errosCampos.arquivo}</p>
            )}
          </div>

          {ehPerfilAdmin && (
            <div className="md:col-span-4">
              <label
                htmlFor="print-perfil-estudante"
                className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-[var(--text-muted)]"
              >
                ID Perfil Estudante (opcional)
              </label>
              <input
                id="print-perfil-estudante"
                type="number"
                min={1}
                value={perfilEstudanteId}
                onChange={handlePerfilIdChange}
                placeholder="Próprio usuário se vazio"
                className="min-h-[48px] w-full rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)]"
              />
            </div>
          )}
        </div>

        {previewUrl && (
          <div className="mt-4 overflow-hidden rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] p-2">
            <img
              src={previewUrl}
              alt="Pré-visualização do print do SUAP selecionado"
              className="max-h-56 w-full rounded object-contain"
            />
          </div>
        )}

        <div className="mt-5 flex justify-end border-t border-[var(--border-subtle)] pt-4">
          <button
            type="submit"
            disabled={extraindo || confirmando}
            className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-5 text-sm font-semibold text-[var(--text-on-primary)] transition-colors hover:bg-[var(--color-primary-hover)] disabled:cursor-not-allowed disabled:opacity-60 cursor-pointer"
          >
            {extraindo ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                <span>Analisando horários do SUAP...</span>
              </>
            ) : (
              <>
                <ScanLine className="h-4 w-4" aria-hidden="true" />
                <span>Extrair e Corrigir Horários</span>
              </>
            )}
          </button>
        </div>
      </form>

      {resultadoExtracao && (
        <form
          onSubmit={handleConfirmarGradeSubmit}
          className="space-y-6 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]"
        >
          <div className="flex flex-wrap items-start justify-between gap-3 border-b border-[var(--border-subtle)] pb-4">
            <div>
              <h3 className="text-base font-semibold text-[var(--text-primary)]">
                2. Prévia Corrigida da Grade (17:20–22:00)
              </h3>
              <p className="mt-0.5 text-xs text-[var(--text-muted)]">
                Matrícula SUAP:{" "}
                <span className="font-mono text-[var(--text-secondary)]">
                  {resultadoExtracao.matricula_suap_estudante || "—"}
                </span>{" "}
                · Período detectado:{" "}
                <span className="font-mono text-[var(--text-secondary)]">
                  {resultadoExtracao.periodo_letivo_detectado || "Atual"}
                </span>
              </p>
            </div>

            <div className="font-mono text-xs tabular-nums text-[var(--text-muted)]">
              {resultadoExtracao.total_diarios_extraidos} diários ·{" "}
              {resultadoExtracao.total_matriculas_oficiais_criadas +
                resultadoExtracao.total_matriculas_oficiais_ja_existentes}{" "}
              oficiais ·{" "}
              {resultadoExtracao.total_matriculas_locais_criadas +
                resultadoExtracao.total_matriculas_locais_mescladas}{" "}
              da grade pessoal
            </div>
          </div>

          {Array.isArray(resultadoExtracao.avisos) &&
            resultadoExtracao.avisos.length > 0 && (
              <div className="flex items-start gap-2.5 rounded-xl border border-[var(--color-warning)] bg-[var(--color-warning-soft)] px-4 py-3 text-xs text-[var(--text-primary)]">
                <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-warning)]" aria-hidden="true" />
                <ul className="list-disc space-y-0.5 pl-4">
                  {resultadoExtracao.avisos.map((aviso, index) => (
                    <li key={`aviso-print-${index}`}>{aviso}</li>
                  ))}
                </ul>
              </div>
            )}

          <div className="overflow-x-auto">
            <table className="w-full min-w-[740px] border-collapse border border-[var(--border-subtle)] text-left text-xs">
              <thead>
                <tr className="bg-[var(--bg-surface-muted)] text-[var(--text-secondary)]">
                  <th className="w-36 border border-[var(--border-subtle)] px-3 py-2.5 font-semibold">
                    Faixa Real
                  </th>
                  {DIAS_SEMANA_GRADE.map((dia) => (
                    <th
                      key={dia.key}
                      className="border border-[var(--border-subtle)] px-3 py-2.5 font-semibold"
                    >
                      {dia.label}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {linhasGrade.map((faixa) => (
                  <tr key={faixa.codigo}>
                    <td className="border border-[var(--border-subtle)] bg-[var(--bg-surface-muted)] px-3 py-3 align-top">
                      <div className="font-mono font-bold text-[var(--color-primary)]">
                        {faixa.codigo}
                      </div>
                      <div className="mt-0.5 font-mono text-[11px] tabular-nums text-[var(--text-secondary)]">
                        {faixa.horaInicio && faixa.horaFim
                          ? `${faixa.horaInicio}–${faixa.horaFim}`
                          : "Horário real"}
                      </div>
                    </td>
                    {DIAS_SEMANA_GRADE.map((dia) => {
                      const entradas =
                        celulasGrade[`${faixa.codigo}_${dia.key}`] || [];
                      return (
                        <td
                          key={`${faixa.codigo}_${dia.key}`}
                          className="border border-[var(--border-subtle)] px-2.5 py-2 align-top"
                        >
                          {entradas.length === 0 ? (
                            <span className="text-[var(--text-muted)]">—</span>
                          ) : (
                            <div className="space-y-2">
                              {entradas.map((entrada, idx) => (
                                <div
                                  key={`${faixa.codigo}-${dia.key}-${idx}`}
                                  className="rounded-lg border border-[var(--border-strong)] bg-[var(--color-sage-soft)] px-2 py-1.5 text-[var(--text-primary)]"
                                >
                                  <p className="font-semibold leading-snug text-[var(--text-primary)]">
                                    {entrada.disciplina}
                                  </p>
                                  <p className="mt-0.5 font-mono text-[11px] tabular-nums text-[var(--text-secondary)]">
                                    {entrada.horaInicio}–{entrada.horaFim}
                                    {entrada.sala ? ` · ${entrada.sala}` : ""}
                                  </p>
                                  {entrada.bruto && (
                                    <p className="font-mono text-[10px] text-[var(--text-muted)]">
                                      SUAP: {entrada.bruto}
                                    </p>
                                  )}
                                </div>
                              ))}
                            </div>
                          )}
                        </td>
                      );
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="space-y-3 border-t border-[var(--border-subtle)] pt-5">
            <h4 className="text-sm font-semibold text-[var(--text-primary)]">
              Diários e Vínculos de Matrícula Extraídos
            </h4>

            {itensRevisao.length === 0 ? (
              <p className="rounded-xl border border-dashed border-[var(--border-subtle)] px-4 py-6 text-center text-sm text-[var(--text-muted)]">
                Nenhum diário encontrado na captura de tela enviada.
              </p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[700px] border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-[var(--border-subtle)] text-xs font-semibold uppercase tracking-wide text-[var(--text-muted)]">
                      <th className="py-2 pr-3">Manter</th>
                      <th className="py-2 pr-3">Disciplina / Diário</th>
                      <th className="py-2 pr-3">Vínculo</th>
                      <th className="py-2 pr-3">Horários Corrigidos</th>
                      <th className="py-2 text-right">Notificações</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--border-subtle)]">
                    {itensRevisao.map((item) => (
                      <tr
                        key={item.localKey}
                        className={item.manterNaGrade ? "" : "opacity-50"}
                      >
                        <td className="py-2.5 pr-3">
                          <input
                            type="checkbox"
                            checked={item.manterNaGrade}
                            onChange={() =>
                              handleAlternarManterItem(item.localKey)
                            }
                            aria-label={`Manter ${item.nome_disciplina}`}
                            className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                          />
                        </td>
                        <td className="py-2.5 pr-3">
                          <p className="font-semibold text-[var(--text-primary)]">
                            {item.nome_disciplina || "Disciplina sem título"}
                          </p>
                          <p className="font-mono text-xs text-[var(--text-muted)]">
                            {item.codigo_disciplina || "—"} · Diário{" "}
                            {item.diario_suap || "—"}
                            {item.docente_detectado
                              ? ` · ${item.docente_detectado}`
                              : ""}
                          </p>
                        </td>
                        <td className="py-2.5 pr-3 text-xs text-[var(--text-secondary)]">
                          <span className="font-semibold text-[var(--color-primary)]">
                            {item.mesclavel
                              ? "Grade pessoal (importada do print)"
                              : "Matrícula Oficial"}
                          </span>
                          {Array.isArray(item.codigos_nao_reconhecidos) &&
                            item.codigos_nao_reconhecidos.length > 0 && (
                              <p className="mt-0.5 font-mono text-[11px] text-[var(--color-warning)]">
                                Não reconhecido:{" "}
                                {item.codigos_nao_reconhecidos.join(", ")}
                              </p>
                            )}
                        </td>
                        <td className="py-2.5 pr-3 font-mono text-xs tabular-nums text-[var(--text-secondary)]">
                          {Array.isArray(item.horarios_resolvidos) &&
                          item.horarios_resolvidos.length > 0
                            ? item.horarios_resolvidos
                                .map(
                                  (h) =>
                                    `${formatarDiaSemanaCurto(h.dia_semana)} ${h.codigo_faixa} (${formatarHoraCurta(
                                      h.hora_inicio
                                    )}–${formatarHoraCurta(h.hora_fim)})`
                                )
                                .join(" · ")
                            : "Sem horário resolvido"}
                        </td>
                        <td className="py-2.5 text-right">
                          <label className="inline-flex items-center gap-1.5 text-xs text-[var(--text-secondary)]">
                            <input
                              type="checkbox"
                              checked={item.notificacaoPushAtiva}
                              disabled={!item.manterNaGrade}
                              onChange={() =>
                                handleAlternarPushItem(item.localKey)
                              }
                              className="h-4 w-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
                            />
                            <span>
                              {item.notificacaoPushAtiva ? "Ativo" : "Mudo"}
                            </span>
                          </label>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--border-subtle)] pt-4">
            <span className="text-xs text-[var(--text-muted)]">
              {confirmado
                ? "Grade confirmada e sincronizada com a tabela de horários reais."
                : "Desmarque qualquer diário incorreto antes de confirmar sua grade."}
            </span>
            <button
              type="submit"
              disabled={confirmando || extraindo}
              className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg bg-[var(--color-primary)] px-5 text-sm font-semibold text-[var(--text-on-primary)] transition-colors hover:bg-[var(--color-primary-hover)] disabled:cursor-not-allowed disabled:opacity-60 cursor-pointer"
            >
              {confirmando ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                  <span>Confirmando...</span>
                </>
              ) : (
                <>
                  <CheckCircle2 className="h-4 w-4" aria-hidden="true" />
                  <span>Confirmar Grade Corrigida</span>
                </>
              )}
            </button>
          </div>
        </form>
      )}

      <ConfirmDeleteModal
        isOpen={modalRemoverMatriculasAberto}
        title="Remover disciplinas desmarcadas"
        message={`Você desmarcou ${itensDesmarcadosComMatricula.length} disciplina(s) da sua grade. Deseja excluí-la(s) das suas matrículas e confirmar o restante?`}
        itemName={itensDesmarcadosComMatricula
          .map(
            (item) =>
              item.nome_disciplina || item.codigo_disciplina || "Disciplina"
          )
          .join(", ")}
        confirmLabel="Excluir e confirmar grade"
        loading={confirmando}
        onConfirm={executarConfirmacaoGrade}
        onCancel={() => setModalRemoverMatriculasAberto(false)}
      />
    </section>
  );
}
