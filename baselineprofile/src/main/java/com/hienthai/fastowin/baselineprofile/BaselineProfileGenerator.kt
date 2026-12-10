package com.hienthai.fastowin.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * #215 B: records the cold-start path (splash → login → Home) into the app's Baseline Profile.
 *
 * Run against the dev flavor and a local server that has the dev seed account
 * (`./gradlew :server:seedDevFullAccount`), see README.md. The account can be overridden with the
 * instrumentation arguments `email` and `password`.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun startupAndHome() {
        val account = devAccount()
        rule.collect(packageName = account.packageName, includeInStartupProfile = true) {
            pressHome()
            startActivityAndWait()
            device.signInIfNeeded(account.email, account.password)
            device.reachHome()
            // Scroll Home once so the lower dashboard sections are composed and recorded too.
            device.findObject(By.pkg(account.packageName).scrollable(true))?.let { list ->
                list.fling(Direction.DOWN)
                list.fling(Direction.UP)
            }
            device.waitForIdle()
            // Give the first profile/mission/event loads time to render under the profile.
            Thread.sleep(SETTLE_MS)
        }
    }

    private companion object {
        const val SETTLE_MS = 3_000L
    }
}

/** The dev flavor's application id; profiles and benchmarks run against the local dev server. */
internal const val DEV_PACKAGE = "com.hienthai.fastowin.dev"

internal data class DevAccount(val packageName: String, val email: String, val password: String)

/** Dev seed account defaults (DevFullAccountSeed.kt), overridable with instrumentation arguments. */
internal fun devAccount(): DevAccount {
    val arguments = InstrumentationRegistry.getArguments()
    return DevAccount(
        packageName = arguments.getString("targetAppId") ?: DEV_PACKAGE,
        email = arguments.getString("email") ?: "fulltest@fasttowin.dev",
        password = arguments.getString("password") ?: "12345678"
    )
}

private const val LOGIN_TIMEOUT_MS = 8_000L
private val TEXT_FIELD = By.clazz("android.widget.EditText")
private val HOME_TAB = By.text(Pattern.compile("(?i)trang chủ|home"))
private val DISMISS = By.text(Pattern.compile("(?i)để sau|bỏ qua|later|not now|skip"))

/** Fills the login form when it is shown; a remembered session goes straight to Home. */
internal fun UiDevice.signInIfNeeded(email: String, password: String) {
    // The login screen shows two text fields.
    if (!wait(Until.hasObject(TEXT_FIELD), LOGIN_TIMEOUT_MS)) return
    val fields = findObjects(TEXT_FIELD)
    if (fields.size < 2) return
    fields[0].text = email
    fields[1].click()
    fields[1].text = password
    // The password field submits on the keyboard's done action, like CriticalFlowsUiTest.
    pressEnter()
    wait(Until.gone(TEXT_FIELD), LOGIN_TIMEOUT_MS)
}

/**
 * After sign-in the dev seed account sees prompts over the tutorial and Home (God of Wealth, a friend
 * request, notifications). Dismiss them ("Để sau" / "Bỏ qua") until the Home tab is shown with nothing on top.
 */
internal fun UiDevice.reachHome(timeoutMs: Long = 45_000) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        val prompt = findObject(DISMISS)
        if (prompt != null) {
            prompt.click()
            waitForIdle()
            continue
        }
        if (hasObject(HOME_TAB)) return
        wait(Until.hasObject(DISMISS), 1_000)
    }
    val visible = findObjects(By.textContains("")).mapNotNull { it.text }.filter { it.isNotBlank() }.take(15)
    error("Home did not appear; on screen: $visible")
}
