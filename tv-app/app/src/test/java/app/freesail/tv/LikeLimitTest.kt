package app.freesail.tv

import app.freesail.tv.data.isLikeLimit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A refused like becomes "slow down" on the TV (roadmap PR 11). */
class LikeLimitTest {
    private fun postgrest(key: String) = """Server error 400: {"code":"P0001","details":null,"hint":null,"message":"$key"}"""

    @Test fun theThreeLimits() {
        assertTrue(isLikeLimit(postgrest("like_rate_limited")))
        assertTrue(isLikeLimit(postgrest("like_churn")))
        assertTrue(isLikeLimit(postgrest("like_new_account_limit")))
    }

    @Test fun otherErrorsAreNot() {
        assertFalse(isLikeLimit(null))
        assertFalse(isLikeLimit(postgrest("rate_limited")))     // posting, not liking
        assertFalse(isLikeLimit(postgrest("like_rate_limited_x")))
        assertFalse(isLikeLimit("Server error 409: duplicate key value violates unique constraint \"likes_pkey\""))
    }
}
