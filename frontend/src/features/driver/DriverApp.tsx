import { useEffect, useState } from "react";
import * as api from "@/shared/api/client";
import { AppShell } from "@/shared/components/AppShell";
import { StatusBadge } from "@/shared/components/StatusBadge";
import { usePolling } from "@/shared/hooks/usePolling";
import { SEED } from "@/shared/data/seed";
import type { Driver, RideOffer, Trip } from "@/shared/types";
import { formatRoute } from "@/shared/utils/route";

const POLL_MS = 2000;

export default function DriverApp() {
  const [driverId, setDriverId] = useState<string>(SEED.drivers[0].id);
  const [driver, setDriver] = useState<Driver | null>(null);
  const [offers, setOffers] = useState<RideOffer[]>([]);
  const [activeTrip, setActiveTrip] = useState<Trip | null>(null);
  const [loadingRideId, setLoadingRideId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [simulating, setSimulating] = useState(false);
  const [apiOk, setApiOk] = useState(true);

  const selected = SEED.drivers.find((d) => d.id === driverId);
  const busy = loadingRideId !== null;

  useEffect(() => {
    api.checkHealth().then(() => setApiOk(true)).catch(() => setApiOk(false));
  }, []);

  useEffect(() => {
    api
      .getDriver(driverId)
      .then(setDriver)
      .catch((e) => setError(e instanceof Error ? e.message : "Load failed"));
    setOffers([]);
    setActiveTrip(null);
  }, [driverId]);

  usePolling(async () => {
    try {
      const [d, pending, trip] = await Promise.all([
        api.getDriver(driverId),
        api.getPendingOffers(driverId),
        api.getActiveTrip(driverId),
      ]);
      setDriver(d);
      setOffers(pending);
      if (trip) {
        setActiveTrip(trip);
      } else if (pending.length === 0) {
        setActiveTrip((prev) => (prev?.status === "COMPLETED" ? prev : null));
      }
    } catch {
      /* ignore */
    }
  }, POLL_MS, true);

  useEffect(() => {
    if (!simulating) return;
    const interval = setInterval(() => {
      const lat = SEED.defaultPickup.lat + (Math.random() - 0.5) * 0.02;
      const lng = SEED.defaultPickup.lng + (Math.random() - 0.5) * 0.02;
      api.updateDriverLocation(driverId, lat, lng).then(setDriver).catch(() => undefined);
    }, 3000);
    return () => clearInterval(interval);
  }, [simulating, driverId]);

  async function goOnline() {
    setLoadingRideId("__online__");
    setError(null);
    try {
      const updated = await api.updateDriverLocation(
        driverId,
        SEED.defaultPickup.lat,
        SEED.defaultPickup.lng,
      );
      setDriver(updated);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Failed");
    } finally {
      setLoadingRideId(null);
    }
  }

  async function accept(rideId: string) {
    setLoadingRideId(rideId);
    setError(null);
    try {
      const trip = await api.acceptRide(driverId, rideId);
      setActiveTrip(trip);
      setOffers((prev) => prev.filter((o) => o.rideId !== rideId));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Accept failed");
    } finally {
      setLoadingRideId(null);
    }
  }

  async function decline(rideId: string) {
    setLoadingRideId(rideId);
    try {
      await api.declineRide(driverId, rideId);
      setOffers((prev) => prev.filter((o) => o.rideId !== rideId));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Decline failed");
    } finally {
      setLoadingRideId(null);
    }
  }

  async function endTrip() {
    if (!activeTrip) return;
    setLoadingRideId(activeTrip.rideId);
    setError(null);
    try {
      const trip = await api.endTrip(activeTrip.id);
      setActiveTrip(trip);
    } catch (e) {
      setError(e instanceof Error ? e.message : "End trip failed");
    } finally {
      setLoadingRideId(null);
    }
  }

  return (
    <AppShell
      userName={selected?.name ?? "Driver"}
      userRole="Driver partner"
      apiOk={apiOk}
    >
      <section className="qr-card">
        <div className="qr-card-head">
          <h3 style={{ margin: 0 }}>Your account</h3>
          <span className="qr-status-pill">
            {driver?.status ?? "—"}
            {offers.length > 0 && !activeTrip
              ? ` · ${offers.length} offer${offers.length > 1 ? "s" : ""}`
              : ""}
          </span>
        </div>

        <label className="qr-fields" style={{ gridTemplateColumns: "1fr", marginTop: 0 }}>
          <span style={{ fontSize: "0.8rem", color: "var(--qr-muted)" }}>Switch driver</span>
          <select value={driverId} onChange={(e) => setDriverId(e.target.value)}>
            {SEED.drivers.map((d) => (
              <option key={d.id} value={d.id}>
                {d.name}
              </option>
            ))}
          </select>
        </label>

        {driver && (
          <div className="qr-person">
            <div className="qr-avatar">{selected?.name.charAt(0)}</div>
            <div>
              <strong>{driver.name}</strong>
              <StatusBadge status={driver.status} small />
              <span className="qr-meta">
                {driver.tier} · {driver.region}
              </span>
            </div>
          </div>
        )}

        <div className="qr-actions row">
          <button type="button" className="qr-btn primary" onClick={goOnline} disabled={busy}>
            Go online
          </button>
          <button
            type="button"
            className={`qr-btn${simulating ? " active" : ""}`}
            onClick={() => setSimulating((s) => !s)}
          >
            {simulating ? "Stop GPS" : "Simulate GPS"}
          </button>
        </div>
      </section>

      {!activeTrip && (
        <section className="qr-card">
          <h3>
            Ride offers
            {offers.length > 0 && <span className="qr-offer-count">{offers.length}</span>}
          </h3>
          {offers.length > 0 ? (
            <div className="qr-offers">
              {offers.map((offer) => (
                <div key={offer.rideId} className="qr-offer">
                  <div className="qr-offer-badge">New request</div>
                  <p className="qr-offer-fare">${offer.estimatedFare.toFixed(2)}</p>
                  <p className="qr-offer-route">{formatRoute(offer.pickup, offer.dest)}</p>
                  <p className="qr-hint">
                    {offer.tier} · {offer.offerTimeoutMs / 1000}s to respond
                  </p>
                  <div className="qr-actions row">
                    <button
                      type="button"
                      className="qr-btn primary"
                      onClick={() => accept(offer.rideId)}
                      disabled={busy}
                    >
                      Accept
                    </button>
                    <button
                      type="button"
                      className="qr-btn danger"
                      onClick={() => decline(offer.rideId)}
                      disabled={busy}
                    >
                      Decline
                    </button>
                  </div>
                </div>
              ))}
            </div>
          ) : (
            <div className="qr-empty">
              <p>No offers right now</p>
              <span>Go online to receive ride requests</span>
            </div>
          )}
        </section>
      )}

      {activeTrip && (
        <section className="qr-card">
          <h3>Active trip</h3>
          <StatusBadge status={activeTrip.status} />
          <dl className="qr-trip-meta">
            <div>
              <dt>Trip</dt>
              <dd>{activeTrip.id.slice(0, 12)}…</dd>
            </div>
            <div>
              <dt>Ride</dt>
              <dd>{activeTrip.rideId.slice(0, 12)}…</dd>
            </div>
          </dl>
          {activeTrip.status === "IN_PROGRESS" && (
            <div className="qr-actions row">
              <button type="button" className="qr-btn primary" onClick={endTrip} disabled={busy}>
                Complete trip
              </button>
              <button
                type="button"
                className="qr-btn"
                onClick={() => api.pauseTrip(activeTrip.id).then(setActiveTrip)}
                disabled={busy}
              >
                Pause
              </button>
            </div>
          )}
          {activeTrip.fareAmount != null && (
            <p className="qr-price" style={{ marginTop: "0.75rem" }}>
              Earned ${activeTrip.fareAmount.toFixed(2)}
            </p>
          )}
          {activeTrip.status === "COMPLETED" && (
            <button type="button" className="qr-btn" onClick={() => setActiveTrip(null)}>
              Clear · wait for next offer
            </button>
          )}
        </section>
      )}

      {error && <p className="qr-error">{error}</p>}
    </AppShell>
  );
}
