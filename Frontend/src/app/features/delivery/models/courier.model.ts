export interface Courier {
  id: number;
  name: string;
  phone: string;
  zoneId: number | null;
  zoneName: string | null;
  available: boolean;
}

export interface CourierRequest {
  name: string;
  phone: string;
  zoneId: number;
}
