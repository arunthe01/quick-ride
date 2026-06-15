import type { Driver, Payment, Ride, RideOffer, Trip, TripReceipt } from "@/shared/types";
import { clearSession, getAccessToken, inferRoleFromPath } from "@/shared/auth/session";

const API_BASE = import.meta.env.VITE_API_URL ?? "";

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresInMs: number;
  userId: string;
  email: string;
  name: string;
  role: string;
}

async function request<T>(
  path: string,
  options: RequestInit = {},
  auth = true,
): Promise<T> {
  const headers = new Headers(options.headers);
  if (options.body && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }

  if (auth) {
    const token = getAccessToken();
    if (token) {
      headers.set("Authorization", `Bearer ${token}`);
    }
  }

  const response = await fetch(`${API_BASE}${path}`, { ...options, headers });

  if (response.status === 401 && auth) {
    const role = inferRoleFromPath();
    clearSession(role);
    const loginPath = role === "DRIVER" ? "/driver/login" : "/rider/login";
    if (!window.location.pathname.endsWith("/login")) {
      window.location.assign(loginPath);
    }
  }

  if (!response.ok) {
    let message = response.statusText;
    try {
      const body = (await response.json()) as { message?: string };
      message = body.message ?? message;
    } catch {
      /* ignore */
    }
    throw new Error(message);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return response.json() as Promise<T>;
}

export function loginRider(email: string, password: string): Promise<LoginResponse> {
  return request<LoginResponse>(
    "/v1/auth/rider/login",
    {
      method: "POST",
      body: JSON.stringify({ email, password }),
    },
    false,
  );
}

export function loginDriver(email: string, password: string): Promise<LoginResponse> {
  return request<LoginResponse>(
    "/v1/auth/driver/login",
    {
      method: "POST",
      body: JSON.stringify({ email, password }),
    },
    false,
  );
}

export function checkHealth(): Promise<{ status: string }> {
  return request("/actuator/health", {}, false);
}

export function createRide(body: {
  riderId: string;
  pickupLat: number;
  pickupLng: number;
  destLat: number;
  destLng: number;
  paymentMethod: string;
}): Promise<Ride> {
  return request("/v1/rides", {
    method: "POST",
    headers: { "Idempotency-Key": crypto.randomUUID() },
    body: JSON.stringify(body),
  });
}

export function getRide(rideId: string): Promise<Ride> {
  return request(`/v1/rides/${rideId}`);
}

export function cancelRide(rideId: string): Promise<Ride> {
  return request(`/v1/rides/${rideId}/cancel`, { method: "POST" });
}

export async function getTripByRide(rideId: string): Promise<Trip | null> {
  const token = getAccessToken();
  const headers: HeadersInit = {};
  if (token) headers.Authorization = `Bearer ${token}`;

  const response = await fetch(`${API_BASE}/v1/rides/${rideId}/trip`, { headers });
  if (response.status === 204) return null;
  if (!response.ok) throw new Error("Failed to load trip");
  return response.json() as Promise<Trip>;
}

export function getDriver(driverId: string): Promise<Driver> {
  return request(`/v1/drivers/${driverId}`);
}

function parsePendingOffer(body: {
  rideId: string;
  pickupLat: number;
  pickupLng: number;
  destLat: number;
  destLng: number;
  estimatedFare: number;
  offerTimeoutMs: number;
  expiresAt?: string;
}): RideOffer {
  return {
    rideId: body.rideId,
    pickup: { lat: body.pickupLat, lng: body.pickupLng },
    dest: { lat: body.destLat, lng: body.destLng },
    estimatedFare: body.estimatedFare,
    offerTimeoutMs: body.offerTimeoutMs,
    expiresAt: body.expiresAt,
  };
}

export async function getPendingOffers(driverId: string): Promise<RideOffer[]> {
  const list = await request<Array<Parameters<typeof parsePendingOffer>[0]>>(
    `/v1/drivers/${driverId}/pending-offers`,
  );
  return list.map(parsePendingOffer);
}

export async function getPendingOffer(driverId: string): Promise<RideOffer | null> {
  const offers = await getPendingOffers(driverId);
  return offers[0] ?? null;
}

export async function getActiveTrip(driverId: string): Promise<Trip | null> {
  const token = getAccessToken();
  const headers: HeadersInit = {};
  if (token) headers.Authorization = `Bearer ${token}`;

  const response = await fetch(`${API_BASE}/v1/drivers/${driverId}/active-trip`, { headers });
  if (response.status === 204) return null;
  if (!response.ok) throw new Error("Failed to load active trip");
  return response.json() as Promise<Trip>;
}

export function updateDriverLocation(
  driverId: string,
  latitude: number,
  longitude: number,
): Promise<Driver> {
  return request(`/v1/drivers/${driverId}/location`, {
    method: "POST",
    body: JSON.stringify({ latitude, longitude }),
  });
}

export function acceptRide(driverId: string, rideId: string): Promise<Trip> {
  return request(`/v1/drivers/${driverId}/accept`, {
    method: "POST",
    body: JSON.stringify({ rideId }),
  });
}

export function declineRide(driverId: string, rideId: string): Promise<void> {
  return request(`/v1/drivers/${driverId}/decline`, {
    method: "POST",
    body: JSON.stringify({ rideId }),
  });
}

export function getTrip(tripId: string): Promise<Trip> {
  return request(`/v1/trips/${tripId}`);
}

export function startTrip(tripId: string): Promise<Trip> {
  return request(`/v1/trips/${tripId}/start`, { method: "POST" });
}

export function resumeTrip(tripId: string): Promise<Trip> {
  return request(`/v1/trips/${tripId}/resume`, { method: "POST" });
}

export function getTripReceipt(tripId: string): Promise<TripReceipt> {
  return request(`/v1/trips/${tripId}/receipt`);
}

export function endTrip(tripId: string): Promise<Trip> {
  return request(`/v1/trips/${tripId}/end`, {
    method: "POST",
    body: JSON.stringify({}),
  });
}

export function pauseTrip(tripId: string): Promise<Trip> {
  return request(`/v1/trips/${tripId}/pause`, { method: "POST" });
}

export function getPaymentConfig(): Promise<import("@/shared/types").PaymentConfig> {
  return request("/v1/payments/config");
}

export function createPaymentIntent(tripId: string): Promise<import("@/shared/types").PaymentIntent> {
  return request("/v1/payments/intent", {
    method: "POST",
    headers: { "Idempotency-Key": crypto.randomUUID() },
    body: JSON.stringify({ tripId }),
  });
}

export function syncPayment(paymentId: string): Promise<Payment> {
  return request(`/v1/payments/${paymentId}/sync`, { method: "POST" });
}

export function getNearbyDrivers(
  region: string,
  lat: number,
  lng: number,
): Promise<Array<Record<string, unknown>>> {
  const params = new URLSearchParams({
    region,
    lat: String(lat),
    lng: String(lng),
  });
  return request(`/v1/matching/nearby?${params}`);
}

export function goOffline(driverId: string): Promise<Driver> {
  return request(`/v1/drivers/${driverId}/offline`, { method: "POST" });
}

export function getRiderTripHistory(riderId: string): Promise<import("@/shared/types").TripHistoryItem[]> {
  return request(`/v1/riders/${riderId}/trip-history`);
}

export function getDriverTripHistory(driverId: string): Promise<import("@/shared/types").TripHistoryItem[]> {
  return request(`/v1/drivers/${driverId}/trip-history`);
}
