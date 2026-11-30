@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.hienthai.fastowin.web

import com.hienthai.fastowin.platform.AppNavigationBridge

internal class WebAppNavigationBridge : AppNavigationBridge {
    override val initialRoute: String = appRouteFromBrowser(currentBrowserRoute())
    override val currentRoute: String get() = appRouteFromBrowser(currentBrowserRoute())

    init {
        prepareBrowserHistory()
    }

    override fun observe(onRouteRequested: (String) -> Unit): () -> Unit {
        val listenerId = addBrowserRouteListener { route -> onRouteRequested(appRouteFromBrowser(route)) }
        return { removeBrowserRouteListener(listenerId) }
    }

    override fun publish(route: String) {
        publishBrowserRoute(browserRouteFromApp(normalizeRoute(route)))
    }

    override fun replace(route: String) {
        replaceBrowserRoute(browserRouteFromApp(normalizeRoute(route)))
    }

    override fun goBack(): Boolean = goBackInBrowserHistory()

    override fun publicUrl(route: String): String = browserPublicUrl(browserRouteFromApp(normalizeRoute(route)))
}

/**
 * Trang chủ tên miền ("/") là landing page; trang chủ của game trên web nằm ở "/play".
 * Ứng dụng vẫn dùng "/" cho trang chủ, chỉ địa chỉ trên trình duyệt đổi thành "/play".
 */
internal const val WEB_GAME_HOME = "/play"

internal fun browserRouteFromApp(route: String): String = if (route == "/") WEB_GAME_HOME else route

internal fun appRouteFromBrowser(route: String): String =
    if (route == WEB_GAME_HOME || route == "$WEB_GAME_HOME/") "/" else route

private fun normalizeRoute(route: String): String {
    val path = route.trim().substringBefore('?').substringBefore('#')
    return when {
        path.isBlank() || path == "/" -> "/"
        path.startsWith('/') -> path
        else -> "/$path"
    }
}

private fun currentBrowserRoute(): String = js(
    "window.location.pathname || '/'"
)

private fun prepareBrowserHistory(): Unit = js(
    "window.FASTTOWIN_PWA.navigation.prepare()"
)

private fun addBrowserRouteListener(onRoute: (String) -> Unit): Int = js(
    "window.FASTTOWIN_PWA.navigation.addRouteListener(onRoute)"
)

private fun removeBrowserRouteListener(listenerId: Int): Unit = js(
    "window.FASTTOWIN_PWA.navigation.removeRouteListener(listenerId)"
)

private fun publishBrowserRoute(route: String): Unit = js(
    "window.FASTTOWIN_PWA.navigation.publish(route)"
)

private fun replaceBrowserRoute(route: String): Unit = js(
    "window.FASTTOWIN_PWA.navigation.replace(route)"
)

private fun goBackInBrowserHistory(): Boolean = js(
    "window.FASTTOWIN_PWA.navigation.goBack()"
)

private fun browserPublicUrl(route: String): String = js(
    "window.FASTTOWIN_PWA.navigation.publicUrl(route)"
)
