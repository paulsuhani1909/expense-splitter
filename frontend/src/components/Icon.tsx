export type IconName = 'receipt' | 'scale' | 'swap' | 'chart';

const PATHS: Record<IconName, string> = {
  receipt: 'M6 3h12v18l-3-2-3 2-3-2-3 2V3zm3 5h6m-6 4h6',
  scale: 'M12 4v16m-6 0h12M5 7h14M5 7l-3 7a3 3 0 0 0 6 0L5 7zm14 0l-3 7a3 3 0 0 0 6 0l-3-7z',
  swap: 'M4 8h14l-3-3m3 3-3 3M20 16H6l3-3m-3 3 3 3',
  chart: 'M5 20V10m7 10V4m7 16v-7',
};

export function Icon({ name, size = 22 }: { name: IconName; size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d={PATHS[name]} />
    </svg>
  );
}
