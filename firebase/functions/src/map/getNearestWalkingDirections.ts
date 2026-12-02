import { onCall, HttpsError } from "firebase-functions/v2/https";
import { decodePolyline, haversineMeters, LatLngPoint } from "./getWalkingDirections";

const MAX_CANDIDATES = 5;
const WALKING_SPEED_MPS = 80 / 60; // ~4.8 km/h — khớp fallback getWalkingDirections
const ROUTE_DETOUR_FACTOR = 1.25; // Hệ số đường phố đi bộ so với đường chim bay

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
 * Chọn chi nhánh CÓ ĐƯỜNG ĐI BỘ THỰC TẾ NGẮN NHẤT trong tối đa 5 ứng viên.
 *
 * - Có GOOGLE_MAPS_SERVER_KEY + production: 1 request Distance Matrix (mode=walking)
 *   xếp hạng theo duration thực tế → thắng thì gọi Directions lấy polyline.
 * - Emulator/chưa có key: mô phỏng quãng đường đi bộ (Haversine * 1.25) cho từng
 *   ứng viên rồi chọn min — vẫn đảm bảo demo E2E không cần Billing.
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

        // ===== Production: Distance Matrix xếp hạng theo thời gian đi bộ thực =====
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

            // Chọn element OK có duration nhỏ nhất (hòa → distance nhỏ hơn)
            let bestIdx = -1;
            let bestDuration = Number.POSITIVE_INFINITY;
            let bestDistance = Number.POSITIVE_INFINITY;
            elements.forEach((el, i) => {
                if (el.status !== "OK") return;
                const duration = Number(el.duration?.value ?? Number.POSITIVE_INFINITY);
                const distance = Number(el.distance?.value ?? Number.POSITIVE_INFINITY);
                if (
                    duration < bestDuration ||
                    (duration === bestDuration && distance < bestDistance)
                ) {
                    bestIdx = i;
                    bestDuration = duration;
                    bestDistance = distance;
                }
            });

            if (bestIdx >= 0) {
                const winner = pool[bestIdx];
                // Directions API lấy polyline cho chi nhánh thắng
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
                // Directions lỗi → vẫn trả kết quả Distance Matrix (không polyline)
                return {
                    targetBranchId: winner.branchId,
                    polylinePoints: [origin, { latitude: winner.lat, longitude: winner.lng }],
                    distanceMeters: Math.round(bestDistance),
                    durationMinutes: Math.max(1, Math.round(bestDuration / 60)),
                    evaluatedCandidates: pool.length,
                };
            }
            // Matrix không trả element OK nào → rơi xuống fallback mô phỏng
        }

        // ===== Fallback Emulator / chưa có key: mô phỏng quãng đường đi bộ =====
        let winner = pool[0];
        let winnerMeters = Number.POSITIVE_INFINITY;
        for (const c of pool) {
            const dest: LatLngPoint = { latitude: c.lat, longitude: c.lng };
            const walkingMeters = haversineMeters(origin, dest) * ROUTE_DETOUR_FACTOR;
            if (walkingMeters < winnerMeters) {
                winnerMeters = walkingMeters;
                winner = c;
            }
        }

        const dest: LatLngPoint = { latitude: winner.lat, longitude: winner.lng };
        const walkingMeters = Math.round(haversineMeters(origin, dest) * ROUTE_DETOUR_FACTOR);
        const durationMinutes = Math.max(1, Math.round(walkingMeters / (WALKING_SPEED_MPS * 60)));
        const cornerPoint = { latitude: originLat, longitude: winner.lng };

        return {
            targetBranchId: winner.branchId,
            polylinePoints: [origin, cornerPoint, dest],
            distanceMeters: walkingMeters,
            durationMinutes,
            evaluatedCandidates: pool.length,
        };
    },
);
