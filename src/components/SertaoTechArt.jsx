/**
 * Composições vetoriais leves inspiradas no semiárido de Irecê e tecnologia acadêmica.
 * Todas as cores utilizam tokens CSS semânticos para adaptação automática aos 3 temas.
 */

/**
 * Fundo abstrato moderno e leve para a Landing Page:
 * Camada 1: formas orgânicas onduladas em degradê verde translúcido.
 * Camada 2: feixe diagonal de linhas curvas paralelas sutis.
 * Camada 3: detalhes geométricos discretos nos cantos para profundidade.
 * Oculto automaticamente no tema [data-theme="alto-contraste"] via .landing-backdrop-svg.
 */
export function TopographicBackdrop({ className = "" }) {
  return (
    <svg
      aria-hidden="true"
      viewBox="0 0 1440 820"
      fill="none"
      preserveAspectRatio="xMidYMid slice"
      xmlns="http://www.w3.org/2000/svg"
      className={`landing-backdrop-svg pointer-events-none select-none ${className}`}
    >
      <defs>
        <linearGradient id="sincronifWaveTop" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stopColor="var(--landing-wave-1)" stopOpacity="0.58" />
          <stop offset="55%" stopColor="var(--landing-wave-2)" stopOpacity="0.34" />
          <stop offset="100%" stopColor="var(--landing-wave-3)" stopOpacity="0.08" />
        </linearGradient>

        <linearGradient id="sincronifWaveBottom" x1="100%" y1="100%" x2="0%" y2="0%">
          <stop offset="0%" stopColor="var(--landing-wave-3)" stopOpacity="0.36" />
          <stop offset="52%" stopColor="var(--landing-wave-1)" stopOpacity="0.44" />
          <stop offset="100%" stopColor="var(--landing-wave-2)" stopOpacity="0.06" />
        </linearGradient>

        <linearGradient id="sincronifWaveCenter" x1="0%" y1="50%" x2="100%" y2="50%">
          <stop offset="0%" stopColor="var(--landing-wave-2)" stopOpacity="0.22" />
          <stop offset="50%" stopColor="var(--landing-wave-1)" stopOpacity="0.34" />
          <stop offset="100%" stopColor="var(--landing-wave-3)" stopOpacity="0.18" />
        </linearGradient>
      </defs>

      {/* Camada 1: 3 formas orgânicas fluidas/onduladas translúcidas */}
      <g>
        <path
          d="M-80 -40 L 660 -40 C 590 120, 470 210, 310 250 C 170 285, 65 365, -80 430 Z"
          fill="url(#sincronifWaveTop)"
        />
        <path
          d="M1520 860 L 760 860 C 840 700, 975 615, 1140 570 C 1290 530, 1410 435, 1520 340 Z"
          fill="url(#sincronifWaveBottom)"
        />
        <path
          d="M-80 610 C 180 510, 420 695, 730 590 C 1010 495, 1210 315, 1520 365 L 1520 610 C 1220 565, 1005 705, 710 765 C 405 825, 175 725, -80 790 Z"
          fill="url(#sincronifWaveCenter)"
        />
      </g>

      {/* Camada 2: feixe elegante de linhas curvas paralelas fluindo na diagonal */}
      <g fill="none" strokeLinecap="round">
        <path
          d="M-90 650 C 210 535, 455 395, 745 315 C 1025 238, 1245 140, 1530 -10"
          stroke="var(--green-mandacaru)"
          strokeWidth="1.35"
          opacity="0.15"
        />
        <path
          d="M-90 682 C 218 567, 468 427, 760 347 C 1038 270, 1258 172, 1530 24"
          stroke="var(--green-folha)"
          strokeWidth="1.25"
          opacity="0.19"
        />
        <path
          d="M-90 714 C 226 599, 481 459, 775 379 C 1051 302, 1271 204, 1530 58"
          stroke="var(--green-mandacaru)"
          strokeWidth="1.2"
          opacity="0.14"
        />
        <path
          d="M-90 746 C 234 631, 494 491, 790 411 C 1064 334, 1284 236, 1530 92"
          stroke="var(--green-folha)"
          strokeWidth="1.15"
          opacity="0.17"
        />
        <path
          d="M-90 778 C 242 663, 507 523, 805 443 C 1077 366, 1297 268, 1530 126"
          stroke="var(--green-mandacaru)"
          strokeWidth="1.1"
          opacity="0.12"
        />
        <path
          d="M-90 810 C 250 695, 520 555, 820 475 C 1090 398, 1310 300, 1530 160"
          stroke="var(--green-folha)"
          strokeWidth="1.05"
          opacity="0.14"
        />
      </g>

      {/* Camada 3: detalhes geométricos sutis nos cantos */}
      <g>
        {/* Canto superior esquerdo */}
        <circle
          cx="116"
          cy="118"
          r="54"
          stroke="var(--green-folha)"
          strokeWidth="1.2"
          opacity="0.22"
        />
        <circle
          cx="116"
          cy="118"
          r="30"
          fill="var(--landing-wave-1)"
          opacity="0.42"
        />
        <circle cx="192" cy="84" r="3.5" fill="var(--green-mandacaru)" opacity="0.2" />
        <circle cx="208" cy="96" r="2.2" fill="var(--green-folha)" opacity="0.24" />
        <circle cx="176" cy="102" r="2.2" fill="var(--green-folha)" opacity="0.18" />

        {/* Canto superior direito */}
        <circle
          cx="1328"
          cy="104"
          r="42"
          stroke="var(--green-mandacaru)"
          strokeWidth="1.1"
          strokeDasharray="4 6"
          opacity="0.18"
        />
        <circle cx="1268" cy="148" r="3.2" fill="var(--green-folha)" opacity="0.24" />
        <circle cx="1286" cy="162" r="2" fill="var(--green-mandacaru)" opacity="0.18" />

        {/* Canto inferior esquerdo */}
        <circle
          cx="94"
          cy="712"
          r="64"
          stroke="var(--green-mandacaru)"
          strokeWidth="1.1"
          opacity="0.14"
        />
        <circle cx="164" cy="744" r="3.2" fill="var(--green-folha)" opacity="0.24" />
        <circle cx="182" cy="730" r="2.2" fill="var(--green-mandacaru)" opacity="0.18" />

        {/* Canto inferior direito */}
        <circle
          cx="1342"
          cy="704"
          r="48"
          fill="var(--landing-wave-2)"
          opacity="0.28"
        />
        <circle
          cx="1342"
          cy="704"
          r="72"
          stroke="var(--green-folha)"
          strokeWidth="1.15"
          opacity="0.2"
        />
        <circle cx="1256" cy="688" r="3" fill="var(--green-mandacaru)" opacity="0.2" />
        <circle cx="1240" cy="706" r="2" fill="var(--green-folha)" opacity="0.22" />
      </g>
    </svg>
  );
}

/**
 * Ilustração Sertão Tech: disco solar ocre com anel tracejado, mandacaru à esquerda
 * e árvore/cacto cujos ramos terminam em nós de circuito eletrônico à direita,
 * sobre linhas suaves de horizonte terroso.
 */
export function SertaoTechIllustration({ className = "" }) {
  return (
    <svg
      role="img"
      aria-label="Ilustração Sertão Tech: sol do semiárido de Irecê, mandacaru e circuitos digitais"
      viewBox="0 0 480 340"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className={`select-none ${className}`}
    >
      {/* Atmosfera e relevo sutil de fundo */}
      <ellipse
        cx="244"
        cy="128"
        rx="148"
        ry="104"
        fill="var(--green-nevoa)"
        opacity="0.45"
      />

      {/* Curvas de horizonte ao fundo */}
      <path
        d="M28 242 Q 138 206, 246 232 T 456 226"
        stroke="var(--color-sage)"
        strokeWidth="1.2"
        strokeDasharray="4 6"
        opacity="0.45"
      />

      {/* Sol ocre do Sertão com anel tracejado delicado */}
      <g>
        {/* Anel externo tracejado */}
        <circle
          cx="242"
          cy="108"
          r="66"
          stroke="var(--sertao-sol)"
          strokeWidth="1.35"
          strokeDasharray="5 6"
          opacity="0.72"
        />
        {/* Halo suave */}
        <circle
          cx="242"
          cy="108"
          r="53"
          fill="var(--sertao-sol)"
          opacity="0.16"
        />
        {/* Disco solar principal */}
        <circle cx="242" cy="108" r="41" fill="var(--sertao-sol)" opacity="0.92" />
        {/* Arco interno luminoso */}
        <path
          d="M217 94 A 30 30 0 0 1 264 89"
          stroke="var(--bg-surface)"
          strokeWidth="2"
          strokeLinecap="round"
          opacity="0.5"
        />
        {/* Pequenos nós orbitais */}
        <circle cx="308" cy="108" r="3" fill="var(--sertao-sol)" opacity="0.85" />
        <circle cx="195" cy="61" r="2.5" fill="var(--sertao-agua)" opacity="0.85" />
      </g>

      {/* Mandacaru estilizado à esquerda */}
      <g>
        {/* Braço esquerdo do mandacaru */}
        <path
          d="M114 204 H 90 C 81 204, 76 198, 76 189 V 150 C 76 141, 89 141, 89 150 V 186 H 114"
          fill="var(--green-mandacaru)"
          stroke="var(--green-folha)"
          strokeWidth="1.4"
          strokeLinejoin="round"
        />
        {/* Braço direito do mandacaru */}
        <path
          d="M134 182 H 158 C 167 182, 172 176, 172 167 V 134 C 172 125, 159 125, 159 134 V 164 H 134"
          fill="var(--green-mandacaru)"
          stroke="var(--green-folha)"
          strokeWidth="1.4"
          strokeLinejoin="round"
        />
        {/* Tronco central do mandacaru */}
        <rect
          x="112"
          y="96"
          width="24"
          height="168"
          rx="12"
          fill="var(--green-mandacaru)"
          stroke="var(--green-folha)"
          strokeWidth="1.4"
        />
        {/* Linhas sutis das costelas botânicas */}
        <line
          x1="120"
          y1="108"
          x2="120"
          y2="254"
          stroke="var(--green-folha)"
          strokeWidth="1.4"
          strokeLinecap="round"
          opacity="0.55"
        />
        <line
          x1="128"
          y1="112"
          x2="128"
          y2="254"
          stroke="var(--green-folha)"
          strokeWidth="1.2"
          strokeLinecap="round"
          opacity="0.4"
        />
        <line
          x1="82.5"
          y1="154"
          x2="82.5"
          y2="192"
          stroke="var(--green-folha)"
          strokeWidth="1.2"
          strokeLinecap="round"
          opacity="0.45"
        />
        <line
          x1="165.5"
          y1="138"
          x2="165.5"
          y2="171"
          stroke="var(--green-folha)"
          strokeWidth="1.2"
          strokeLinecap="round"
          opacity="0.45"
        />
        {/* Broto/flor discreta no topo do mandacaru */}
        <circle cx="124" cy="91" r="4.2" fill="var(--sertao-barro)" />
        <circle cx="165.5" cy="123" r="3" fill="var(--sertao-sol)" />
      </g>

      {/* Árvore / Cacto de Circuitos Eletrônicos à direita */}
      <g strokeLinecap="round" strokeLinejoin="round">
        {/* Tronco principal */}
        <line
          x1="352"
          y1="264"
          x2="352"
          y2="112"
          stroke="var(--green-folha)"
          strokeWidth="5"
        />

        {/* Ramo esquerdo superior em trilha PCB */}
        <polyline
          points="352,188 324,188 308,172 308,134"
          stroke="var(--sertao-agua)"
          strokeWidth="3.2"
          fill="none"
        />
        {/* Sub-ramo esquerdo */}
        <polyline
          points="324,188 304,208 286,208"
          stroke="var(--green-folha)"
          strokeWidth="2.4"
          fill="none"
        />

        {/* Ramo direito principal em trilha PCB */}
        <polyline
          points="352,166 382,166 398,150 398,118"
          stroke="var(--sertao-agua)"
          strokeWidth="3.2"
          fill="none"
        />
        {/* Ramo direito inferior */}
        <polyline
          points="352,212 384,212 402,194 416,194"
          stroke="var(--green-folha)"
          strokeWidth="2.6"
          fill="none"
        />
        {/* Ramo central superior bifurcado */}
        <polyline
          points="352,138 336,122 336,96"
          stroke="var(--green-folha)"
          strokeWidth="2.6"
          fill="none"
        />
        <polyline
          points="352,126 368,110 368,88"
          stroke="var(--sertao-agua)"
          strokeWidth="2.6"
          fill="none"
        />

        {/* Nós de circuito nas pontas dos ramos */}
        <circle
          cx="352"
          cy="108"
          r="5.5"
          fill="var(--bg-surface)"
          stroke="var(--green-ifba)"
          strokeWidth="2.8"
        />
        <circle
          cx="308"
          cy="128"
          r="5"
          fill="var(--bg-surface)"
          stroke="var(--sertao-agua)"
          strokeWidth="2.6"
        />
        <circle
          cx="398"
          cy="112"
          r="5.5"
          fill="var(--bg-surface)"
          stroke="var(--sertao-agua)"
          strokeWidth="2.6"
        />
        <circle cx="336" cy="92" r="4" fill="var(--green-folha)" />
        <circle cx="368" cy="84" r="4.2" fill="var(--sertao-agua)" />
        <circle cx="282" cy="208" r="4" fill="var(--green-ifba)" />
        <circle
          cx="421"
          cy="194"
          r="4.5"
          fill="var(--bg-surface)"
          stroke="var(--green-folha)"
          strokeWidth="2.4"
        />
        {/* Pontos de junção ao longo do tronco */}
        <circle cx="352" cy="188" r="3.2" fill="var(--sertao-agua)" />
        <circle cx="352" cy="166" r="3.2" fill="var(--sertao-agua)" />
        <circle cx="352" cy="212" r="3" fill="var(--green-ifba)" />
      </g>

      {/* Linhas suaves de horizonte terroso na base */}
      <g>
        {/* Camada traseira terrosa */}
        <path
          d="M24 274 C 110 250, 210 256, 304 268 C 366 276, 418 266, 458 258 L 458 312 L 24 312 Z"
          fill="var(--sertao-barro)"
          opacity="0.14"
        />
        {/* Camada frontal verde-terra */}
        <path
          d="M24 288 C 122 272, 224 292, 336 276 C 392 268, 428 274, 458 282 L 458 316 L 24 316 Z"
          fill="var(--green-mandacaru)"
          opacity="0.16"
        />
        {/* Linhas de horizonte limpas */}
        <path
          d="M28 266 C 126 250, 226 266, 334 260 C 388 257, 424 260, 454 265"
          stroke="var(--sertao-barro)"
          strokeWidth="2"
          strokeLinecap="round"
          opacity="0.72"
        />
        <path
          d="M52 286 C 148 276, 250 292, 356 282 C 398 278, 426 282, 444 286"
          stroke="var(--sertao-sol)"
          strokeWidth="1.6"
          strokeLinecap="round"
          opacity="0.65"
        />
        <path
          d="M84 304 C 176 298, 274 308, 396 300"
          stroke="var(--border-strong)"
          strokeWidth="1.35"
          strokeLinecap="round"
          opacity="0.7"
        />
      </g>
    </svg>
  );
}

export default SertaoTechIllustration;
