package com.example

import com.example.data.util.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun `compareVersions handles v prefix and different lengths`() {
        assertTrue(AppUpdateChecker.compareVersions("v1.1.0", "1.0") > 0)
        assertTrue(AppUpdateChecker.compareVersions("2.0", "1.9.9") > 0)
        assertEquals(0, AppUpdateChecker.compareVersions("v1.0.0", "1.0"))
        assertTrue(AppUpdateChecker.compareVersions("1.0", "1.1.0") < 0)
    }

    @Test
    fun `normalizeRepo and isValidRepoFormat validate github repositories`() {
        assertEquals(
            "myuser/mawuood-scouts",
            AppUpdateChecker.normalizeRepo("https://github.com/myuser/mawuood-scouts.git")
        )
        assertTrue(AppUpdateChecker.isValidRepoFormat("myuser/mawuood-scouts"))
        assertTrue(AppUpdateChecker.isValidRepoFormat(""))
        assertFalse(AppUpdateChecker.isValidRepoFormat("not-a-valid-repo"))
        assertFalse(AppUpdateChecker.isValidRepoFormat("a/b/c"))
    }
}
