package com.haitech.find.features.branchmap.domain.calculator

import com.haitech.find.features.branchmap.domain.contract.BankBranch
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import com.haitech.find.features.branchmap.domain.contract.WalkingCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadGraphRouterTest {
    @Test
    fun `findShortestRoute routes via bridges across river rather than straight line`() {
        // Điểm xuất phát tại Thảo Điền (bờ Đông sông Sài Gòn) → Bitexco Q.1 (bờ Tây)
        val thaoDien = GeoPoint(10.8032, 106.7292)
        val bitexco = GeoPoint(10.7725, 106.7030)

        val crowFlies = DistanceCalculator.haversineMeters(thaoDien, bitexco)
        val route = RoadGraphRouter.findShortestRoute(thaoDien, bitexco, "br-bitexco")

        assertEquals("br-bitexco", route.targetBranchId)
        assertTrue("Road polyline must pass through intersections", route.polylinePoints.size >= 4)
        assertTrue(
            "Road route (${route.distanceMeters}m) must exceed crow-flies (${crowFlies}m)",
            route.distanceMeters > crowFlies,
        )
        assertTrue(route.durationMinutes >= 1)
    }

    @Test
    fun `rankBranches sorts by road network distance rather than crow-flies`() {
        // Người dùng đứng phía Đông Cầu Ba Son (Thủ Thiêm), rất gần Bitexco theo đường chim bay
        // nhưng phải vòng qua cầu Ba Son; trong khi Landmark 81 hoặc Diamond nối theo cầu có thể khác thứ tự
        val thuThiem = GeoPoint(10.7765, 106.7160)
        val branches =
            listOf(
                BankBranch("br-bitexco", "Bitexco", "", "", "", GeoPoint(10.7725, 106.7030)),
                BankBranch("br-diamond", "Diamond", "", "", "", GeoPoint(10.7769, 106.7045)),
                BankBranch("br-landmark", "Landmark 81", "", "", "", GeoPoint(10.7945, 106.7220)),
                BankBranch("br-q7", "Quận 7", "", "", "", GeoPoint(10.7320, 106.7200)),
            )

        val ranked = RoadGraphRouter.rankBranches(thuThiem, branches)

        assertEquals(branches.size, ranked.size)
        for (i in 0 until ranked.lastIndex) {
            assertTrue(
                "Expected ascending road distance",
                ranked[i].distanceMeters <= ranked[i + 1].distanceMeters,
            )
        }

        val nearestRoute =
            RoadGraphRouter.findNearestRoute(
                thuThiem,
                branches.map { WalkingCandidate(it.id, it.location) },
            )
        assertEquals(ranked.first().branch.id, nearestRoute.targetBranchId)
    }

    @Test
    fun `findShortestRoute handles close points on same road segment`() {
        val origin = GeoPoint(10.7752, 106.7024)
        val dest = GeoPoint(10.7738, 106.7035)

        val route = RoadGraphRouter.findShortestRoute(origin, dest, "br-leloi")

        assertEquals(origin, route.polylinePoints.first())
        assertEquals(dest, route.polylinePoints.last())
        assertTrue(route.distanceMeters >= 30)
    }

    @Test
    fun `polyline decoder decodes standard Google encoded polyline`() {
        // Sample chuẩn Google: "_p~iF~ps|U_ulLnnqC_mqNvxq`@"
        val decoded = PolylineDecoder.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@")

        assertEquals(3, decoded.size)
        assertEquals(38.5, decoded[0].latitude, 0.001)
        assertEquals(-120.2, decoded[0].longitude, 0.001)
        assertEquals(40.7, decoded[1].latitude, 0.001)
        assertEquals(-120.95, decoded[1].longitude, 0.001)
        assertEquals(43.252, decoded[2].latitude, 0.001)
        assertEquals(-126.453, decoded[2].longitude, 0.001)
    }
}
