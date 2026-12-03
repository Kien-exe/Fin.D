import { onCall, HttpsError } from "firebase-functions/v2/https";
import {
    decodePolyline,
    fetchOsrmRoadRoute,
    findGraphShortestRoute,
    LatLngPoint,
} from "./osrmAndGraphRouter";

export type { LatLngPoint };
export { decodePolyline, haversineMeters } from "./osrmAndGraphRouter";

interface DirectionsPayload {
    originLat: number;
    originLng: number;
    destLat: number;
    destLng: number;
    targetBranchId: string;
}

/**
 * Định tuyến đường bộ ngắn nhất:
 * 1. Google Directions API (khi có GOOGLE_MAPS_SERVER_KEY trên production)
 * 2. OSRM OpenStreetMap (đường phố thực tế không cần key)
 * 3. Thuật toán A* trên mạng lưới đường & cầu (offline fallback, không nối đường chim bay).
 */
export const getWalkingDirections = onCall<DirectionsPayload>(
    { region: "asia-southeast1" },
    async (request) => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const { originLat, originLng, destLat, destLng, targetBranchId } = request.data;
        const apiKey = process.env.GOOGLE_MAPS_SERVER_KEY;

        // 1. Google Directions API khi có Server Key thật
        if (apiKey && process.env.FUNCTIONS_EMULATOR !== "true") {
            const url =
                `https://maps.googleapis.com/maps/api/directions/json` +
                `?origin=${originLat},${originLng}&destination=${destLat},${destLng}` +
                `&mode=walking&language=vi&key=${apiKey}`;

            const resp = await fetch(url);
            const json = (await resp.json()) as {
                status?: string;
                routes?: {
                    legs?: { distance?: { value?: number }; duration?: { value?: number } }[];
                    overview_polyline?: { points?: string };
                }[];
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

        const origin: LatLngPoint = { latitude: originLat, longitude: originLng };
        const dest: LatLngPoint = { latitude: destLat, longitude: destLng };

        // 2. OSRM (đường bộ thực tế OpenStreetMap)
        const osrmRoute = await fetchOsrmRoadRoute(origin, dest);
        if (osrmRoute) {
            return { targetBranchId, ...osrmRoute };
        }

        // 3. Offline A* trên đồ thị đường & cầu
        const graphRoute = findGraphShortestRoute(origin, dest);
        return { targetBranchId, ...graphRoute };
    },
);
