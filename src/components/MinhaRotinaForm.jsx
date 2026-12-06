import { useCallback, useEffect, useState } from "react";
import { AlertCircle, CheckCircle2, Save, ShieldCheck } from "lucide-react";
import { useAuth } from "./AuthContext.jsx";
import {
  atualizarPerfilEstudante,
  listarPerfisEstudante,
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
 * Integrado a GET /estudantes/findall e PUT /estudantes/update com proteção LGPD explícita.
 */
export default function MinhaRotinaForm({
  perfilEstudanteInicial = null,
  onSalvo = null,
}) {
  const { usuario } = useAuth();

  const [carregando, setCarregando] = useState(!perfilEstudanteInicial);
  const [salvando, setSalvando] = useState(false);
  const [erroGeral, setErroGeral] = useState("");
  const [errosCampos, setErrosCampos] = useState({});
  const [sucesso, setSucesso] = useState("");

  const [perfilBase, setPerfilBase] = useState(perfilEstudanteInicial);
  const [cidadeResidencia, setCidadeResidencia] = useState(
    perfilEstudanteInicial?.cidadeResidencia || "Irecê"
  );
  const [horarioSaidaCasa, setHorarioSaidaCasa] = useState(
    perfilEstudanteInicial?.horarioSaidaCasa
      ? String(perfilEstudanteInicial.horarioSaidaCasa).slice(0, 5)
      : "16:30"
  );
  const [meioTransporte, setMeioTransporte] = useState(
    perfilEstudanteInicial?.meioTransporte || MEIOS_TRANSPORTE[0]
  );
  const [utilizaTransporteIntermunicipal, setUtilizaTransporteIntermunicipal] =
    useState(Boolean(perfilEstudanteInicial?.utilizaTransporteIntermunicipal));
  const [tempoMedioDeslocamentoMin, setTempoMedioDeslocamentoMin] = useState(
    perfilEstudanteInicial?.tempoMedioDeslocamentoMin ?? 30
  );

  const preencherFormularioComPerfil = useCallback((perfil) => {
    setPerfilBase(perfil);
    setCidadeResidencia(perfil.cidadeResidencia || "Irecê");
    setHorarioSaidaCasa(
      perfil.horarioSaidaCasa ? String(perfil.horarioSaidaCasa).slice(0, 5) : ""
    );
    setMeioTransporte(perfil.meioTransporte || MEIOS_TRANSPORTE[0]);
    setUtilizaTransporteIntermunicipal(
      Boolean(perfil.utilizaTransporteIntermunicipal)
    );
    setTempoMedioDeslocamentoMin(perfil.tempoMedioDeslocamentoMin ?? 15);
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
      const resposta = await listarPerfisEstudante({ size: 50 });
      const lista = Array.isArray(resposta?.content) ? resposta.content : [];
      const encontrado = usuario?.usuarioId
        ? lista.find((p) => p.usuarioId === usuario.usuarioId) || lista[0] || null
        : lista[0] || null;

      if (encontrado) {
        preencherFormularioComPerfil(encontrado);
      } else {
        setPerfilBase(null);
      }
    } catch (erro) {
      setErroGeral(
        erro?.message ||
          "Não foi possível carregar os dados da sua rotina de deslocamento."
      );
    } finally {
      setCarregando(false);
    }
  }, [perfilEstudanteInicial, usuario, preencherFormularioComPerfil]);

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

    const tempoNumerico = Number(tempoMedioDeslocamentoMin);
    if (Number.isNaN(tempoNumerico) || tempoNumerico < 0) {
      validacao.tempoMedioDeslocamentoMin =
        "O tempo médio de deslocamento não pode ser negativo.";
    }

    if (Object.keys(validacao).length > 0) {
      setErrosCampos(validacao);
      return;
    }

    if (!perfilBase?.id) {
      setErroGeral(
        "Nenhum perfil estudantil vinculado foi localizado para salvar a rotina. Cadastre ou selecione um perfil estudantil no servidor."
      );
      return;
    }

    setErrosCampos({});
    setSalvando(true);

    const payload = {
      id: perfilBase.id,
      usuarioId: perfilBase.usuarioId,
      cursoId: perfilBase.cursoId,
      turmaBaseId: perfilBase.turmaBaseId ?? null,
      matriculaSuap: perfilBase.matriculaSuap,
      semestreIngresso: perfilBase.semestreIngresso,
      semestreAtual: perfilBase.semestreAtual ?? 1,
      cidadeResidencia: cidadeResidencia.trim(),
      utilizaTransporteIntermunicipal: Boolean(utilizaTransporteIntermunicipal),
      tempoMedioDeslocamentoMin: Math.round(tempoNumerico),
      horarioSaidaCasa: horarioSaidaCasa || null,
      meioTransporte: meioTransporte.trim(),
      acompanhamentoNapne: Boolean(perfilBase.acompanhamentoNapne),
      janelasEstudoJson: perfilBase.janelasEstudoJson ?? null,
      ehRepresentanteTurma: Boolean(perfilBase.ehRepresentanteTurma),
      ativo: perfilBase.ativo ?? true,
    };

    try {
      await atualizarPerfilEstudante(payload);
      setPerfilBase(payload);
      setSucesso(
        "Sua rotina de deslocamento foi salva. Os alertas agregados de cutoff considerarão seu novo horário de saída."
      );
      if (onSalvo) {
        onSalvo(payload);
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
      className="max-w-2xl bg-white border border-slate-200 rounded-xl p-6 sm:p-8"
    >
      <div className="mb-6">
        <p className="text-xs font-medium text-[#1B5E3A]">
          Perfil Estudantil · Deslocamento Intermunicipal
        </p>
        <h2
          id="titulo-minha-rotina"
          className="mt-1 text-xl sm:text-2xl font-bold tracking-tight text-slate-900"
        >
          Minha Rotina de Deslocamento
        </h2>
        <p className="mt-1.5 text-sm text-slate-600">
          Informe sua cidade, horário de saída e meio de transporte para calibrar
          os alertas de cutoff antes do embarque.
        </p>
      </div>

      {/* Garantia de privacidade LGPD */}
      <div className="mb-6 rounded-lg bg-[#F7F9F8] border border-slate-200 px-4 py-3 text-xs sm:text-sm text-slate-700 flex items-start gap-2.5">
        <ShieldCheck
          className="w-4 h-4 shrink-0 text-[#1B5E3A] mt-0.5"
          aria-hidden="true"
        />
        <span>
          <strong>Privacidade garantida (LGPD):</strong> docentes nunca visualizam
          seu nome, cidade ou transporte individual. Apenas contagens anônimas e o
          menor horário de saída da turma são exibidos.
        </span>
      </div>

      {sucesso && (
        <div
          role="status"
          className="mb-5 rounded-lg border border-[#1B5E3A]/30 bg-[#EEF5F1] px-4 py-3 text-sm text-[#14482C] flex items-center gap-2.5"
        >
          <CheckCircle2 className="w-4 h-4 shrink-0 text-[#1B5E3A]" aria-hidden="true" />
          <span>{sucesso}</span>
        </div>
      )}

      {erroGeral && (
        <div
          role="alert"
          className="mb-5 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800 flex items-start gap-2.5"
        >
          <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-red-600" aria-hidden="true" />
          <span>{erroGeral}</span>
        </div>
      )}

      {carregando ? (
        <div className="space-y-4 animate-pulse">
          <div className="h-11 bg-slate-100 rounded-lg" />
          <div className="h-11 bg-slate-100 rounded-lg" />
          <div className="h-11 bg-slate-100 rounded-lg" />
        </div>
      ) : (
        <form onSubmit={handleSubmit} noValidate className="space-y-5">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label
                htmlFor="rotina-cidade"
                className="block text-sm font-medium text-slate-800 mb-1.5"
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
                className={`w-full min-h-[44px] px-3.5 py-2.5 rounded-lg border text-sm text-slate-900 bg-white focus:outline-none focus:ring-2 focus:ring-[#1B5E3A]/20 ${
                  errosCampos.cidadeResidencia
                    ? "border-red-400 focus:border-red-500"
                    : "border-slate-300 focus:border-[#1B5E3A]"
                }`}
              />
              <datalist id="lista-cidades-irece">
                {CIDADES_TERRITORIO_IRECE.map((cidade) => (
                  <option key={cidade} value={cidade} />
                ))}
              </datalist>
              {errosCampos.cidadeResidencia && (
                <p className="mt-1 text-xs text-red-700">
                  {errosCampos.cidadeResidencia}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="rotina-horario-saida"
                className="block text-sm font-medium text-slate-800 mb-1.5"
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
                className={`w-full min-h-[44px] px-3.5 py-2.5 rounded-lg border font-mono tabular-nums text-sm text-slate-900 bg-white focus:outline-none focus:ring-2 focus:ring-[#1B5E3A]/20 ${
                  errosCampos.horarioSaidaCasa
                    ? "border-red-400 focus:border-red-500"
                    : "border-slate-300 focus:border-[#1B5E3A]"
                }`}
              />
              {errosCampos.horarioSaidaCasa && (
                <p className="mt-1 text-xs text-red-700">
                  {errosCampos.horarioSaidaCasa}
                </p>
              )}
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label
                htmlFor="rotina-transporte"
                className="block text-sm font-medium text-slate-800 mb-1.5"
              >
                Meio de transporte principal
              </label>
              <select
                id="rotina-transporte"
                name="meioTransporte"
                value={meioTransporte}
                onChange={handleAlterarMeioTransporte}
                aria-invalid={Boolean(errosCampos.meioTransporte)}
                className={`w-full min-h-[44px] px-3.5 py-2.5 rounded-lg border text-sm text-slate-900 bg-white focus:outline-none focus:ring-2 focus:ring-[#1B5E3A]/20 ${
                  errosCampos.meioTransporte
                    ? "border-red-400 focus:border-red-500"
                    : "border-slate-300 focus:border-[#1B5E3A]"
                }`}
              >
                {MEIOS_TRANSPORTE.map((opcao) => (
                  <option key={opcao} value={opcao}>
                    {opcao}
                  </option>
                ))}
              </select>
              {errosCampos.meioTransporte && (
                <p className="mt-1 text-xs text-red-700">
                  {errosCampos.meioTransporte}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="rotina-tempo-min"
                className="block text-sm font-medium text-slate-800 mb-1.5"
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
                className={`w-full min-h-[44px] px-3.5 py-2.5 rounded-lg border font-mono tabular-nums text-sm text-slate-900 bg-white focus:outline-none focus:ring-2 focus:ring-[#1B5E3A]/20 ${
                  errosCampos.tempoMedioDeslocamentoMin
                    ? "border-red-400 focus:border-red-500"
                    : "border-slate-300 focus:border-[#1B5E3A]"
                }`}
              />
              {errosCampos.tempoMedioDeslocamentoMin && (
                <p className="mt-1 text-xs text-red-700">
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
              className="w-4 h-4 rounded border-slate-300 accent-[#1B5E3A]"
            />
            <span className="text-sm text-slate-800">
              Utilizo transporte intermunicipal para chegar ao IFBA Campus Irecê
            </span>
          </label>

          <div className="pt-2 flex items-center justify-end">
            <button
              type="submit"
              disabled={salvando}
              className="min-h-[44px] px-5 py-2.5 rounded-lg bg-[#1B5E3A] hover:bg-[#154B2E] active:bg-[#103A24] disabled:opacity-60 text-white text-sm font-semibold inline-flex items-center gap-2 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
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
