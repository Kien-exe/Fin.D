import { onCall, HttpsError } from "firebase-functions/v2/https";

interface DirectionsPayload {
    originLat: number;
    originLng: number;
    destLat: number;
    destLng: number;
    targetBranchId: string;
}

export interface LatLngPoint {
    latitude: number;
    longitude: number;
}

/** Giải mã chuỗi Encoded Polyline chuẩn Google Maps. */
export function decodePolyline(encoded: string): LatLngPoint[] {
    const points: LatLngPoint[] = [];
    let index = 0;
    let lat = 0;
    let lng = 0;

    while (index < encoded.length) {
        let shift = 0;
        let result = 0;
        let byte: number;
        do {
            byte = encoded.charCodeAt(index++) - 63;
            result |= (byte & 0x1f) << shift;
            shift += 5;
        } while (byte >= 0x20);
        lat += result & 1 ? ~(result >> 1) : result >> 1;

        shift = 0;
        result = 0;
        do {
            byte = encoded.charCodeAt(index++) - 63;
            result |= (byte & 0x1f) << shift;
            shift += 5;
        } while (byte >= 0x20);
        lng += result & 1 ? ~(result >> 1) : result >> 1;

        points.push({ latitude: lat / 1e5, longitude: lng / 1e5 });
    }
    return points;
}

export function haversineMeters(
    a: LatLngPoint,
    b: LatLngPoint,
): number {
    const R = 6371000;
    const toRad = (deg: number) => (deg * Math.PI) / 180;
    const dLat = toRad(b.latitude - a.latitude);
    const dLng = toRad(b.longitude - a.longitude);
    const sinA =
        Math.sin(dLat / 2) ** 2 +
        Math.cos(toRad(a.latitude)) * Math.cos(toRad(b.latitude)) * Math.sin(dLng / 2) ** 2;
    return Math.round(2 * R * Math.atan2(Math.sqrt(sinA), Math.sqrt(1 - sinA)));
}

/**
 * Proxy Google Directions/Routes API — giấu GOOGLE_MAPS_SERVER_KEY phía server.
 * Emulator/chưa cấu hình key → fallback tuyến đi bộ mô phỏng (Haversine * 1.25,
 * tốc độ 80 m/phút ≈ 4.8 km/h) để demo E2E không cần Billing.
 */
export const getWalkingDirections = onCall<DirectionsPayload>(
    { region: "asia-southeast1" },
    async (request) => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const { originLat, originLng, destLat, destLng, targetBranchId } = request.data;
        const apiKey = process.env.GOOGLE_MAPS_SERVER_KEY;

        // Gọi Google Directions API (mode=walking) khi có Server Key thật
        if (apiKey && process.env.FUNCTIONS_EMULATOR !== "true") {
            const url =
                `https://maps.googleapis.com/maps/api/directions/json` +
                `?origin=${originLat},${originLng}&destination=${destLat},${destLng}` +
                `&mode=walking&language=vi&key=${apiKey}`;

            const resp = await fetch(url);
            const json = (await resp.json()) as {
                status?: string;
                routes?: { legs?: { distance?: { value?: number }; duration?: { value?: number } }[]; overview_polyline?: { points?: string } }[];
            };
            if (json.status === "OK" && json.routes?.length) {
                const route = json.routes[0];
                const leg = route.legs?.[0];
                const points = route.overview_polyline?.points;
                if (leg && points) {
                    return {
                        targetBranchId,
                        polylinePoints: decodePolyline(points),
                        distanceMeters: Number(leg.distance?.value ?? 0),
                        durationMinutes: Math.max(1, Math.round(Number(leg.duration?.value ?? 60) / 60)),
                    };
                }
            }
        }

        // Fallback tuyến đi bộ mô phỏng cho Emulator / chưa có Billing Google Maps
        const origin = { latitude: originLat, longitude: originLng };
        const dest = { latitude: destLat, longitude: destLng };
        const straightMeters = haversineMeters(origin, dest);
        const walkingMeters = Math.round(straightMeters * 1.25); // Hệ số đường phố đi bộ
        const durationMinutes = Math.max(1, Math.round(walkingMeters / 80));

        // Điểm gãy góc L mô phỏng đi theo lưới đường phố
        const cornerPoint = { latitude: originLat, longitude: destLng };
        return {
            targetBranchId,
            polylinePoints: [origin, cornerPoint, dest],
            distanceMeters: walkingMeters,
            durationMinutes,
        };
    },
);
