interface Point {
  lat: number;
  lng: number;
  label: string;
  kind: "pickup" | "dest" | "driver";
}

interface Props {
  pickup: { lat: number; lng: number };
  dest: { lat: number; lng: number };
  driver?: { lat: number; lng: number } | null;
}

function project(lat: number, lng: number, bounds: Props) {
  const minLat = Math.min(bounds.pickup.lat, bounds.dest.lat) - 0.01;
  const maxLat = Math.max(bounds.pickup.lat, bounds.dest.lat) + 0.01;
  const minLng = Math.min(bounds.pickup.lng, bounds.dest.lng) - 0.01;
  const maxLng = Math.max(bounds.pickup.lng, bounds.dest.lng) + 0.01;

  const x = ((lng - minLng) / (maxLng - minLng)) * 100;
  const y = ((maxLat - lat) / (maxLat - minLat)) * 100;
  return { x, y };
}

export function MiniMap({ pickup, dest, driver }: Props) {
  const points: Point[] = [
    { ...pickup, label: "Pickup", kind: "pickup" },
    { ...dest, label: "Drop-off", kind: "dest" },
  ];
  if (driver) {
    points.push({ ...driver, label: "Driver", kind: "driver" });
  }

  const bounds = { pickup, dest };
  const pickupPos = project(pickup.lat, pickup.lng, bounds);
  const destPos = project(dest.lat, dest.lng, bounds);

  return (
    <div className="mini-map">
      <svg viewBox="0 0 100 100" className="mini-map-svg" aria-hidden>
        <defs>
          <linearGradient id="routeGrad" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor="#6366f1" />
            <stop offset="100%" stopColor="#22d3ee" />
          </linearGradient>
        </defs>
        <rect width="100" height="100" rx="12" className="map-bg" />
        <line
          x1={pickupPos.x}
          y1={pickupPos.y}
          x2={destPos.x}
          y2={destPos.y}
          className="route-line"
        />
      </svg>
      {points.map((p) => {
        const pos = project(p.lat, p.lng, bounds);
        return (
          <div
            key={p.kind + p.label}
            className={`map-pin pin-${p.kind}`}
            style={{ left: `${pos.x}%`, top: `${pos.y}%` }}
            title={p.label}
          >
            <span>{p.label}</span>
          </div>
        );
      })}
    </div>
  );
}
