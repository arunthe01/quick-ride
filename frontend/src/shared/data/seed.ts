export const SEED = {
  rider: {
    id: "11111111-1111-1111-1111-111111111111",
    name: "Alice Rider",
    region: "us-east-1",
  },
  drivers: [
    {
      id: "22222222-2222-2222-2222-222222222222",
      name: "Bob Driver",
      tier: "STANDARD",
    },
    {
      id: "33333333-3333-3333-3333-333333333333",
      name: "Carol Driver",
      tier: "PREMIUM",
    },
    {
      id: "44444444-4444-4444-4444-444444444444",
      name: "Dave Driver",
      tier: "STANDARD",
    },
  ],
  defaultPickup: { lat: 40.7128, lng: -74.006 },
  defaultDest: { lat: 40.758, lng: -73.9855 },
} as const;
