package dev.dashcast.app

import android.content.Intent
import android.graphics.SurfaceTexture
import android.view.Surface
import androidx.car.app.AppManager
import androidx.car.app.SessionInfo
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.SearchTemplate
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.SessionController
import androidx.car.app.testing.TestAppManager
import androidx.car.app.testing.TestCarContext
import androidx.car.app.testing.TestScreenManager
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import dev.dashcast.app.car.CarBookmarksScreen
import dev.dashcast.app.car.CarHostScreen
import dev.dashcast.app.car.CarSearchScreen
import dev.dashcast.app.car.DashCastSession
import dev.dashcast.app.car.NavigationCarAppService
import dev.dashcast.app.car.SafetyGateScreen
import dev.dashcast.app.car.WeatherCarAppService
import dev.dashcast.app.data.AspectMode
import dev.dashcast.app.data.BrowserCommand
import dev.dashcast.app.data.CarConnectionState
import dev.dashcast.app.data.CarMode
import dev.dashcast.app.data.MirrorState
import dev.dashcast.app.mirror.MirrorController
import dev.dashcast.app.mirror.MirrorCoordinateMapper
import dev.dashcast.app.mirror.MirrorRendererEngine
import dev.dashcast.app.mirror.ViewportMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CarAppIntegrationTest {

    private lateinit var app: DashCastApplication
    private lateinit var testCarContext: TestCarContext

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.mirrorController = MirrorController { FakeTestEngine() }
        app.sessionRepository.onCarDisconnected()
        app.sessionRepository.setActiveMode(CarMode.BROWSER)
        app.sessionRepository.setMirrorState(MirrorState.STOPPED)
        app.sessionRepository.setAspectMode(AspectMode.FIT)
        testCarContext = TestCarContext.createCarContext(app)
    }

    private class FakeTestEngine : MirrorRendererEngine {
        private var mapping: ViewportMapping? = MirrorCoordinateMapper.compute(
            1080, 2340, 800, 400, AspectMode.FIT
        )
        override fun currentMapping(): ViewportMapping? = mapping
        override fun acquireInputSurface(channel: CarMode, width: Int, height: Int): Surface =
            Surface(SurfaceTexture(channel.ordinal + 10))
        override fun releaseInputSurface(channel: CarMode) = Unit
        override fun updateSourceSize(channel: CarMode, width: Int, height: Int) = Unit
        override fun setActiveChannel(channel: CarMode) = Unit
        override fun setAspectMode(mode: AspectMode) {
            mapping = MirrorCoordinateMapper.compute(1080, 2340, 800, 400, mode)
        }
        override fun attachOutputSurface(surface: Surface, width: Int, height: Int) = Unit
        override fun detachOutputSurface() = Unit
        override fun release() = Unit
    }

    @Test
    fun carAppServicesCreateValidatorAndSession() {
        val weatherService = Robolectric.buildService(WeatherCarAppService::class.java).create().get()
        assertNotNull(weatherService.createHostValidator())
        assertTrue(weatherService.onCreateSession(SessionInfo.DEFAULT_SESSION_INFO) is DashCastSession)

        val navService = Robolectric.buildService(NavigationCarAppService::class.java).create().get()
        assertNotNull(navService.createHostValidator())
        assertTrue(navService.onCreateSession(SessionInfo.DEFAULT_SESSION_INFO) is DashCastSession)
    }

    @Test
    fun sessionStartsLockedOnSafetyGateAndBlocksUntilConfirmed() {
        val session = DashCastSession()
        val controller = SessionController(session, testCarContext, Intent())
        controller.moveToState(Lifecycle.State.RESUMED)

        assertEquals(CarConnectionState.CONNECTED_LOCKED, app.sessionRepository.connectionState.value)

        val screenManager = testCarContext.getCarService(TestScreenManager::class.java)
        val topScreen = screenManager.top
        assertTrue(topScreen is SafetyGateScreen)

        val template = topScreen.onGetTemplate() as MessageTemplate
        assertEquals(2, template.actions.size)

        // Tap Confirm
        template.actions[0].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        assertEquals(CarConnectionState.CONNECTED_ACTIVE, app.sessionRepository.connectionState.value)
        assertTrue(screenManager.top is CarHostScreen)

        controller.moveToState(Lifecycle.State.DESTROYED)
        assertEquals(CarConnectionState.DISCONNECTED, app.sessionRepository.connectionState.value)
    }

    @Test
    fun overlappingSessionsDoNotClobberNewerSessionOnOldDestroy() {
        val oldSession = DashCastSession(serviceName = "WeatherCarAppService")
        val oldController = SessionController(oldSession, testCarContext, Intent())
        oldController.moveToState(Lifecycle.State.RESUMED)
        assertEquals(CarConnectionState.CONNECTED_LOCKED, app.sessionRepository.connectionState.value)

        // New session takes over (e.g. after switching category slot)
        val newCarContext = TestCarContext.createCarContext(app)
        val newSession = DashCastSession(serviceName = "NavigationCarAppService")
        val newController = SessionController(newSession, newCarContext, Intent())
        newController.moveToState(Lifecycle.State.RESUMED)
        val newScreenManager = newCarContext.getCarService(TestScreenManager::class.java)
        val template = newScreenManager.top.onGetTemplate() as MessageTemplate
        template.actions[0].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        assertEquals(CarConnectionState.CONNECTED_ACTIVE, app.sessionRepository.connectionState.value)

        // Late destroy of the older session must NOT disconnect the newer active session
        oldController.moveToState(Lifecycle.State.DESTROYED)
        assertEquals(CarConnectionState.CONNECTED_ACTIVE, app.sessionRepository.connectionState.value)

        // Destroying the newer session disconnects cleanly
        newController.moveToState(Lifecycle.State.DESTROYED)
        assertEquals(CarConnectionState.DISCONNECTED, app.sessionRepository.connectionState.value)
    }

    @Test
    fun safetyGateCancelFinishesCarAppWithoutUnlocking() {
        val session = DashCastSession()
        val controller = SessionController(session, testCarContext, Intent())
        controller.moveToState(Lifecycle.State.RESUMED)

        val screenManager = testCarContext.getCarService(TestScreenManager::class.java)
        val template = screenManager.top.onGetTemplate() as MessageTemplate

        // Tap Exit
        template.actions[1].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        assertTrue(testCarContext.hasCalledFinishCarApp())
        assertEquals(CarConnectionState.CONNECTED_LOCKED, app.sessionRepository.connectionState.value)

        controller.moveToState(Lifecycle.State.DESTROYED)
    }

    @Test
    fun carHostScreenSwitchesBetweenBrowserMirrorWaitingLockedAndBookmarks() {
        val session = DashCastSession()
        val controller = SessionController(session, testCarContext, Intent())
        controller.moveToState(Lifecycle.State.RESUMED)

        val screenManager = testCarContext.getCarService(TestScreenManager::class.java)
        val safetyTemplate = screenManager.top.onGetTemplate() as MessageTemplate
        safetyTemplate.actions[0].onClickDelegate!!.sendClick(NoOpOnDoneCallback)

        val hostScreen = screenManager.top as CarHostScreen
        ScreenController(hostScreen).moveToState(Lifecycle.State.RESUMED)

        // Default Browser NavigationTemplate
        val browserTemplate = hostScreen.onGetTemplate() as NavigationTemplate
        assertEquals(4, browserTemplate.actionStrip!!.actions.size)
        assertEquals(3, browserTemplate.mapActionStrip!!.actions.size)
        assertEquals(Action.PAN, browserTemplate.mapActionStrip!!.actions[0])

        // Trigger Browser toolbar buttons (Back, Reload, Home)
        browserTemplate.actionStrip!!.actions[0].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        browserTemplate.actionStrip!!.actions[1].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        browserTemplate.actionStrip!!.actions[2].onClickDelegate!!.sendClick(NoOpOnDoneCallback)

        // Open native Car Search screen -> type query -> submit -> pops back to CarHostScreen
        browserTemplate.mapActionStrip!!.actions[1].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        assertTrue(screenManager.top is CarSearchScreen)
        val searchScreen = screenManager.top as CarSearchScreen
        ScreenController(searchScreen).moveToState(Lifecycle.State.RESUMED)
        val initialSearchTemplate = searchScreen.onGetTemplate() as SearchTemplate
        initialSearchTemplate.searchCallbackDelegate.sendSearchTextChanged("jazz", NoOpOnDoneCallback)
        val populatedSearchTemplate = searchScreen.onGetTemplate() as SearchTemplate
        assertEquals(2, populatedSearchTemplate.itemList!!.items.size)
        populatedSearchTemplate.searchCallbackDelegate.sendSearchSubmitted("jazz", NoOpOnDoneCallback)
        assertTrue(screenManager.top is CarHostScreen)
        assertEquals("https://m.youtube.com/results?search_query=jazz", app.sessionRepository.currentUrl.value)

        // Open Bookmarks screen
        browserTemplate.mapActionStrip!!.actions[2].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        assertTrue(screenManager.top is CarBookmarksScreen)
        val bookmarksScreen = screenManager.top as CarBookmarksScreen
        ScreenController(bookmarksScreen).moveToState(Lifecycle.State.RESUMED)
        val bookmarksTemplate = bookmarksScreen.onGetTemplate() as ListTemplate
        assertTrue(bookmarksTemplate.singleList!!.items.isNotEmpty())

        // Click first bookmark -> pops back to CarHostScreen
        val firstRow = bookmarksTemplate.singleList!!.items[0] as androidx.car.app.model.Row
        firstRow.onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        assertTrue(screenManager.top is CarHostScreen)

        // Switch to Mirror mode while MirrorState == STOPPED -> Waiting MessageTemplate
        browserTemplate.actionStrip!!.actions[3].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        assertEquals(CarMode.MIRROR, app.sessionRepository.activeMode.value)
        val waitingTemplate = hostScreen.onGetTemplate() as MessageTemplate
        assertEquals(
            app.getString(R.string.car_mirror_waiting_title),
            waitingTemplate.header!!.title!!.toString()
        )

        // Mirror stopped by lock -> Locked MessageTemplate
        app.sessionRepository.setMirrorState(MirrorState.STOPPED_BY_LOCK)
        val lockedTemplate = hostScreen.onGetTemplate() as MessageTemplate
        assertEquals(
            app.getString(R.string.car_mirror_locked_title),
            lockedTemplate.header!!.title!!.toString()
        )

        // Mirror active -> Mirror NavigationTemplate + Aspect toggle
        app.sessionRepository.setMirrorState(MirrorState.ACTIVE)
        val mirrorTemplate = hostScreen.onGetTemplate() as NavigationTemplate
        assertEquals(4, mirrorTemplate.actionStrip!!.actions.size)

        // Back, Home, Aspect toggle (FIT -> FILL -> FIT), Switch back to Browser
        mirrorTemplate.actionStrip!!.actions[0].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        mirrorTemplate.actionStrip!!.actions[1].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        mirrorTemplate.actionStrip!!.actions[2].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        assertEquals(AspectMode.FILL, app.sessionRepository.aspectMode.value)
        mirrorTemplate.actionStrip!!.actions[2].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        assertEquals(AspectMode.FIT, app.sessionRepository.aspectMode.value)

        // Exercise surface callbacks with valid & non-finite coordinates without crashing
        val testAppManager = testCarContext.getCarService(AppManager::class.java) as TestAppManager
        val surfaceCallback = testAppManager.surfaceCallback
        assertNotNull(surfaceCallback)
        val dummyTexture = SurfaceTexture(1)
        val dummySurface = Surface(dummyTexture)
        val container = SurfaceContainer(dummySurface, 800, 400, 160)
        surfaceCallback!!.onSurfaceAvailable(container)
        surfaceCallback.onClick(100f, 100f)
        surfaceCallback.onClick(Float.NaN, 100f)
        surfaceCallback.onScroll(10f, 20f)
        ShadowLooper.idleMainLooper(200, TimeUnit.MILLISECONDS)
        surfaceCallback.onScroll(Float.POSITIVE_INFINITY, 0f)
        surfaceCallback.onFling(100f, -100f)
        surfaceCallback.onFling(Float.NaN, 0f)

        // Switch back to Browser via toolbar action and exercise Browser gestures
        mirrorTemplate.actionStrip!!.actions[3].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        assertEquals(CarMode.BROWSER, app.sessionRepository.activeMode.value)
        surfaceCallback.onClick(200f, 200f)
        surfaceCallback.onScroll(0f, 30f)
        surfaceCallback.onFling(0f, -150f)
        surfaceCallback.onSurfaceDestroyed(container)
        dummySurface.release()
        dummyTexture.release()

        // Also test waiting template's Switch-to-Browser button
        app.sessionRepository.setMirrorState(MirrorState.STOPPED)
        app.sessionRepository.setActiveMode(CarMode.MIRROR)
        val waitingAgain = hostScreen.onGetTemplate() as MessageTemplate
        waitingAgain.actions[0].onClickDelegate!!.sendClick(NoOpOnDoneCallback)
        assertEquals(CarMode.BROWSER, app.sessionRepository.activeMode.value)

        // Browser commands through repository
        app.sessionRepository.sendCommand(BrowserCommand.Back)
        app.sessionRepository.sendCommand(BrowserCommand.Forward)
        app.sessionRepository.sendCommand(BrowserCommand.Reload)
        app.sessionRepository.sendCommand(BrowserCommand.Home)
        app.sessionRepository.sendCommand(BrowserCommand.LoadUrl("https://example.com"))

        controller.moveToState(Lifecycle.State.DESTROYED)
    }

    private object NoOpOnDoneCallback : androidx.car.app.OnDoneCallback {
        override fun onSuccess(response: androidx.car.app.serialization.Bundleable?) = Unit
        override fun onFailure(response: androidx.car.app.serialization.Bundleable) = Unit
    }
}
