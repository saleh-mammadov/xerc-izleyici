package app.xercizleyici.ui.nav

import android.net.Uri
import app.xercizleyici.domain.DateRange

object Routes {
    const val ONBOARDING = "onboarding"
    const val SETUP = "setup/{step}"
    const val HOME = "home"
    const val CATEGORY = "category/{id}"

    /** [CATEGORY] with the optional period (epoch days, end exclusive; -1 = current period). */
    const val CATEGORY_WITH_RANGE = "category/{id}?start={start}&end={end}"
    const val REVIEW = "review"
    const val DEBTS = "debts"
    const val TAG = "tag/{name}"
    const val SUBSCRIPTIONS = "subscriptions"

    /** id 0 = new subscription. */
    const val SUBSCRIPTION_EDIT = "subscription/{id}"
    const val CATEGORIES = "categories"
    const val SETTINGS = "settings"
    const val RAW = "raw"
    const val BANKS = "settings/banks"

    const val ARG_STEP = "step"
    const val ARG_ID = "id"
    const val ARG_NAME = "name"
    const val ARG_START = "start"
    const val ARG_END = "end"

    fun setup(step: Int): String = "setup/$step"
    /** Category detail; [range] (e.g. Home's selected period) defaults to the current budget period. */
    fun category(id: Long, range: DateRange? = null): String =
        if (range == null) "category/$id"
        else "category/$id?start=${range.start.toEpochDay()}&end=${range.endExclusive.toEpochDay()}"
    fun tag(name: String): String = "tag/${Uri.encode(name)}"
    fun subscriptionEdit(id: Long): String = "subscription/$id"

    /** Routes that show the bottom bar. */
    val bottomBarRoutes: Set<String> = setOf(HOME, SUBSCRIPTIONS, SETTINGS)
}
