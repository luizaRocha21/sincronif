import { useEffect, useState } from "react";
import {
  AlertCircle,
  CalendarDays,
  CheckCircle2,
  FileUp,
  Loader2,
  Plus,
  Send,
  Trash2,
  UploadCloud,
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

const MAX_PDF_BYTES = 15 * 1024 * 1024;

const TIPOS_DIA_OPCOES = [
  { value: "FERIADO_NACIONAL", label: "Feriado Nacional", letivoPadrao: false },
  { value: "FERIADO_ESTADUAL", label: "Feriado Estadual", letivoPadrao: false },
  { value: "FERIADO_MUNICIPAL", label: "Feriado Municipal", letivoPadrao: false },
  { value: "PONTO_FACULTATIVO", label: "Ponto Facultativo", letivoPadrao: false },
  { value: "RECESSO_ACADEMICO", label: "Recesso Acadêmico", letivoPadrao: false },
  { value: "CONSELHO_CLASSE", label: "Conselho de Classe", letivoPadrao: false },
  { value: "EVENTO_INSTITUCIONAL", label: "Evento Institucional", letivoPadrao: true },
  { value: "LETIVO", label: "Dia Letivo", letivoPadrao: true },
];

const DIAS_SEMANA_SABADO = [
  { enumValue: "SEGUNDA", numero: 1, label: "Segunda-feira" },
  { enumValue: "TERCA", numero: 2, label: "Terça-feira" },
  { enumValue: "QUARTA", numero: 3, label: "Quarta-feira" },
  { enumValue: "QUINTA", numero: 4, label: "Quinta-feira" },
  { enumValue: "SEXTA", numero: 5, label: "Sexta-feira" },
];

function mapearEnumParaNumeroDia(diaEnum) {
  const encontrado = DIAS_SEMANA_SABADO.find(
    (item) => item.enumValue === String(diaEnum || "").toUpperCase()
  );
  return encontrado ? encontrado.numero : 1;
}

function criarIdLocal() {
  return `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
}

function obterRotuloDiaSemana(diaEnum) {
  const encontrado = DIAS_SEMANA_SABADO.find(
    (item) => item.enumValue === String(diaEnum || "").toUpperCase()
  );
  return encontrado ? encontrado.label : "Segunda-feira";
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

export default function ImportadorCalendarioPdf({ onPublicado }) {
  const { token } = useAuth();

  const [modalidades, setModalidades] = useState([]);
  const [carregandoModalidades, setCarregandoModalidades] = useState(true);
  const [modalidadeId, setModalidadeId] = useState("");
  const [arquivoPdf, setArquivoPdf] = useState(null);

  const [extraindo, setExtraindo] = useState(false);
  const [publicando, setPublicando] = useState(false);
  const [progressoPublicacao, setProgressoPublicacao] = useState("");

  const [erroGeral, setErroGeral] = useState("");
  const [errosCampos, setErrosCampos] = useState({});
  const [mensagemSucesso, setMensagemSucesso] = useState("");

  const [metadadosExtracao, setMetadadosExtracao] = useState(null);
  const [periodo, setPeriodo] = useState({
    codigo: "",
    ano: new Date().getFullYear(),
    semestre: 1,
    data_inicio: "",
    data_fim: "",
    em_andamento: true,
  });
  const [diasEspeciais, setDiasEspeciais] = useState([]);
  const [sabadosLetivos, setSabadosLetivos] = useState([]);
  const [avisosRevisao, setAvisosRevisao] = useState([]);
  const [publicadoComSucesso, setPublicadoComSucesso] = useState(false);
  const [itemParaRemover, setItemParaRemover] = useState(null);

  useEffect(() => {
    let ativo = true;

    async function carregarModalidades() {
      setCarregandoModalidades(true);
      try {
        const headers = { Accept: "application/json" };
        if (token) {
          headers.Authorization = `Bearer ${token}`;
        }
        const response = await fetch(
          `${API_BASE_URL}/modalidades/findall?size=50`,
          { method: "GET", headers }
        );
        if (!response.ok) {
          const erro = await extrairRespostaErro(response);
          if (ativo) {
            setErroGeral(erro.mensagem);
          }
          return;
        }
        const data = await response.json();
        const lista = Array.isArray(data?.content) ? data.content : [];
        if (ativo) {
          setModalidades(lista);
          if (lista.length > 0 && !modalidadeId) {
            setModalidadeId(String(lista[0].id));
          }
        }
      } catch {
        if (ativo) {
          setErroGeral(
            "Não foi possível carregar as modalidades de ensino do Campus Irecê."
          );
        }
      } finally {
        if (ativo) {
          setCarregandoModalidades(false);
        }
      }
    }

    carregarModalidades();

    return () => {
      ativo = false;
    };
  }, [token]);

  function handleModalidadeChange(event) {
    setModalidadeId(event.target.value);
    setErrosCampos((prev) => ({ ...prev, modalidadeId: "" }));
  }

  function handleArquivoChange(event) {
    const selecionado = event.target.files?.[0] || null;
    setErroGeral("");
    setErrosCampos((prev) => ({ ...prev, arquivo: "" }));

    if (!selecionado) {
      setArquivoPdf(null);
      return;
    }
    if (selecionado.size > MAX_PDF_BYTES) {
      setArquivoPdf(null);
      setErrosCampos((prev) => ({
        ...prev,
        arquivo: "O arquivo PDF excede o limite máximo de 15 MB.",
      }));
      return;
    }
    setArquivoPdf(selecionado);
  }

  async function handleExtrairPdfSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");
    setPublicadoComSucesso(false);

    const novosErros = {};
    if (!modalidadeId) {
      novosErros.modalidadeId = "Selecione a modalidade de ensino alvo.";
    }
    if (!arquivoPdf) {
      novosErros.arquivo = "Selecione o PDF oficial do calendário acadêmico.";
    }
    if (Object.keys(novosErros).length > 0) {
      setErrosCampos(novosErros);
      return;
    }

    setExtraindo(true);
    try {
      const formData = new FormData();
      formData.append("arquivo", arquivoPdf);
      formData.append("modalidadeId", String(modalidadeId));

      const headers = { Accept: "application/json" };
      if (token) {
        headers.Authorization = `Bearer ${token}`;
      }

      const response = await fetch(
        `${API_BASE_URL}/ia/extrair-calendario-pdf`,
        {
          method: "POST",
          headers,
          body: formData,
        }
      );

      if (!response.ok) {
        const erro = await extrairRespostaErro(response);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }

      const dados = await response.json();
      setMetadadosExtracao({
        modalidade_id: dados.modalidade_id ?? Number(modalidadeId),
        storage_bucket: dados.storage_bucket || "",
        storage_object_path: dados.storage_object_path || "",
        url_assinada_pdf: dados.url_assinada_pdf || "",
      });

      const periodoExtraido = dados.periodo_letivo || {};
      setPeriodo({
        codigo: periodoExtraido.codigo || "",
        ano: periodoExtraido.ano ?? new Date().getFullYear(),
        semestre: periodoExtraido.semestre ?? 1,
        data_inicio: periodoExtraido.data_inicio || "",
        data_fim: periodoExtraido.data_fim || "",
        em_andamento: true,
      });

      const combinados = [
        ...(Array.isArray(dados.feriados) ? dados.feriados : []),
        ...(Array.isArray(dados.recessos) ? dados.recessos : []),
        ...(Array.isArray(dados.outros_eventos_institucionais)
          ? dados.outros_eventos_institucionais
          : []),
      ].map((item) => ({
        localId: criarIdLocal(),
        data_referencia: item.data_referencia || "",
        tipo_dia: item.tipo_dia || "FERIADO_NACIONAL",
        titulo: item.titulo || "",
        descricao: item.descricao || "",
        eh_dia_letivo: Boolean(item.eh_dia_letivo),
      }));
      setDiasEspeciais(combinados);

      const sabados = (
        Array.isArray(dados.sabados_letivos) ? dados.sabados_letivos : []
      ).map((item) => ({
        localId: criarIdLocal(),
        data_sabado: item.data_sabado || "",
        dia_semana_referencia: item.dia_semana_referencia || "SEGUNDA",
        observacao: item.observacao || "",
      }));
      setSabadosLetivos(sabados);
      setAvisosRevisao(
        Array.isArray(dados.avisos_revisao) ? dados.avisos_revisao : []
      );
      setMensagemSucesso(
        "PDF processado com sucesso. Revise os dados abaixo antes de publicar no Calendário Institucional."
      );
    } catch {
      setErroGeral(
        "Não foi possível enviar o PDF do calendário agora. Tente novamente em alguns instantes."
      );
    } finally {
      setExtraindo(false);
    }
  }

  function handlePeriodoFieldChange(event) {
    const { name, value, type, checked } = event.target;
    setPeriodo((prev) => ({
      ...prev,
      [name]: type === "checkbox" ? checked : value,
    }));
    setErrosCampos((prev) => ({ ...prev, [name]: "" }));
  }

  function handleDiaChange(localId, campo, valor) {
    setDiasEspeciais((prev) =>
      prev.map((item) => {
        if (item.localId !== localId) {
          return item;
        }
        if (campo === "tipo_dia") {
          const opcao = TIPOS_DIA_OPCOES.find((opt) => opt.value === valor);
          return {
            ...item,
            tipo_dia: valor,
            eh_dia_letivo: opcao ? opcao.letivoPadrao : item.eh_dia_letivo,
          };
        }
        return { ...item, [campo]: valor };
      })
    );
  }

  function handleAdicionarDia() {
    setDiasEspeciais((prev) => [
      ...prev,
      {
        localId: criarIdLocal(),
        data_referencia: periodo.data_inicio || "",
        tipo_dia: "FERIADO_NACIONAL",
        titulo: "",
        descricao: "",
        eh_dia_letivo: false,
      },
    ]);
  }

  function handleSabadoChange(localId, campo, valor) {
    setSabadosLetivos((prev) =>
      prev.map((item) =>
        item.localId === localId ? { ...item, [campo]: valor } : item
      )
    );
  }

  function handleAdicionarSabado() {
    setSabadosLetivos((prev) => [
      ...prev,
      {
        localId: criarIdLocal(),
        data_sabado: "",
        dia_semana_referencia: "SEGUNDA",
        observacao: "",
      },
    ]);
  }

  function handleConfirmarRemocaoItem() {
    if (!itemParaRemover) {
      return;
    }
    if (itemParaRemover.tipo === "DIA") {
      setDiasEspeciais((prev) =>
        prev.filter((item) => item.localId !== itemParaRemover.localId)
      );
    } else if (itemParaRemover.tipo === "SABADO") {
      setSabadosLetivos((prev) =>
        prev.filter((item) => item.localId !== itemParaRemover.localId)
      );
    }
    setItemParaRemover(null);
  }

  async function handlePublicarCamada1Submit(event) {
    event.preventDefault();
    setErroGeral("");
    setErrosCampos({});
    setMensagemSucesso("");

    const modalidadeAlvo = Number(
      metadadosExtracao?.modalidade_id || modalidadeId
    );
    const novosErros = {};
    if (!modalidadeAlvo) {
      novosErros.modalidadeId = "A modalidade de ensino é obrigatória.";
    }
    if (!periodo.codigo.trim()) {
      novosErros.codigo = "O código do período letivo é obrigatório.";
    }
    if (!periodo.data_inicio) {
      novosErros.dataInicio = "A data de início é obrigatória.";
    }
    if (!periodo.data_fim) {
      novosErros.dataFim = "A data de término é obrigatória.";
    }
    if (Object.keys(novosErros).length > 0) {
      setErrosCampos(novosErros);
      return;
    }

    setPublicando(true);
    setProgressoPublicacao("Publicando período letivo no Calendário Institucional...");

    const headersJson = {
      "Content-Type": "application/json",
      Accept: "application/json",
    };
    if (token) {
      headersJson.Authorization = `Bearer ${token}`;
    }

    try {
      const payloadPeriodo = {
        modalidadeId: modalidadeAlvo,
        codigo: periodo.codigo.trim(),
        ano: Number(periodo.ano),
        semestre: periodo.semestre ? Number(periodo.semestre) : null,
        dataInicio: periodo.data_inicio,
        dataFim: periodo.data_fim,
        emAndamento: Boolean(periodo.em_andamento),
        ativo: true,
      };

      const respPeriodo = await fetch(`${API_BASE_URL}/periodos-letivos/save`, {
        method: "POST",
        headers: headersJson,
        body: JSON.stringify(payloadPeriodo),
      });

      if (!respPeriodo.ok) {
        const erro = await extrairRespostaErro(respPeriodo);
        setErroGeral(erro.mensagem);
        setErrosCampos(erro.fields);
        return;
      }

      const periodoSalvo = await respPeriodo.json();
      const periodoLetivoId = periodoSalvo.id;

      let diasPublicados = 0;
      const diasValidos = diasEspeciais.filter((d) => d.data_referencia);
      for (const dia of diasValidos) {
        setProgressoPublicacao(
          `Publicando dias especiais (${diasPublicados + 1}/${diasValidos.length})...`
        );
        const respDia = await fetch(
          `${API_BASE_URL}/dias-calendario-base/save`,
          {
            method: "POST",
            headers: headersJson,
            body: JSON.stringify({
              periodoLetivoId,
              modalidadeId: modalidadeAlvo,
              dataReferencia: dia.data_referencia,
              tipoDia: dia.tipo_dia,
              titulo:
                dia.titulo?.trim() ||
                TIPOS_DIA_OPCOES.find((opt) => opt.value === dia.tipo_dia)?.label ||
                "Evento institucional",
              descricao: dia.descricao?.trim() || null,
              ehDiaLetivo: Boolean(dia.eh_dia_letivo),
            }),
          }
        );

        if (!respDia.ok) {
          const erro = await extrairRespostaErro(respDia);
          setErroGeral(
            `Não foi possível publicar o dia ${dia.data_referencia}: ${erro.mensagem}`
          );
          setErrosCampos(erro.fields);
          return;
        }
        diasPublicados += 1;
      }

      let sabadosPublicados = 0;
      const sabadosValidos = sabadosLetivos.filter((s) => s.data_sabado);
      for (const sabado of sabadosValidos) {
        setProgressoPublicacao(
          `Publicando sábados letivos (${sabadosPublicados + 1}/${sabadosValidos.length})...`
        );
        const respDiaSabado = await fetch(
          `${API_BASE_URL}/dias-calendario-base/save`,
          {
            method: "POST",
            headers: headersJson,
            body: JSON.stringify({
              periodoLetivoId,
              modalidadeId: modalidadeAlvo,
              dataReferencia: sabado.data_sabado,
              tipoDia: "SABADO_LETIVO",
              titulo: `Sábado Letivo (Referência ${obterRotuloDiaSemana(
                sabado.dia_semana_referencia
              )})`,
              descricao: sabado.observacao?.trim() || null,
              ehDiaLetivo: true,
            }),
          }
        );

        let diaCalendarioId = null;
        if (respDiaSabado.ok) {
          const diaSalvo = await respDiaSabado.json();
          diaCalendarioId = diaSalvo.id;
        } else {
          verificarSessaoExpiradaResposta(respDiaSabado);
        }

        const respSabado = await fetch(
          `${API_BASE_URL}/sabados-referencia/save`,
          {
            method: "POST",
            headers: headersJson,
            body: JSON.stringify({
              periodoLetivoId,
              modalidadeId: modalidadeAlvo,
              diaCalendarioId,
              dataSabado: sabado.data_sabado,
              diaSemanaSubstituido: mapearEnumParaNumeroDia(
                sabado.dia_semana_referencia
              ),
              observacao: sabado.observacao?.trim() || null,
            }),
          }
        );

        if (!respSabado.ok) {
          const erro = await extrairRespostaErro(respSabado);
          setErroGeral(
            `Erro ao publicar sábado ${sabado.data_sabado}: ${erro.mensagem}`
          );
          setErrosCampos(erro.fields);
          return;
        }
        sabadosPublicados += 1;
      }

      setPublicadoComSucesso(true);
      setMensagemSucesso(
        `Calendário Institucional publicado: período ${periodoSalvo.codigo}, ${diasPublicados} dia(s) especial(is) e ${sabadosPublicados} sábado(s) letivo(s).`
      );
      if (typeof onPublicado === "function") {
        onPublicado({
          periodoLetivo: periodoSalvo,
          diasPublicados,
          sabadosPublicados,
        });
      }
    } catch {
      setErroGeral(
        "Não foi possível publicar o calendário revisado agora. Tente novamente em alguns instantes."
      );
    } finally {
      setPublicando(false);
      setProgressoPublicacao("");
    }
  }

  return (
    <section className="space-y-6">
      <header className="flex flex-col gap-1 border-b border-[var(--border-subtle)] pb-4">
        <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-[var(--color-primary)]">
          <CalendarDays className="h-4 w-4" aria-hidden="true" />
          <span>Calendário Institucional · IFBA Campus Irecê</span>
        </div>
        <h2 className="text-xl font-bold tracking-tight text-[var(--text-primary)]">
          Importador de Calendário Acadêmico em PDF
        </h2>
        <p className="text-sm text-[var(--text-secondary)]">
          Envie o PDF do calendário acadêmico para revisar e publicar as datas.
        </p>
      </header>

      {erroGeral && (
        <div
          role="alert"
          className="flex items-start gap-3 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)]"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-[var(--color-danger)]" aria-hidden="true" />
          <div className="space-y-1">
            <p className="font-semibold">{erroGeral}</p>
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
        onSubmit={handleExtrairPdfSubmit}
        className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]"
      >
        <div className="mb-4 flex items-center justify-between gap-2">
          <div>
            <h3 className="text-base font-semibold text-[var(--text-primary)]">
              1. Envio do PDF Oficial
            </h3>
          </div>
          <span className="font-mono text-xs tabular-nums text-[var(--text-muted)]">
            Máx. 15 MB · PDF
          </span>
        </div>

        <div className="grid grid-cols-1 gap-4 md:grid-cols-12">
          <div className="md:col-span-5">
            <label
              htmlFor="calendario-modalidade"
              className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-[var(--text-secondary)]"
            >
              Modalidade de Ensino
            </label>
            <select
              id="calendario-modalidade"
              name="modalidadeId"
              value={modalidadeId}
              onChange={handleModalidadeChange}
              disabled={carregandoModalidades || extraindo}
              className="min-h-[44px] w-full rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3 text-sm text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
            >
              {carregandoModalidades ? (
                <option value="">Carregando modalidades...</option>
              ) : modalidades.length === 0 ? (
                <option value="">Nenhuma modalidade disponível</option>
              ) : (
                modalidades.map((mod) => (
                  <option key={mod.id} value={mod.id}>
                    {mod.nome || mod.codigo || `Modalidade #${mod.id}`}
                  </option>
                ))
              )}
            </select>
            {errosCampos.modalidadeId && (
              <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.modalidadeId}
              </p>
            )}
          </div>

          <div className="md:col-span-7">
            <label
              htmlFor="calendario-arquivo-pdf"
              className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-[var(--text-secondary)]"
            >
              Arquivo PDF do Calendário
            </label>
            <label
              htmlFor="calendario-arquivo-pdf"
              className="flex min-h-[44px] cursor-pointer items-center justify-between gap-3 rounded-xl border border-dashed border-[var(--border-strong)] bg-[var(--bg-surface-muted)] px-3.5 py-2 text-sm text-[var(--text-primary)] transition-colors hover:border-[var(--color-primary)] hover:bg-[var(--bg-surface-hover)]"
            >
              <span className="flex items-center gap-2 truncate">
                <UploadCloud className="h-4 w-4 shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
                <span className="truncate">
                  {arquivoPdf
                    ? arquivoPdf.name
                    : "Selecionar PDF do calendário acadêmico..."}
                </span>
              </span>
              {arquivoPdf && (
                <span className="shrink-0 font-mono text-xs tabular-nums text-[var(--text-muted)]">
                  {(arquivoPdf.size / (1024 * 1024)).toFixed(2)} MB
                </span>
              )}
              <input
                id="calendario-arquivo-pdf"
                type="file"
                accept="application/pdf,.pdf"
                onChange={handleArquivoChange}
                disabled={extraindo}
                className="sr-only"
              />
            </label>
            {errosCampos.arquivo && (
              <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                {errosCampos.arquivo}
              </p>
            )}
          </div>
        </div>

        <div className="mt-5 flex flex-wrap items-center justify-end gap-3 border-t border-[var(--border-subtle)] pt-4">
          <button
            type="submit"
            disabled={extraindo || publicando}
            className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-xl bg-[var(--color-primary)] px-5 text-sm font-semibold text-[var(--text-on-primary)] transition-colors hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] disabled:cursor-not-allowed disabled:opacity-60 cursor-pointer"
          >
            {extraindo ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                <span>Extraindo com IA...</span>
              </>
            ) : (
              <>
                <FileUp className="h-4 w-4" aria-hidden="true" />
                <span>Enviar e Extrair Datas</span>
              </>
            )}
          </button>
        </div>
      </form>

      {metadadosExtracao && (
        <form
          onSubmit={handlePublicarCamada1Submit}
          className="space-y-6 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-6 shadow-[var(--shadow-surface)]"
        >
          <div className="flex flex-wrap items-start justify-between gap-3 border-b border-[var(--border-subtle)] pb-4">
            <div>
              <h3 className="text-base font-semibold text-[var(--text-primary)]">
                2. Revisão Editável antes da Publicação
              </h3>
              <p className="mt-0.5 text-xs text-[var(--text-muted)]">
                Status:{" "}
                <span className="font-semibold text-[var(--color-primary)]">
                  {publicadoComSucesso
                    ? "Publicado no Calendário Institucional"
                    : "Aguardando revisão antes da publicação"}
                </span>
              </p>
            </div>
            <div className="font-mono text-xs tabular-nums text-[var(--text-secondary)]">
              {diasEspeciais.length} dias especiais · {sabadosLetivos.length}{" "}
              sábados letivos
            </div>
          </div>

          {avisosRevisao.length > 0 && (
            <div className="rounded-xl border border-[var(--color-warning)] bg-[var(--color-warning-soft)] px-4 py-3 text-xs text-[var(--text-primary)]">
              <p className="font-semibold">Avisos da extração para revisão:</p>
              <ul className="mt-1 list-disc space-y-0.5 pl-4 text-[var(--text-secondary)]">
                {avisosRevisao.map((aviso, index) => (
                  <li key={`aviso-${index}`}>{aviso}</li>
                ))}
              </ul>
            </div>
          )}

          <div>
            <h4 className="mb-3 text-sm font-semibold text-[var(--text-primary)]">
              Período Letivo
            </h4>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-5">
              <div>
                <label
                  htmlFor="periodo-codigo"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Código
                </label>
                <input
                  id="periodo-codigo"
                  name="codigo"
                  type="text"
                  value={periodo.codigo}
                  onChange={handlePeriodoFieldChange}
                  placeholder="2026.1"
                  className="min-h-[44px] w-full rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3 font-mono text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                />
                {errosCampos.codigo && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.codigo}
                  </p>
                )}
              </div>

              <div>
                <label
                  htmlFor="periodo-ano"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Ano
                </label>
                <input
                  id="periodo-ano"
                  name="ano"
                  type="number"
                  min={2000}
                  max={2100}
                  value={periodo.ano}
                  onChange={handlePeriodoFieldChange}
                  className="min-h-[44px] w-full rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="periodo-semestre"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Semestre
                </label>
                <select
                  id="periodo-semestre"
                  name="semestre"
                  value={periodo.semestre ?? ""}
                  onChange={handlePeriodoFieldChange}
                  className="min-h-[44px] w-full rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3 font-mono text-sm text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                >
                  <option value="">Anual</option>
                  <option value="1">1º Semestre</option>
                  <option value="2">2º Semestre</option>
                </select>
              </div>

              <div>
                <label
                  htmlFor="periodo-data-inicio"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Início
                </label>
                <input
                  id="periodo-data-inicio"
                  name="data_inicio"
                  type="date"
                  value={periodo.data_inicio}
                  onChange={handlePeriodoFieldChange}
                  className="min-h-[44px] w-full rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
                {errosCampos.dataInicio && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.dataInicio}
                  </p>
                )}
              </div>

              <div>
                <label
                  htmlFor="periodo-data-fim"
                  className="mb-1 block text-xs font-medium text-[var(--text-secondary)]"
                >
                  Término
                </label>
                <input
                  id="periodo-data-fim"
                  name="data_fim"
                  type="date"
                  value={periodo.data_fim}
                  onChange={handlePeriodoFieldChange}
                  className="min-h-[44px] w-full rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3 font-mono text-sm tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                />
                {errosCampos.dataFim && (
                  <p className="mt-1 text-xs font-medium text-[var(--color-danger)]">
                    {errosCampos.dataFim}
                  </p>
                )}
              </div>
            </div>

            <label className="mt-3 inline-flex items-center gap-2 text-sm text-[var(--text-secondary)] cursor-pointer">
              <input
                type="checkbox"
                name="em_andamento"
                checked={Boolean(periodo.em_andamento)}
                onChange={handlePeriodoFieldChange}
                className="h-4 w-4 rounded border-[var(--border-strong)] accent-[var(--color-primary)]"
              />
              <span>Marcar este período como em andamento na modalidade</span>
            </label>
          </div>

          <div className="space-y-3 border-t border-[var(--border-subtle)] pt-5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h4 className="text-sm font-semibold text-[var(--text-primary)]">
                  Feriados, Recessos e Eventos Institucionais
                </h4>
                <p className="text-xs text-[var(--text-muted)]">
                  Edite datas, classificações e indicação de dia letivo antes de
                  publicar.
                </p>
              </div>
              <button
                type="button"
                onClick={handleAdicionarDia}
                className="inline-flex min-h-[40px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3 text-xs font-semibold text-[var(--text-primary)] transition-colors hover:bg-[var(--bg-surface-hover)] cursor-pointer"
              >
                <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Adicionar data</span>
              </button>
            </div>

            {diasEspeciais.length === 0 ? (
              <p className="rounded-xl border border-dashed border-[var(--border-strong)] bg-[var(--bg-surface-muted)] px-4 py-6 text-center text-sm text-[var(--text-muted)]">
                Nenhum feriado, recesso ou evento extraído. Use &ldquo;Adicionar
                data&rdquo; para incluir manualmente.
              </p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[720px] border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-[var(--border-subtle)] text-xs font-semibold uppercase tracking-wide text-[var(--text-muted)]">
                      <th className="py-2 pr-3">Data</th>
                      <th className="py-2 pr-3">Tipo</th>
                      <th className="py-2 pr-3">Título</th>
                      <th className="py-2 pr-3">Letivo?</th>
                      <th className="py-2 text-right">Ação</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--border-subtle)]">
                    {diasEspeciais.map((dia) => (
                      <tr key={dia.localId}>
                        <td className="py-2 pr-3">
                          <input
                            type="date"
                            value={dia.data_referencia}
                            onChange={(e) =>
                              handleDiaChange(
                                dia.localId,
                                "data_referencia",
                                e.target.value
                              )
                            }
                            className="min-h-[40px] rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                          />
                        </td>
                        <td className="py-2 pr-3">
                          <select
                            value={dia.tipo_dia}
                            onChange={(e) =>
                              handleDiaChange(
                                dia.localId,
                                "tipo_dia",
                                e.target.value
                              )
                            }
                            className="min-h-[40px] rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface)] px-2.5 text-xs text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                          >
                            {TIPOS_DIA_OPCOES.map((opt) => (
                              <option key={opt.value} value={opt.value}>
                                {opt.label}
                              </option>
                            ))}
                          </select>
                        </td>
                        <td className="py-2 pr-3">
                          <input
                            type="text"
                            value={dia.titulo}
                            onChange={(e) =>
                              handleDiaChange(
                                dia.localId,
                                "titulo",
                                e.target.value
                              )
                            }
                            placeholder="Descrição do evento"
                            className="min-h-[40px] w-full rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface)] px-2.5 text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                          />
                        </td>
                        <td className="py-2 pr-3">
                          <label className="inline-flex items-center gap-1.5 text-xs text-[var(--text-secondary)] cursor-pointer">
                            <input
                              type="checkbox"
                              checked={Boolean(dia.eh_dia_letivo)}
                              onChange={(e) =>
                                handleDiaChange(
                                  dia.localId,
                                  "eh_dia_letivo",
                                  e.target.checked
                                )
                              }
                              className="h-4 w-4 rounded border-[var(--border-strong)] accent-[var(--color-primary)]"
                            />
                            <span>{dia.eh_dia_letivo ? "Sim" : "Não"}</span>
                          </label>
                        </td>
                        <td className="py-2 text-right">
                          <button
                            type="button"
                            onClick={() =>
                              setItemParaRemover({
                                tipo: "DIA",
                                localId: dia.localId,
                                rotulo:
                                  [dia.data_referencia, dia.titulo]
                                    .filter(Boolean)
                                    .join(" — ") || "Data especial",
                              })
                            }
                            aria-label="Remover data"
                            className="inline-flex min-h-[36px] items-center justify-center rounded-lg px-2 text-[var(--text-muted)] transition-colors hover:bg-[var(--color-danger-soft)] hover:text-[var(--color-danger)] cursor-pointer"
                          >
                            <Trash2 className="h-4 w-4" aria-hidden="true" />
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="space-y-3 border-t border-[var(--border-subtle)] pt-5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h4 className="text-sm font-semibold text-[var(--text-primary)]">
                  Sábados Letivos de Referência
                </h4>
                <p className="text-xs text-[var(--text-muted)]">
                  Define qual dia útil (Segunda a Sexta) será seguido em cada
                  sábado letivo.
                </p>
              </div>
              <button
                type="button"
                onClick={handleAdicionarSabado}
                className="inline-flex min-h-[40px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-3 text-xs font-semibold text-[var(--text-primary)] transition-colors hover:bg-[var(--bg-surface-hover)] cursor-pointer"
              >
                <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Adicionar sábado</span>
              </button>
            </div>

            {sabadosLetivos.length === 0 ? (
              <p className="rounded-xl border border-dashed border-[var(--border-strong)] bg-[var(--bg-surface-muted)] px-4 py-6 text-center text-sm text-[var(--text-muted)]">
                Nenhum sábado letivo extraído.
              </p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[640px] border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-[var(--border-subtle)] text-xs font-semibold uppercase tracking-wide text-[var(--text-muted)]">
                      <th className="py-2 pr-3">Data do Sábado</th>
                      <th className="py-2 pr-3">Horário Referente a</th>
                      <th className="py-2 pr-3">Observação</th>
                      <th className="py-2 text-right">Ação</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--border-subtle)]">
                    {sabadosLetivos.map((sabado) => (
                      <tr key={sabado.localId}>
                        <td className="py-2 pr-3">
                          <input
                            type="date"
                            value={sabado.data_sabado}
                            onChange={(e) =>
                              handleSabadoChange(
                                sabado.localId,
                                "data_sabado",
                                e.target.value
                              )
                            }
                            className="min-h-[40px] rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface)] px-2.5 font-mono text-xs tabular-nums text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                          />
                        </td>
                        <td className="py-2 pr-3">
                          <select
                            value={sabado.dia_semana_referencia}
                            onChange={(e) =>
                              handleSabadoChange(
                                sabado.localId,
                                "dia_semana_referencia",
                                e.target.value
                              )
                            }
                            className="min-h-[40px] rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface)] px-2.5 text-xs text-[var(--text-primary)] focus:border-[var(--color-primary)] focus:outline-none"
                          >
                            {DIAS_SEMANA_SABADO.map((dia) => (
                              <option key={dia.enumValue} value={dia.enumValue}>
                                {dia.label} ({dia.numero})
                              </option>
                            ))}
                          </select>
                        </td>
                        <td className="py-2 pr-3">
                          <input
                            type="text"
                            value={sabado.observacao}
                            onChange={(e) =>
                              handleSabadoChange(
                                sabado.localId,
                                "observacao",
                                e.target.value
                              )
                            }
                            placeholder="Ex.: Reposição de segunda-feira"
                            className="min-h-[40px] w-full rounded-lg border border-[var(--border-strong)] bg-[var(--bg-surface)] px-2.5 text-xs text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:border-[var(--color-primary)] focus:outline-none"
                          />
                        </td>
                        <td className="py-2 text-right">
                          <button
                            type="button"
                            onClick={() =>
                              setItemParaRemover({
                                tipo: "SABADO",
                                localId: sabado.localId,
                                rotulo: sabado.data_sabado
                                  ? `Sábado ${sabado.data_sabado} (${obterRotuloDiaSemana(
                                      sabado.dia_semana_referencia
                                    )})`
                                  : `Sábado letivo (${obterRotuloDiaSemana(
                                      sabado.dia_semana_referencia
                                    )})`,
                              })
                            }
                            aria-label="Remover sábado letivo"
                            className="inline-flex min-h-[36px] items-center justify-center rounded-lg px-2 text-[var(--text-muted)] transition-colors hover:bg-[var(--color-danger-soft)] hover:text-[var(--color-danger)] cursor-pointer"
                          >
                            <Trash2 className="h-4 w-4" aria-hidden="true" />
                          </button>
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
              {progressoPublicacao || ""}
            </span>
            <button
              type="submit"
              disabled={publicando || extraindo}
              className="inline-flex min-h-[44px] shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-xl bg-[var(--color-primary)] px-5 text-sm font-semibold text-[var(--text-on-primary)] transition-colors hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] disabled:cursor-not-allowed disabled:opacity-60 cursor-pointer"
            >
              {publicando ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                  <span>Publicando...</span>
                </>
              ) : (
                <>
                  <Send className="h-4 w-4" aria-hidden="true" />
                  <span>Publicar no Calendário Institucional</span>
                </>
              )}
            </button>
          </div>
        </form>
      )}

      <ConfirmDeleteModal
        isOpen={Boolean(itemParaRemover)}
        title={
          itemParaRemover?.tipo === "SABADO"
            ? "Remover sábado letivo"
            : "Remover data do calendário"
        }
        message={
          itemParaRemover?.tipo === "SABADO"
            ? "Deseja remover este sábado letivo da pré-visualização antes de publicar o calendário?"
            : "Deseja remover esta data especial da pré-visualização antes de publicar o calendário?"
        }
        itemName={itemParaRemover?.rotulo || ""}
        confirmLabel="Remover"
        onConfirm={handleConfirmarRemocaoItem}
        onCancel={() => setItemParaRemover(null)}
      />
    </section>
  );
}
