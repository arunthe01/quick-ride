export interface Place {
  id: string;
  name: string;
  area: string;
  lat: number;
  lng: number;
  keywords: string[];
}

export const PLACES: Place[] = [
  {
    id: "financial-district",
    name: "Financial District",
    area: "Manhattan, NYC",
    lat: 40.7128,
    lng: -74.006,
    keywords: ["wall street", "downtown", "fidi", "world trade"],
  },
  {
    id: "central-park",
    name: "Central Park",
    area: "Manhattan, NYC",
    lat: 40.7829,
    lng: -73.9654,
    keywords: ["midtown", "park", "met"],
  },
  {
    id: "times-square",
    name: "Times Square",
    area: "Manhattan, NYC",
    lat: 40.758,
    lng: -73.9855,
    keywords: ["broadway", "theater", "42nd"],
  },
  {
    id: "jfk",
    name: "JFK Airport",
    area: "Queens, NYC",
    lat: 40.6413,
    lng: -73.7781,
    keywords: ["airport", "terminal", "flight"],
  },
  {
    id: "brooklyn-bridge",
    name: "Brooklyn Bridge",
    area: "Brooklyn, NYC",
    lat: 40.7061,
    lng: -73.9969,
    keywords: ["dumbo", "waterfront"],
  },
  {
    id: "soho",
    name: "SoHo",
    area: "Manhattan, NYC",
    lat: 40.7233,
    lng: -74.003,
    keywords: ["shopping", "boutique", "prince"],
  },
  {
    id: "chelsea",
    name: "Chelsea Market",
    area: "Manhattan, NYC",
    lat: 40.7424,
    lng: -74.0061,
    keywords: ["high line", "market", "food"],
  },
  {
    id: "grand-central",
    name: "Grand Central Terminal",
    area: "Manhattan, NYC",
    lat: 40.7527,
    lng: -73.9772,
    keywords: ["train", "station", "commute"],
  },
];

export const DEFAULT_PICKUP = PLACES[0];
export const DEFAULT_DEST = PLACES[1];

export function searchPlaces(query: string): Place[] {
  const q = query.trim().toLowerCase();
  if (!q) return PLACES;

  return PLACES.filter((place) => {
    const haystack = [place.name, place.area, ...place.keywords].join(" ").toLowerCase();
    return haystack.includes(q);
  });
}

export function findPlaceByCoords(lat: number, lng: number): Place | undefined {
  return PLACES.find((p) => Math.abs(p.lat - lat) < 0.002 && Math.abs(p.lng - lng) < 0.002);
}

export function formatPlaceLabel(place: Place): string {
  return `${place.name} · ${place.area}`;
}
