import { findPlaceByCoords, formatPlaceLabel } from "@/shared/data/places";

export function formatRoute(
  pickup: { lat: number; lng: number },
  dest: { lat: number; lng: number },
): string {
  const from = findPlaceByCoords(pickup.lat, pickup.lng);
  const to = findPlaceByCoords(dest.lat, dest.lng);

  if (from && to) {
    return `${from.name} → ${to.name}`;
  }
  if (from) {
    return `${from.name} → ${dest.lat.toFixed(2)}, ${dest.lng.toFixed(2)}`;
  }
  if (to) {
    return `${pickup.lat.toFixed(2)}, ${pickup.lng.toFixed(2)} → ${to.name}`;
  }
  return `${pickup.lat.toFixed(2)}, ${pickup.lng.toFixed(2)} → ${dest.lat.toFixed(2)}, ${dest.lng.toFixed(2)}`;
}

export function placeName(lat: number, lng: number): string {
  const place = findPlaceByCoords(lat, lng);
  return place ? formatPlaceLabel(place) : `${lat.toFixed(4)}, ${lng.toFixed(4)}`;
}
