import type { TripHistoryItem } from "@/shared/types";
import { formatRoute } from "@/shared/utils/route";

interface Props {
  items: TripHistoryItem[];
  loading?: boolean;
  /** Which name to display: driver (rider view) or rider (driver view) */
  showCounterparty: "driver" | "rider";
}

function formatWhen(iso: string | null): string {
  if (!iso) return "—";
  return new Date(iso).toLocaleString(undefined, {
    month: "short",
    day: "numeric",
    hour: "numeric",
    minute: "2-digit",
  });
}

export function TripHistoryList({ items, loading, showCounterparty }: Props) {
  if (loading) {
    return (
      <div className="qr-empty qr-history-empty">
        <p>Loading trip history…</p>
      </div>
    );
  }

  if (items.length === 0) {
    return (
      <div className="qr-empty qr-history-empty">
        <p>No completed trips yet</p>
      </div>
    );
  }

  return (
    <ul className="qr-history-list">
      {items.map((item) => {
        const counterpartyLabel =
          showCounterparty === "driver"
            ? `Driver: ${item.driverName ?? "—"}`
            : `Rider: ${item.riderName ?? "—"}`;
        const pickup = { lat: item.pickupLat, lng: item.pickupLng };
        const dest = { lat: item.destLat, lng: item.destLng };

        return (
          <li key={item.tripId} className="qr-history-item">
            <div className="qr-history-item-head">
              <span className="qr-history-date">{formatWhen(item.endedAt)}</span>
              {item.fareAmount != null && (
                <span className="qr-history-fare">${Number(item.fareAmount).toFixed(2)}</span>
              )}
            </div>
            <p className="qr-history-route">{formatRoute(pickup, dest)}</p>
            <p className="qr-hint">
              {counterpartyLabel}
              {item.distanceKm != null && ` · ${item.distanceKm.toFixed(1)} km`}
              {item.paymentStatus && ` · ${item.paymentStatus}`}
            </p>
          </li>
        );
      })}
    </ul>
  );
}
