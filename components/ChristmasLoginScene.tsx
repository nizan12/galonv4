import React from 'react';

interface FlakeSpec {
  left: string;
  size: number;
  fallDuration: string;
  fallDelay: string;
  swayDuration: string;
  swayDelay: string;
  opacity: number;
  wind: string;
  sway: string;
  spin: string;
  variant: 0 | 1 | 2;
}

const BACK_FLAKES: FlakeSpec[] = [
  { left: '6%', size: 6, fallDuration: '19s', fallDelay: '-4s', swayDuration: '6.2s', swayDelay: '-1s', opacity: 0.55, wind: '32px', sway: '14px', spin: '120deg', variant: 2 },
  { left: '19%', size: 5, fallDuration: '21s', fallDelay: '-11s', swayDuration: '6.8s', swayDelay: '-3s', opacity: 0.48, wind: '28px', sway: '12px', spin: '-110deg', variant: 2 },
  { left: '33%', size: 6, fallDuration: '18.5s', fallDelay: '-7s', swayDuration: '5.8s', swayDelay: '-2s', opacity: 0.5, wind: '36px', sway: '15px', spin: '100deg', variant: 2 },
  { left: '47%', size: 5, fallDuration: '20.5s', fallDelay: '-14s', swayDuration: '6.5s', swayDelay: '-4s', opacity: 0.45, wind: '24px', sway: '10px', spin: '-90deg', variant: 2 },
  { left: '61%', size: 6, fallDuration: '19.5s', fallDelay: '-2s', swayDuration: '6.0s', swayDelay: '-1.5s', opacity: 0.52, wind: '30px', sway: '14px', spin: '130deg', variant: 2 },
  { left: '74%', size: 5, fallDuration: '22s', fallDelay: '-9s', swayDuration: '6.6s', swayDelay: '-3.5s', opacity: 0.48, wind: '34px', sway: '12px', spin: '-100deg', variant: 2 },
  { left: '84%', size: 6, fallDuration: '18s', fallDelay: '-15s', swayDuration: '5.6s', swayDelay: '-2.5s', opacity: 0.5, wind: '26px', sway: '14px', spin: '110deg', variant: 2 },
  { left: '94%', size: 5, fallDuration: '20s', fallDelay: '-6s', swayDuration: '6.4s', swayDelay: '-0.8s', opacity: 0.46, wind: '32px', sway: '11px', spin: '-120deg', variant: 2 }
];

const FRONT_FLAKES: FlakeSpec[] = [
  { left: '2%', size: 17, fallDuration: '11.5s', fallDelay: '-1.2s', swayDuration: '4.4s', swayDelay: '-0.5s', opacity: 0.92, wind: '52px', sway: '18px', spin: '180deg', variant: 0 },
  { left: '7%', size: 12, fallDuration: '14.5s', fallDelay: '-6.4s', swayDuration: '5.1s', swayDelay: '-2.1s', opacity: 0.82, wind: '38px', sway: '14px', spin: '-180deg', variant: 1 },
  { left: '12%', size: 21, fallDuration: '9.8s', fallDelay: '-3.1s', swayDuration: '3.9s', swayDelay: '-1.4s', opacity: 0.95, wind: '68px', sway: '22px', spin: '180deg', variant: 0 },
  { left: '17%', size: 10, fallDuration: '15.8s', fallDelay: '-8.7s', swayDuration: '5.4s', swayDelay: '-3.2s', opacity: 0.78, wind: '30px', sway: '12px', spin: '-180deg', variant: 1 },
  { left: '22%', size: 15, fallDuration: '12.4s', fallDelay: '-2.5s', swayDuration: '4.6s', swayDelay: '-0.9s', opacity: 0.88, wind: '46px', sway: '16px', spin: '180deg', variant: 1 },
  { left: '27%', size: 19, fallDuration: '10.4s', fallDelay: '-5.8s', swayDuration: '4.1s', swayDelay: '-2.4s', opacity: 0.9, wind: '62px', sway: '20px', spin: '-180deg', variant: 0 },
  { left: '32%', size: 7, fallDuration: '16.8s', fallDelay: '-10.2s', swayDuration: '5.8s', swayDelay: '-1.8s', opacity: 0.76, wind: '26px', sway: '10px', spin: '120deg', variant: 2 },
  { left: '37%', size: 16, fallDuration: '13.2s', fallDelay: '-4.0s', swayDuration: '4.8s', swayDelay: '-2.9s', opacity: 0.86, wind: '44px', sway: '17px', spin: '-180deg', variant: 1 },
  { left: '42%', size: 13, fallDuration: '11.9s', fallDelay: '-7.3s', swayDuration: '4.3s', swayDelay: '-0.7s', opacity: 0.9, wind: '54px', sway: '15px', spin: '180deg', variant: 0 },
  { left: '48%', size: 8, fallDuration: '15.2s', fallDelay: '-1.7s', swayDuration: '5.2s', swayDelay: '-3.6s', opacity: 0.78, wind: '34px', sway: '12px', spin: '-150deg', variant: 2 },
  { left: '53%', size: 18, fallDuration: '10.9s', fallDelay: '-9.1s', swayDuration: '4.0s', swayDelay: '-1.6s', opacity: 0.92, wind: '58px', sway: '19px', spin: '180deg', variant: 0 },
  { left: '58%', size: 14, fallDuration: '13.0s', fallDelay: '-3.6s', swayDuration: '4.7s', swayDelay: '-2.2s', opacity: 0.88, wind: '42px', sway: '16px', spin: '-180deg', variant: 1 },
  { left: '63%', size: 7, fallDuration: '17.2s', fallDelay: '-6.8s', swayDuration: '5.9s', swayDelay: '-0.4s', opacity: 0.75, wind: '28px', sway: '11px', spin: '120deg', variant: 2 },
  { left: '68%', size: 15, fallDuration: '11.4s', fallDelay: '-2.8s', swayDuration: '4.2s', swayDelay: '-2.7s', opacity: 0.88, wind: '50px', sway: '18px', spin: '-180deg', variant: 1 },
  { left: '73%', size: 20, fallDuration: '9.4s', fallDelay: '-8.1s', swayDuration: '3.7s', swayDelay: '-1.1s', opacity: 0.94, wind: '74px', sway: '23px', spin: '180deg', variant: 0 },
  { left: '78%', size: 12, fallDuration: '14.0s', fallDelay: '-4.9s', swayDuration: '5.0s', swayDelay: '-3.0s', opacity: 0.82, wind: '40px', sway: '13px', spin: '-180deg', variant: 1 },
  { left: '83%', size: 18, fallDuration: '10.6s', fallDelay: '-11.2s', swayDuration: '4.1s', swayDelay: '-1.9s', opacity: 0.9, wind: '60px', sway: '21px', spin: '180deg', variant: 0 },
  { left: '88%', size: 13, fallDuration: '13.6s', fallDelay: '-12.5s', swayDuration: '4.9s', swayDelay: '-2.5s', opacity: 0.85, wind: '44px', sway: '15px', spin: '-180deg', variant: 1 },
  { left: '93%', size: 16, fallDuration: '12.2s', fallDelay: '-5.4s', swayDuration: '4.5s', swayDelay: '-0.6s', opacity: 0.86, wind: '48px', sway: '17px', spin: '180deg', variant: 0 },
  { left: '15%', size: 8, fallDuration: '18.2s', fallDelay: '-13.4s', swayDuration: '6.1s', swayDelay: '-2.8s', opacity: 0.74, wind: '24px', sway: '11px', spin: '140deg', variant: 2 },
  { left: '51%', size: 14, fallDuration: '12.8s', fallDelay: '-10.6s', swayDuration: '4.6s', swayDelay: '-1.3s', opacity: 0.86, wind: '46px', sway: '16px', spin: '-180deg', variant: 1 },
  { left: '76%', size: 16, fallDuration: '11.2s', fallDelay: '-7.6s', swayDuration: '4.2s', swayDelay: '-2.0s', opacity: 0.9, wind: '56px', sway: '19px', spin: '180deg', variant: 0 }
];

const SnowLayer: React.FC<{ flakes: FlakeSpec[] }> = ({ flakes }) => (
  <div className="absolute inset-0 overflow-hidden">
    {flakes.map((flake, i) => (
      <span
        key={i}
        className="christmas-flake"
        style={
          {
            left: flake.left,
            animationDuration: flake.fallDuration,
            animationDelay: flake.fallDelay,
            '--flake-opacity': flake.opacity,
            '--flake-wind': flake.wind
          } as React.CSSProperties
        }
      >
        <span
          className="christmas-flake-inner"
          style={
            {
              animationDuration: flake.swayDuration,
              animationDelay: flake.swayDelay,
              '--flake-sway': flake.sway,
              '--flake-spin': flake.spin
            } as React.CSSProperties
          }
        >
          <IceCrystalSvg variant={flake.variant} size={flake.size} />
        </span>
      </span>
    ))}
  </div>
);

const IceCrystalSvg: React.FC<{ variant: 0 | 1 | 2; size: number }> = ({ variant, size }) => {
  if (variant === 2) {
    return (
      <svg width={size} height={size} viewBox="0 0 12 12" fill="none">
        <circle cx="6" cy="6" r="4.2" fill="#FFFFFF" />
        <circle cx="6" cy="6" r="2.2" fill="#E0F2FE" />
      </svg>
    );
  }

  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none">
      {[0, 60, 120].map((angle) => (
        <g key={angle} transform={`rotate(${angle} 12 12)`}>
          <line x1="12" y1="1.8" x2="12" y2="22.2" stroke="#FFFFFF" strokeWidth="1.7" strokeLinecap="round" />
          <line x1="12" y1="1.8" x2="12" y2="22.2" stroke="#BAE6FD" strokeWidth="0.6" strokeLinecap="round" opacity="0.7" />
          {variant === 0 ? (
            <>
              <path d="M9.2 5.4 L12 8.2 L14.8 5.4" stroke="#FFFFFF" strokeWidth="1.4" strokeLinecap="round" strokeLinejoin="round" />
              <path d="M9.2 18.6 L12 15.8 L14.8 18.6" stroke="#FFFFFF" strokeWidth="1.4" strokeLinecap="round" strokeLinejoin="round" />
              <path d="M10.4 3.4 L12 4.8 L13.6 3.4" stroke="#FFFFFF" strokeWidth="1.1" strokeLinecap="round" strokeLinejoin="round" />
              <path d="M10.4 20.6 L12 19.2 L13.6 20.6" stroke="#FFFFFF" strokeWidth="1.1" strokeLinecap="round" strokeLinejoin="round" />
            </>
          ) : (
            <>
              <path d="M9.6 6.2 L12 8.6 L14.4 6.2" stroke="#FFFFFF" strokeWidth="1.4" strokeLinecap="round" strokeLinejoin="round" />
              <path d="M9.6 17.8 L12 15.4 L14.4 17.8" stroke="#FFFFFF" strokeWidth="1.4" strokeLinecap="round" strokeLinejoin="round" />
            </>
          )}
        </g>
      ))}
      {variant === 0 && (
        <polygon
          points="12,9 14.6,10.5 14.6,13.5 12,15 9.4,13.5 9.4,10.5"
          fill="#E0F2FE"
          fillOpacity="0.6"
          stroke="#FFFFFF"
          strokeWidth="1"
        />
      )}
    </svg>
  );
};

const ReindeerSvg: React.FC<{
  x: number;
  y: number;
  fill: string;
  farLegFill: string;
  baseDelay: number;
  rudolph?: boolean;
}> = ({ x, y, fill, farLegFill, baseDelay, rudolph = false }) => {
  const d = (offset: number) => `${(baseDelay + offset).toFixed(2)}s`;
  return (
    <g transform={`translate(${x}, ${y})`}>
      <g className="christmas-deer-soar" style={{ animationDelay: d(0) }}>
        {/* Far legs (slightly darker for 3D depth) */}
        <path
          d="M12.5,33.5 C8,35.5 4.5,37.5 1.5,41.5 C0.2,43 1.4,44.2 3,42.8 C6.5,39.5 10.5,37.5 14.5,35.8 Z"
          fill={farLegFill}
          className="christmas-hind-stride"
          style={{ transformOrigin: '13px 33px', animationDelay: d(-0.12) }}
        />
        <path
          d="M36,30.5 C41,31.5 46,32.5 51,31 C52.6,30.5 53,32.2 51.3,33 C46,35 40.5,34.5 35.5,33 Z"
          fill={farLegFill}
          className="christmas-front-stride"
          style={{ transformOrigin: '36px 31px', animationDelay: d(-0.12) }}
        />

        {/* Sleek organic body, arched neck, head & short tail */}
        <path
          d="M10,31 C8,28.5 7,26.5 9.5,26.5 C11,26.5 12,28.5 12,31 C18,28.5 26,27.5 34,27 C39,26 42,20 44,14 C46,11 49,10 53,11 C55,11.5 56,13.5 54,14.5 C51,15.5 48,15.5 46,18 C44,22 44,27 42,31 C39,34 33,35.5 26,36 C19,36.5 13,36 10,34 Z"
          fill={fill}
        />

        {/* Near legs (bent-knee tapered silhouettes, slightly ahead in phase) */}
        <path
          d="M14,33 C9.5,35.8 6,39.2 3,44.5 C2.1,46.1 3.7,47 5,45.3 C8.2,41 11.8,37.8 16.2,35.2 Z"
          fill={fill}
          className="christmas-hind-stride"
          style={{ transformOrigin: '13px 33px', animationDelay: d(0) }}
        />
        <path
          d="M36.5,30.5 C40,34 42.5,37.5 46,41.2 C47.3,42.5 45.8,44 44.3,42.6 C40.5,39.2 37.5,35.8 34.8,32.6 Z"
          fill={fill}
          className="christmas-front-stride"
          style={{ transformOrigin: '36px 31px', animationDelay: d(0) }}
        />

        {/* Ear */}
        <path d="M44,12 L41,8 L45,10 Z" fill={fill} />
        {/* Collar & gold bell */}
        <path d="M39,21 L44,24" stroke="#DC2626" strokeWidth="2.4" strokeLinecap="round" />
        <circle cx="43" cy="24.6" r="1.4" fill="#FBBF24" />
        {/* Branching antlers */}
        <path
          d="M46,10 C45,5 43,2 40,0 M44.5,6 L47,3.5 M43,4 L40,4.5 M48,10.5 C49.5,5.5 52,2.5 55,1 M50,6 L53.5,5.5 M51.5,3.5 L50,0.5"
          stroke="#4A2912"
          strokeWidth="1.4"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        {rudolph && (
          <>
            <circle cx="55" cy="13.2" r="4.2" fill="#EF4444" className="christmas-rudolph-glow" />
            <circle cx="55" cy="13.2" r="1.7" fill="#DC2626" />
          </>
        )}
      </g>
    </g>
  );
};

interface ForestTreeSpec {
  x: number;
  y: number;
  scale: number;
  widthScale?: number;
  tilt?: number;
  bodyColor: string;
  snowOpacity: number;
}

// Irregular mountain slope groves (kecil & sedang climbing unevenly up the ridges)
const FAR_FOREST: ForestTreeSpec[] = [
  // Left slope cluster
  { x: 18, y: 286, scale: 0.62, widthScale: 0.92, tilt: -2, bodyColor: '#547B81', snowOpacity: 0.62 },
  { x: 39, y: 298, scale: 0.88, widthScale: 1.04, tilt: 1.5, bodyColor: '#4E757B', snowOpacity: 0.66 },
  { x: 58, y: 312, scale: 0.44, widthScale: 0.88, tilt: -1, bodyColor: '#638A90', snowOpacity: 0.56 },
  { x: 84, y: 292, scale: 0.74, widthScale: 1.08, tilt: 2, bodyColor: '#567E84', snowOpacity: 0.62 },
  { x: 109, y: 274, scale: 0.41, widthScale: 0.9, tilt: -1.5, bodyColor: '#6A9197', snowOpacity: 0.52 },
  { x: 146, y: 304, scale: 0.82, widthScale: 0.96, tilt: 1, bodyColor: '#52797F', snowOpacity: 0.64 },
  { x: 162, y: 318, scale: 0.48, widthScale: 1.05, tilt: -2.2, bodyColor: '#61888E', snowOpacity: 0.58 },
  { x: 208, y: 288, scale: 0.55, widthScale: 0.9, tilt: 1.8, bodyColor: '#5D848A', snowOpacity: 0.56 },
  { x: 229, y: 298, scale: 0.78, widthScale: 1.06, tilt: -1.2, bodyColor: '#547B81', snowOpacity: 0.62 },
  { x: 251, y: 326, scale: 0.42, widthScale: 0.95, tilt: 2.4, bodyColor: '#688F95', snowOpacity: 0.55 },
  { x: 288, y: 310, scale: 0.68, widthScale: 0.92, tilt: -1.6, bodyColor: '#5A8287', snowOpacity: 0.6 },
  // Natural snowy clearing around x=315..365
  { x: 374, y: 316, scale: 0.5, widthScale: 1.04, tilt: 1.4, bodyColor: '#648B91', snowOpacity: 0.56 },
  { x: 392, y: 296, scale: 0.76, widthScale: 0.9, tilt: -2, bodyColor: '#587F85', snowOpacity: 0.62 },
  { x: 408, y: 328, scale: 0.39, widthScale: 1.0, tilt: 1.2, bodyColor: '#6C9399', snowOpacity: 0.54 },
  { x: 468, y: 312, scale: 0.64, widthScale: 1.08, tilt: -1, bodyColor: '#5E858B', snowOpacity: 0.58 },
  { x: 491, y: 322, scale: 0.46, widthScale: 0.88, tilt: 2.2, bodyColor: '#678E94', snowOpacity: 0.56 },
  // Central sparse foothills
  { x: 562, y: 330, scale: 0.43, widthScale: 0.94, tilt: -1.4, bodyColor: '#6A9197', snowOpacity: 0.54 },
  { x: 583, y: 314, scale: 0.66, widthScale: 1.02, tilt: 1.5, bodyColor: '#5C8389', snowOpacity: 0.58 },
  { x: 644, y: 328, scale: 0.38, widthScale: 0.9, tilt: -1, bodyColor: '#6E959B', snowOpacity: 0.52 },
  { x: 716, y: 320, scale: 0.58, widthScale: 1.06, tilt: 1.8, bodyColor: '#61888E', snowOpacity: 0.56 },
  { x: 734, y: 334, scale: 0.41, widthScale: 0.88, tilt: -2, bodyColor: '#6B9298', snowOpacity: 0.54 },
  // Right foothills & slope groves
  { x: 804, y: 306, scale: 0.72, widthScale: 0.95, tilt: 1.2, bodyColor: '#587F85', snowOpacity: 0.6 },
  { x: 826, y: 324, scale: 0.48, widthScale: 1.06, tilt: -1.5, bodyColor: '#658C92', snowOpacity: 0.56 },
  { x: 848, y: 314, scale: 0.84, widthScale: 1.02, tilt: 2.1, bodyColor: '#52797F', snowOpacity: 0.64 },
  { x: 912, y: 328, scale: 0.44, widthScale: 0.92, tilt: -1.2, bodyColor: '#688F95', snowOpacity: 0.55 },
  { x: 954, y: 294, scale: 0.7, widthScale: 1.04, tilt: 1.6, bodyColor: '#5A8287', snowOpacity: 0.6 },
  { x: 974, y: 316, scale: 0.52, widthScale: 0.9, tilt: -2.3, bodyColor: '#62898F', snowOpacity: 0.56 },
  { x: 1018, y: 282, scale: 0.6, widthScale: 0.96, tilt: 1.2, bodyColor: '#5E858B', snowOpacity: 0.58 },
  // Right alpine ridge behind cabin & Christmas spruce
  { x: 1168, y: 308, scale: 0.66, widthScale: 1.04, tilt: -1.5, bodyColor: '#5A8287', snowOpacity: 0.6 },
  { x: 1264, y: 290, scale: 0.82, widthScale: 0.94, tilt: 1.8, bodyColor: '#52797F', snowOpacity: 0.64 },
  { x: 1292, y: 316, scale: 0.46, widthScale: 1.06, tilt: -1, bodyColor: '#648B91', snowOpacity: 0.56 },
  { x: 1338, y: 284, scale: 0.76, widthScale: 0.92, tilt: 2, bodyColor: '#557C82', snowOpacity: 0.62 },
  { x: 1378, y: 302, scale: 0.54, widthScale: 1.04, tilt: -1.8, bodyColor: '#60868B', snowOpacity: 0.58 },
  { x: 1412, y: 278, scale: 0.86, widthScale: 0.96, tilt: 1.4, bodyColor: '#50777D', snowOpacity: 0.65 }
];

// Mid-valley wild clusters (mix of kecil, sedang, and besar at uneven depths)
const MID_FOREST: ForestTreeSpec[] = [
  // Dense left grove
  { x: 34, y: 304, scale: 1.56, widthScale: 1.06, tilt: -1.8, bodyColor: '#22493E', snowOpacity: 0.94 },
  { x: 64, y: 342, scale: 0.68, widthScale: 0.92, tilt: 2.2, bodyColor: '#326658', snowOpacity: 0.86 },
  { x: 96, y: 318, scale: 1.12, widthScale: 0.95, tilt: -1, bodyColor: '#29574B', snowOpacity: 0.9 },
  { x: 138, y: 334, scale: 1.42, widthScale: 1.04, tilt: 1.6, bodyColor: '#21483D', snowOpacity: 0.93 },
  { x: 182, y: 348, scale: 0.58, widthScale: 0.9, tilt: -2, bodyColor: '#35695B', snowOpacity: 0.84 },
  { x: 242, y: 316, scale: 1.32, widthScale: 0.98, tilt: 1.2, bodyColor: '#265246', snowOpacity: 0.92 },
  { x: 268, y: 346, scale: 0.72, widthScale: 1.08, tilt: -1.6, bodyColor: '#316356', snowOpacity: 0.86 },
  // Scattered central-left grove
  { x: 348, y: 336, scale: 0.96, widthScale: 0.92, tilt: 2, bodyColor: '#2B5B4E', snowOpacity: 0.88 },
  { x: 378, y: 312, scale: 1.48, widthScale: 1.05, tilt: -1.4, bodyColor: '#20473C', snowOpacity: 0.93 },
  { x: 432, y: 354, scale: 0.56, widthScale: 0.96, tilt: 1.5, bodyColor: '#34685A', snowOpacity: 0.84 },
  { x: 486, y: 338, scale: 1.08, widthScale: 1.02, tilt: -2.2, bodyColor: '#275347', snowOpacity: 0.9 },
  // Central valley low cluster (keeps login card bottom open & calm)
  { x: 592, y: 356, scale: 0.64, widthScale: 0.94, tilt: 1.8, bodyColor: '#316356', snowOpacity: 0.85 },
  { x: 618, y: 340, scale: 0.92, widthScale: 1.06, tilt: -1.2, bodyColor: '#29574B', snowOpacity: 0.88 },
  { x: 678, y: 360, scale: 0.54, widthScale: 0.9, tilt: 2.1, bodyColor: '#35695B', snowOpacity: 0.84 },
  { x: 762, y: 344, scale: 0.88, widthScale: 0.96, tilt: -1.6, bodyColor: '#2B5B4E', snowOpacity: 0.88 },
  { x: 794, y: 322, scale: 1.38, widthScale: 1.04, tilt: 1.2, bodyColor: '#224A3F', snowOpacity: 0.92 },
  // Right-center grove approaching cabin
  { x: 874, y: 352, scale: 0.62, widthScale: 1.05, tilt: -2, bodyColor: '#326658', snowOpacity: 0.85 },
  { x: 922, y: 326, scale: 1.18, widthScale: 0.94, tilt: 1.6, bodyColor: '#265246', snowOpacity: 0.9 },
  { x: 964, y: 346, scale: 0.78, widthScale: 1.08, tilt: -1, bodyColor: '#2F5F52', snowOpacity: 0.88 },
  { x: 1006, y: 318, scale: 1.52, widthScale: 1.02, tilt: 1.4, bodyColor: '#1F463B', snowOpacity: 0.94 },
  // Right forest beside cabin & golden spruce
  { x: 1272, y: 328, scale: 1.14, widthScale: 0.95, tilt: -1.5, bodyColor: '#275347', snowOpacity: 0.9 },
  { x: 1306, y: 306, scale: 1.62, widthScale: 1.06, tilt: 1.8, bodyColor: '#1F463B', snowOpacity: 0.94 },
  { x: 1358, y: 340, scale: 0.82, widthScale: 0.92, tilt: -2.1, bodyColor: '#2E5E51', snowOpacity: 0.88 },
  { x: 1396, y: 320, scale: 1.44, widthScale: 1.04, tilt: 1, bodyColor: '#21483D', snowOpacity: 0.93 }
];

// Dramatic foreground alpine trees (sangat besar, besar, sedang & kecil tucked asymmetrically)
const NEAR_FOREST: ForestTreeSpec[] = [
  // Towering far-left sentinel pair + saplings
  { x: 8, y: 332, scale: 2.24, widthScale: 1.08, tilt: 1.5, bodyColor: '#16362E', snowOpacity: 0.96 },
  { x: 74, y: 382, scale: 1.12, widthScale: 0.94, tilt: -2, bodyColor: '#21493E', snowOpacity: 0.92 },
  { x: 112, y: 406, scale: 0.6, widthScale: 1.05, tilt: 2.4, bodyColor: '#285548', snowOpacity: 0.88 },
  { x: 156, y: 356, scale: 1.68, widthScale: 1.02, tilt: -1.2, bodyColor: '#1A3E35', snowOpacity: 0.95 },
  // Left-mid irregular cluster
  { x: 222, y: 398, scale: 0.84, widthScale: 0.9, tilt: 1.8, bodyColor: '#244E42', snowOpacity: 0.9 },
  { x: 298, y: 368, scale: 1.38, widthScale: 1.06, tilt: -1.6, bodyColor: '#1D443A', snowOpacity: 0.93 },
  { x: 336, y: 412, scale: 0.56, widthScale: 0.96, tilt: 2.1, bodyColor: '#29574B', snowOpacity: 0.88 },
  // Foreground rolling valley accents (varied small/medium with one large off-center)
  { x: 454, y: 390, scale: 1.02, widthScale: 0.92, tilt: -1.4, bodyColor: '#21493E', snowOpacity: 0.92 },
  { x: 526, y: 416, scale: 0.54, widthScale: 1.04, tilt: 1.6, bodyColor: '#29574B', snowOpacity: 0.86 },
  { x: 558, y: 378, scale: 1.28, widthScale: 1.05, tilt: -2, bodyColor: '#1D443A', snowOpacity: 0.92 },
  { x: 696, y: 408, scale: 0.68, widthScale: 0.94, tilt: 1.8, bodyColor: '#255044', snowOpacity: 0.88 },
  { x: 836, y: 376, scale: 1.46, widthScale: 0.98, tilt: -1.2, bodyColor: '#1B4036', snowOpacity: 0.94 },
  { x: 882, y: 414, scale: 0.62, widthScale: 1.06, tilt: 2.2, bodyColor: '#285548', snowOpacity: 0.88 },
  { x: 966, y: 386, scale: 1.06, widthScale: 0.95, tilt: -1.5, bodyColor: '#21493E', snowOpacity: 0.92 },
  // Right foreground sentinel cluster + towering giant
  { x: 1038, y: 358, scale: 1.88, widthScale: 1.04, tilt: 1.4, bodyColor: '#173A31', snowOpacity: 0.95 },
  { x: 1122, y: 412, scale: 0.58, widthScale: 0.92, tilt: -1.8, bodyColor: '#29574B', snowOpacity: 0.88 },
  { x: 1278, y: 392, scale: 0.94, widthScale: 1.06, tilt: 1.6, bodyColor: '#234D41', snowOpacity: 0.9 },
  { x: 1336, y: 350, scale: 1.98, widthScale: 1.08, tilt: -1.6, bodyColor: '#16362E', snowOpacity: 0.96 },
  { x: 1384, y: 404, scale: 0.72, widthScale: 0.92, tilt: 2, bodyColor: '#255044', snowOpacity: 0.9 },
  { x: 1428, y: 334, scale: 2.34, widthScale: 1.05, tilt: -1.2, bodyColor: '#14322A', snowOpacity: 0.96 }
];

const SPRUCE_TIERS = [
  // Bottom to top: slender Nordic spruce proportions (width ~±15, height ~52)
  {
    green: 'M0,33 C-5,39 -11,44 -15.5,46.5 C-11.5,47.8 -7,46.8 -3.5,48 C-1,48.6 1,48.6 3.5,48 C7,46.8 11.5,47.8 15.5,46.5 C11,44 5,39 0,33 Z',
    shade: 'M0,33 C5,39 11,44 15.5,46.5 C11.5,47.8 7,46.8 3.5,48 C1.5,48.4 0,48 0,47 Z',
    snow: 'M-15.5,46.5 C-11.5,44.2 -8.5,41.6 -6.2,39.4 C-6.8,42 -9.4,44.5 -11.4,45.8 C-13,46.7 -14.4,47 -15.5,46.5 Z M0,33 C-2.2,35.8 -4.4,38.2 -6.2,39.4 C-3.6,38.6 -1.5,38 0,38.8 C1.5,38 3.6,38.6 6.2,39.4 C4.4,38.2 2.2,35.8 0,33 Z'
  },
  {
    green: 'M0,25 C-4.6,31 -9.8,35.5 -13.8,38.2 C-10.2,39.4 -6.2,38.5 -3,39.6 C-0.8,40.2 0.8,40.2 3,39.6 C6.2,38.5 10.2,39.4 13.8,38.2 C9.8,35.5 4.6,31 0,25 Z',
    shade: 'M0,25 C4.6,31 9.8,35.5 13.8,38.2 C10.2,39.4 6.2,38.5 3,39.6 C1.2,40 0,39.5 0,38.5 Z',
    snow: 'M-13.8,38.2 C-10,35.8 -7.2,33.2 -5.2,31.2 C-5.8,33.6 -8.2,36.2 -10.2,37.4 C-11.6,38.2 -12.8,38.6 -13.8,38.2 Z M-4.2,33.8 C-1.8,34.4 -0.4,34.2 1.2,33.6 C3.4,34.8 6,36.6 8.8,37.8 C5.5,37.6 3.2,36.2 0.8,35.2 C-1.4,35.8 -2.8,35.2 -4.2,33.8 Z'
  },
  {
    green: 'M0,17 C-4.2,23 -8.5,27.2 -11.8,29.8 C-8.6,31 -5.2,30.2 -2.4,31.2 C-0.6,31.8 0.6,31.8 2.4,31.2 C5.2,30.2 8.6,31 11.8,29.8 C8.5,27.2 4.2,23 0,17 Z',
    shade: 'M0,17 C4.2,23 8.5,27.2 11.8,29.8 C8.6,31 5.2,30.2 2.4,31.2 C1,31.6 0,31.2 0,30.2 Z',
    snow: 'M-11.8,29.8 C-8.4,27.4 -5.8,25 -4.2,23 C-4.8,25.2 -6.8,27.6 -8.6,28.8 C-9.8,29.6 -10.8,30 -11.8,29.8 Z M-3.2,26 C-1.2,26.6 0.2,26.4 1.6,25.8 C3.6,27 5.8,28.4 7.8,29.4 C5,29.2 3,28 1,27.1 C-0.8,27.6 -2,27 -3.2,26 Z'
  },
  {
    green: 'M0,9.5 C-3.6,15 -7.2,19 -9.8,21.6 C-7,22.6 -4.2,22 -1.8,22.8 C0,23.4 0,23.4 1.8,22.8 C4.2,22 7,22.6 9.8,21.6 C7.2,19 3.6,15 0,9.5 Z',
    shade: 'M0,9.5 C3.6,15 7.2,19 9.8,21.6 C7,22.6 4.2,22 1.8,22.8 C0.6,23.1 0,22.8 0,22 Z',
    snow: 'M-9.8,21.6 C-6.8,19.4 -4.6,17.2 -3.2,15.4 C-3.8,17.4 -5.4,19.6 -7,20.6 C-8.1,21.3 -9,21.7 -9.8,21.6 Z M-2.2,18 C-0.6,18.5 0.6,18.3 1.8,17.8 C3.4,18.8 5,20 6.6,20.9 C4.4,20.8 2.8,19.8 1,19 C-0.4,19.4 -1.4,18.9 -2.2,18 Z'
  },
  {
    green: 'M0,0 C-2.4,5.4 -5,10.2 -7.2,13.4 C-4.8,14.2 -2.6,13.8 -0.8,14.4 C0,14.6 0,14.6 0.8,14.4 C2.6,13.8 4.8,14.2 7.2,13.4 C5,10.2 2.4,5.4 0,0 Z',
    shade: 'M0,0 C2.4,5.4 5,10.2 7.2,13.4 C4.8,14.2 2.6,13.8 0.8,14.4 C0.2,14.5 0,14.2 0,13.4 Z',
    snow: 'M0,0 C-1.8,4 -3.8,7.8 -5.4,10.4 C-3.6,9.4 -1.8,8.8 0,9.4 C1.6,8.8 3.2,9.2 4.6,10 C3.2,7.4 1.6,3.8 0,0 Z'
  }
];

const SpruceTree: React.FC<{
  x: number;
  y: number;
  scale?: number;
  widthScale?: number;
  tilt?: number;
  bodyColor?: string;
  snowOpacity?: number;
}> = ({ x, y, scale = 1, widthScale = 1, tilt = 0, bodyColor = '#234D41', snowOpacity = 0.94 }) => (
  <g transform={`translate(${x} ${y}) rotate(${tilt}) scale(${scale * widthScale} ${scale})`}>
    <rect x="-2" y="45" width="4" height="10" rx="0.8" fill="#4A382B" />
    {SPRUCE_TIERS.map((tier, i) => (
      <g key={i}>
        <path d={tier.green} fill={bodyColor} />
        <path d={tier.shade} fill="#0A1C18" opacity="0.16" />
        <path d={tier.snow} fill="#FFFFFF" opacity={snowOpacity} />
      </g>
    ))}
  </g>
);

export const CardSnowCap: React.FC = () => (
  <svg
    aria-hidden="true"
    viewBox="0 0 400 30"
    preserveAspectRatio="none"
    className="pointer-events-none select-none absolute -top-[15px] -inset-x-[1px] w-[calc(100%+2px)] h-[30px]"
  >
    <defs>
      <linearGradient id="cardSnowGrad" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stopColor="#FFFFFF" />
        <stop offset="68%" stopColor="#F8FBFE" />
        <stop offset="100%" stopColor="#E6F1FA" />
      </linearGradient>
    </defs>
    {/* Soft ice-blue contact shadow under snow overhang */}
    <path
      d="M2,27 C12,24 28,20 56,23 C90,26 118,19 156,22 C196,25 232,18 276,22 C318,25 352,20 380,23 C391,24 396,26 398,28 L398,29 L2,29 Z"
      fill="#B8D2E8"
      opacity="0.32"
    />
    {/* Pillowy fresh snowdrift hugging both top rounded corners seamlessly */}
    <path
      d="M1,26 C1,16 14,9 36,10 C58,11 72,4 106,6 C138,8 156,11 190,7 C224,3 252,2 288,7 C322,12 344,7 368,10 C387,12 399,17 399,26 C394,28 386,25 376,23 C356,19 332,26 304,22 C272,18 244,26 208,22 C172,18 140,26 104,22 C70,18 44,26 20,23 C10,22 4,24 1,26 Z"
      fill="url(#cardSnowGrad)"
    />
  </svg>
);

const ChristmasLoginScene: React.FC = () => {
  return (
    <div aria-hidden="true" className="pointer-events-none select-none absolute inset-0 overflow-hidden">
      {/* Soft winter sun & clouds */}
      <div className="absolute top-[10%] left-[8%] sm:left-[12%] h-24 w-24 sm:h-32 sm:w-32 rounded-full bg-white/90 shadow-[0_0_80px_30px_rgba(255,255,255,0.85)]" />
      <svg
        viewBox="0 0 1440 220"
        preserveAspectRatio="none"
        className="absolute top-[14%] inset-x-0 w-full h-36 opacity-55"
      >
        <path d="M160,92 C180,68 220,66 244,82 C264,62 308,68 320,92 Z" fill="#FFFFFF" />
        <path d="M980,76 C1006,44 1062,44 1088,68 C1114,48 1168,54 1184,76 Z" fill="#FFFFFF" />
        <path d="M640,56 C656,40 692,40 708,52 C724,42 752,44 762,56 Z" fill="#FFFFFF" />
      </svg>

      {/* Smoothly gliding Santa sleigh & leaping reindeer silhouette */}
      <div className="christmas-santa">
        <div className="christmas-santa-glide">
          <svg width="210" height="68" viewBox="0 0 260 84" fill="none">
            {/* Subtle twinkling golden trail sparkles */}
            <g className="christmas-sparkle" style={{ animationDelay: '0s' }}>
              <path d="M12,50 L13.5,45.5 L15,50 L19.5,51.5 L15,53 L13.5,57.5 L12,53 L7.5,51.5 Z" fill="#F59E0B" />
            </g>
            <g className="christmas-sparkle" style={{ animationDelay: '0.45s' }}>
              <path d="M28,42 L29,39 L30,42 L33,43 L30,44 L29,47 L28,44 L25,43 Z" fill="#FBBF24" />
            </g>
            <g className="christmas-sparkle" style={{ animationDelay: '0.9s' }}>
              <path d="M40,56 L41,53.5 L42,56 L44.5,57 L42,58 L41,60.5 L40,58 L37.5,57 Z" fill="#F59E0B" />
            </g>

            {/* Reins connecting Santa's hand cleanly to both reindeer collars */}
            <path d="M112,43 C134,51 156,50 178,41" fill="none" stroke="#78350F" strokeWidth="1.25" strokeLinecap="round" opacity="0.88" />
            <path d="M112,43 C152,56 196,50 236,32" fill="none" stroke="#78350F" strokeWidth="1.15" strokeLinecap="round" opacity="0.8" />

            {/* Gift sack tucked in rear of sleigh */}
            <path
              d="M57,46 C53,39 56,31 64,31 C68,28 73,29 76,34 C81,35 83,42 79,48 Z"
              fill="#7C4A27"
            />
            <rect x="61" y="25" width="7" height="7" rx="1" fill="#15803D" transform="rotate(-14 64 28)" />
            <path d="M64.5,25 L64.5,32 M61,28.5 L68,28.5" stroke="#FBBF24" strokeWidth="1.1" transform="rotate(-14 64 28)" />

            {/* Seated Santa profile inside sleigh */}
            <g>
              {/* Crimson coat body */}
              <path
                d="M78,49 C78,40 84,35 92,35 C99,35 103,40 104,49 Z"
                fill="#B91C1C"
              />
              {/* Arm reaching forward to hold reins */}
              <path
                d="M96,40 C102,40 107,41 112,43"
                stroke="#B91C1C"
                strokeWidth="4.2"
                strokeLinecap="round"
              />
              <circle cx="112.5" cy="43" r="2" fill="#FFFFFF" />
              {/* Head & flowing white beard */}
              <circle cx="94" cy="30.5" r="4.6" fill="#FDE6C4" />
              <path
                d="M91,31.5 C91,35.5 96,39 101.5,37.5 C99.5,34.5 98,32 95.5,31.5 Z"
                fill="#FFFFFF"
              />
              {/* Fur trim & curved drooping Santa hat */}
              <path
                d="M88.5,28.5 C91,26.5 97,26.5 99.5,29 L98.5,30.5 C96,28.5 91.5,28.5 89,30.5 Z"
                fill="#FFFFFF"
              />
              <path
                d="M89.5,28 C90,22 86.5,19 82,21 C85,17 94,17 98.5,28 Z"
                fill="#B91C1C"
              />
              <circle cx="81.5" cy="21.5" r="2.2" fill="#FFFFFF" />
            </g>

            {/* Classic curved crimson & gold sleigh */}
            <path
              d="M52,36 C56,34 61,39 63,45 L103,45 C109,45 116,42 119,37 C121,44 118,54 110,59 L62,59 C54,59 49,49 52,36 Z"
              fill="#B91C1C"
            />
            <path
              d="M52,38 C56,36 60,41 62,47 L104,47 C109,47 115,44 118,39"
              fill="none"
              stroke="#F59E0B"
              strokeWidth="2"
              strokeLinecap="round"
            />
            {/* Sleigh struts & gracefully scrolling runner */}
            <path d="M68,59 L67,67 M102,59 L103,67" stroke="#92400E" strokeWidth="2.4" strokeLinecap="round" />
            <path
              d="M46,65 C51,69 62,69 78,68 L108,67 C119,66 127,62 129,56 C130,52 127,49 123,51 C121,52 121,55 124,55"
              stroke="#92400E"
              strokeWidth="2.8"
              strokeLinecap="round"
              strokeLinejoin="round"
            />

            {/* Back leaping reindeer */}
            <ReindeerSvg x={136} y={18} fill="#6B3F22" farLegFill="#522F18" baseDelay={-0.29} />

            {/* Lead leaping reindeer (Rudolph) */}
            <ReindeerSvg x={194} y={9} fill="#7D4A29" farLegFill="#5E361C" baseDelay={0} rudolph />
          </svg>
        </div>
      </div>

      {/* Background distant snow specks (behind mountains for depth) */}
      <SnowLayer flakes={BACK_FLAKES} />

      {/* Layered Nordic alpine landscape, valley mist, spruce forest & cozy cabin */}
      <svg
        viewBox="0 0 1440 460"
        preserveAspectRatio="xMidYMax slice"
        className="absolute bottom-0 inset-x-0 w-full h-[50vh] min-h-[290px] max-h-[460px]"
      >
        <defs>
          <linearGradient id="farRidgeGrad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#BFD9EE" />
            <stop offset="68%" stopColor="#DCEBF7" />
            <stop offset="100%" stopColor="#F4F9FE" />
          </linearGradient>
          <linearGradient id="peakShadowGrad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#6D93B7" />
            <stop offset="55%" stopColor="#94B5D3" />
            <stop offset="100%" stopColor="#CFE3F3" />
          </linearGradient>
          <linearGradient id="peakLightGrad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#8DB2D3" />
            <stop offset="55%" stopColor="#B4CFE6" />
            <stop offset="100%" stopColor="#E1EFFA" />
          </linearGradient>
          <linearGradient id="peakSnowGrad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#FFFFFF" />
            <stop offset="100%" stopColor="#E4F0FA" />
          </linearGradient>
          <linearGradient id="valleyMistGrad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#FFFFFF" stopOpacity="0" />
            <stop offset="55%" stopColor="#FFFFFF" stopOpacity="0.62" />
            <stop offset="100%" stopColor="#FFFFFF" stopOpacity="0.92" />
          </linearGradient>
          <linearGradient id="snowSlopeBack" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#DCEAF6" />
            <stop offset="100%" stopColor="#F2F8FD" />
          </linearGradient>
          <linearGradient id="snowSlopeMid" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#EEF5FC" />
            <stop offset="100%" stopColor="#FAFDFF" />
          </linearGradient>
          <linearGradient id="snowSlopeFront" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#FFFFFF" />
            <stop offset="100%" stopColor="#EFF6FC" />
          </linearGradient>
          <radialGradient id="warmGlow" cx="50%" cy="50%" r="50%">
            <stop offset="0%" stopColor="#FDE68A" stopOpacity="0.82" />
            <stop offset="50%" stopColor="#F59E0B" stopOpacity="0.22" />
            <stop offset="100%" stopColor="#F59E0B" stopOpacity="0" />
          </radialGradient>
        </defs>

        {/* Distant hazy mountain range */}
        <path
          d="M0,460 L0,278 Q80,235 165,205 Q255,248 340,262 Q430,224 520,256 Q620,295 725,288 Q825,232 925,254 Q1020,218 1110,248 Q1210,185 1300,220 Q1380,242 1440,226 L1440,460 Z"
          fill="url(#farRidgeGrad)"
        />

        {/* Left majestic alpine massif */}
        <path d="M-40,460 L152,138 L370,460 Z" fill="url(#peakLightGrad)" />
        <path d="M152,138 L174,218 L196,268 L370,460 L236,460 L170,310 Z" fill="url(#peakShadowGrad)" />
        {/* Natural irregular snow cap */}
        <path
          d="M152,138 L108,214 L126,204 L138,224 L156,208 L170,228 L184,210 L204,226 L152,138 Z"
          fill="url(#peakSnowGrad)"
        />
        <path d="M152,138 L170,228 L184,210 L204,226 Z" fill="#D4E6F5" opacity="0.72" />

        {/* Secondary left ridge */}
        <path d="M168,460 L328,212 L488,460 Z" fill="url(#peakLightGrad)" opacity="0.92" />
        <path d="M328,212 L348,295 L488,460 L388,460 Z" fill="url(#peakShadowGrad)" opacity="0.88" />
        <path
          d="M328,212 L292,272 L310,264 L326,280 L344,262 L364,276 Z"
          fill="url(#peakSnowGrad)"
        />

        {/* Far-right alpine massif */}
        <path d="M1000,460 L1254,104 L1480,460 Z" fill="url(#peakLightGrad)" />
        <path d="M1254,104 L1278,195 L1305,280 L1480,460 L1328,460 L1265,305 Z" fill="url(#peakShadowGrad)" />
        <path
          d="M1254,104 L1182,206 L1208,194 L1228,220 L1252,198 L1276,222 L1296,198 L1324,218 Z"
          fill="url(#peakSnowGrad)"
        />
        <path d="M1254,104 L1276,222 L1296,198 L1324,218 Z" fill="#D4E6F5" opacity="0.72" />

        {/* Secondary right ridge */}
        <path d="M880,460 L1052,218 L1220,460 Z" fill="url(#peakLightGrad)" opacity="0.92" />
        <path d="M1052,218 L1072,298 L1220,460 L1106,460 Z" fill="url(#peakShadowGrad)" opacity="0.88" />
        <path
          d="M1052,218 L1016,272 L1038,262 L1054,280 L1072,262 L1092,276 Z"
          fill="url(#peakSnowGrad)"
        />

        {/* Soft atmospheric valley mist at the base of the peaks */}
        <rect x="0" y="255" width="1440" height="125" fill="url(#valleyMistGrad)" />

        {/* Distant misty spruce forest lining the entire mountain base */}
        <g opacity="0.52">
          {FAR_FOREST.map((tree, idx) => (
            <SpruceTree key={`far-${idx}`} {...tree} />
          ))}
        </g>

        {/* Back sculpted snow slope */}
        <path
          d="M0,348 Q200,308 420,356 T960,354 Q1220,318 1440,340 L1440,460 L0,460 Z"
          fill="url(#snowSlopeBack)"
        />

        {/* Mid-ground Nordic spruce forest spanning full valley width */}
        {MID_FOREST.map((tree, idx) => (
          <SpruceTree key={`mid-${idx}`} {...tree} />
        ))}

        {/* Cozy snow-roofed alpine cabin nestled in the right valley */}
        <g transform="translate(1078, 304)">
          {/* Soft ambient window glow */}
          <circle cx="38" cy="40" r="36" fill="url(#warmGlow)" opacity="0.6" />
          {/* Gentle chimney smoke wisps */}
          <path
            d="M52,4 Q48,-6 54,-14 Q60,-22 54,-30"
            fill="none"
            stroke="#FFFFFF"
            strokeWidth="3.5"
            strokeLinecap="round"
            opacity="0.55"
          />
          <rect x="48" y="4" width="9" height="16" fill="#64748B" rx="1" />
          {/* Timber walls */}
          <rect x="12" y="28" width="52" height="30" fill="#7C563C" rx="1.5" />
          <polygon points="12,28 38,9 64,28" fill="#6B4830" />
          {/* Roof snow blanket */}
          <path
            d="M4,30 L38,5 L72,30 C70,33 65,33 61,30 L38,13 L15,30 C11,33 6,33 4,30 Z"
            fill="#FFFFFF"
          />
          <path d="M8,28 L38,6.5 L68,28" fill="none" stroke="#DCEBF7" strokeWidth="1.6" strokeLinecap="round" />
          {/* Door & warm glowing windows */}
          <rect x="33" y="42" width="10" height="16" rx="1.5" fill="#4A3222" />
          <rect x="18" y="37" width="10" height="10" rx="1" fill="#FDE68A" stroke="#5C3D28" strokeWidth="1.2" />
          <path d="M23,37 L23,47 M18,42 L28,42" stroke="#5C3D28" strokeWidth="0.9" />
          <rect x="48" y="37" width="10" height="10" rx="1" fill="#FDE68A" stroke="#5C3D28" strokeWidth="1.2" />
          <path d="M53,37 L53,47 M48,42 L58,42" stroke="#5C3D28" strokeWidth="0.9" />
        </g>

        {/* Elegant champagne-gold lit Christmas spruce */}
        <g transform="translate(1206, 286)">
          <circle cx="0" cy="-4" r="24" fill="url(#warmGlow)" opacity="0.85" />
          <SpruceTree x={0} y={0} scale={1.72} bodyColor="#1B4639" snowOpacity={0.78} />
          {/* Minimalist warm golden star */}
          <path
            d="M0,-14 L2.2,-6.8 L9.5,-6.8 L3.6,-2.4 L5.8,4.6 L0,0.4 L-5.8,4.6 L-3.6,-2.4 L-9.5,-6.8 L-2.2,-6.8 Z"
            fill="#FBBF24"
          />
          {/* Delicate warm fairy-light dots */}
          <circle cx="-8" cy="24" r="1.9" fill="#FDE68A" />
          <circle cx="6" cy="29" r="1.7" fill="#FCD34D" />
          <circle cx="-15" cy="44" r="2.1" fill="#FDE68A" />
          <circle cx="2" cy="42" r="1.9" fill="#FBBF24" />
          <circle cx="14" cy="48" r="1.8" fill="#FDE68A" />
          <circle cx="-22" cy="64" r="2.2" fill="#FCD34D" />
          <circle cx="-5" cy="60" r="2" fill="#FDE68A" />
          <circle cx="11" cy="65" r="2.2" fill="#FBBF24" />
          <circle cx="24" cy="72" r="1.9" fill="#FDE68A" />
          <circle cx="-16" cy="78" r="1.9" fill="#FBBF24" />
          <circle cx="4" cy="79" r="2.1" fill="#FDE68A" />
          <circle cx="29" cy="80" r="1.8" fill="#FCD34D" />
        </g>

        {/* Mid snowdrift wrapping bases naturally */}
        <path
          d="M0,376 Q280,338 560,388 T1120,372 Q1290,356 1440,368 L1440,460 L0,460 Z"
          fill="url(#snowSlopeMid)"
        />

        {/* Dense foreground mountain spruce forest (varied tall & small trees) */}
        {NEAR_FOREST.map((tree, idx) => (
          <SpruceTree key={`near-${idx}`} {...tree} />
        ))}

        {/* Crisp foreground snow ridge with subtle ice-blue shadow lip */}
        <path
          d="M0,404 Q320,374 680,414 Q1040,444 1440,394 L1440,460 L0,460 Z"
          fill="url(#snowSlopeFront)"
        />
        <path
          d="M0,404 Q320,374 680,414 Q1040,444 1440,394"
          fill="none"
          stroke="#DCEBF7"
          strokeWidth="2"
          opacity="0.85"
        />
      </svg>

      {/* Foreground 6-pointed ice crystal snowflakes (in front of mountains all the way down) */}
      <SnowLayer flakes={FRONT_FLAKES} />
    </div>
  );
};

export default ChristmasLoginScene;
