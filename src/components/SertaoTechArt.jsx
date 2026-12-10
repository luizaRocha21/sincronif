/**
 * Composições vetoriais leves inspiradas no semiárido de Irecê e tecnologia acadêmica.
 * Todas as cores utilizam tokens CSS semânticos para adaptação automática aos 3 temas.
 */

/**
 * Fundo sutil de curvas topográficas orgânicas em tons de verde sálvia/oliva.
 */
export function TopographicBackdrop({ className = "" }) {
  return (
    <svg
      aria-hidden="true"
      viewBox="0 0 1200 520"
      fill="none"
      preserveAspectRatio="xMidYMid slice"
      xmlns="http://www.w3.org/2000/svg"
      className={`pointer-events-none select-none ${className}`}
    >
      {/* Curvas topográficas primárias */}
      <g stroke="var(--color-sage)" strokeLinecap="round" fill="none">
        <path
          d="M-60 95 C 120 30, 290 150, 480 105 C 670 60, 810 -15, 1020 55 C 1120 88, 1185 118, 1260 92"
          strokeWidth="1.2"
          opacity="0.24"
        />
        <path
          d="M-60 155 C 145 88, 305 215, 515 162 C 710 112, 855 42, 1055 112 C 1145 142, 1205 164, 1260 144"
          strokeWidth="1.2"
          opacity="0.22"
        />
        <path
          d="M-60 222 C 170 158, 330 285, 550 224 C 745 170, 900 105, 1090 176 C 1165 204, 1218 220, 1260 202"
          strokeWidth="1.15"
          opacity="0.2"
        />
        <path
          d="M-60 296 C 185 234, 355 352, 585 290 C 780 238, 935 176, 1120 245 C 1185 268, 1228 282, 1260 268"
          strokeWidth="1.15"
          opacity="0.18"
        />
        <path
          d="M-60 374 C 210 318, 390 422, 625 362 C 815 314, 970 255, 1150 322 C 1205 342, 1236 352, 1260 342"
          strokeWidth="1.1"
          opacity="0.16"
        />
        <path
          d="M-60 452 C 235 404, 425 488, 665 436 C 855 395, 1005 344, 1175 402 C 1218 416, 1244 424, 1260 416"
          strokeWidth="1.05"
          opacity="0.14"
        />
      </g>

      {/* Anéis topográficos fechados sutis (relevo do Planalto de Irecê) */}
      <g stroke="var(--green-folha)" fill="none">
        <path
          d="M780 128 C 845 72, 995 76, 1042 138 C 1084 194, 1018 262, 922 266 C 824 270, 722 180, 780 128 Z"
          strokeWidth="1.15"
          opacity="0.16"
        />
        <path
          d="M824 146 C 868 106, 968 110, 998 152 C 1024 188, 982 232, 918 234 C 852 236, 784 182, 824 146 Z"
          strokeWidth="1.05"
          opacity="0.14"
        />
        <path
          d="M96 312 C 164 268, 294 276, 336 334 C 374 386, 314 446, 224 446 C 134 446, 34 352, 96 312 Z"
          strokeWidth="1.1"
          opacity="0.14"
        />
        <path
          d="M142 334 C 188 304, 270 310, 296 346 C 320 378, 282 416, 224 416 C 166 416, 100 362, 142 334 Z"
          strokeWidth="1"
          opacity="0.12"
        />
      </g>

      {/* Pontos discretos de referência cartográfica */}
      <g fill="var(--color-primary)" opacity="0.22">
        <circle cx="912" cy="178" r="2.5" />
        <circle cx="222" cy="364" r="2.2" />
        <circle cx="548" cy="224" r="2" />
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
