package com.haitech.find.features.ekyc.domain.matcher

import kotlin.math.sqrt

/**
 * So khớp vector embedding khuôn mặt (MobileFaceNet 192 chiều):
 * L2-normalize rồi tính Cosine Similarity ∈ [-1, 1]. Ngưỡng khớp mặc định 0.75.
 */
object FaceEmbeddingMatcher {
    const val MATCH_THRESHOLD = 0.75f

    fun l2Normalize(embedding: FloatArray): FloatArray {
        var sumSq = 0.0
        for (v in embedding) sumSq += (v * v).toDouble()
        val norm = sqrt(sumSq).toFloat()
        if (norm <= 1e-6f) return FloatArray(embedding.size)
        return FloatArray(embedding.size) { i -> embedding[i] / norm }
    }

    fun cosineSimilarity(
        a: FloatArray,
        b: FloatArray,
    ): Float {
        require(a.size == b.size && a.isNotEmpty()) { "Kích thước vector embedding không khớp." }
        val normA = l2Normalize(a)
        val normB = l2Normalize(b)
        var dot = 0.0
        for (i in normA.indices) {
            dot += (normA[i] * normB[i]).toDouble()
        }
        return dot.toFloat().coerceIn(-1f, 1f)
    }

    fun isSamePerson(
        a: FloatArray,
        b: FloatArray,
        threshold: Float = MATCH_THRESHOLD,
    ): Boolean = cosineSimilarity(a, b) >= threshold
}
