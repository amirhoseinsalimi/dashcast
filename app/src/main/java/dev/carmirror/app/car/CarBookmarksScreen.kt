package dev.carmirror.app.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import dev.carmirror.app.CarMirrorApplication
import dev.carmirror.app.R
import dev.carmirror.app.data.AppPreferences
import dev.carmirror.app.data.Bookmark
import dev.carmirror.app.data.BrowserCommand
import kotlinx.coroutines.launch

/**
 * Native Android Auto bookmark picker backed by user bookmarks stored in DataStore.
 */
class CarBookmarksScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

    private val app by lazy { carContext.applicationContext as CarMirrorApplication }
    private var bookmarks: List<Bookmark> = AppPreferences.DEFAULT_BOOKMARKS

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        lifecycleScope.launch {
            app.preferences.bookmarks.collect { items ->
                bookmarks = items
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val listBuilder = ItemList.Builder()
            .setNoItemsMessage(carContext.getString(R.string.car_bookmarks_empty))

        bookmarks.take(MAX_CAR_LIST_ITEMS).forEach { bookmark ->
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(bookmark.title)
                    .addText(bookmark.url)
                    .setOnClickListener {
                        app.sessionRepository.sendCommand(BrowserCommand.LoadUrl(bookmark.url))
                        screenManager.pop()
                    }
                    .build()
            )
        }

        val header = Header.Builder()
            .setTitle(carContext.getString(R.string.car_bookmarks_title))
            .setStartHeaderAction(Action.BACK)
            .build()

        return ListTemplate.Builder()
            .setHeader(header)
            .setSingleList(listBuilder.build())
            .build()
    }

    companion object {
        private const val MAX_CAR_LIST_ITEMS = 6
    }
}
