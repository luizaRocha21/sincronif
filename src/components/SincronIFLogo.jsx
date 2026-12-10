const TAMANHOS_LOGO = {
  sm: {
    texto: "text-[1.2rem] sm:text-[1.3rem]",
    subtitulo: "text-[11px]",
    gapSubtitulo: "gap-0.5",
  },
  md: {
    texto: "text-2xl sm:text-[1.75rem]",
    subtitulo: "text-xs",
    gapSubtitulo: "gap-1",
  },
  lg: {
    texto: "text-3xl sm:text-4xl",
    subtitulo: "text-sm",
    gapSubtitulo: "gap-1.5",
  },
};

/**
 * Identidade vetorial autoral do SincronIF (IFBA Campus Irecê).
 * Combina tipografia firme ("Sincr" + "n"), relógio circular minimalista no lugar do "o"
 * (com rotação suave dos ponteiros ao passar o mouse) e o emblema geométrico inspirado
 * na marca institucional do IFBA (1 círculo + 9 quadradinhos arredondados).
 */
export default function SincronIFLogo({
  size = "md",
  showSubtitle = false,
  className = "",
}) {
  const escala = TAMANHOS_LOGO[size] || TAMANHOS_LOGO.md;

  return (
    <span
      role="img"
      aria-label="SincronIF - IFBA Campus Irecê"
      className={`group inline-flex flex-col items-start select-none leading-none ${escala.gapSubtitulo} ${className}`}
    >
      <span
        aria-hidden="true"
        className={`inline-flex items-baseline font-[var(--font-display)] font-bold tracking-[-0.03em] text-[var(--text-primary)] whitespace-nowrap ${escala.texto}`}
      >
        <span>Sincr</span>

        {/* Relógio circular minimalista no lugar da letra "o" */}
        <svg
          viewBox="0 0 24 24"
          fill="none"
          xmlns="http://www.w3.org/2000/svg"
          className="mx-[0.025em] inline-block h-[0.74em] w-[0.74em] shrink-0 translate-y-[0.08em] align-baseline"
        >
          {/* Aro fino do mostrador */}
          <circle
            cx="12"
            cy="12"
            r="9.4"
            stroke="currentColor"
            strokeWidth="2.1"
          />

          {/* 4 marcações cardeais */}
          <line
            x1="12"
            y1="4.4"
            x2="12"
            y2="6.3"
            stroke="currentColor"
            strokeWidth="1.6"
            strokeLinecap="round"
          />
          <line
            x1="19.6"
            y1="12"
            x2="17.7"
            y2="12"
            stroke="currentColor"
            strokeWidth="1.6"
            strokeLinecap="round"
          />
          <line
            x1="12"
            y1="19.6"
            x2="12"
            y2="17.7"
            stroke="currentColor"
            strokeWidth="1.6"
            strokeLinecap="round"
          />
          <line
            x1="4.4"
            y1="12"
            x2="6.3"
            y2="12"
            stroke="currentColor"
            strokeWidth="1.6"
            strokeLinecap="round"
          />

          {/* Ponteiros com rotação sutil ao passar o mouse */}
          <g className="transition-transform duration-300 ease-out [transform-box:view-box] [transform-origin:12px_12px] group-hover:rotate-[30deg]">
            <line
              x1="12"
              y1="12"
              x2="12"
              y2="7.2"
              stroke="var(--green-ifba)"
              strokeWidth="2.1"
              strokeLinecap="round"
            />
            <line
              x1="12"
              y1="12"
              x2="16.1"
              y2="14.3"
              stroke="currentColor"
              strokeWidth="1.85"
              strokeLinecap="round"
            />
          </g>

          {/* Eixo central */}
          <circle cx="12" cy="12" r="1.45" fill="var(--sertao-barro)" />
        </svg>

        <span className="mr-[0.08em]">n</span>

        {/* Emblema geométrico inspirado na marca institucional do IFBA */}
        <svg
          viewBox="0 0 23.2 32"
          fill="none"
          xmlns="http://www.w3.org/2000/svg"
          className="inline-block h-[0.98em] w-auto shrink-0 translate-y-[0.1em] align-baseline"
        >
          {/* Linha 1: círculo no topo esquerdo + 2 quadradinhos */}
          <circle cx="4.1" cy="5.1" r="3.1" fill="var(--sertao-barro)" />
          <rect
            x="8.5"
            y="2"
            width="6.2"
            height="6.2"
            rx="1.45"
            fill="var(--green-ifba)"
          />
          <rect
            x="16"
            y="2"
            width="6.2"
            height="6.2"
            rx="1.45"
            fill="var(--green-ifba)"
          />

          {/* Linha 2: 2 quadradinhos */}
          <rect
            x="1"
            y="9.27"
            width="6.2"
            height="6.2"
            rx="1.45"
            fill="var(--green-ifba)"
          />
          <rect
            x="8.5"
            y="9.27"
            width="6.2"
            height="6.2"
            rx="1.45"
            fill="var(--green-ifba)"
          />

          {/* Linha 3: 3 quadradinhos */}
          <rect
            x="1"
            y="16.53"
            width="6.2"
            height="6.2"
            rx="1.45"
            fill="var(--green-ifba)"
          />
          <rect
            x="8.5"
            y="16.53"
            width="6.2"
            height="6.2"
            rx="1.45"
            fill="var(--green-ifba)"
          />
          <rect
            x="16"
            y="16.53"
            width="6.2"
            height="6.2"
            rx="1.45"
            fill="var(--green-ifba)"
          />

          {/* Linha 4: 2 quadradinhos */}
          <rect
            x="1"
            y="23.8"
            width="6.2"
            height="6.2"
            rx="1.45"
            fill="var(--green-ifba)"
          />
          <rect
            x="8.5"
            y="23.8"
            width="6.2"
            height="6.2"
            rx="1.45"
            fill="var(--green-ifba)"
          />
        </svg>
      </span>

      {showSubtitle && (
        <span
          aria-hidden="true"
          className={`font-medium tracking-[0.02em] text-[var(--text-muted)] whitespace-nowrap ${escala.subtitulo}`}
        >
          IFBA Campus Irecê
        </span>
      )}
    </span>
  );
}
