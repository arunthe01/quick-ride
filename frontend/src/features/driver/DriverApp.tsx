import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import * as api from "@/shared/api/client";
import { useAuth } from "@/shared/auth/AuthContext";
import { AppShell } from "@/shared/components/AppShell";
import { StatusBadge } from "@/shared/components/StatusBadge";
import { usePolling } from "@/shared/hooks/usePolling";
import { SEED } from "@/shared/data/seed";
import { TripHistoryList } from "@/shared/components/TripHistoryList";
import type { Driver, RideOffer, Trip, TripHistoryItem } from "@/shared/types";
import { formatRoute } from "@/shared/utils/route";

const POLL_MS = 2000;

function isOfferActive(offer: RideOffer): boolean {
  if (!offer.expiresAt) return true;
  return new Date(offer.expiresAt).getTime() > Date.now();
}

function OfferCountdown({
  expiresAt,
  fallbackSec,
  onExpired,
}: {
  expiresAt?: string;
  fallbackSec: number;
  onExpired?: () => void;
}) {
  const [secsLeft, setSecsLeft] = useState(fallbackSec);
  const expiredRef = useRef(false);

  useEffect(() => {
    expiredRef.current = false;
    if (!expiresAt) {
      setSecsLeft(fallbackSec);
      return;
    }
    const tick = () => {
      const left = Math.max(0, Math.ceil((new Date(expiresAt).getTime() - Date.now()) / 1000));
      setSecsLeft(left);
      if (left === 0 && !expiredRef.current) {
        expiredRef.current = true;
        onExpired?.();
      }
    };
    tick();
    const id = setInterval(tick, 1000);
    return () => clearInterval(id);
  }, [expiresAt, fallbackSec, onExpired]);

  if (secsLeft === 0) {
    return <>Offer expired</>;
  }

  return <>{secsLeft}s to respond</>;
}

export default function DriverApp() {
  const { session, logout } = useAuth("DRIVER");
  const navigate = useNavigate();
  const driverId = session!.userId;
  const [driver, setDriver] = useState<Driver | null>(null);
  const [offers, setOffers] = useState<RideOffer[]>([]);
  const [activeTrip, setActiveTrip] = useState<Trip | null>(null);
  const [loadingRideId, setLoadingRideId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [simulating, setSimulating] = useState(false);
  const [apiOk, setApiOk] = useState(true);
  const [tripHistory, setTripHistory] = useState<TripHistoryItem[]>([]);
  const [historyLoading, setHistoryLoading] = useState(true);

  const busy = loadingRideId !== null;
  const isOffline = driver?.status === "OFFLINE";
  const onTrip = driver?.status === "ON_TRIP";

  useEffect(() => {
    api.checkHealth().then(() => setApiOk(true)).catch(() => setApiOk(false));
  }, []);

  function refreshHistory() {
    setHistoryLoading(true);
    api
      .getDriverTripHistory(driverId)
      .then(setTripHistory)
      .catch(() => setTripHistory([]))
      .finally(() => setHistoryLoading(false));
  }

  useEffect(() => {
    refreshHistory();
  }, [driverId]);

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
      setOffers(pending.filter(isOfferActive));
      if (trip) {
        setActiveTrip(trip);
      } else {
        setActiveTrip((prev) => {
          if (prev?.status === "PENDING") {
            setNotice("Rider cancelled this ride.");
          }
          return prev?.status === "COMPLETED" ? prev : null;
        });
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

  function dismissOffer(rideId: string) {
    setOffers((prev) => prev.filter((o) => o.rideId !== rideId));
  }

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

  async function goOffline() {
    setLoadingRideId("__offline__");
    setError(null);
    try {
      const updated = await api.goOffline(driverId);
      setDriver(updated);
      setSimulating(false);
      setOffers([]);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Failed to go offline");
    } finally {
      setLoadingRideId(null);
    }
  }

  async function accept(rideId: string) {
    setLoadingRideId(rideId);
    setError(null);
    setNotice(null);
    try {
      const trip = await api.acceptRide(driverId, rideId);
      setActiveTrip(trip);
      setOffers((prev) => prev.filter((o) => o.rideId !== rideId));
    } catch (e) {
      const msg = e instanceof Error ? e.message : "Accept failed";
      if (/already accepted/i.test(msg)) {
        setOffers((prev) => prev.filter((o) => o.rideId !== rideId));
        setNotice("Another driver accepted this ride.");
      } else {
        setError(msg);
      }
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

  async function startTrip() {
    if (!activeTrip) return;
    setLoadingRideId(activeTrip.id);
    setError(null);
    try {
      setActiveTrip(await api.startTrip(activeTrip.id));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Start failed");
    } finally {
      setLoadingRideId(null);
    }
  }

  async function pauseTrip() {
    if (!activeTrip) return;
    setLoadingRideId(activeTrip.id);
    try {
      setActiveTrip(await api.pauseTrip(activeTrip.id));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Pause failed");
    } finally {
      setLoadingRideId(null);
    }
  }

  async function resumeTrip() {
    if (!activeTrip) return;
    setLoadingRideId(activeTrip.id);
    try {
      setActiveTrip(await api.resumeTrip(activeTrip.id));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Resume failed");
    } finally {
      setLoadingRideId(null);
    }
  }

  async function endTrip() {
    if (!activeTrip) return;
    setLoadingRideId(activeTrip.id);
    setError(null);
    try {
      setActiveTrip(await api.endTrip(activeTrip.id));
      refreshHistory();
    } catch (e) {
      setError(e instanceof Error ? e.message : "End trip failed");
    } finally {
      setLoadingRideId(null);
    }
  }

  const estFare =
    activeTrip?.fareAmount ??
    activeTrip?.estimatedFare ??
    null;

  return (
    <AppShell
      userName={session!.name}
      userRole="Driver partner"
      apiOk={apiOk}
      onLogout={() => {
        logout();
        navigate("/driver/login");
      }}
    >
      <div className="qr-page qr-page-driver">
        <aside className="qr-page-sidebar">
          <section className="qr-card">
            <div className="qr-card-head">
              <h3>Your account</h3>
              <span className="qr-status-pill">
                {driver?.status ?? "—"}
                {offers.length > 0 && !activeTrip
                  ? ` · ${offers.length} offer${offers.length > 1 ? "s" : ""}`
                  : ""}
              </span>
            </div>

            {driver && (
              <div className="qr-person">
                <div className="qr-avatar">{driver.name.charAt(0)}</div>
                <div>
                  <strong>{driver.name}</strong>
                  <StatusBadge status={driver.status} small />
                  <span className="qr-meta">{driver.region}</span>
                </div>
              </div>
            )}

            <div className="qr-actions row">
              <button
                type="button"
                className="qr-btn primary"
                onClick={goOnline}
                disabled={busy || onTrip}
              >
                Go online
              </button>
              <button
                type="button"
                className="qr-btn danger"
                onClick={goOffline}
                disabled={busy || isOffline || onTrip || !!activeTrip}
              >
                Go offline
              </button>
              <button
                type="button"
                className={`qr-btn${simulating ? " active" : ""}`}
                onClick={() => setSimulating((s) => !s)}
                disabled={isOffline || onTrip}
              >
                {simulating ? "Stop GPS" : "Simulate GPS"}
              </button>
            </div>
          </section>

          <section className="qr-card qr-history-card">
            <h3>Trip history</h3>
            <TripHistoryList
              items={tripHistory}
              loading={historyLoading}
              showCounterparty="rider"
            />
          </section>
        </aside>

        <div className="qr-page-panel">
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
                        <OfferCountdown
                          expiresAt={offer.expiresAt}
                          fallbackSec={offer.offerTimeoutMs / 1000}
                          onExpired={() => dismissOffer(offer.rideId)}
                        />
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
              <div className="qr-card-head">
                <h3>Active trip</h3>
                <StatusBadge status={activeTrip.status} kind="trip" />
              </div>

              {activeTrip.status === "PENDING" && (
                <p className="qr-hint">Passenger accepted — start when rider is in the car.</p>
              )}
              {activeTrip.status === "PAUSED" && (
                <p className="qr-hint">Trip paused. Resume when ready.</p>
              )}

              {estFare != null && activeTrip.status !== "COMPLETED" && (
                <p className="qr-hint">Est. fare ${estFare.toFixed(2)}</p>
              )}

              {activeTrip.status === "PENDING" && (
                <button type="button" className="qr-btn primary" onClick={startTrip} disabled={busy}>
                  Start trip
                </button>
              )}

              {activeTrip.status === "IN_PROGRESS" && (
                <div className="qr-actions row">
                  <button type="button" className="qr-btn primary" onClick={endTrip} disabled={busy}>
                    End trip
                  </button>
                  <button type="button" className="qr-btn" onClick={pauseTrip} disabled={busy}>
                    Pause
                  </button>
                </div>
              )}

              {activeTrip.status === "PAUSED" && (
                <div className="qr-actions row">
                  <button type="button" className="qr-btn primary" onClick={resumeTrip} disabled={busy}>
                    Resume
                  </button>
                  <button type="button" className="qr-btn" onClick={endTrip} disabled={busy}>
                    End trip
                  </button>
                </div>
              )}

              {activeTrip.status === "COMPLETED" && activeTrip.fareAmount != null && (
                <>
                  <p className="qr-price">Earned ${activeTrip.fareAmount.toFixed(2)}</p>
                  {activeTrip.distanceKm != null && (
                    <p className="qr-hint">
                      {activeTrip.distanceKm.toFixed(1)} km · {Math.round(activeTrip.durationMin ?? 0)} min
                    </p>
                  )}
                  <button type="button" className="qr-btn" onClick={() => setActiveTrip(null)}>
                    Clear · wait for next offer
                  </button>
                </>
              )}
            </section>
          )}

          {notice && <p className="qr-hint">{notice}</p>}
          {error && <p className="qr-error">{error}</p>}
        </div>
      </div>
    </AppShell>
  );
}
