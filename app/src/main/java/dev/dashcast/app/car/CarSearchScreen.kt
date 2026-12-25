package dev.dashcast.app.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import dev.dashcast.app.DashCastApplication
import dev.dashcast.app.R
import dev.dashcast.app.data.BrowserCommand
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import dev.dashcast.app.ui.resolveSiteOrSearchUrl
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Native Android Auto SearchTemplate screen providing on-car keyboard and voice input
 * for searching YouTube or opening any website in Car Browser.
 */
class CarSearchScreen(carContext: CarContext) : Screen(carContext) {

    private val app by lazy { carContext.applicationContext as DashCastApplication }
    private var currentQuery: String = ""

    private val searchCallback = object : SearchTemplate.SearchCallback {
        override fun onSearchTextChanged(searchText: String) {
            currentQuery = searchText.trim()
            invalidate()
        }

        override fun onSearchSubmitted(searchText: String) {
            val cleaned = searchText.trim()
            if (cleaned.isEmpty()) return
            val targetUrl = if (looksLikeDirectUrl(cleaned)) {
                resolveSiteOrSearchUrl(cleaned)
            } else {
                buildYouTubeSearchUrl(cleaned)
            }
            openAndReturn(targetUrl)
        }
    }

    override fun onGetTemplate(): Template {
        val listBuilder = ItemList.Builder()
            .setNoItemsMessage(carContext.getString(R.string.car_search_empty))

        if (currentQuery.isNotEmpty()) {
            val ytUrl = buildYouTubeSearchUrl(currentQuery)
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.car_search_youtube, currentQuery))
                    .setOnClickListener { openAndReturn(ytUrl) }
                    .build()
            )

            val webUrl = resolveSiteOrSearchUrl(currentQuery)
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.car_search_web, currentQuery))
                    .setOnClickListener { openAndReturn(webUrl) }
                    .build()
            )
        }

        return SearchTemplate.Builder(searchCallback)
            .setHeaderAction(Action.BACK)
            .setInitialSearchText(currentQuery)
            .setSearchHint(carContext.getString(R.string.car_search_hint))
            .setShowKeyboardByDefault(true)
            .setItemList(listBuilder.build())
            .build()
    }

    private fun openAndReturn(url: String) {
        DashCastLogger.i(
            LogCategory.CAR,
            "car_search_open",
            mapOf("url" to DashCastLogger.sanitizeUrl(url))
        )
        app.sessionRepository.sendCommand(BrowserCommand.LoadUrl(url))
        screenManager.pop()
    }

    companion object {
        fun looksLikeDirectUrl(query: String): Boolean {
            val trimmed = query.trim()
            return trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                (!trimmed.contains(' ') && trimmed.contains('.'))
        }

        fun buildYouTubeSearchUrl(query: String): String {
            val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
            return "https://m.youtube.com/results?search_query=$encoded"
        }
    }
}
