import { avatarColor, initialOf } from '../ui/flair';

export function Avatar({ id, name, size = 38 }: { id: number; name: string; size?: number }) {
  return (
    <span
      className="avatar"
      style={{
        background: avatarColor(id),
        width: size,
        height: size,
        fontSize: Math.round(size * 0.42),
      }}
      aria-hidden="true"
    >
      {initialOf(name)}
    </span>
  );
}
