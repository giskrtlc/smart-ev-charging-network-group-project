/* Yılbaşı temasının çizimleri. Hepsi bu proje için çizilmiş SVG'lerdir, dış görsel yoktur. */

/** Noel Baba'nın kafası; diğer çizimlerin içinde de kullanılır (0 0 40 48 alanında). */
function SantaHead() {
  return (
    <g>
      <circle cx="20" cy="22" r="11" fill="#f5c9a5" />
      <path d="M8 24q0 20 12 22 12-2 12-22-5 6-12 4-7 2-12-4z" fill="#fff" />
      <path d="M13 28q4-4 7 0 3-4 7 0-3 4-7 1-4 3-7-1z" fill="#e8eef0" />
      <circle cx="16" cy="20" r="1.5" fill="#2b2b2b" />
      <circle cx="24" cy="20" r="1.5" fill="#2b2b2b" />
      <circle cx="20" cy="24" r="2.4" fill="#e8908a" />
      <path d="M8 16Q14-2 30 4q8 4 6 14l-4-5z" fill="#c8102e" />
      <rect x="7" y="12" width="26" height="6" rx="3" fill="#fff" />
      <circle cx="36" cy="19" r="4" fill="#fff" />
    </g>
  );
}

export function Santa({ size = 64, className = '' }) {
  return (
    <svg className={`santa ${className}`} width={size} height={size * 1.5} viewBox="0 0 64 96" aria-hidden="true">
      <rect x="20" y="78" width="9" height="13" rx="3" fill="#1d2b24" />
      <rect x="35" y="78" width="9" height="13" rx="3" fill="#1d2b24" />
      <path d="M14 80q-2-38 18-38t18 38z" fill="#c8102e" />
      <rect x="13" y="74" width="38" height="7" rx="3" fill="#fff" />
      <rect x="17" y="62" width="30" height="6" fill="#1d2b24" />
      <rect x="28" y="61" width="8" height="8" rx="1" fill="#f2c14e" />
      <g className="wave">
        <path d="M46 52q14-4 12-20" stroke="#c8102e" strokeWidth="8" fill="none" strokeLinecap="round" />
        <circle cx="58" cy="30" r="5" fill="#146b3a" />
      </g>
      <path d="M18 52q-12 8-9 20" stroke="#c8102e" strokeWidth="8" fill="none" strokeLinecap="round" />
      <circle cx="9" cy="72" r="5" fill="#146b3a" />
      <g transform="translate(12 6)">
        <SantaHead />
      </g>
    </svg>
  );
}

function Reindeer({ x }) {
  return (
    <g transform={`translate(${x} 0)`} fill="#8a5a36">
      <ellipse cx="18" cy="30" rx="14" ry="8" />
      <circle cx="34" cy="20" r="6" />
      <path d="M26 30l8-12 5 4-8 12z" />
      <path d="M9 36l-6 12M15 37l-1 12M24 37l4 12M29 34l9 9" stroke="#8a5a36" strokeWidth="3" />
      <path d="M32 15l-4-10m1 4l-5-2M37 15l5-10m-2 4l6-1" stroke="#c99a6b" strokeWidth="2" fill="none" />
      <circle cx="40" cy="21" r="2.5" fill="#ff3b30" />
    </g>
  );
}

/** Gökyüzünde uçan kızak. */
export function Sleigh() {
  return (
    <svg className="sleigh" width="190" height="62" viewBox="0 0 190 62" aria-hidden="true">
      <path d="M62 30L96 34M112 32L142 30" stroke="#f2c14e" strokeWidth="1.5" />
      <g transform="translate(8 -6) scale(0.8)">
        <SantaHead />
      </g>
      <circle cx="12" cy="30" r="10" fill="#146b3a" />
      <path d="M2 28q4 24 30 22h30q10-2 4-16-4 8-14 6H24q-12 0-22-12z" fill="#c8102e" />
      <path d="M8 58h54q12 0 10-12M22 50v8M50 50v8" stroke="#f2c14e" strokeWidth="3" fill="none" />
      <Reindeer x={88} />
      <Reindeer x={140} />
    </svg>
  );
}

/** Elektrikli araç. santa=true ise sürücü koltuğunda Noel Baba oturur. */
export function Car({ color = '#c8102e', santa = false, width = 150 }) {
  return (
    <svg className="car" width={width} height={width * 0.55} viewBox="0 0 150 82" aria-hidden="true">
      <path d="M34 36L50 12q3-4 8-4h38q6 0 10 5l18 23z" fill="#cfeaf2" stroke={color} strokeWidth="5" />
      {santa && (
        <g transform="translate(62 9) scale(0.65)">
          <SantaHead />
        </g>
      )}
      <path d="M6 52q0-14 16-17l112-1q12 3 12 18v8q0 6-7 6H13q-7 0-7-6z" fill={color} />
      <path d="M8 49h136" stroke="#fff" strokeOpacity="0.35" strokeWidth="3" />
      <rect x="140" y="46" width="6" height="8" rx="2" fill="#ffe58a" />
      {[38, 114].map((cx) => (
        <g key={cx}>
          <circle cx={cx} cy="66" r="13" fill="#17211c" />
          <circle cx={cx} cy="66" r="5" fill="#cfd8d3" />
        </g>
      ))}
    </svg>
  );
}

/** Şarj direği. state: AVAILABLE | OCCUPIED | ACTIVE | OUT_OF_SERVICE */
export function Charger({ state, height = 74 }) {
  return (
    <svg className={`charger ${state}`} width={height * 0.6} height={height} viewBox="0 0 44 74" aria-hidden="true">
      <rect x="6" y="6" width="28" height="62" rx="7" fill="#24483a" />
      <rect x="11" y="13" width="18" height="16" rx="3" fill="#0d1f18" />
      <path d="M22 15l-7 8h5l-2 5 8-8h-5z" fill="#f2c14e" />
      <circle className="led" cx="20" cy="40" r="5" />
      <path d="M34 30q10 2 6 18t-8 6" stroke="#17211c" strokeWidth="3" fill="none" />
      <rect x="2" y="66" width="36" height="6" rx="2" fill="#17211c" />
      <path d="M5 8q15-12 30 0z" fill="#fff" />
    </svg>
  );
}

/** Araca giden kablo; active iken enerji akar. */
export function Cable({ active }) {
  return (
    <svg className={`cable ${active ? 'on' : ''}`} viewBox="0 0 100 30" preserveAspectRatio="none" aria-hidden="true">
      <path className="wire" d="M0 8C30 34 70 34 100 14" />
      {active && <path className="flow" d="M0 8C30 34 70 34 100 14" />}
    </svg>
  );
}

function Tree({ height = 90 }) {
  return (
    <svg className="tree" width={height * 0.7} height={height} viewBox="0 0 70 100" aria-hidden="true">
      <rect x="30" y="84" width="10" height="14" fill="#6b4226" />
      <path d="M35 8L55 36H45L62 62H50L68 86H2L20 62H8L25 36H15z" fill="#1c8a4a" />
      {[
        [35, 30, '#ff5a5f'],
        [27, 50, '#f2c14e'],
        [45, 55, '#6ec6ff'],
        [20, 76, '#ff5a5f'],
        [39, 72, '#fff'],
        [53, 78, '#f2c14e'],
      ].map(([cx, cy, fill], i) => (
        <circle key={i} className="bauble" style={{ animationDelay: `${i * 0.3}s` }} cx={cx} cy={cy} r="3.5" fill={fill} />
      ))}
      <path d="M35 0l3 7h7l-6 4 2 8-6-5-6 5 2-8-6-4h7z" fill="#f2c14e" />
    </svg>
  );
}

/** Ana sayfadaki canlı gece sahnesi. */
export function HeroScene({ children }) {
  return (
    <section className="hero">
      <div className="moon" />
      <Sleigh />
      <div className="hero-text">{children}</div>
      <div className="hero-ground" aria-hidden="true">
        <Tree height={110} />
        <Santa size={56} />
        <Charger state="ACTIVE" height={96} />
        <Cable active />
        <Car santa width={170} />
        <Tree height={74} />
      </div>
    </section>
  );
}

/** Başlığın altındaki yanıp sönen ışık dizisi. */
export function Lights() {
  return (
    <div className="lights" aria-hidden="true">
      {Array.from({ length: 40 }, (_, i) => (
        <span key={i} style={{ animationDelay: `${(i % 4) * 0.35}s` }} />
      ))}
    </div>
  );
}

export function Snow() {
  return (
    <div className="snow" aria-hidden="true">
      {Array.from({ length: 45 }, (_, i) => (
        <span
          key={i}
          style={{
            left: `${(i * 37) % 100}%`,
            fontSize: `${8 + ((i * 7) % 11)}px`,
            animationDuration: `${9 + ((i * 5) % 11)}s`,
            animationDelay: `-${(i * 13) % 20}s`,
          }}
        >
          ❄
        </span>
      ))}
    </div>
  );
}
