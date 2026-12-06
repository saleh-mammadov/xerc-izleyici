package app.xercizleyici.ui.nav

import android.net.Uri

object Routes {
    const val ONBOARDING = "onboarding"
    const val SETUP = "setup/{step}"
    const val HOME = "home"
    const val CATEGORY = "category/{id}"
    const val REVIEW = "review"
    const val DEBTS = "debts"
    const val TAG = "tag/{name}"
    const val SUBSCRIPTIONS = "subscriptions"

    /** id 0 = new subscription. */
    const val SUBSCRIPTION_EDIT = "subscription/{id}"
    const val CATEGORIES = "categories"
    const val SETTINGS = "settings"
    const val RAW = "raw"

    const val ARG_STEP = "step"
    const val ARG_ID = "id"
    const val ARG_NAME = "name"

    fun setup(step: Int): String = "setup/$step"
    fun category(id: Long): String = "category/$id"
    fun tag(name: String): String = "tag/${Uri.encode(name)}"
    fun subscriptionEdit(id: Long): String = "subscription/$id"

    /** Routes that show the bottom bar. */
    val bottomBarRoutes: Set<String> = setOf(HOME, SUBSCRIPTIONS, SETTINGS)
}
