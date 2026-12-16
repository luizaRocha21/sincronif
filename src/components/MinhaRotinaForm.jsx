import { useCallback, useEffect, useState } from "react";
import { AlertCircle, CheckCircle2, GraduationCap, MapPin, Save } from "lucide-react";
import { useAuth } from "./AuthContext.jsx";
import {
  atualizarMeuPerfilEstudante,
  buscarMeuPerfilEstudante,
} from "../services/api.js";

const CIDADES_TERRITORIO_IRECE = [
  "Irecê",
  "Lapão",
  "João Dourado",
  "São Gabriel",
  "Central",
  "América Dourada",
  "Canarana",
  "Cafarnaum",
  "Presidente Dutra",
  "Uibaí",
  "Ibipeba",
  "Barra do Mendes",
];

const MEIOS_TRANSPORTE = [
  "Ônibus Intermunicipal / Prefeitura",
  "Van / Transporte Alternativo",
  "Veículo Próprio (Carro / Moto)",
  "Transporte Coletivo Urbano",
  "A pé / Bicicleta",
];

/**
 * Formulário de rotina de deslocamento do estudante (cidade, horário de saída e transporte).
 * Integrado exclusivamente a GET /estudantes/meu-perfil e PUT /estudantes/meu-perfil.
 */
export default function MinhaRotinaForm({
  perfilEstudanteInicial = null,
  onSalvo = null,
}) {
  const { usuario, atualizarDadosSessao } = useAuth();

  const [carregando, setCarregando] = useState(!perfilEstudanteInicial);
  const [salvando, setSalvando] = useState(false);
  const [erroGeral, setErroGeral] = useState("");
  const [errosCampos, setErrosCampos] = useState({});
  const [sucesso, setSucesso] = useState("");

  const [perfilBase, setPerfilBase] = useState(perfilEstudanteInicial);
  const [cidadeResidencia, setCidadeResidencia] = useState(
    perfilEstudanteInicial?.cidadeResidencia || ""
  );
  const [horarioSaidaCasa, setHorarioSaidaCasa] = useState(
    perfilEstudanteInicial?.horarioSaidaCasa
      ? String(perfilEstudanteInicial.horarioSaidaCasa).slice(0, 5)
      : ""
  );
  const [meioTransporte, setMeioTransporte] = useState(
    perfilEstudanteInicial?.meioTransporte || MEIOS_TRANSPORTE[0]
  );
  const [utilizaTransporteIntermunicipal, setUtilizaTransporteIntermunicipal] =
    useState(Boolean(perfilEstudanteInicial?.utilizaTransporteIntermunicipal));
  const [tempoMedioDeslocamentoMin, setTempoMedioDeslocamentoMin] = useState(
    perfilEstudanteInicial?.tempoMedioDeslocamentoMin ?? ""
  );

  const preencherFormularioComPerfil = useCallback((perfil) => {
    setPerfilBase(perfil);
    setCidadeResidencia(perfil.cidadeResidencia || "");
    setHorarioSaidaCasa(
      perfil.horarioSaidaCasa ? String(perfil.horarioSaidaCasa).slice(0, 5) : ""
    );
    setMeioTransporte(perfil.meioTransporte || MEIOS_TRANSPORTE[0]);
    setUtilizaTransporteIntermunicipal(
      Boolean(perfil.utilizaTransporteIntermunicipal)
    );
    setTempoMedioDeslocamentoMin(perfil.tempoMedioDeslocamentoMin ?? "");
  }, []);

  const limparFormularioEmBranco = useCallback(() => {
    setPerfilBase(null);
    setCidadeResidencia("");
    setHorarioSaidaCasa("");
    setMeioTransporte(MEIOS_TRANSPORTE[0]);
    setUtilizaTransporteIntermunicipal(false);
    setTempoMedioDeslocamentoMin("");
    setErroGeral("");
  }, []);

  const carregarPerfilEstudante = useCallback(async () => {
    if (perfilEstudanteInicial) {
      preencherFormularioComPerfil(perfilEstudanteInicial);
      setCarregando(false);
      return;
    }

    setCarregando(true);
    setErroGeral("");
    try {
      const perfil = await buscarMeuPerfilEstudante();

      if (perfil && typeof perfil === "object" && Object.keys(perfil).length > 0) {
        preencherFormularioComPerfil(perfil);
        atualizarDadosSessao({
          cursoId: perfil.cursoId ?? perfil.curso_id,
          cursoSigla: perfil.cursoSigla ?? perfil.curso_sigla,
          cursoNome: perfil.cursoNome ?? perfil.curso_nome,
          cidadeResidencia: perfil.cidadeResidencia ?? perfil.cidade_residencia,
        });
      } else {
        limparFormularioEmBranco();
      }
    } catch (erro) {
      const mensagem = String(erro?.message || "").toLowerCase();
      const perfilAindaNaoPreenchido =
        erro?.status === 404 ||
        (erro?.status === 400 &&
          (mensagem.includes("não encontrado") ||
            mensagem.includes("nao encontrado")));

      if (perfilAindaNaoPreenchido) {
        limparFormularioEmBranco();
      } else {
        setErroGeral(
          erro?.message ||
            "Não foi possível carregar os dados da sua rotina de deslocamento."
        );
      }
    } finally {
      setCarregando(false);
    }
  }, [
    perfilEstudanteInicial,
    preencherFormularioComPerfil,
    limparFormularioEmBranco,
  ]);

  useEffect(() => {
    carregarPerfilEstudante();
  }, [carregarPerfilEstudante]);

  function handleAlterarCidade(event) {
    const novaCidade = event.target.value;
    setCidadeResidencia(novaCidade);
    const foraDeIrece =
      novaCidade.trim() !== "" &&
      novaCidade.trim().toLowerCase() !== "irecê" &&
      novaCidade.trim().toLowerCase() !== "irece";
    setUtilizaTransporteIntermunicipal(foraDeIrece);
    if (errosCampos.cidadeResidencia) {
      setErrosCampos((anterior) => ({ ...anterior, cidadeResidencia: "" }));
    }
    setSucesso("");
  }

  function handleAlterarHorarioSaida(event) {
    setHorarioSaidaCasa(event.target.value);
    if (errosCampos.horarioSaidaCasa) {
      setErrosCampos((anterior) => ({ ...anterior, horarioSaidaCasa: "" }));
    }
    setSucesso("");
  }

  function handleAlterarMeioTransporte(event) {
    setMeioTransporte(event.target.value);
    if (errosCampos.meioTransporte) {
      setErrosCampos((anterior) => ({ ...anterior, meioTransporte: "" }));
    }
    setSucesso("");
  }

  function handleAlterarIntermunicipal(event) {
    setUtilizaTransporteIntermunicipal(event.target.checked);
    setSucesso("");
  }

  function handleAlterarTempoDeslocamento(event) {
    setTempoMedioDeslocamentoMin(event.target.value);
    if (errosCampos.tempoMedioDeslocamentoMin) {
      setErrosCampos((anterior) => ({
        ...anterior,
        tempoMedioDeslocamentoMin: "",
      }));
    }
    setSucesso("");
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setErroGeral("");
    setSucesso("");

    const validacao = {};
    if (!cidadeResidencia.trim() || cidadeResidencia.trim().length < 2) {
      validacao.cidadeResidencia = "Informe a cidade de residência (mín. 2 caracteres).";
    }
    if (!horarioSaidaCasa) {
      validacao.horarioSaidaCasa = "Informe seu horário habitual de saída de casa.";
    }
    if (!meioTransporte.trim()) {
      validacao.meioTransporte = "Selecione ou informe o meio de transporte.";
    }

    const tempoNumerico =
      tempoMedioDeslocamentoMin === "" ? 0 : Number(tempoMedioDeslocamentoMin);
    if (Number.isNaN(tempoNumerico) || tempoNumerico < 0) {
      validacao.tempoMedioDeslocamentoMin =
        "O tempo médio de deslocamento não pode ser negativo.";
    }

    if (Object.keys(validacao).length > 0) {
      setErrosCampos(validacao);
      return;
    }

    setErrosCampos({});
    setSalvando(true);

    const payload = {
      id: perfilBase?.id ?? 0,
      usuarioId: perfilBase?.usuarioId ?? usuario?.usuarioId ?? 0,
      cursoId: perfilBase?.cursoId ?? usuario?.cursoId ?? 1,
      turmaBaseId: perfilBase?.turmaBaseId ?? null,
      matriculaSuap: perfilBase?.matriculaSuap || "PENDENTE",
      semestreIngresso: perfilBase?.semestreIngresso || "2026.1",
      semestreAtual: perfilBase?.semestreAtual ?? 1,
      cidadeResidencia: cidadeResidencia.trim(),
      utilizaTransporteIntermunicipal: Boolean(utilizaTransporteIntermunicipal),
      tempoMedioDeslocamentoMin: Math.round(tempoNumerico),
      horarioSaidaCasa: horarioSaidaCasa || null,
      meioTransporte: meioTransporte.trim(),
      acompanhamentoNapne: Boolean(perfilBase?.acompanhamentoNapne),
      janelasEstudoJson: perfilBase?.janelasEstudoJson ?? null,
      ehRepresentanteTurma: Boolean(perfilBase?.ehRepresentanteTurma),
      ativo: perfilBase?.ativo ?? true,
    };

    try {
      const respostaPerfil = await atualizarMeuPerfilEstudante(payload);
      const perfilAtualizado =
        respostaPerfil && typeof respostaPerfil === "object"
          ? { ...payload, ...respostaPerfil }
          : payload;
      setPerfilBase(perfilAtualizado);
      atualizarDadosSessao({
        cursoId: perfilAtualizado.cursoId ?? perfilAtualizado.curso_id ?? usuario?.cursoId,
        cursoSigla:
          perfilAtualizado.cursoSigla ??
          perfilAtualizado.curso_sigla ??
          usuario?.cursoSigla,
        cursoNome:
          perfilAtualizado.cursoNome ??
          perfilAtualizado.curso_nome ??
          usuario?.cursoNome,
        cidadeResidencia:
          perfilAtualizado.cidadeResidencia ??
          perfilAtualizado.cidade_residencia ??
          cidadeResidencia.trim(),
      });
      setSucesso(
        "Sua rotina de deslocamento foi salva. Os avisos antes do embarque considerarão seu novo horário de saída."
      );
      if (onSalvo) {
        onSalvo(perfilAtualizado);
      }
    } catch (erro) {
      if (erro?.status === 400 && erro?.fields && Object.keys(erro.fields).length > 0) {
        setErrosCampos(erro.fields);
      }
      setErroGeral(
        erro?.message || "Não foi possível atualizar sua rotina de deslocamento."
      );
    } finally {
      setSalvando(false);
    }
  }

  return (
    <section
      aria-labelledby="titulo-minha-rotina"
      className="max-w-2xl bg-[var(--bg-surface)] border border-[var(--border-subtle)] rounded-2xl p-6 sm:p-8 shadow-[var(--shadow-surface)]"
    >
      <div className="mb-6">
        <p className="text-xs font-semibold text-[var(--color-primary)]">
          Perfil Estudantil · Deslocamento Intermunicipal
        </p>
        <h2
          id="titulo-minha-rotina"
          className="mt-1 text-xl sm:text-2xl font-bold tracking-tight text-[var(--text-primary)]"
        >
          Minha Rotina de Deslocamento
        </h2>
        <p className="mt-1.5 text-sm text-[var(--text-muted)]">
          Informe sua cidade, horário de saída e meio de transporte para receber
          avisos no momento certo antes do embarque.
        </p>

        {/* Resumo discreto do curso e cidade atuais */}
        <div className="mt-4 flex flex-wrap items-center gap-x-4 gap-y-2 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-3.5 py-2.5 text-xs text-[var(--text-secondary)]">
          <span className="inline-flex items-center gap-1.5 font-medium text-[var(--text-primary)]">
            <GraduationCap className="h-3.5 w-3.5 shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
            <span>
              Curso:{" "}
              <strong className="font-semibold">
                {perfilBase?.cursoSigla ||
                  usuario?.cursoSigla ||
                  "Não vinculado"}
              </strong>
              {(perfilBase?.cursoNome || usuario?.cursoNome) && (
                <span className="font-normal text-[var(--text-muted)]">
                  {" "}
                  — {perfilBase?.cursoNome || usuario?.cursoNome}
                </span>
              )}
            </span>
          </span>
          <span className="inline-flex items-center gap-1.5 font-medium text-[var(--text-primary)]">
            <MapPin className="h-3.5 w-3.5 shrink-0 text-[var(--color-primary)]" aria-hidden="true" />
            <span>
              Cidade:{" "}
              <strong className="font-semibold">
                {perfilBase?.cidadeResidencia ||
                  usuario?.cidadeResidencia ||
                  "Não informada"}
              </strong>
            </span>
          </span>
        </div>
      </div>

      {sucesso && (
        <div
          role="status"
          className="mb-5 rounded-xl border border-[var(--color-success)] bg-[var(--color-success-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-center gap-2.5"
        >
          <CheckCircle2 className="w-4 h-4 shrink-0 text-[var(--color-success)]" aria-hidden="true" />
          <span>{sucesso}</span>
        </div>
      )}

      {erroGeral && (
        <div
          role="alert"
          className="mb-5 rounded-xl border border-[var(--color-danger)] bg-[var(--color-danger-soft)] px-4 py-3 text-sm text-[var(--text-primary)] flex items-start gap-2.5"
        >
          <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-[var(--color-danger)]" aria-hidden="true" />
          <span>{erroGeral}</span>
        </div>
      )}

      {carregando ? (
        <div className="space-y-4 animate-pulse">
          <div className="h-11 bg-[var(--bg-surface-muted)] rounded-lg" />
          <div className="h-11 bg-[var(--bg-surface-muted)] rounded-lg" />
          <div className="h-11 bg-[var(--bg-surface-muted)] rounded-lg" />
        </div>
      ) : (
        <form onSubmit={handleSubmit} noValidate className="space-y-5">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label
                htmlFor="rotina-cidade"
                className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
              >
                Cidade de residência
              </label>
              <input
                id="rotina-cidade"
                name="cidadeResidencia"
                type="text"
                list="lista-cidades-irece"
                value={cidadeResidencia}
                onChange={handleAlterarCidade}
                placeholder="Ex.: Lapão, João Dourado, Irecê"
                aria-invalid={Boolean(errosCampos.cidadeResidencia)}
                className={`w-full min-h-[44px] px-3.5 py-2.5 rounded-lg border text-sm text-[var(--text-primary)] bg-[var(--bg-surface)] placeholder:text-[var(--text-muted)] ${
                  errosCampos.cidadeResidencia
                    ? "border-[var(--color-danger)]"
                    : "border-[var(--border-subtle)] focus:border-[var(--color-primary)]"
                }`}
              />
              <datalist id="lista-cidades-irece">
                {CIDADES_TERRITORIO_IRECE.map((cidade) => (
                  <option key={cidade} value={cidade} />
                ))}
              </datalist>
              {errosCampos.cidadeResidencia && (
                <p className="mt-1 text-xs text-[var(--color-danger)]">
                  {errosCampos.cidadeResidencia}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="rotina-horario-saida"
                className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
              >
                Horário de saída de casa
              </label>
              <input
                id="rotina-horario-saida"
                name="horarioSaidaCasa"
                type="time"
                value={horarioSaidaCasa}
                onChange={handleAlterarHorarioSaida}
                aria-invalid={Boolean(errosCampos.horarioSaidaCasa)}
                className={`w-full min-h-[44px] px-3.5 py-2.5 rounded-lg border font-mono tabular-nums text-sm text-[var(--text-primary)] bg-[var(--bg-surface)] ${
                  errosCampos.horarioSaidaCasa
                    ? "border-[var(--color-danger)]"
                    : "border-[var(--border-subtle)] focus:border-[var(--color-primary)]"
                }`}
              />
              {errosCampos.horarioSaidaCasa && (
                <p className="mt-1 text-xs text-[var(--color-danger)]">
                  {errosCampos.horarioSaidaCasa}
                </p>
              )}
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label
                htmlFor="rotina-transporte"
                className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
              >
                Meio de transporte principal
              </label>
              <select
                id="rotina-transporte"
                name="meioTransporte"
                value={meioTransporte}
                onChange={handleAlterarMeioTransporte}
                aria-invalid={Boolean(errosCampos.meioTransporte)}
                className={`w-full min-h-[44px] px-3.5 py-2.5 rounded-lg border text-sm text-[var(--text-primary)] bg-[var(--bg-surface)] ${
                  errosCampos.meioTransporte
                    ? "border-[var(--color-danger)]"
                    : "border-[var(--border-subtle)] focus:border-[var(--color-primary)]"
                }`}
              >
                {MEIOS_TRANSPORTE.map((opcao) => (
                  <option key={opcao} value={opcao}>
                    {opcao}
                  </option>
                ))}
              </select>
              {errosCampos.meioTransporte && (
                <p className="mt-1 text-xs text-[var(--color-danger)]">
                  {errosCampos.meioTransporte}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="rotina-tempo-min"
                className="block text-sm font-medium text-[var(--text-primary)] mb-1.5"
              >
                Tempo médio de deslocamento (min)
              </label>
              <input
                id="rotina-tempo-min"
                name="tempoMedioDeslocamentoMin"
                type="number"
                min={0}
                max={300}
                value={tempoMedioDeslocamentoMin}
                onChange={handleAlterarTempoDeslocamento}
                aria-invalid={Boolean(errosCampos.tempoMedioDeslocamentoMin)}
                className={`w-full min-h-[44px] px-3.5 py-2.5 rounded-lg border font-mono tabular-nums text-sm text-[var(--text-primary)] bg-[var(--bg-surface)] ${
                  errosCampos.tempoMedioDeslocamentoMin
                    ? "border-[var(--color-danger)]"
                    : "border-[var(--border-subtle)] focus:border-[var(--color-primary)]"
                }`}
              />
              {errosCampos.tempoMedioDeslocamentoMin && (
                <p className="mt-1 text-xs text-[var(--color-danger)]">
                  {errosCampos.tempoMedioDeslocamentoMin}
                </p>
              )}
            </div>
          </div>

          <label className="flex items-center gap-3 pt-1 cursor-pointer select-none">
            <input
              type="checkbox"
              checked={utilizaTransporteIntermunicipal}
              onChange={handleAlterarIntermunicipal}
              className="w-4 h-4 rounded border-[var(--border-subtle)] accent-[var(--color-primary)]"
            />
            <span className="text-sm text-[var(--text-primary)]">
              Utilizo transporte intermunicipal para chegar ao IFBA Campus Irecê
            </span>
          </label>

          <div className="pt-2 flex items-center justify-end">
            <button
              type="submit"
              disabled={salvando}
              className="min-h-[44px] px-5 py-2.5 rounded-lg bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] disabled:opacity-60 text-[var(--text-on-primary)] text-sm font-semibold inline-flex items-center gap-2 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
            >
              <Save className="w-4 h-4 shrink-0" aria-hidden="true" />
              <span>{salvando ? "Salvando rotina..." : "Salvar rotina"}</span>
            </button>
          </div>
        </form>
      )}
    </section>
  );
}
