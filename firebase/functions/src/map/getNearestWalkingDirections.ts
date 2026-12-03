import { onCall, HttpsError } from "firebase-functions/v2/https";
import {
    decodePolyline,
    fetchOsrmRoadDistances,
    fetchOsrmRoadRoute,
    findGraphShortestRoute,
    LatLngPoint,
} from "./osrmAndGraphRouter";

const MAX_CANDIDATES = 10;

interface CandidatePayload {
    branchId: string;
    lat: number;
    lng: number;
}

interface NearestDirectionsPayload {
    originLat: number;
    originLng: number;
    candidates: CandidatePayload[];
}

interface DistanceMatrixElement {
    status?: string;
    duration?: { value?: number };
    distance?: { value?: number };
}

/**
 * Chọn chi nhánh CÓ ĐƯỜNG BỘ NGẮN NHẤT trong các ứng viên:
 * 1. Google Distance Matrix + Directions API (khi có GOOGLE_MAPS_SERVER_KEY trên production)
 * 2. OSRM Table + Route API (OpenStreetMap đường bộ thực tế)
 * 3. Thuật toán A* trên mạng lưới đường & cầu (offline fallback).
 */
export const getNearestWalkingDirections = onCall<NearestDirectionsPayload>(
    { region: "asia-southeast1" },
    async (request) => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const { originLat, originLng, candidates } = request.data;
        if (!Array.isArray(candidates) || candidates.length === 0) {
            throw new HttpsError("invalid-argument", "Danh sách chi nhánh ứng viên rỗng");
        }
        const pool = candidates.slice(0, MAX_CANDIDATES);
        const origin: LatLngPoint = { latitude: originLat, longitude: originLng };
        const apiKey = process.env.GOOGLE_MAPS_SERVER_KEY;

        // 1. Production: Google Distance Matrix + Directions
        if (apiKey && process.env.FUNCTIONS_EMULATOR !== "true") {
            const destinations = pool.map((c) => `${c.lat},${c.lng}`).join("|");
            const matrixUrl =
                `https://maps.googleapis.com/maps/api/distancematrix/json` +
                `?origins=${originLat},${originLng}&destinations=${destinations}` +
                `&mode=walking&language=vi&key=${apiKey}`;

            const matrixResp = await fetch(matrixUrl);
            const matrixJson = (await matrixResp.json()) as {
                status?: string;
                rows?: { elements?: DistanceMatrixElement[] }[];
            };
            const elements = matrixJson.rows?.[0]?.elements ?? [];

            let bestIdx = -1;
            let bestDistance = Number.POSITIVE_INFINITY;
            let bestDuration = Number.POSITIVE_INFINITY;
            elements.forEach((el, i) => {
                if (el.status !== "OK") return;
                const distance = Number(el.distance?.value ?? Number.POSITIVE_INFINITY);
                const duration = Number(el.duration?.value ?? Number.POSITIVE_INFINITY);
                if (
                    distance < bestDistance ||
                    (distance === bestDistance && duration < bestDuration)
                ) {
                    bestIdx = i;
                    bestDistance = distance;
                    bestDuration = duration;
                }
            });

            if (bestIdx >= 0) {
                const winner = pool[bestIdx];
                const dirUrl =
                    `https://maps.googleapis.com/maps/api/directions/json` +
                    `?origin=${originLat},${originLng}` +
                    `&destination=${winner.lat},${winner.lng}` +
                    `&mode=walking&language=vi&key=${apiKey}`;
                const dirResp = await fetch(dirUrl);
                const dirJson = (await dirResp.json()) as {
                    status?: string;
                    routes?: {
                        legs?: { distance?: { value?: number }; duration?: { value?: number } }[];
                        overview_polyline?: { points?: string };
                    }[];
                };
                const route = dirJson.routes?.[0];
                const leg = route?.legs?.[0];
                const encoded = route?.overview_polyline?.points;
                if (leg && encoded) {
                    return {
                        targetBranchId: winner.branchId,
                        polylinePoints: decodePolyline(encoded),
                        distanceMeters: Number(leg.distance?.value ?? bestDistance),
                        durationMinutes: Math.max(1, Math.round(Number(leg.duration?.value ?? bestDuration) / 60)),
                        evaluatedCandidates: pool.length,
                    };
                }
                return {
                    targetBranchId: winner.branchId,
                    polylinePoints: [origin, { latitude: winner.lat, longitude: winner.lng }],
                    distanceMeters: Math.round(bestDistance),
                    durationMinutes: Math.max(1, Math.round(bestDuration / 60)),
                    evaluatedCandidates: pool.length,
                };
            }
        }

        // 2. OSRM Table + Route API
        const destPoints: LatLngPoint[] = pool.map((c) => ({ latitude: c.lat, longitude: c.lng }));
        const osrmDistances = await fetchOsrmRoadDistances(origin, destPoints);
        if (osrmDistances) {
            let bestIdx = 0;
            for (let i = 1; i < osrmDistances.length; i++) {
                if (osrmDistances[i] < osrmDistances[bestIdx]) bestIdx = i;
            }
            if (Number.isFinite(osrmDistances[bestIdx])) {
                const winner = pool[bestIdx];
                const osrmRoute = await fetchOsrmRoadRoute(origin, destPoints[bestIdx]);
                if (osrmRoute) {
                    return {
                        targetBranchId: winner.branchId,
                        ...osrmRoute,
                        evaluatedCandidates: pool.length,
                    };
                }
            }
        }

        // 3. Offline A* trên đồ thị đường & cầu
        let winner = pool[0];
        let winnerRoute = findGraphShortestRoute(origin, destPoints[0]);
        for (let i = 1; i < pool.length; i++) {
            const candidateRoute = findGraphShortestRoute(origin, destPoints[i]);
            if (candidateRoute.distanceMeters < winnerRoute.distanceMeters) {
                winner = pool[i];
                winnerRoute = candidateRoute;
            }
        }

        return {
            targetBranchId: winner.branchId,
            ...winnerRoute,
            evaluatedCandidates: pool.length,
        };
    },
);
