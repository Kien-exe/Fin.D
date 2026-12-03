package com.haitech.find.features.branchmap.domain.calculator

import com.haitech.find.features.branchmap.domain.contract.BankBranch
import com.haitech.find.features.branchmap.domain.contract.BranchWithDistance
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import com.haitech.find.features.branchmap.domain.contract.WalkingCandidate
import com.haitech.find.features.branchmap.domain.contract.WalkingRoute
import java.util.PriorityQueue
import kotlin.math.cos
import kotlin.math.roundToInt

private const val MAX_SNAP_METERS = 15_000
private const val METERS_PER_MINUTE = 80.0
private const val MIN_DISTANCE_METERS = 30
private const val START_NODE_ID = "__snap_origin__"
private const val DEST_NODE_ID = "__snap_dest__"

private data class EdgeProjection(
    val edge: RoadEdge,
    val projectedPoint: GeoPoint,
    val snapDistanceMeters: Int,
    val distToFromMeters: Int,
    val distToToMeters: Int,
) {
    fun isWithinSnapRange(): Boolean = snapDistanceMeters <= MAX_SNAP_METERS
}

private data class QueueState(
    val nodeId: String,
    val gScore: Int,
    val fScore: Int,
) : Comparable<QueueState> {
    override fun compareTo(other: QueueState): Int = fScore.compareTo(other.fScore)
}

/**
 * Bộ định tuyến đường bộ ngắn nhất dùng thuật toán **A\*** (cặp điểm) và **Multi-Target Dijkstra**
 * (xếp hạng toàn bộ chi nhánh) trên đồ thị đường & cầu [HcmcRoadNetwork].
 *
 * - Mỗi tọa độ GPS bất kỳ (`origin`, `destination`) được chiếu vuông góc lên đoạn đường gần nhất
 *   (point-to-edge snapping) thay vì chỉ nối đỉnh gần nhất.
 * - Khi điểm đầu/cuối cách mạng lưới đường > [MAX_SNAP_METERS], fallback về lưới Manhattan đường bộ.
 */
object RoadGraphRouter {
    /** Tìm đường bộ ngắn nhất từ [origin] đến [destination] bằng thuật toán A\*. */
    fun findShortestRoute(
        origin: GeoPoint,
        destination: GeoPoint,
        targetBranchId: String,
    ): WalkingRoute {
        val originSnap = projectOntoNearestEdge(origin)
        val destSnap = projectOntoNearestEdge(destination)

        val bothWithinRange =
            originSnap != null && destSnap != null &&
                originSnap.isWithinSnapRange() && destSnap.isWithinSnapRange()
        if (!bothWithinRange) {
            return manhattanFallbackRoute(origin, destination, targetBranchId)
        }

        val safeOriginSnap = requireNotNull(originSnap)
        val safeDestSnap = requireNotNull(destSnap)
        val extraAdj = buildVirtualAdjacency(safeOriginSnap, safeDestSnap)
        val pathNodeIds = runAStar(safeOriginSnap.projectedPoint, safeDestSnap.projectedPoint, extraAdj)
        if (pathNodeIds.isEmpty()) {
            return manhattanFallbackRoute(origin, destination, targetBranchId)
        }

        val polyline =
            buildPolylineFromPath(
                origin = origin,
                originSnapPoint = safeOriginSnap.projectedPoint,
                destSnapPoint = safeDestSnap.projectedPoint,
                destination = destination,
                nodeIds = pathNodeIds,
            )
        val roadMeters = computePolylineMeters(polyline).coerceAtLeast(MIN_DISTANCE_METERS)
        return WalkingRoute(
            targetBranchId = targetBranchId,
            polylinePoints = polyline,
            distanceMeters = roadMeters,
            durationMinutes = (roadMeters / METERS_PER_MINUTE).roundToInt().coerceAtLeast(1),
        )
    }

    /** Xếp hạng tất cả [branches] theo khoảng cách đường bộ ngắn nhất từ [origin] (Multi-Target Dijkstra). */
    fun rankBranches(
        origin: GeoPoint,
        branches: List<BankBranch>,
    ): List<BranchWithDistance> {
        if (branches.isEmpty()) return emptyList()
        val distanceMap = computeDistancesToTargets(origin, branches.map { it.id to it.location })
        return branches
            .map { branch ->
                BranchWithDistance(
                    branch = branch,
                    distanceMeters = distanceMap[branch.id] ?: manhattanMeters(origin, branch.location),
                )
            }.sortedBy { it.distanceMeters }
    }

    /** Chọn ứng viên có đường bộ ngắn nhất trong [candidates] rồi trả về route chi tiết. */
    fun findNearestRoute(
        origin: GeoPoint,
        candidates: List<WalkingCandidate>,
    ): WalkingRoute {
        val distanceMap = computeDistancesToTargets(origin, candidates.map { it.branchId to it.location })
        val winner =
            candidates.minByOrNull { distanceMap[it.branchId] ?: Int.MAX_VALUE }
                ?: candidates.first()
        return findShortestRoute(origin, winner.location, winner.branchId)
    }

    private fun computeDistancesToTargets(
        origin: GeoPoint,
        targets: List<Pair<String, GeoPoint>>,
    ): Map<String, Int> {
        val originSnap = projectOntoNearestEdge(origin)
        if (originSnap == null || !originSnap.isWithinSnapRange()) {
            return targets.associate { (id, loc) -> id to manhattanMeters(origin, loc) }
        }

        val baseDistances = runDijkstraFromSnap(originSnap)
        return targets.associate { (id, targetLoc) ->
            val targetSnap = projectOntoNearestEdge(targetLoc)
            val meters =
                if (targetSnap == null || !targetSnap.isWithinSnapRange()) {
                    manhattanMeters(origin, targetLoc)
                } else {
                    shortestViaSnap(originSnap, targetSnap, baseDistances)
                }
            id to meters.coerceAtLeast(MIN_DISTANCE_METERS)
        }
    }

    private fun shortestViaSnap(
        originSnap: EdgeProjection,
        targetSnap: EdgeProjection,
        distFromOriginSnap: Map<String, Int>,
    ): Int {
        val viaFrom =
            distFromOriginSnap[targetSnap.edge.fromId]?.let { it + targetSnap.distToFromMeters }
                ?: Int.MAX_VALUE
        val viaTo =
            distFromOriginSnap[targetSnap.edge.toId]?.let { it + targetSnap.distToToMeters }
                ?: Int.MAX_VALUE
        var bestSnapToSnap = minOf(viaFrom, viaTo)

        if (sameUndirectedEdge(originSnap.edge, targetSnap.edge)) {
            val direct = DistanceCalculator.haversineMeters(originSnap.projectedPoint, targetSnap.projectedPoint)
            bestSnapToSnap = minOf(bestSnapToSnap, direct)
        }
        return if (bestSnapToSnap == Int.MAX_VALUE) {
            manhattanMeters(originSnap.projectedPoint, targetSnap.projectedPoint)
        } else {
            originSnap.snapDistanceMeters + bestSnapToSnap + targetSnap.snapDistanceMeters
        }
    }
}

private fun runDijkstraFromSnap(originSnap: EdgeProjection): Map<String, Int> {
    val dist = HashMap<String, Int>(HcmcRoadNetwork.nodes.size + 4)
    val pq = PriorityQueue<QueueState>()
    val startCandidates =
        listOf(
            originSnap.edge.fromId to originSnap.distToFromMeters,
            originSnap.edge.toId to originSnap.distToToMeters,
        )
    for ((nodeId, d) in startCandidates) {
        if (d < (dist[nodeId] ?: Int.MAX_VALUE)) {
            dist[nodeId] = d
            pq.add(QueueState(nodeId = nodeId, gScore = d, fScore = d))
        }
    }

    while (pq.isNotEmpty()) {
        val current = pq.poll() ?: break
        if (current.gScore <= (dist[current.nodeId] ?: Int.MAX_VALUE)) {
            for (edge in HcmcRoadNetwork.adjacency[current.nodeId].orEmpty()) {
                relaxDijkstraEdge(current, edge, dist, pq)
            }
        }
    }
    return dist
}

private fun relaxDijkstraEdge(
    current: QueueState,
    edge: RoadEdge,
    dist: MutableMap<String, Int>,
    pq: PriorityQueue<QueueState>,
) {
    val nextDist = current.gScore + edge.distanceMeters
    if (nextDist < (dist[edge.toId] ?: Int.MAX_VALUE)) {
        dist[edge.toId] = nextDist
        pq.add(QueueState(nodeId = edge.toId, gScore = nextDist, fScore = nextDist))
    }
}

private fun runAStar(
    originSnapPoint: GeoPoint,
    destSnapPoint: GeoPoint,
    extraAdj: Map<String, List<RoadEdge>>,
): List<String> {
    val gScore = HashMap<String, Int>()
    val cameFrom = HashMap<String, String>()
    val openSet = PriorityQueue<QueueState>()

    gScore[START_NODE_ID] = 0
    openSet.add(
        QueueState(
            nodeId = START_NODE_ID,
            gScore = 0,
            fScore = DistanceCalculator.haversineMeters(originSnapPoint, destSnapPoint),
        ),
    )

    while (openSet.isNotEmpty()) {
        val current = openSet.poll() ?: break
        if (current.nodeId == DEST_NODE_ID) {
            return reconstructPath(cameFrom, DEST_NODE_ID)
        }
        if (current.gScore <= (gScore[current.nodeId] ?: Int.MAX_VALUE)) {
            val edges = HcmcRoadNetwork.adjacency[current.nodeId].orEmpty() + extraAdj[current.nodeId].orEmpty()
            for (edge in edges) {
                relaxAStarEdge(
                    current = current,
                    edge = edge,
                    originSnapPoint = originSnapPoint,
                    destSnapPoint = destSnapPoint,
                    gScore = gScore,
                    cameFrom = cameFrom,
                    openSet = openSet,
                )
            }
        }
    }
    return emptyList()
}

private fun relaxAStarEdge(
    current: QueueState,
    edge: RoadEdge,
    originSnapPoint: GeoPoint,
    destSnapPoint: GeoPoint,
    gScore: MutableMap<String, Int>,
    cameFrom: MutableMap<String, String>,
    openSet: PriorityQueue<QueueState>,
) {
    val tentativeG = current.gScore + edge.distanceMeters
    if (tentativeG >= (gScore[edge.toId] ?: Int.MAX_VALUE)) return

    cameFrom[edge.toId] = current.nodeId
    gScore[edge.toId] = tentativeG
    val nextLocation =
        when (edge.toId) {
            DEST_NODE_ID -> destSnapPoint
            START_NODE_ID -> originSnapPoint
            else -> HcmcRoadNetwork.nodes[edge.toId]?.location ?: destSnapPoint
        }
    val heuristic = DistanceCalculator.haversineMeters(nextLocation, destSnapPoint)
    openSet.add(QueueState(nodeId = edge.toId, gScore = tentativeG, fScore = tentativeG + heuristic))
}

private fun reconstructPath(
    cameFrom: Map<String, String>,
    endNodeId: String,
): List<String> {
    val reversed = mutableListOf(endNodeId)
    var cursor = endNodeId
    while (cameFrom.containsKey(cursor)) {
        cursor = cameFrom.getValue(cursor)
        reversed.add(cursor)
    }
    return reversed.asReversed()
}

private fun buildVirtualAdjacency(
    originSnap: EdgeProjection,
    destSnap: EdgeProjection,
): Map<String, List<RoadEdge>> {
    val map = HashMap<String, MutableList<RoadEdge>>()

    fun addEdge(
        from: String,
        to: String,
        dist: Int,
    ) {
        map.getOrPut(from) { mutableListOf() }.add(RoadEdge(from, to, dist.coerceAtLeast(1)))
    }

    addEdge(START_NODE_ID, originSnap.edge.fromId, originSnap.distToFromMeters)
    addEdge(START_NODE_ID, originSnap.edge.toId, originSnap.distToToMeters)
    addEdge(destSnap.edge.fromId, DEST_NODE_ID, destSnap.distToFromMeters)
    addEdge(destSnap.edge.toId, DEST_NODE_ID, destSnap.distToToMeters)

    if (sameUndirectedEdge(originSnap.edge, destSnap.edge)) {
        val direct = DistanceCalculator.haversineMeters(originSnap.projectedPoint, destSnap.projectedPoint)
        addEdge(START_NODE_ID, DEST_NODE_ID, direct)
    }
    return map
}

private fun buildPolylineFromPath(
    origin: GeoPoint,
    originSnapPoint: GeoPoint,
    destSnapPoint: GeoPoint,
    destination: GeoPoint,
    nodeIds: List<String>,
): List<GeoPoint> {
    val raw = mutableListOf(origin)
    for (id in nodeIds) {
        val pt =
            when (id) {
                START_NODE_ID -> originSnapPoint
                DEST_NODE_ID -> destSnapPoint
                else -> HcmcRoadNetwork.nodes[id]?.location
            }
        if (pt != null && raw.last() != pt) {
            raw.add(pt)
        }
    }
    if (raw.last() != destination) {
        raw.add(destination)
    }
    return raw
}

private fun projectOntoNearestEdge(point: GeoPoint): EdgeProjection? {
    var best: EdgeProjection? = null
    val nodes = HcmcRoadNetwork.nodes
    val seen = HashSet<String>()

    for (edge in HcmcRoadNetwork.edges) {
        val pairKey =
            if (edge.fromId < edge.toId) "${edge.fromId}|${edge.toId}" else "${edge.toId}|${edge.fromId}"
        val a = nodes[edge.fromId]?.location
        val b = nodes[edge.toId]?.location
        if (seen.add(pairKey) && a != null && b != null) {
            val projected = projectPointToSegment(point, a, b)
            val snapDist = DistanceCalculator.haversineMeters(point, projected)
            if (best == null || snapDist < best.snapDistanceMeters) {
                best =
                    EdgeProjection(
                        edge = edge,
                        projectedPoint = projected,
                        snapDistanceMeters = snapDist,
                        distToFromMeters = DistanceCalculator.haversineMeters(projected, a),
                        distToToMeters = DistanceCalculator.haversineMeters(projected, b),
                    )
            }
        }
    }
    return best
}

private fun projectPointToSegment(
    p: GeoPoint,
    a: GeoPoint,
    b: GeoPoint,
): GeoPoint {
    val cosLat = cos(Math.toRadians((a.latitude + b.latitude) / 2.0))
    val ax = a.longitude * cosLat
    val ay = a.latitude
    val bx = b.longitude * cosLat
    val by = b.latitude
    val px = p.longitude * cosLat
    val py = p.latitude

    val abx = bx - ax
    val aby = by - ay
    val lenSq = abx * abx + aby * aby
    if (lenSq <= 0.0) return a

    val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0.0, 1.0)
    return GeoPoint(
        latitude = a.latitude + (b.latitude - a.latitude) * t,
        longitude = a.longitude + (b.longitude - a.longitude) * t,
    )
}

private fun sameUndirectedEdge(
    a: RoadEdge,
    b: RoadEdge,
): Boolean =
    (a.fromId == b.fromId && a.toId == b.toId) ||
        (a.fromId == b.toId && a.toId == b.fromId)

private fun computePolylineMeters(points: List<GeoPoint>): Int {
    var total = 0
    for (i in 0 until points.lastIndex) {
        total += DistanceCalculator.haversineMeters(points[i], points[i + 1])
    }
    return total
}

private fun manhattanMeters(
    a: GeoPoint,
    b: GeoPoint,
): Int {
    val corner = GeoPoint(a.latitude, b.longitude)
    return (
        DistanceCalculator.haversineMeters(a, corner) +
            DistanceCalculator.haversineMeters(corner, b)
    ).coerceAtLeast(MIN_DISTANCE_METERS)
}

private fun manhattanFallbackRoute(
    origin: GeoPoint,
    destination: GeoPoint,
    targetBranchId: String,
): WalkingRoute {
    val corner = GeoPoint(origin.latitude, destination.longitude)
    val meters = manhattanMeters(origin, destination)
    return WalkingRoute(
        targetBranchId = targetBranchId,
        polylinePoints = listOf(origin, corner, destination),
        distanceMeters = meters,
        durationMinutes = (meters / METERS_PER_MINUTE).roundToInt().coerceAtLeast(1),
    )
}
