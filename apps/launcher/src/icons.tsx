// SPDX-License-Identifier: GPL-3.0-only
import type { ReactNode, SVGProps } from 'react';

type IconProps = SVGProps<SVGSVGElement>;

const icon = (shape: ReactNode) =>
  function Icon(props: IconProps) {
    return (
      <svg
        width={16}
        height={16}
        viewBox="0 0 16 16"
        fill="none"
        stroke="currentColor"
        strokeWidth={1.5}
        strokeLinecap="round"
        strokeLinejoin="round"
        aria-hidden
        {...props}
      >
        {shape}
      </svg>
    );
  };

/** VEYRA mark. */
export const VeyraMark = (props: IconProps) => (
  <svg viewBox="0 0 32 32" fill="currentColor" aria-hidden {...props}>
    <path d="M2.5 6h8.6L20 27h-7.6z" />
    <path d="M20.9 6h8.6L20 27l-4.15-9.8z" opacity={0.5} />
  </svg>
);

export const BackIcon = icon(<path d="M9.5 3.5 5 8l4.5 4.5" />);
export const CheckIcon = icon(<path d="m3.5 8.5 3 3 6-7" />);
export const ChevronIcon = icon(<path d="m4 10 4-4 4 4" />);
export const FileIcon = icon(<path d="M4 2.500h5l3 3v8H4zM9 2.500v3h3" />);
export const PlusIcon = icon(<path d="M8 3v10M3 8h10" />);
export const SearchIcon = icon(
  <>
    <circle cx="7" cy="7" r="4.2" />
    <path d="m10.2 10.2 3.3 3.3" />
  </>,
);
export const SettingsIcon = icon(
  <>
    <path d="M2 5h7M13 5h1M2 11h1M7 11h7" />
    <circle cx="11" cy="5" r="1.8" />
    <circle cx="5" cy="11" r="1.8" />
  </>,
);
export const RemoveIcon = icon(<path d="m5 5 6 6M11 5l-6 6" />);
export const SkinIcon = icon(<path d="M5.500 2.500 1.800 4.700l1.400 2.700 1.500-.7v6.800h6.600V6.700l1.500.7 1.400-2.700-3.700-2.200c-.6 1-1.400 1.500-2.500 1.500s-1.900-.5-2.500-1.500z" />);
export const UserIcon = icon(
  <>
    <circle cx="8" cy="5.5" r="2.6" />
    <path d="M3 13.6c.8-2.6 2.7-3.9 5-3.9s4.2 1.3 5 3.9" />
  </>,
);

/* Window buttons. */
const windowIcon = (d: string) => () => (
  <svg width={11} height={11} viewBox="0 0 11 11" fill="none" stroke="currentColor" aria-hidden>
    <path d={d} />
  </svg>
);
export const MinimizeIcon = windowIcon('M0 5.5h11');
export const CloseIcon = windowIcon('m0 0 11 11M11 0 0 11');
