import { useEffect, useState } from "react";
import { PaymentCheckout } from "@/features/payment/PaymentCheckout";
import * as api from "@/shared/api/client";
import { AppShell } from "@/shared/components/AppShell";
import { LocationSearch } from "@/shared/components/LocationSearch";
import { MiniMap } from "@/shared/components/MiniMap";
import { StatusBadge } from "@/shared/components/StatusBadge";
import { DEFAULT_DEST, DEFAULT_PICKUP, type Place } from "@/shared/data/places";
import { usePolling } from "@/shared/hooks/usePolling";
import { SEED } from "@/shared/data/seed";
import type { Payment, PaymentConfig, PaymentIntent, Ride, Trip } from "@/shared/types";

const POLL_MS = 2000;

export default function RiderApp() {
  const [pickup, setPickup] = useState<Place>(DEFAULT_PICKUP);
  const [dest, setDest] = useState<Place>(DEFAULT_DEST);
  const [ride, setRide] = useState<Ride | null>(null);
  const [trip, setTrip] = useState<Trip | null>(null);
  const [payment, setPayment] = useState<Payment | null>(null);
  const [paymentIntent, setPaymentIntent] = useState<PaymentIntent | null>(null);
  const [paymentConfig, setPaymentConfig] = useState<PaymentConfig | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [tier, setTier] = useState<"STANDARD" | "PREMIUM">("STANDARD");
  const [paymentMethod, setPaymentMethod] = useState("CARD");
  const [apiOk, setApiOk] = useState(true);

  useEffect(() => {
    api.checkHealth().then(() => setApiOk(true)).catch(() => setApiOk(false));
    api.getPaymentConfig().then(setPaymentConfig).catch(() => setPaymentConfig(null));
  }, []);

  const polling = !!ride && !payment && !paymentIntent;

  usePolling(async () => {
    if (!ride?.id) return;
    try {
      const updated = await api.getRide(ride.id);
      setRide(updated);

      if (
        updated.status === "IN_PROGRESS" ||
        updated.status === "COMPLETED" ||
        updated.status === "ACCEPTED"
      ) {
        const t = await api.getTripByRide(ride.id);
        if (t) setTrip(t);
      }
    } catch {
      /* ignore transient errors */
    }
  }, POLL_MS, polling);

  function swapLocations() {
    setPickup(dest);
    setDest(pickup);
  }

  async function requestRide() {
    if (pickup.id === dest.id) {
      setError("Pickup and drop-off must be different");
      return;
    }
    setLoading(true);
    setError(null);
    setTrip(null);
    setPayment(null);
    setPaymentIntent(null);
    try {
      const created = await api.createRide({
        riderId: SEED.rider.id,
        pickupLat: pickup.lat,
        pickupLng: pickup.lng,
        destLat: dest.lat,
        destLng: dest.lng,
        tier,
        paymentMethod,
      });
      setRide(created);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Failed to request ride");
    } finally {
      setLoading(false);
    }
  }

  async function pay() {
    if (!trip?.id) return;
    setLoading(true);
    setError(null);
    try {
      const intent = await api.createPaymentIntent(trip.id);
      if (intent.stub) {
        const result = await api.syncPayment(intent.paymentId);
        setPayment(result);
      } else {
        setPaymentIntent(intent);
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : "Payment failed");
    } finally {
      setLoading(false);
    }
  }

  function reset() {
    setRide(null);
    setTrip(null);
    setPayment(null);
    setPaymentIntent(null);
    setError(null);
  }

  const confirmedDriver =
    ride?.status === "ACCEPTED" || ride?.status === "IN_PROGRESS" || ride?.status === "COMPLETED"
      ? SEED.drivers.find((d) => d.id === ride.assignedDriverId)?.name
      : null;

  const pendingDriver =
    ride?.status === "ASSIGNED"
      ? SEED.drivers.find((d) => d.id === ride.assignedDriverId)?.name
      : null;

  const pspLabel = paymentConfig?.stub === false ? "Stripe" : "local stub PSP";

  return (
    <AppShell userName={SEED.rider.name} userRole="Rider" apiOk={apiOk}>
      <section className="qr-hero">
        <MiniMap pickup={pickup} dest={dest} />
      </section>

      {!ride ? (
        <section className="qr-card">
          <h2>Where to?</h2>
          <LocationSearch
            label="Pickup"
            variant="pickup"
            value={pickup}
            onChange={setPickup}
          />
          <div className="qr-swap-wrap">
            <button
              type="button"
              className="qr-swap"
              onClick={swapLocations}
              title="Swap pickup and drop-off"
              aria-label="Swap pickup and drop-off"
            >
              ⇅
            </button>
          </div>
          <LocationSearch
            label="Drop-off"
            variant="dest"
            value={dest}
            onChange={setDest}
          />
          <div className="qr-fields">
            <label>
              Ride type
              <select value={tier} onChange={(e) => setTier(e.target.value as typeof tier)}>
                <option value="STANDARD">Standard</option>
                <option value="PREMIUM">Premium</option>
              </select>
            </label>
            <label>
              Payment
              <select value={paymentMethod} onChange={(e) => setPaymentMethod(e.target.value)}>
                <option value="CARD">Card</option>
                <option value="WALLET">Wallet</option>
              </select>
            </label>
          </div>
          <p className="qr-hint">Payments via {pspLabel}</p>
          <button type="button" className="qr-btn primary" onClick={requestRide} disabled={loading}>
            {loading ? "Finding drivers…" : "Confirm ride"}
          </button>
        </section>
      ) : (
        <section className="qr-card">
          <div className="qr-card-head">
            <StatusBadge status={ride.status} />
            {ride.estimatedFare != null && (
              <span className="qr-price">${Number(ride.estimatedFare).toFixed(2)}</span>
            )}
          </div>

          <p className="qr-hint">
            {pickup.name} → {dest.name}
          </p>

          {ride.status === "MATCHING" && (
            <p className="qr-hint">Searching for nearby drivers…</p>
          )}

          {pendingDriver && (
            <p className="qr-hint">Waiting for {pendingDriver} to accept…</p>
          )}

          {confirmedDriver && (
            <div className="qr-person">
              <div className="qr-avatar">{confirmedDriver[0]}</div>
              <div>
                <strong>{confirmedDriver}</strong>
                <span>Your driver</span>
              </div>
            </div>
          )}

          {payment && (
            <div className="qr-paid">
              Paid ${payment.amount} · {payment.status}
              {payment.provider && ` · ${payment.provider}`}
            </div>
          )}

          {paymentIntent && !payment && (
            <PaymentCheckout
              intent={paymentIntent}
              onPaid={setPayment}
              onError={(msg) => setError(msg)}
            />
          )}

          <div className="qr-actions">
            {trip?.status === "COMPLETED" && !payment && !paymentIntent && (
              <button type="button" className="qr-btn primary" onClick={pay} disabled={loading}>
                {loading ? "Starting checkout…" : `Pay $${(trip.fareAmount ?? ride.estimatedFare)?.toFixed(2)}`}
              </button>
            )}
            {(payment || ride.status === "CANCELLED") && (
              <button type="button" className="qr-btn" onClick={reset}>
                Book another ride
              </button>
            )}
          </div>
        </section>
      )}

      {error && <p className="qr-error">{error}</p>}
    </AppShell>
  );
}
