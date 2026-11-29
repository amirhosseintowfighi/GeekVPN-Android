package com.geekvpn.guard

import androidx.core.content.ContextCompat
import com.v2ray.ang.util.Utils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * What other apps on the phone can reach. Each entry point that is exported, and each
 * runtime receiver, is a way for any installed app to talk to the VPN; a new one has to
 * be added here on purpose.
 */
class ExportedComponentsTest {
    private val androidNs = "http://schemas.android.com/apk/res/android"

    private val components: List<Element> by lazy {
        // Gradle runs unit tests from the module directory (V2rayNG/app).
        val manifest = File("src/main/AndroidManifest.xml")
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = factory.newDocumentBuilder().parse(manifest)
        listOf("activity", "receiver", "service", "provider").flatMap { tag ->
            val nodes = doc.getElementsByTagName(tag)
            (0 until nodes.length).map { nodes.item(it) as Element }
        }
    }

    private fun Element.attr(name: String): String = getAttributeNS(androidNs, name)

    private fun component(name: String): Element = components.single { it.attr("name") == name }

    @Test
    fun only_the_known_entry_points_are_exported() {
        val exported = components.filter { it.attr("exported") == "true" }.map { it.attr("name") }.toSet()
        assertEquals(
            setOf(
                "com.geekvpn.ui.login.LaunchActivity", // launcher
                "com.geekvpn.ui.shop.PaymentReturnActivity", // geekvpn://payment/result from the browser
                "com.geekvpn.autoconnect.AutoConnectBootReceiver", // system broadcasts
                ".ui.main.MainActivity", // QS tile long press; closed by V2rayScreens
                ".ui.UrlSchemeActivity", // shared text and v2rayng:// links
                ".receiver.WidgetProvider", // launcher widget updates
                "com.geekvpn.widget.InfoWidget", // launcher widget updates
                ".receiver.BootReceiver", // system broadcasts
                ".service.QSTileService", // BIND_QUICK_SETTINGS_TILE
                "com.geekvpn.quick.RouteTileService", // BIND_QUICK_SETTINGS_TILE
            ),
            exported,
        )
    }

    @Test
    fun exported_services_require_a_system_permission() {
        components.filter { it.localName == "service" && it.attr("exported") == "true" }.forEach {
            assertEquals(it.attr("name"), "android.permission.BIND_QUICK_SETTINGS_TILE", it.attr("permission"))
        }
    }

    @Test
    fun tasker_cannot_start_or_stop_the_vpn() {
        for (name in listOf(".ui.shortcut.TaskerActivity", ".receiver.TaskerReceiver")) {
            val element = component(name)
            assertEquals(name, "false", element.attr("enabled"))
            assertEquals(name, "false", element.attr("exported"))
        }
    }

    @Test
    fun the_exported_widget_receivers_take_no_toggle_action() {
        for (name in listOf(".receiver.WidgetProvider", "com.geekvpn.widget.InfoWidget")) {
            val actions = component(name).getElementsByTagName("action")
            val names = (0 until actions.length).map { (actions.item(it) as Element).attr("name") }
            assertFalse(name, names.any { it.contains("widget.click") || it.contains("TOGGLE") })
        }
        assertEquals("false", component("com.geekvpn.widget.InfoWidgetToggle").attr("exported"))
    }

    @Test
    fun runtime_receivers_are_not_exported() {
        // CoreServiceManager (core commands), MainRepository (Home's state) and QSTileService.
        assertEquals(ContextCompat.RECEIVER_NOT_EXPORTED, Utils.receiverFlags())
        assertTrue(Utils.receiverFlags() and ContextCompat.RECEIVER_EXPORTED == 0)
    }
}
