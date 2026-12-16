import type { SVGProps } from "react";

/** Icones de linha, tracado uniforme. Sem emoji: o visual fica sobrio e igual em todo aparelho. */
type P = SVGProps<SVGSVGElement>;

function Bottom({ children, ...p }: P) {
  return (
    <svg
      viewBox="0 0 24 24"
      width="24"
      height="24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden
      {...p}
    >
      {children}
    </svg>
  );
}

export const HangerIcon = (p: P) => (
  <Bottom {...p}>
    <path d="M12 6.5a2 2 0 1 0-2-2" />
    <path d="M12 6.5v2L3.5 14.2a1.4 1.4 0 0 0 .8 2.5h15.4a1.4 1.4 0 0 0 .8-2.5L12 8.5" />
  </Bottom>
);

export const LayersIcon = (p: P) => (
  <Bottom {...p}>
    <path d="M12 3 3 8l9 5 9-5-9-5Z" />
    <path d="m3 12.5 9 5 9-5" />
    <path d="m3 17 9 5 9-5" />
  </Bottom>
);

export const CalendarIcon = (p: P) => (
  <Bottom {...p}>
    <rect x="3.5" y="5" width="17" height="15.5" rx="3" />
    <path d="M3.5 10h17M8 3v4M16 3v4" />
  </Bottom>
);

export const MenuIcon = (p: P) => (
  <Bottom {...p}>
    <path d="M4 7h16M4 12h16M4 17h10" />
  </Bottom>
);

export const BackIcon = (p: P) => (
  <Bottom {...p}>
    <path d="M15 5 8 12l7 7" />
  </Bottom>
);

export const ArrowIcon = (p: P) => (
  <Bottom {...p}>
    <path d="m9 5 7 7-7 7" />
  </Bottom>
);

export const PlusIcon = (p: P) => (
  <Bottom {...p}>
    <path d="M12 5v14M5 12h14" />
  </Bottom>
);

export const SearchIcon = (p: P) => (
  <Bottom {...p}>
    <circle cx="11" cy="11" r="6.5" />
    <path d="m16 16 4 4" />
  </Bottom>
);

export const FilterIcon = (p: P) => (
  <Bottom {...p}>
    <path d="M4 7h9M17 7h3M4 17h3M11 17h9" />
    <circle cx="15" cy="7" r="2" />
    <circle cx="9" cy="17" r="2" />
  </Bottom>
);

export const CloseIcon = (p: P) => (
  <Bottom {...p}>
    <path d="m6 6 12 12M18 6 6 18" />
  </Bottom>
);

export const CheckIcon = (p: P) => (
  <Bottom {...p}>
    <path d="m5 12.5 4.5 4.5L19 7.5" />
  </Bottom>
);

export const CameraIcon = (p: P) => (
  <Bottom {...p}>
    <path d="M4 8.5A2.5 2.5 0 0 1 6.5 6H8l1.2-1.8h5.6L16 6h1.5A2.5 2.5 0 0 1 20 8.5v8A2.5 2.5 0 0 1 17.5 19h-11A2.5 2.5 0 0 1 4 16.5v-8Z" />
    <circle cx="12" cy="12.5" r="3.3" />
  </Bottom>
);

export const ImageIcon = (p: P) => (
  <Bottom {...p}>
    <rect x="3.5" y="4.5" width="17" height="15" rx="3" />
    <circle cx="9" cy="10" r="1.6" />
    <path d="m4 17 5-4.5 4 3.5 3-2.5 4 3.5" />
  </Bottom>
);

export const LogoutIcon = (p: P) => (
  <Bottom {...p}>
    <path d="M14 4.5h3.5A2.5 2.5 0 0 1 20 7v10a2.5 2.5 0 0 1-2.5 2.5H14M10 8l-4 4 4 4M6 12h10" />
  </Bottom>
);

export const HeartIcon = ({ filled, ...p }: P & { filled?: boolean }) => (
  <Bottom {...p} fill={filled ? "currentColor" : "none"}>
    <path d="M12 20.5s-7.5-4.6-7.5-10.2A4.3 4.3 0 0 1 12 7.6a4.3 4.3 0 0 1 7.5 2.7c0 5.6-7.5 10.2-7.5 10.2Z" />
  </Bottom>
);

export const TrashIcon = (p: P) => (
  <Bottom {...p}>
    <path d="M4 7h16M10 11v6M14 11v6M6 7l1 12.2a1 1 0 0 0 1 .8h8a1 1 0 0 0 1-.8L18 7M9 7V4.5h6V7" />
  </Bottom>
);

export const ChartIcon = (p: P) => (
  <Bottom {...p}>
    <path d="M5 20V10M12 20V4M19 20v-7" />
  </Bottom>
);
