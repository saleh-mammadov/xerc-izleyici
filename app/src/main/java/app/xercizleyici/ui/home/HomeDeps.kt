package app.xercizleyici.ui.home

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Number of Wallet notifications waiting in the review list ("N Wallet bildirişi yoxlanmalıdır"). */
fun interface ReviewCountSource {
    fun observe(): Flow<Int>
}

/**
 * Optional home-screen dependencies that later tasks provide. The review count stays 0 until the
 * Wallet review task sets [reviewCountSource] (e.g. from `AppGraph`/`XercApp.onCreate`).
 */
object HomeDeps {
    val NoReview: ReviewCountSource = ReviewCountSource { flowOf(0) }

    @Volatile
    var reviewCountSource: ReviewCountSource = NoReview
}
