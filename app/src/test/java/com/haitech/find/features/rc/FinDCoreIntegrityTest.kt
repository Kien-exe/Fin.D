package com.haitech.find.features.rc

import com.haitech.find.core.domain.Money
import com.haitech.find.features.branchmap.domain.calculator.DistanceCalculator
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import com.haitech.find.features.ekyc.domain.matcher.FaceEmbeddingMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RC1 smoke test: khóa cứng hàm tính toán tài chính lõi — chống regression. */
class FinDCoreIntegrityTest {
    @Test
    fun `money formats VND cleanly without negative overflow`() {
        assertEquals("1.500.000 ₫", Money(1_500_000L).formatVnd())
        assertEquals("0 ₫", Money(0L).formatVnd())
    }

    @Test
    fun `money rejects negative amounts and insufficient subtraction`() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            Money(-1L)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            Money(100L) - Money(200L)
        }
    }

    @Test
    fun `haversine distance formats meters and kilometers accurately`() {
        val dist =
            DistanceCalculator.haversineMeters(
                GeoPoint(10.7769, 106.7009),
                GeoPoint(10.7798, 106.6990),
            )
        assertTrue(dist in 250..450)
        assertEquals("850 m", DistanceCalculator.formatDistance(850))
        assertEquals("1.25 km", DistanceCalculator.formatDistance(1250))
    }

    @Test
    fun `face embedding matcher separates same person and different person`() {
        val a = FloatArray(192) { if (it % 2 == 0) 1f else 0f }
        val same = FloatArray(192) { if (it % 2 == 0) 0.99f else 0.02f }
        val different = FloatArray(192) { if (it % 2 == 0) 0f else 1f }

        assertTrue(FaceEmbeddingMatcher.isSamePerson(a, same))
        assertFalse(FaceEmbeddingMatcher.isSamePerson(a, different))
    }
}
