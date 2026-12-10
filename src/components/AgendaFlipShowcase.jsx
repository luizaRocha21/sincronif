import { useEffect, useRef, useState } from "react";
import LANDING_AGENDA_PAGES from "../data/landingAgendaPages";
import SincronIFLogo from "./SincronIFLogo";

const ARGOLAS_ESPIRAL = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10];

const ESTILOS_ABAS = {
  mandacaru: {
    fundoAtivo:
      "bg-[var(--green-mandacaru)] text-[#FDFCF7] border-[var(--border-strong)]",
    fundoInativo:
      "bg-[var(--green-mandacaru)]/85 text-[#FDFCF7] border-transparent hover:bg-[var(--green-mandacaru)]",
    ponto: "bg-[#FDFCF7]",
  },
  primary: {
    fundoAtivo:
      "bg-[var(--color-primary)] text-[var(--text-on-primary)] border-[var(--border-strong)]",
    fundoInativo:
      "bg-[var(--color-primary)]/85 text-[var(--text-on-primary)] border-transparent hover:bg-[var(--color-primary)]",
    ponto: "bg-[var(--text-on-primary)]",
  },
  sol: {
    fundoAtivo:
      "bg-[var(--sertao-sol)] text-[#141916] border-[var(--border-strong)]",
    fundoInativo:
      "bg-[var(--sertao-sol)]/85 text-[#141916] border-transparent hover:bg-[var(--sertao-sol)]",
    ponto: "bg-[#141916]",
  },
};

const ESTILOS_STATUS_AULA = {
  success: {
    cartao: "border-l-[var(--color-success)] bg-[var(--bg-surface)]",
    badge:
      "bg-[var(--color-success-soft)] text-[var(--color-success)] border-[var(--color-success)]/35",
    ponto: "bg-[var(--color-success)]",
  },
  warning: {
    cartao: "border-l-[var(--color-warning)] bg-[var(--bg-surface)]",
    badge:
      "bg-[var(--color-warning-soft)] text-[var(--text-primary)] border-[var(--color-warning)]/45",
    ponto: "bg-[var(--color-warning)]",
  },
  danger: {
    cartao: "border-l-[var(--color-danger)] bg-[var(--bg-surface)]",
    badge:
      "bg-[var(--color-danger-soft)] text-[var(--color-danger)] border-[var(--color-danger)]/35",
    ponto: "bg-[var(--color-danger)]",
  },
};

function obterEtiquetaMesAtual() {
  const agora = new Date();
  const formatado = new Intl.DateTimeFormat("pt-BR", {
    month: "long",
    year: "numeric",
  }).format(agora);
  return formatado.charAt(0).toUpperCase() + formatado.slice(1);
}

/**
 * Grande Agenda Interativa de mesa do SincronIF (3 folhas navegáveis com efeito 3D).
 * A troca de páginas acontece pelas abas laterais, pelos cantos dobrados clicáveis,
 * pelo teclado (ArrowLeft / ArrowRight) e por deslize horizontal no celular.
 */
export default function AgendaFlipShowcase({ onEntrar, onVerAgendaPublica }) {
  const [indiceAtual, setIndiceAtual] = useState(0);
  const [direcaoFlip, setDirecaoFlip] = useState(null);
  const [contadorAnimacao, setContadorAnimacao] = useState(0);
  const toqueInicioRef = useRef({ x: 0, y: 0, ativo: false });

  const totalFolhas = LANDING_AGENDA_PAGES.length;
  const folhaAtual = LANDING_AGENDA_PAGES[indiceAtual];
  const ehPrimeiraFolha = indiceAtual === 0;
  const ehUltimaFolha = indiceAtual === totalFolhas - 1;
  const mesAtualLabel = obterEtiquetaMesAtual();

  function navegarParaFolha(novoIndice, direcaoExplicita) {
    if (
      novoIndice === indiceAtual ||
      novoIndice < 0 ||
      novoIndice >= totalFolhas
    ) {
      return;
    }
    const direcao =
      direcaoExplicita || (novoIndice > indiceAtual ? "next" : "prev");
    setDirecaoFlip(direcao);
    setContadorAnimacao((valor) => valor + 1);
    setIndiceAtual(novoIndice);
  }

  function handleProximaFolha() {
    if (ehUltimaFolha) return;
    navegarParaFolha(indiceAtual + 1, "next");
  }

  function handleFolhaAnterior() {
    if (ehPrimeiraFolha) return;
    navegarParaFolha(indiceAtual - 1, "prev");
  }

  function handleSelecionarFolha(indiceDestino) {
    navegarParaFolha(indiceDestino);
  }

  function handleClickEntrar() {
    if (typeof onEntrar === "function") {
      onEntrar();
    }
  }

  function handleClickVerAgendaPublica() {
    if (typeof onVerAgendaPublica === "function") {
      onVerAgendaPublica();
    }
  }

  function handleTouchStart(evento) {
    if (!evento.touches || evento.touches.length !== 1) return;
    const toque = evento.touches[0];
    toqueInicioRef.current = {
      x: toque.clientX,
      y: toque.clientY,
      ativo: true,
    };
  }

  function handleTouchEnd(evento) {
    if (!toqueInicioRef.current.ativo || !evento.changedTouches?.length) return;
    const toqueFinal = evento.changedTouches[0];
    const deltaX = toqueFinal.clientX - toqueInicioRef.current.x;
    const deltaY = toqueFinal.clientY - toqueInicioRef.current.y;
    toqueInicioRef.current.ativo = false;

    if (Math.abs(deltaX) > 48 && Math.abs(deltaX) > Math.abs(deltaY) * 1.2) {
      if (deltaX < 0) {
        handleProximaFolha();
      } else {
        handleFolhaAnterior();
      }
    }
  }

  useEffect(() => {
    function handleTecladoGlobal(evento) {
      const alvo = evento.target;
      const tag = alvo?.tagName?.toLowerCase();
      if (
        tag === "input" ||
        tag === "textarea" ||
        tag === "select" ||
        alvo?.isContentEditable
      ) {
        return;
      }

      if (evento.key === "ArrowRight") {
        evento.preventDefault();
        setIndiceAtual((atual) => {
          if (atual >= totalFolhas - 1) return atual;
          setDirecaoFlip("next");
          setContadorAnimacao((valor) => valor + 1);
          return atual + 1;
        });
      } else if (evento.key === "ArrowLeft") {
        evento.preventDefault();
        setIndiceAtual((atual) => {
          if (atual <= 0) return atual;
          setDirecaoFlip("prev");
          setContadorAnimacao((valor) => valor + 1);
          return atual - 1;
        });
      }
    }

    window.addEventListener("keydown", handleTecladoGlobal);
    return () => window.removeEventListener("keydown", handleTecladoGlobal);
  }, [totalFolhas]);

  const classeAnimacao =
    direcaoFlip === "next"
      ? "agenda-flip-next"
      : direcaoFlip === "prev"
      ? "agenda-flip-prev"
      : "";

  return (
    <section
      aria-label="Grande Agenda Interativa do SincronIF"
      className="relative mx-auto w-full max-w-5xl pt-4 pb-6"
    >
      <div className="relative flex flex-col lg:flex-row lg:items-stretch">
        {/* Corpo principal da Agenda de Mesa */}
        <div className="relative z-10 min-w-0 flex-1">
          {/* Argolas metálicas da espiral sobrepondo o topo da lombada */}
          <div
            aria-hidden="true"
            className="pointer-events-none relative z-30 -mb-3.5 flex items-end justify-around px-6 sm:px-12"
          >
            {ARGOLAS_ESPIRAL.map((argola, idx) => (
              <div
                key={argola}
                className={idx >= 7 ? "hidden sm:block" : "block"}
              >
                <svg
                  viewBox="0 0 28 34"
                  className="h-7 w-6 drop-shadow-sm sm:h-8 sm:w-7"
                  fill="none"
                  xmlns="http://www.w3.org/2000/svg"
                >
                  <ellipse
                    cx="14"
                    cy="27"
                    rx="6.2"
                    ry="3.6"
                    fill="#141916"
                    opacity="0.72"
                  />
                  <path
                    d="M9 27 V 11 C 9 5.5, 19 5.5, 19 11 V 27"
                    stroke="#A6B0A8"
                    strokeWidth="3.4"
                    strokeLinecap="round"
                  />
                  <path
                    d="M10.5 26 V 11 C 10.5 6.8, 17.5 6.8, 17.5 11 V 26"
                    stroke="#F4F2EA"
                    strokeWidth="1.25"
                    strokeLinecap="round"
                    opacity="0.88"
                  />
                </svg>
              </div>
            ))}
          </div>

          {/* Moldura externa da Agenda */}
          <div className="relative rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] shadow-[var(--shadow-popover)]">
            {/* Cabeçalho / Lombada em var(--green-mandacaru) */}
            <header className="relative rounded-t-2xl border-b border-[var(--border-subtle)] bg-[var(--green-mandacaru)] px-5 pt-5 pb-3.5 text-[#FDFCF7] sm:px-8">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2.5 text-xs font-medium tracking-[0.04em] uppercase text-[#FDFCF7]/90 sm:text-[13px]">
                  <span
                    aria-hidden="true"
                    className="inline-block h-2 w-2 rounded-full bg-[var(--sertao-sol)]"
                  />
                  <span>{mesAtualLabel}</span>
                  <span aria-hidden="true" className="opacity-50">
                    ·
                  </span>
                  <span>IFBA Campus Irecê</span>
                </div>

                <div className="flex items-center gap-2">
                  <span className="rounded-md border border-[#FDFCF7]/25 bg-black/15 px-2.5 py-1 font-mono text-xs font-semibold tabular-nums text-[#FDFCF7]">
                    Folha {folhaAtual.numero} de {totalFolhas}
                  </span>
                </div>
              </div>
            </header>

            {/* Abas horizontais no mobile (< lg) */}
            <div
              role="tablist"
              aria-label="Folhas da agenda (navegação rápida)"
              className="sincronif-nav-scroll flex items-center gap-2 border-b border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-4 py-2.5 lg:hidden"
            >
              {LANDING_AGENDA_PAGES.map((folha, idx) => {
                const ativa = idx === indiceAtual;
                const estiloAba = ESTILOS_ABAS[folha.corAbaChave];
                return (
                  <button
                    key={folha.id}
                    type="button"
                    role="tab"
                    aria-selected={ativa}
                    aria-controls={`painel-folha-${folha.id}`}
                    id={`aba-mobile-${folha.id}`}
                    onClick={() => handleSelecionarFolha(idx)}
                    className={`inline-flex shrink-0 cursor-pointer items-center gap-1.5 rounded-full border px-3.5 py-1.5 text-xs font-semibold transition-all ${
                      ativa
                        ? `${estiloAba.fundoAtivo} shadow-sm`
                        : `${estiloAba.fundoInativo} opacity-85`
                    }`}
                  >
                    <span className="font-mono text-[10px] opacity-80">
                      0{folha.numero}
                    </span>
                    <span>{folha.aba}</span>
                  </button>
                );
              })}
            </div>

            {/* Palco 3D da folha em papel creme com .agenda-paper-grid */}
            <div
              className="agenda-perspective relative overflow-hidden rounded-b-2xl bg-[var(--bg-surface-alt)]/40"
              onTouchStart={handleTouchStart}
              onTouchEnd={handleTouchEnd}
            >
              <article
                key={`${folhaAtual.id}-${contadorAnimacao}`}
                id={`painel-folha-${folhaAtual.id}`}
                role="tabpanel"
                aria-labelledby={`aba-desktop-${folhaAtual.id}`}
                className={`agenda-paper-grid relative flex min-h-[450px] flex-col justify-between rounded-b-2xl bg-[var(--bg-surface)] px-5 py-7 sm:min-h-[480px] sm:px-10 sm:py-9 ${classeAnimacao}`}
              >
                {/* Linha vertical discreta de margem de caderno (apenas desktop) */}
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute top-0 bottom-0 left-5 hidden w-px bg-[var(--sertao-barro)]/15 sm:block"
                />

                {/* Conteúdo específico de cada folha */}
                <div className="relative z-10 flex flex-1 flex-col justify-center pb-12 sm:pl-3">
                  {folhaAtual.id === "inicio" && (
                    <FolhaInicio
                      folha={folhaAtual}
                      onEntrar={handleClickEntrar}
                      onVerAgendaPublica={handleClickVerAgendaPublica}
                    />
                  )}

                  {folhaAtual.id === "rotina" && (
                    <FolhaRotina folha={folhaAtual} />
                  )}

                  {folhaAtual.id === "acessar" && (
                    <FolhaAcessar
                      folha={folhaAtual}
                      onEntrar={handleClickEntrar}
                      onVerAgendaPublica={handleClickVerAgendaPublica}
                    />
                  )}
                </div>

                {/* Indicador discreto central na base da folha */}
                <div className="pointer-events-none absolute right-16 bottom-3.5 left-16 z-10 flex items-center justify-center gap-2">
                  <div className="pointer-events-auto flex items-center gap-1.5">
                    {LANDING_AGENDA_PAGES.map((folha, idx) => (
                      <button
                        key={folha.id}
                        type="button"
                        onClick={() => handleSelecionarFolha(idx)}
                        aria-label={`Ir para folha ${folha.numero}: ${folha.aba}`}
                        className={`h-2 cursor-pointer rounded-full transition-all ${
                          idx === indiceAtual
                            ? "w-6 bg-[var(--color-primary)]"
                            : "w-2 bg-[var(--border-strong)] hover:bg-[var(--text-muted)]"
                        }`}
                      />
                    ))}
                  </div>
                </div>

                {/* Canto inferior esquerdo dobrado clicável (.agenda-page-curl-prev) */}
                {!ehPrimeiraFolha && (
                  <div className="group/curl-prev absolute bottom-0 left-0 z-20">
                    <span
                      aria-hidden="true"
                      className="pointer-events-none absolute bottom-3 left-12 whitespace-nowrap rounded-md border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 py-1 text-[11px] font-semibold text-[var(--text-primary)] opacity-0 shadow-sm transition-opacity duration-150 group-hover/curl-prev:opacity-100 group-focus-within/curl-prev:opacity-100"
                    >
                      Folha anterior
                    </span>
                    <button
                      type="button"
                      onClick={handleFolhaAnterior}
                      title="Folha anterior"
                      aria-label="Folha anterior"
                      className="agenda-page-curl-prev block h-14 w-14 cursor-pointer border-0 bg-transparent p-0 focus-visible:rounded-tr-lg"
                    >
                      <span className="sr-only">Folha anterior</span>
                    </button>
                  </div>
                )}

                {/* Canto inferior direito dobrado clicável (.agenda-page-curl) */}
                {!ehUltimaFolha && (
                  <div className="group/curl-next absolute right-0 bottom-0 z-20">
                    <span
                      aria-hidden="true"
                      className="pointer-events-none absolute right-12 bottom-3 whitespace-nowrap rounded-md border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-2.5 py-1 text-[11px] font-semibold text-[var(--text-primary)] opacity-0 shadow-sm transition-opacity duration-150 group-hover/curl-next:opacity-100 group-focus-within/curl-next:opacity-100"
                    >
                      Próxima folha
                    </span>
                    <button
                      type="button"
                      onClick={handleProximaFolha}
                      title="Próxima folha"
                      aria-label="Próxima folha"
                      className="agenda-page-curl block h-14 w-14 cursor-pointer border-0 bg-transparent p-0 focus-visible:rounded-tl-lg"
                    >
                      <span className="sr-only">Próxima folha</span>
                    </button>
                  </div>
                )}
              </article>
            </div>
          </div>

          {/* Efeito sutil de folhas empilhadas abaixo da agenda */}
          <div
            aria-hidden="true"
            className="mx-3 h-2 rounded-b-xl border-x border-b border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]"
          />
          <div
            aria-hidden="true"
            className="mx-6 h-1.5 rounded-b-xl border-x border-b border-[var(--border-subtle)] bg-[var(--bg-surface-hover)]/75"
          />
        </div>

        {/* Abas laterais coloridas (Início, Rotina e Acessar — desktop lg+) */}
        <aside
          role="tablist"
          aria-orientation="vertical"
          aria-label="Índice lateral das 3 folhas da agenda"
          className="hidden lg:flex lg:w-36 lg:flex-col lg:justify-center lg:gap-2.5 lg:pt-14 lg:pb-10"
        >
          {LANDING_AGENDA_PAGES.map((folha, idx) => {
            const ativa = idx === indiceAtual;
            const estiloAba = ESTILOS_ABAS[folha.corAbaChave];
            return (
              <button
                key={folha.id}
                type="button"
                role="tab"
                aria-selected={ativa}
                aria-controls={`painel-folha-${folha.id}`}
                id={`aba-desktop-${folha.id}`}
                onClick={() => handleSelecionarFolha(idx)}
                className={`group relative -ml-1 flex cursor-pointer items-center justify-between gap-2 rounded-r-xl border border-l-0 py-3.5 pr-3.5 pl-4 text-left text-xs font-semibold transition-all duration-200 ${
                  ativa
                    ? `${estiloAba.fundoAtivo} z-20 translate-x-1 shadow-md`
                    : `${estiloAba.fundoInativo} z-0 opacity-90 hover:translate-x-0.5 hover:opacity-100`
                }`}
              >
                <span className="flex flex-col leading-tight">
                  <span className="font-mono text-[10px] opacity-80">
                    0{folha.numero}
                  </span>
                  <span className="mt-0.5 text-[13px] tracking-[-0.01em]">
                    {folha.aba}
                  </span>
                </span>
                <span
                  aria-hidden="true"
                  className={`h-2 w-2 shrink-0 rounded-full transition-transform ${
                    ativa ? `${estiloAba.ponto} scale-100` : "scale-0"
                  }`}
                />
              </button>
            );
          })}
        </aside>
      </div>
    </section>
  );
}

function CabecalhoFolha({
  selo,
  titulo,
  subtitulo,
  tagTitulo = "h2",
  centralizado = false,
}) {
  const HeadingTag = tagTitulo;
  return (
    <div className={centralizado ? "mx-auto max-w-2xl text-center" : "max-w-3xl"}>
      <p
        className={`inline-flex items-center gap-2 text-xs font-semibold tracking-[0.06em] uppercase text-[var(--color-primary)] ${
          centralizado ? "justify-center" : ""
        }`}
      >
        <span
          aria-hidden="true"
          className="inline-block h-1.5 w-1.5 rounded-full bg-[var(--green-ifba)]"
        />
        {selo}
      </p>
      <HeadingTag className="mt-2 font-[var(--font-display)] text-2xl font-bold tracking-[-0.025em] text-[var(--text-primary)] sm:text-4xl">
        {titulo}
      </HeadingTag>
      <p
        className={`mt-3 text-sm leading-relaxed text-[var(--text-secondary)] sm:text-base ${
          centralizado ? "mx-auto max-w-xl" : ""
        }`}
      >
        {subtitulo}
      </p>
    </div>
  );
}

function FolhaInicio({ folha, onEntrar, onVerAgendaPublica }) {
  return (
    <div className="mx-auto flex w-full max-w-3xl flex-col items-center text-center">
      <div className="mb-5 flex justify-center">
        <SincronIFLogo size="lg" showSubtitle className="items-center" />
      </div>

      <CabecalhoFolha
        selo={folha.selo}
        titulo={folha.titulo}
        subtitulo={folha.subtitulo}
        tagTitulo="h1"
        centralizado
      />

      {/* Destaques curtos */}
      <dl className="mt-6 grid w-full grid-cols-1 gap-3 text-left sm:grid-cols-3">
        {folha.destaques.map((item) => (
          <div
            key={item.titulo}
            className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)]/75 px-4 py-3"
          >
            <dt className="text-xs font-bold tracking-[0.01em] text-[var(--color-primary)]">
              {item.titulo}
            </dt>
            <dd className="mt-1 text-xs leading-snug text-[var(--text-muted)]">
              {item.descricao}
            </dd>
          </div>
        ))}
      </dl>

      {/* Botões principais de ação */}
      <div className="mt-7 flex flex-wrap items-center justify-center gap-3">
        <button
          type="button"
          onClick={onEntrar}
          className="inline-flex cursor-pointer items-center justify-center gap-2 rounded-xl bg-[var(--color-primary)] px-6 py-3 text-sm font-semibold text-[var(--text-on-primary)] shadow-sm transition-colors hover:bg-[var(--color-primary-hover)]"
        >
          <span>Entrar no SincronIF</span>
          <span aria-hidden="true">→</span>
        </button>

        <button
          type="button"
          onClick={onVerAgendaPublica}
          className="inline-flex cursor-pointer items-center justify-center gap-2 rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-6 py-3 text-sm font-semibold text-[var(--text-primary)] transition-colors hover:bg-[var(--bg-surface-hover)]"
        >
          <span>Visualizar Agenda do Mês</span>
        </button>
      </div>
    </div>
  );
}

function FolhaRotina({ folha }) {
  return (
    <div>
      <div className="flex flex-wrap items-end justify-between gap-3">
        <CabecalhoFolha
          selo={folha.selo}
          titulo={folha.titulo}
          subtitulo={folha.subtitulo}
        />
        <span className="rounded-lg border border-[var(--border-subtle)] bg-[var(--bg-surface-alt)] px-3 py-1.5 text-xs font-medium text-[var(--text-secondary)]">
          {folha.notaTransporte}
        </span>
      </div>

      <div className="mt-6 grid gap-4 md:grid-cols-3">
        {folha.cartoesStatus.map((cartao) => {
          const estilo = ESTILOS_STATUS_AULA[cartao.tom];
          return (
            <div
              key={cartao.id}
              className={`flex flex-col justify-between rounded-xl border border-[var(--border-subtle)] border-l-4 p-4 shadow-[var(--shadow-surface)] ${estilo.cartao}`}
            >
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span
                    className={`inline-flex items-center gap-1.5 rounded-md border px-2 py-0.5 text-[11px] font-semibold ${estilo.badge}`}
                  >
                    <span
                      aria-hidden="true"
                      className={`h-1.5 w-1.5 rounded-full ${estilo.ponto}`}
                    />
                    {cartao.etiquetaStatus}
                  </span>
                </div>

                <p className="mt-3 font-mono text-xs font-medium text-[var(--text-muted)]">
                  {cartao.horario}
                </p>
                <h3 className="mt-1 text-base font-bold text-[var(--text-primary)]">
                  {cartao.disciplina}
                </h3>
                <p className="mt-1 text-xs font-medium text-[var(--text-secondary)]">
                  {cartao.docente}
                </p>
              </div>

              <p className="mt-4 border-t border-[var(--border-subtle)] pt-3 text-xs leading-relaxed text-[var(--text-muted)]">
                {cartao.detalheTransporte}
              </p>
            </div>
          );
        })}
      </div>
    </div>
  );
}

function FolhaAcessar({ folha, onEntrar, onVerAgendaPublica }) {
  return (
    <div>
      <CabecalhoFolha
        selo={folha.selo}
        titulo={folha.titulo}
        subtitulo={folha.subtitulo}
      />

      <div className="mt-6 grid gap-4 md:grid-cols-2">
        {folha.caminhosAcesso.map((caminho, idx) => (
          <div
            key={caminho.id}
            className="flex flex-col justify-between rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 shadow-[var(--shadow-surface)]"
          >
            <div>
              <span
                className={`inline-block rounded-md border px-2.5 py-0.5 text-[11px] font-semibold ${
                  idx === 0
                    ? "border-[var(--green-ifba)]/40 bg-[var(--green-nevoa)] text-[var(--green-ifba)]"
                    : "border-[var(--sertao-sol)]/45 bg-[var(--color-warning-soft)] text-[var(--text-primary)]"
                }`}
              >
                {caminho.selo}
              </span>

              <h3 className="mt-3 text-lg font-bold text-[var(--text-primary)]">
                {caminho.titulo}
              </h3>
              <p className="mt-1.5 text-xs leading-relaxed text-[var(--text-secondary)] sm:text-[13px]">
                {caminho.descricao}
              </p>

              <ul className="mt-4 space-y-1.5 text-xs text-[var(--text-secondary)]">
                {caminho.pontos.map((ponto) => (
                  <li key={ponto} className="flex items-start gap-2">
                    <span
                      aria-hidden="true"
                      className="mt-1 inline-block h-1.5 w-1.5 shrink-0 rounded-full bg-[var(--green-ifba)]"
                    />
                    <span>{ponto}</span>
                  </li>
                ))}
              </ul>
            </div>
          </div>
        ))}
      </div>

      <div className="mt-6 flex flex-wrap items-center gap-3">
        <button
          type="button"
          onClick={onVerAgendaPublica}
          className="inline-flex cursor-pointer items-center justify-center gap-2 rounded-xl border border-[var(--border-strong)] bg-[var(--bg-surface)] px-5 py-3 text-sm font-semibold text-[var(--text-primary)] transition-colors hover:bg-[var(--bg-surface-hover)]"
        >
          <span>Visualizar Agenda do Mês (sem login)</span>
        </button>

        <button
          type="button"
          onClick={onEntrar}
          className="inline-flex cursor-pointer items-center justify-center gap-2 rounded-xl bg-[var(--color-primary)] px-5 py-3 text-sm font-semibold text-[var(--text-on-primary)] shadow-sm transition-colors hover:bg-[var(--color-primary-hover)]"
        >
          <span>Entrar ou Criar Conta</span>
          <span aria-hidden="true">→</span>
        </button>
      </div>
    </div>
  );
}
