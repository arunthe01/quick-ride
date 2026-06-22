import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { PaymentCheckout } from "@/features/payment/PaymentCheckout";
import * as api from "@/shared/api/client";
import { useAuth } from "@/shared/auth/AuthContext";
import { AppShell } from "@/shared/components/AppShell";
import { LocationSearch } from "@/shared/components/LocationSearch";
import { MiniMap } from "@/shared/components/MiniMap";
import { StatusBadge } from "@/shared/components/StatusBadge";
import { TripReceiptCard } from "@/shared/components/TripReceiptCard";
import { DEFAULT_DEST, DEFAULT_PICKUP, type Place } from "@/shared/data/places";
import { usePolling } from "@/shared/hooks/usePolling";
import { SEED } from "@/shared/data/seed";
import { TripHistoryList } from "@/shared/components/TripHistoryList";
import type { Payment, PaymentIntent, Ride, Trip, TripHistoryItem, TripReceipt } from "@/shared/types";

const POLL_MS = 2000;

function tripHint(trip: Trip | null): string | null {
  if (!trip) return null;
  switch (trip.status) {
    case "PENDING":
      return "Driver is heading to pickup…";
    case "IN_PROGRESS":
      return "You're on your way.";
    case "PAUSED":
      return "Trip is paused.";
    case "COMPLETED":
      return "Trip completed.";
    default:
      return null;
  }
}

export default function RiderApp() {
  const { session, logout } = useAuth("RIDER");
  const navigate = useNavigate();
  const riderId = session!.userId;
  const [pickup, setPickup] = useState<Place>(DEFAULT_PICKUP);
  const [dest, setDest] = useState<Place>(DEFAULT_DEST);
  const [ride, setRide] = useState<Ride | null>(null);
  const [trip, setTrip] = useState<Trip | null>(null);
  const [payment, setPayment] = useState<Payment | null>(null);
  const [paymentIntent, setPaymentIntent] = useState<PaymentIntent | null>(null);
  const [receipt, setReceipt] = useState<TripReceipt | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [apiOk, setApiOk] = useState(true);
  const [tripHistory, setTripHistory] = useState<TripHistoryItem[]>([]);
  const [historyLoading, setHistoryLoading] = useState(true);

  useEffect(() => {
    api.checkHealth().then(() => setApiOk(true)).catch(() => setApiOk(false));
  }, []);

  useEffect(() => {
    setHistoryLoading(true);
    api
      .getRiderTripHistory(riderId)
      .then(setTripHistory)
      .catch(() => setTripHistory([]))
      .finally(() => setHistoryLoading(false));
  }, [riderId, payment]);

  const polling =
    !!ride && ride.status !== "CANCELLED" && !payment && !paymentIntent;

  usePolling(async () => {
    if (!ride?.id) return;
    try {
      const updated = await api.getRide(ride.id);
      setRide(updated);

      if (updated.status === "CANCELLED") {
        setTrip(null);
        return;
      }

      if (
        updated.status === "ACCEPTED" ||
        updated.status === "IN_PROGRESS" ||
        updated.status === "COMPLETED"
      ) {
        const t = await api.getTripByRide(ride.id);
        if (t) setTrip(t);
      }
    } catch {
      /* ignore transient errors */
    }
  }, POLL_MS, polling);

  useEffect(() => {
    if (payment && trip?.status === "COMPLETED") {
      api.getTripReceipt(trip.id).then(setReceipt).catch(() => undefined);
    }
  }, [payment, trip?.id, trip?.status]);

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
    setReceipt(null);
    try {
      const created = await api.createRide({
        riderId,
        pickupLat: pickup.lat,
        pickupLng: pickup.lng,
        destLat: dest.lat,
        destLng: dest.lng,
        paymentMethod: "CARD",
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
        const r = await api.getTripReceipt(trip.id);
        setReceipt(r);
      } else {
        setPaymentIntent(intent);
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : "Payment failed");
    } finally {
      setLoading(false);
    }
  }

  async function onPaid(p: Payment) {
    setPayment(p);
    if (trip?.id) {
      try {
        const r = await api.getTripReceipt(trip.id);
        setReceipt(r);
      } catch {
        /* receipt may load on next poll */
      }
    }
  }

  function reset() {
    setRide(null);
    setTrip(null);
    setPayment(null);
    setPaymentIntent(null);
    setReceipt(null);
    setError(null);
  }

  async function cancelRide() {
    if (!ride?.id) return;
    setLoading(true);
    setError(null);
    try {
      const updated = await api.cancelRide(ride.id);
      setRide(updated);
      setTrip(null);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Failed to cancel ride");
    } finally {
      setLoading(false);
    }
  }

  const confirmedDriver =
    ride?.status === "ACCEPTED" || ride?.status === "IN_PROGRESS" || ride?.status === "COMPLETED"
      ? SEED.drivers.find((d) => d.id === ride.assignedDriverId)?.name
      : null;

  const displayFare =
    trip?.fareAmount ??
    trip?.estimatedFare ??
    ride?.estimatedFare ??
    null;

  const canCancel =
    !!ride &&
    ride.status !== "CANCELLED" &&
    ride.status !== "COMPLETED" &&
    ride.status !== "IN_PROGRESS" &&
    !payment &&
    !paymentIntent &&
    (!trip || trip.status === "PENDING");

  return (
    <AppShell
      userName={session!.name}
      userRole="Rider"
      apiOk={apiOk}
      onLogout={() => {
        logout();
        navigate("/rider/login");
      }}
    >
      <div className="qr-page qr-page-rider">
        <aside className="qr-page-map" aria-label="Route map">
          <MiniMap pickup={pickup} dest={dest} />
          <p className="qr-map-caption">
            {pickup.name} → {dest.name}
          </p>
        </aside>

        <div className="qr-page-panel">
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
              <button type="button" className="qr-btn primary" onClick={requestRide} disabled={loading}>
                {loading ? "Finding drivers…" : "Confirm ride"}
              </button>
            </section>
          ) : (
            <section className="qr-card">
              <div className="qr-card-head">
                {trip ? (
                  <StatusBadge status={trip.status} kind="trip" />
                ) : (
                  <StatusBadge status={ride.status} />
                )}
                {displayFare != null && (
                  <span className="qr-price">${Number(displayFare).toFixed(2)}</span>
                )}
              </div>

              {tripHint(trip) && <p className="qr-hint">{tripHint(trip)}</p>}

              {ride.status === "MATCHING" && (
                <p className="qr-hint">Searching for nearby drivers…</p>
              )}

              {ride.status === "ASSIGNED" && !ride.assignedDriverId && (
                <p className="qr-hint">Notifying nearby drivers — first to accept gets the trip…</p>
              )}

              {ride.status === "CANCELLED" && (
                <p className="qr-hint">
                  {trip
                    ? "Ride cancelled. You can book another ride when ready."
                    : "No driver accepted in time. You can book another ride when ready."}
                </p>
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

              {trip?.status === "COMPLETED" && trip.distanceKm != null && (
                <p className="qr-hint">
                  {trip.distanceKm.toFixed(1)} km · {Math.round(trip.durationMin ?? 0)} min
                </p>
              )}

              {payment && (
                <div className="qr-paid">
                  Paid ${payment.amount} · {payment.status}
                  {payment.provider && ` · ${payment.provider}`}
                </div>
              )}

              {receipt && <TripReceiptCard receipt={receipt} />}

              {paymentIntent && !payment && (
                <PaymentCheckout
                  intent={paymentIntent}
                  onPaid={onPaid}
                  onError={(msg) => setError(msg)}
                />
              )}

              <div className="qr-actions">
                {canCancel && (
                  <button
                    type="button"
                    className="qr-btn danger"
                    onClick={cancelRide}
                    disabled={loading}
                  >
                    {loading ? "Cancelling…" : "Cancel ride"}
                  </button>
                )}
                {trip?.status === "COMPLETED" && !payment && !paymentIntent && (
                  <button type="button" className="qr-btn primary" onClick={pay} disabled={loading}>
                    {loading ? "Starting checkout…" : `Pay $${displayFare?.toFixed(2)}`}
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

          <section className="qr-card qr-history-card">
            <h3>Trip history</h3>
            <TripHistoryList
              items={tripHistory}
              loading={historyLoading}
              showCounterparty="driver"
            />
          </section>
        </div>
      </div>
    </AppShell>
  );
}
