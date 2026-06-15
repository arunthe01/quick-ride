import type { RideStatus } from "@/shared/types";

const LABELS: Record<RideStatus, string> = {
  REQUESTED: "Requested",
  MATCHING: "Finding driver",
  ASSIGNED: "Awaiting accept",
  ACCEPTED: "Accepted",
  IN_PROGRESS: "On trip",
  COMPLETED: "Completed",
  CANCELLED: "Cancelled",
};

interface Props {
  status: RideStatus | string;
  small?: boolean;
}

export function StatusBadge({ status, small }: Props) {
  return (
    <span className={`badge badge-${status.toLowerCase()}${small ? " badge-sm" : ""}`}>
      {LABELS[status as RideStatus] ?? status}
    </span>
  );
}
