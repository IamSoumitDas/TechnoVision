package com.soumit.technovision

import com.soumit.technovision.data.local.ThemeMode
import com.soumit.technovision.data.model.PortalRoleSections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SettingsTest {

    @Test
    fun themeModeFromKey_parsesValidAndFallbackValues() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("unknown"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("DARK"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("System"))
    }

    @Test
    fun portalRoleSections_includesSettingsBesideActivityHistoryForAllRoles() {
        listOf("owner", "faculty", "receptionist").forEach { role ->
            val sections = PortalRoleSections.getSectionsForRole(role)
            val systemSection = sections.firstOrNull { it.title == "System" }
            assertNotNull("System section missing for $role", systemSection)
            val titles = systemSection!!.actions.map { it.title }
            val activityIndex = titles.indexOf("Activity History")
            val settingsIndex = titles.indexOf("Settings")
            assertEquals("Settings should appear right beside Activity History for $role", activityIndex + 1, settingsIndex)
        }
    }
}
