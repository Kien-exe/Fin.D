package com.haitech.find.features.ekyc.domain.matcher

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FaceEmbeddingMatcherTest {
    @Test
    fun `l2Normalize produces unit vector`() {
        val v = floatArrayOf(3f, 4f)
        val n = FaceEmbeddingMatcher.l2Normalize(v)
        assertThat(n[0]).isWithin(1e-4f).of(0.6f)
        assertThat(n[1]).isWithin(1e-4f).of(0.8f)
    }

    @Test
    fun `cosineSimilarity identical vectors is 1`() {
        val v = FloatArray(192) { it * 0.01f }
        assertThat(FaceEmbeddingMatcher.cosineSimilarity(v, v)).isWithin(1e-4f).of(1f)
    }

    @Test
    fun `cosineSimilarity orthogonal vectors is 0`() {
        val a = FloatArray(192)
        val b = FloatArray(192)
        a[0] = 1f
        b[1] = 1f
        assertThat(FaceEmbeddingMatcher.cosineSimilarity(a, b)).isWithin(1e-4f).of(0f)
    }

    @Test
    fun `isSamePerson respects threshold`() {
        val base = FloatArray(192) { kotlin.math.sin(it.toFloat()) }
        val similar = FloatArray(192) { base[it] + 0.001f * kotlin.math.cos(it.toFloat()) }
        val different = FloatArray(192) { kotlin.math.cos(it.toFloat() * 3f) }
        assertThat(FaceEmbeddingMatcher.isSamePerson(base, similar)).isTrue()
        assertThat(FaceEmbeddingMatcher.isSamePerson(base, different)).isFalse()
    }

    @Test(expected = IllegalArgumentException::class)
    fun `cosineSimilarity rejects mismatched sizes`() {
        FaceEmbeddingMatcher.cosineSimilarity(FloatArray(4), FloatArray(8))
    }
}
