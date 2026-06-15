import type { RideStatus, TripStatus } from "@/shared/types";

const RIDE_LABELS: Record<RideStatus, string> = {
  REQUESTED: "Requested",
  MATCHING: "Finding driver",
  ASSIGNED: "Awaiting accept",
  ACCEPTED: "Driver assigned",
  IN_PROGRESS: "On trip",
  COMPLETED: "Completed",
  CANCELLED: "Cancelled",
};

const TRIP_LABELS: Record<TripStatus, string> = {
  PENDING: "Heading to pickup",
  IN_PROGRESS: "On trip",
  PAUSED: "Paused",
  COMPLETED: "Completed",
};

interface Props {
  status: RideStatus | TripStatus | string;
  small?: boolean;
  kind?: "ride" | "trip";
}

export function StatusBadge({ status, small, kind = "ride" }: Props) {
  const label =
    kind === "trip"
      ? (TRIP_LABELS[status as TripStatus] ?? status)
      : (RIDE_LABELS[status as RideStatus] ?? status);

  return (
    <span className={`badge badge-${status.toLowerCase()}${small ? " badge-sm" : ""}`}>
      {label}
    </span>
  );
}
