import type { TripReceipt } from "@/shared/types";
import { formatRoute } from "@/shared/utils/route";

function formatTime(iso: string | null): string {
  if (!iso) return "—";
  return new Date(iso).toLocaleString(undefined, {
    month: "short",
    day: "numeric",
    hour: "numeric",
    minute: "2-digit",
  });
}

export function TripReceiptCard({ receipt }: { receipt: TripReceipt }) {
  const route = formatRoute(
    { lat: receipt.pickupLat, lng: receipt.pickupLng },
    { lat: receipt.destLat, lng: receipt.destLng },
  );

  return (
    <div className="qr-receipt">
      <div className="qr-receipt-head">
        <span className="qr-receipt-label">Receipt</span>
        <strong>#{receipt.receiptId}</strong>
      </div>
      <p className="qr-receipt-route">{route}</p>
      <dl className="qr-receipt-lines">
        <div>
          <dt>Driver</dt>
          <dd>{receipt.driverName}</dd>
        </div>
        <div>
          <dt>Started</dt>
          <dd>{formatTime(receipt.startedAt)}</dd>
        </div>
        <div>
          <dt>Ended</dt>
          <dd>{formatTime(receipt.endedAt)}</dd>
        </div>
        {receipt.distanceKm != null && (
          <div>
            <dt>Distance</dt>
            <dd>{receipt.distanceKm.toFixed(1)} km</dd>
          </div>
        )}
        {receipt.durationMin != null && (
          <div>
            <dt>Duration</dt>
            <dd>{Math.round(receipt.durationMin)} min</dd>
          </div>
        )}
        {receipt.surgeMultiplier > 1 && (
          <div>
            <dt>Surge</dt>
            <dd>{receipt.surgeMultiplier.toFixed(1)}×</dd>
          </div>
        )}
      </dl>
      <div className="qr-receipt-total">
        <span>Total</span>
        <strong>
          {receipt.currency} ${receipt.fareAmount.toFixed(2)}
        </strong>
      </div>
      <p className="qr-hint">
        Payment: {receipt.paymentStatus}
        {receipt.paymentId && ` · ${receipt.paymentId.slice(0, 8)}…`}
      </p>
    </div>
  );
}
