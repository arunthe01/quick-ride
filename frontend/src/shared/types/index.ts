export type VehicleTier = "STANDARD" | "PREMIUM";

export type RideStatus =
  | "REQUESTED"
  | "MATCHING"
  | "ASSIGNED"
  | "ACCEPTED"
  | "IN_PROGRESS"
  | "COMPLETED"
  | "CANCELLED";

export type TripStatus = "PENDING" | "IN_PROGRESS" | "PAUSED" | "COMPLETED";

export interface Ride {
  id: string;
  riderId: string;
  pickupLat: number;
  pickupLng: number;
  destLat: number;
  destLng: number;
  tier: VehicleTier;
  paymentMethod: string;
  status: RideStatus;
  surgeMultiplier: number;
  assignedDriverId: string | null;
  region: string;
  scheduledAt: string | null;
  createdAt: string;
  estimatedFare: number | null;
}

export interface Trip {
  id: string;
  rideId: string;
  driverId: string;
  status: TripStatus;
  startedAt: string | null;
  pausedAt?: string | null;
  endedAt: string | null;
  distanceKm: number | null;
  durationMin: number | null;
  fareAmount: number | null;
  estimatedFare?: number | null;
  surgeMultiplier: number;
}

export interface TripReceipt {
  receiptId: string;
  tripId: string;
  rideId: string;
  driverId: string;
  driverName: string;
  startedAt: string | null;
  endedAt: string | null;
  pickupLat: number;
  pickupLng: number;
  destLat: number;
  destLng: number;
  distanceKm: number | null;
  durationMin: number | null;
  fareAmount: number;
  currency: string;
  surgeMultiplier: number;
  paymentStatus: string;
  paymentId: string | null;
}

export interface Driver {
  id: string;
  name: string;
  region: string;
  tier: string;
  status: string;
  latitude: number | null;
  longitude: number | null;
}

export interface Payment {
  id: string;
  tripId: string;
  amount: number;
  currency: string;
  paymentMethod: string;
  status: string;
  pspReference: string | null;
  provider?: string;
}

export interface PaymentConfig {
  provider: string;
  publishableKey: string;
  stub: boolean;
}

export interface PaymentIntent {
  paymentId: string;
  tripId: string;
  amount: number;
  currency: string;
  provider: string;
  stub: boolean;
  clientSecret: string | null;
  publishableKey: string | null;
}

export interface RideOffer {
  rideId: string;
  pickup: { lat: number; lng: number };
  dest: { lat: number; lng: number };
  tier: string;
  estimatedFare: number;
  offerTimeoutMs: number;
  expiresAt?: string;
}

export interface TripHistoryItem {
  tripId: string;
  rideId: string;
  status: TripStatus;
  startedAt: string | null;
  endedAt: string | null;
  distanceKm: number | null;
  durationMin: number | null;
  fareAmount: number | null;
  pickupLat: number;
  pickupLng: number;
  destLat: number;
  destLng: number;
  driverId: string;
  driverName: string | null;
  riderId: string;
  riderName: string | null;
  paymentStatus: string | null;
}

export interface WsMessage {
  rideId?: string;
  driverId?: string;
  event: string;
  data: unknown;
  timestamp: number;
}

export interface LogEntry {
  id: string;
  time: string;
  source: "rider" | "driver" | "system";
  event: string;
  detail: string;
}
