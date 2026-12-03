export interface LatLngPoint {
    latitude: number;
    longitude: number;
}

export interface RoadRouteResult {
    polylinePoints: LatLngPoint[];
    distanceMeters: number;
    durationMinutes: number;
}

const OSRM_BASE_URL = "https://router.project-osrm.org";
const OSRM_TIMEOUT_MS = 3500;
const METERS_PER_MINUTE = 80;
const MAX_SNAP_METERS = 15_000;

/** Giải mã chuỗi Encoded Polyline chuẩn Google Maps / OSRM. */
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
        } while (byte >= 0x20 && index < encoded.length);
        lat += result & 1 ? ~(result >> 1) : result >> 1;

        if (index >= encoded.length) break;

        shift = 0;
        result = 0;
        do {
            byte = encoded.charCodeAt(index++) - 63;
            result |= (byte & 0x1f) << shift;
            shift += 5;
        } while (byte >= 0x20 && index < encoded.length);
        lng += result & 1 ? ~(result >> 1) : result >> 1;

        points.push({ latitude: lat / 1e5, longitude: lng / 1e5 });
    }
    return points;
}

export function haversineMeters(a: LatLngPoint, b: LatLngPoint): number {
    const R = 6371000;
    const toRad = (deg: number) => (deg * Math.PI) / 180;
    const dLat = toRad(b.latitude - a.latitude);
    const dLng = toRad(b.longitude - a.longitude);
    const sinA =
        Math.sin(dLat / 2) ** 2 +
        Math.cos(toRad(a.latitude)) * Math.cos(toRad(b.latitude)) * Math.sin(dLng / 2) ** 2;
    return Math.round(2 * R * Math.atan2(Math.sqrt(sinA), Math.sqrt(1 - sinA)));
}

/** Gọi OSRM route (OpenStreetMap road network). */
export async function fetchOsrmRoadRoute(
    origin: LatLngPoint,
    destination: LatLngPoint,
): Promise<RoadRouteResult | null> {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), OSRM_TIMEOUT_MS);
    try {
        const url =
            `${OSRM_BASE_URL}/route/v1/driving/` +
            `${origin.longitude.toFixed(6)},${origin.latitude.toFixed(6)};` +
            `${destination.longitude.toFixed(6)},${destination.latitude.toFixed(6)}` +
            `?overview=full&geometries=polyline`;
        const resp = await fetch(url, {
            signal: controller.signal,
            headers: { "User-Agent": "FinD-Functions/1.0" },
        });
        if (!resp.ok) return null;
        const json = (await resp.json()) as {
            code?: string;
            routes?: { distance?: number; geometry?: string }[];
        };
        if (json.code !== "Ok" || !json.routes?.length) return null;
        const route = json.routes[0];
        if (!route.geometry) return null;
        const points = decodePolyline(route.geometry);
        if (points.length < 2) return null;
        const distanceMeters = Math.max(1, Math.round(Number(route.distance ?? 0)));
        return {
            polylinePoints: points,
            distanceMeters,
            durationMinutes: Math.max(1, Math.round(distanceMeters / METERS_PER_MINUTE)),
        };
    } catch {
        return null;
    } finally {
        clearTimeout(timer);
    }
}

/** Gọi OSRM distance table cho danh sách đích. */
export async function fetchOsrmRoadDistances(
    origin: LatLngPoint,
    destinations: LatLngPoint[],
): Promise<number[] | null> {
    if (destinations.length === 0) return [];
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), OSRM_TIMEOUT_MS);
    try {
        const coords = [
            `${origin.longitude.toFixed(6)},${origin.latitude.toFixed(6)}`,
            ...destinations.map((d) => `${d.longitude.toFixed(6)},${d.latitude.toFixed(6)}`),
        ].join(";");
        const destIndices = destinations.map((_, i) => i + 1).join(";");
        const url = `${OSRM_BASE_URL}/table/v1/driving/${coords}?sources=0&destinations=${destIndices}&annotations=distance`;
        const resp = await fetch(url, {
            signal: controller.signal,
            headers: { "User-Agent": "FinD-Functions/1.0" },
        });
        if (!resp.ok) return null;
        const json = (await resp.json()) as {
            code?: string;
            distances?: (number | null)[][];
        };
        if (json.code !== "Ok") return null;
        const row = json.distances?.[0];
        if (!row || row.length !== destinations.length) return null;
        return row.map((v) => (v == null ? Number.POSITIVE_INFINITY : Math.max(1, Math.round(v))));
    } catch {
        return null;
    } finally {
        clearTimeout(timer);
    }
}

// =====================================================================
// Offline A* / Dijkstra trên mạng lưới đường & cầu TP.HCM
// =====================================================================

const RAW_NODES: Record<string, LatLngPoint> = {
    q1_notre_dame: { latitude: 10.7798, longitude: 106.699 },
    q1_leduan_hbt: { latitude: 10.7785, longitude: 106.7016 },
    q1_leduan_mac_dinh_chi: { latitude: 10.7796, longitude: 106.7038 },
    q1_diamond: { latitude: 10.7769, longitude: 106.7045 },
    q1_leduan_tdt: { latitude: 10.7852, longitude: 106.7068 },
    q1_hbt_ltt: { latitude: 10.7779, longitude: 106.7024 },
    q1_dongkhoi_ltt: { latitude: 10.7769, longitude: 106.7034 },
    q1_nguyenhue_ltt: { latitude: 10.7758, longitude: 106.7019 },
    q1_nguyenhue_branch: { latitude: 10.7759, longitude: 106.7055 },
    q1_nguyenhue_leloi: { latitude: 10.7736, longitude: 106.7036 },
    q1_dongkhoi_leloi: { latitude: 10.7745, longitude: 106.7046 },
    q1_leloi_branch: { latitude: 10.7725, longitude: 106.704 },
    q1_leloi_pasteur: { latitude: 10.7731, longitude: 106.7009 },
    q1_benthanh: { latitude: 10.772, longitude: 106.698 },
    q1_thd_benthanh: { latitude: 10.772, longitude: 106.6989 },
    q1_bitexco: { latitude: 10.7725, longitude: 106.703 },
    q1_hamnghi_tdt: { latitude: 10.7707, longitude: 106.7056 },
    q1_hamnghi_pasteur: { latitude: 10.771, longitude: 106.7015 },
    q1_tdt_melinh: { latitude: 10.7762, longitude: 106.7063 },
    q1_thd_nth: { latitude: 10.7689, longitude: 106.6952 },
    q1_vvk_calmette: { latitude: 10.7686, longitude: 106.7012 },
    q1_calmette_north: { latitude: 10.7679, longitude: 106.7014 },
    q1_khanhhoi_north: { latitude: 10.7695, longitude: 106.7067 },
    q3_nkkd_dbp: { latitude: 10.7828, longitude: 106.6928 },
    q1_hbt_dbp: { latitude: 10.7882, longitude: 106.6952 },
    q3_cmt8_ntmk: { latitude: 10.7738, longitude: 106.6905 },
    q3_cmt8_dbp: { latitude: 10.7792, longitude: 106.6851 },
    q3_danchu: { latitude: 10.7775, longitude: 106.6809 },
    q1_thinghe_south: { latitude: 10.7897, longitude: 106.7054 },
    bt_thinghe_north: { latitude: 10.7914, longitude: 106.7067 },
    q1_nhc_tdt: { latitude: 10.7825, longitude: 106.7082 },
    q1_bason_west: { latitude: 10.7782, longitude: 106.7072 },
    td_bason_east: { latitude: 10.7765, longitude: 106.716 },
    bt_nhc_ntt: { latitude: 10.7903, longitude: 106.7138 },
    bt_landmark: { latitude: 10.7945, longitude: 106.722 },
    bt_xvnt_ncv: { latitude: 10.7947, longitude: 106.7095 },
    bt_xvnt_branch: { latitude: 10.7957, longitude: 106.7105 },
    bt_hangxanh: { latitude: 10.801, longitude: 106.7113 },
    bt_dbp_tancang: { latitude: 10.799, longitude: 106.721 },
    bt_saigon_west: { latitude: 10.7988, longitude: 106.7235 },
    bt_binhtrieu_south: { latitude: 10.818, longitude: 106.7118 },
    bt_binhloi_west: { latitude: 10.826, longitude: 106.712 },
    td_saigon_east: { latitude: 10.7996, longitude: 106.7285 },
    td_xlhn_thaodien: { latitude: 10.8007, longitude: 106.7315 },
    td_thaodien_xuanthuy: { latitude: 10.8035, longitude: 106.7322 },
    td_quochuong: { latitude: 10.8032, longitude: 106.7292 },
    td_xlhn_anphu: { latitude: 10.8045, longitude: 106.7525 },
    td_thuthien_loop: { latitude: 10.7838, longitude: 106.729 },
    td_ngatu_thuduc: { latitude: 10.8492, longitude: 106.7745 },
    td_vovanngan: { latitude: 10.8498, longitude: 106.7665 },
    td_branch: { latitude: 10.85, longitude: 106.77 },
    td_khavancan_pvd: { latitude: 10.8412, longitude: 106.7555 },
    q4_calmette_south: { latitude: 10.7646, longitude: 106.7017 },
    q4_khanhhoi_south: { latitude: 10.7666, longitude: 106.7067 },
    q4_hoangdieu_kh: { latitude: 10.7635, longitude: 106.7027 },
    q4_ntt_tanthuan: { latitude: 10.752, longitude: 106.7155 },
    q4_kenhte_north: { latitude: 10.7528, longitude: 106.6995 },
    q7_kenhte_south: { latitude: 10.7458, longitude: 106.7002 },
    q7_nht_ntt: { latitude: 10.7418, longitude: 106.7008 },
    q7_ntt_lvb: { latitude: 10.7375, longitude: 106.7145 },
    q7_branch: { latitude: 10.732, longitude: 106.72 },
    q7_htp_txs: { latitude: 10.7468, longitude: 106.7245 },
    q10_3t2_lhp: { latitude: 10.7712, longitude: 106.6752 },
    q10_3t2_ltk: { latitude: 10.7668, longitude: 106.6598 },
    q10_ltk_tht: { latitude: 10.7745, longitude: 106.6562 },
    tb_ltk_llq: { latitude: 10.7852, longitude: 106.6525 },
    tb_langchaca: { latitude: 10.7998, longitude: 106.6625 },
    tb_conghoa_tc: { latitude: 10.8058, longitude: 106.6358 },
    tp_tc_auco: { latitude: 10.7995, longitude: 106.6378 },
    tp_auco_branch: { latitude: 10.798, longitude: 106.63 },
    tp_auco_lbb: { latitude: 10.7955, longitude: 106.6305 },
    tp_lbb_hb: { latitude: 10.7752, longitude: 106.6338 },
    q11_3t2_hb: { latitude: 10.7652, longitude: 106.6425 },
};

const RAW_LINKS: [string, string][] = [
    ["q1_notre_dame", "q1_leduan_hbt"],
    ["q1_notre_dame", "q1_leloi_pasteur"],
    ["q1_notre_dame", "q3_nkkd_dbp"],
    ["q1_leduan_hbt", "q1_leduan_mac_dinh_chi"],
    ["q1_leduan_hbt", "q1_hbt_ltt"],
    ["q1_leduan_mac_dinh_chi", "q1_diamond"],
    ["q1_leduan_mac_dinh_chi", "q1_leduan_tdt"],
    ["q1_diamond", "q1_dongkhoi_ltt"],
    ["q1_diamond", "q1_nguyenhue_branch"],
    ["q1_leduan_tdt", "q1_thinghe_south"],
    ["q1_leduan_tdt", "q1_nhc_tdt"],
    ["q1_hbt_ltt", "q1_dongkhoi_ltt"],
    ["q1_hbt_ltt", "q1_nguyenhue_ltt"],
    ["q1_hbt_ltt", "q1_hbt_dbp"],
    ["q1_dongkhoi_ltt", "q1_nguyenhue_ltt"],
    ["q1_dongkhoi_ltt", "q1_dongkhoi_leloi"],
    ["q1_dongkhoi_ltt", "q1_nguyenhue_branch"],
    ["q1_nguyenhue_branch", "q1_tdt_melinh"],
    ["q1_nguyenhue_ltt", "q1_nguyenhue_leloi"],
    ["q1_nguyenhue_leloi", "q1_dongkhoi_leloi"],
    ["q1_nguyenhue_leloi", "q1_leloi_pasteur"],
    ["q1_nguyenhue_leloi", "q1_leloi_branch"],
    ["q1_dongkhoi_leloi", "q1_leloi_branch"],
    ["q1_dongkhoi_leloi", "q1_tdt_melinh"],
    ["q1_leloi_branch", "q1_bitexco"],
    ["q1_leloi_pasteur", "q1_benthanh"],
    ["q1_leloi_pasteur", "q1_hamnghi_pasteur"],
    ["q1_benthanh", "q1_thd_benthanh"],
    ["q1_benthanh", "q3_cmt8_ntmk"],
    ["q1_thd_benthanh", "q1_thd_nth"],
    ["q1_thd_benthanh", "q1_hamnghi_pasteur"],
    ["q1_bitexco", "q1_hamnghi_pasteur"],
    ["q1_bitexco", "q1_hamnghi_tdt"],
    ["q1_hamnghi_tdt", "q1_tdt_melinh"],
    ["q1_hamnghi_tdt", "q1_khanhhoi_north"],
    ["q1_hamnghi_pasteur", "q1_vvk_calmette"],
    ["q1_vvk_calmette", "q1_calmette_north"],
    ["q1_vvk_calmette", "q1_thd_nth"],
    ["q1_vvk_calmette", "q1_khanhhoi_north"],
    ["q1_tdt_melinh", "q1_bason_west"],
    ["q1_bason_west", "q1_nhc_tdt"],
    ["q1_bason_west", "td_bason_east"],
    ["q1_notre_dame", "q3_cmt8_ntmk"],
    ["q3_nkkd_dbp", "q1_hbt_dbp"],
    ["q3_nkkd_dbp", "q3_cmt8_dbp"],
    ["q1_hbt_dbp", "q1_thinghe_south"],
    ["q3_cmt8_ntmk", "q3_cmt8_dbp"],
    ["q3_cmt8_ntmk", "q10_3t2_lhp"],
    ["q3_cmt8_dbp", "q3_danchu"],
    ["q3_danchu", "q10_3t2_lhp"],
    ["q3_danchu", "tb_langchaca"],
    ["q1_thinghe_south", "bt_thinghe_north"],
    ["bt_thinghe_north", "bt_xvnt_ncv"],
    ["q1_nhc_tdt", "bt_nhc_ntt"],
    ["bt_nhc_ntt", "bt_xvnt_ncv"],
    ["bt_nhc_ntt", "bt_landmark"],
    ["bt_landmark", "bt_dbp_tancang"],
    ["bt_xvnt_ncv", "bt_xvnt_branch"],
    ["bt_xvnt_branch", "bt_hangxanh"],
    ["bt_hangxanh", "bt_dbp_tancang"],
    ["bt_hangxanh", "bt_binhtrieu_south"],
    ["bt_dbp_tancang", "bt_saigon_west"],
    ["bt_saigon_west", "td_saigon_east"],
    ["td_bason_east", "td_thuthien_loop"],
    ["td_thuthien_loop", "td_saigon_east"],
    ["td_saigon_east", "td_xlhn_thaodien"],
    ["td_xlhn_thaodien", "td_thaodien_xuanthuy"],
    ["td_thaodien_xuanthuy", "td_quochuong"],
    ["td_xlhn_thaodien", "td_xlhn_anphu"],
    ["td_xlhn_anphu", "td_ngatu_thuduc"],
    ["bt_binhtrieu_south", "bt_binhloi_west"],
    ["bt_binhloi_west", "td_khavancan_pvd"],
    ["td_khavancan_pvd", "td_vovanngan"],
    ["td_vovanngan", "td_branch"],
    ["td_branch", "td_ngatu_thuduc"],
    ["q1_calmette_north", "q4_calmette_south"],
    ["q1_khanhhoi_north", "q4_khanhhoi_south"],
    ["q4_calmette_south", "q4_hoangdieu_kh"],
    ["q4_khanhhoi_south", "q4_hoangdieu_kh"],
    ["q4_khanhhoi_south", "q4_ntt_tanthuan"],
    ["q4_hoangdieu_kh", "q4_kenhte_north"],
    ["q4_kenhte_north", "q7_kenhte_south"],
    ["q7_kenhte_south", "q7_nht_ntt"],
    ["q7_nht_ntt", "q7_ntt_lvb"],
    ["q7_ntt_lvb", "q7_branch"],
    ["q4_ntt_tanthuan", "q7_htp_txs"],
    ["q7_htp_txs", "q7_branch"],
    ["q10_3t2_lhp", "q10_3t2_ltk"],
    ["q10_3t2_ltk", "q10_ltk_tht"],
    ["q10_3t2_ltk", "q11_3t2_hb"],
    ["q10_ltk_tht", "tb_ltk_llq"],
    ["tb_ltk_llq", "tb_langchaca"],
    ["tb_ltk_llq", "tp_auco_lbb"],
    ["tb_langchaca", "tb_conghoa_tc"],
    ["tb_conghoa_tc", "tp_tc_auco"],
    ["tp_tc_auco", "tp_auco_branch"],
    ["tp_auco_branch", "tp_auco_lbb"],
    ["tp_auco_lbb", "tp_lbb_hb"],
    ["tp_lbb_hb", "q11_3t2_hb"],
];

interface Edge {
    to: string;
    dist: number;
}

const ADJACENCY: Record<string, Edge[]> = (() => {
    const map: Record<string, Edge[]> = {};
    for (const [u, v] of RAW_LINKS) {
        const d = Math.max(1, haversineMeters(RAW_NODES[u], RAW_NODES[v]));
        (map[u] ??= []).push({ to: v, dist: d });
        (map[v] ??= []).push({ to: u, dist: d });
    }
    return map;
})();

interface SnapResult {
    u: string;
    v: string;
    projected: LatLngPoint;
    snapMeters: number;
    distToU: number;
    distToV: number;
}

function projectToSegment(p: LatLngPoint, a: LatLngPoint, b: LatLngPoint): LatLngPoint {
    const cosLat = Math.cos((((a.latitude + b.latitude) / 2) * Math.PI) / 180);
    const ax = a.longitude * cosLat;
    const ay = a.latitude;
    const bx = b.longitude * cosLat;
    const by = b.latitude;
    const px = p.longitude * cosLat;
    const py = p.latitude;
    const abx = bx - ax;
    const aby = by - ay;
    const lenSq = abx * abx + aby * aby;
    if (lenSq <= 0) return a;
    const t = Math.max(0, Math.min(1, ((px - ax) * abx + (py - ay) * aby) / lenSq));
    return {
        latitude: a.latitude + (b.latitude - a.latitude) * t,
        longitude: a.longitude + (b.longitude - a.longitude) * t,
    };
}

function snapPoint(point: LatLngPoint): SnapResult | null {
    let best: SnapResult | null = null;
    for (const [u, v] of RAW_LINKS) {
        const a = RAW_NODES[u];
        const b = RAW_NODES[v];
        const projected = projectToSegment(point, a, b);
        const snapMeters = haversineMeters(point, projected);
        if (!best || snapMeters < best.snapMeters) {
            best = {
                u,
                v,
                projected,
                snapMeters,
                distToU: haversineMeters(projected, a),
                distToV: haversineMeters(projected, b),
            };
        }
    }
    return best;
}

export function findGraphShortestRoute(origin: LatLngPoint, destination: LatLngPoint): RoadRouteResult {
    const oSnap = snapPoint(origin);
    const dSnap = snapPoint(destination);
    if (!oSnap || !dSnap || oSnap.snapMeters > MAX_SNAP_METERS || dSnap.snapMeters > MAX_SNAP_METERS) {
        const corner = { latitude: origin.latitude, longitude: destination.longitude };
        const meters = Math.max(30, haversineMeters(origin, corner) + haversineMeters(corner, destination));
        return {
            polylinePoints: [origin, corner, destination],
            distanceMeters: meters,
            durationMinutes: Math.max(1, Math.round(meters / METERS_PER_MINUTE)),
        };
    }

    const START = "__start__";
    const END = "__end__";
    const extra: Record<string, Edge[]> = {
        [START]: [
            { to: oSnap.u, dist: Math.max(1, oSnap.distToU) },
            { to: oSnap.v, dist: Math.max(1, oSnap.distToV) },
        ],
        [dSnap.u]: [{ to: END, dist: Math.max(1, dSnap.distToU) }],
        [dSnap.v]: [...(dSnap.u === dSnap.v ? [] : []), { to: END, dist: Math.max(1, dSnap.distToV) }],
    };
    if ((oSnap.u === dSnap.u && oSnap.v === dSnap.v) || (oSnap.u === dSnap.v && oSnap.v === dSnap.u)) {
        extra[START].push({ to: END, dist: Math.max(1, haversineMeters(oSnap.projected, dSnap.projected)) });
    }

    const gScore: Record<string, number> = { [START]: 0 };
    const fScore: Record<string, number> = { [START]: haversineMeters(oSnap.projected, dSnap.projected) };
    const cameFrom: Record<string, string> = {};
    const open = new Set<string>([START]);

    while (open.size > 0) {
        let current = "";
        let bestF = Number.POSITIVE_INFINITY;
        for (const id of open) {
            const f = fScore[id] ?? Number.POSITIVE_INFINITY;
            if (f < bestF) {
                bestF = f;
                current = id;
            }
        }
        if (current === END) {
            const ids: string[] = [];
            let cur: string | undefined = END;
            while (cur) {
                ids.push(cur);
                cur = cameFrom[cur];
            }
            ids.reverse();
            const pts: LatLngPoint[] = [origin];
            for (const id of ids) {
                const pt = id === START ? oSnap.projected : id === END ? dSnap.projected : RAW_NODES[id];
                const last = pts[pts.length - 1];
                if (pt && (pt.latitude !== last.latitude || pt.longitude !== last.longitude)) {
                    pts.push(pt);
                }
            }
            const last = pts[pts.length - 1];
            if (last.latitude !== destination.latitude || last.longitude !== destination.longitude) {
                pts.push(destination);
            }
            let total = 0;
            for (let i = 0; i < pts.length - 1; i++) {
                total += haversineMeters(pts[i], pts[i + 1]);
            }
            const distanceMeters = Math.max(30, total);
            return {
                polylinePoints: pts,
                distanceMeters,
                durationMinutes: Math.max(1, Math.round(distanceMeters / METERS_PER_MINUTE)),
            };
        }

        open.delete(current);
        const neighbors = [...(ADJACENCY[current] ?? []), ...(extra[current] ?? [])];
        for (const edge of neighbors) {
            const tentative = (gScore[current] ?? Number.POSITIVE_INFINITY) + edge.dist;
            if (tentative < (gScore[edge.to] ?? Number.POSITIVE_INFINITY)) {
                cameFrom[edge.to] = current;
                gScore[edge.to] = tentative;
                const loc = edge.to === END ? dSnap.projected : edge.to === START ? oSnap.projected : RAW_NODES[edge.to];
                fScore[edge.to] = tentative + haversineMeters(loc, dSnap.projected);
                open.add(edge.to);
            }
        }
    }

    const corner = { latitude: origin.latitude, longitude: destination.longitude };
    const meters = Math.max(30, haversineMeters(origin, corner) + haversineMeters(corner, destination));
    return {
        polylinePoints: [origin, corner, destination],
        distanceMeters: meters,
        durationMinutes: Math.max(1, Math.round(meters / METERS_PER_MINUTE)),
    };
}
