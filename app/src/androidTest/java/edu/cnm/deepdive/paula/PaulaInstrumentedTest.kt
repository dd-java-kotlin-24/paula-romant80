package edu.cnm.deepdive.paula

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import edu.cnm.deepdive.paula.model.entity.User
import edu.cnm.deepdive.paula.service.PaulaDatabase
import edu.cnm.deepdive.paula.service.PinSecurityHelper
import edu.cnm.deepdive.paula.service.ThemeHelper
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

class PaulaInstrumentedTest {

    companion object {
        private lateinit var context: Context
        private lateinit var db: PaulaDatabase

        @BeforeAll
        @JvmStatic
        fun setUpClass() {
            context = InstrumentationRegistry.getInstrumentation().targetContext
            db = Room.inMemoryDatabaseBuilder(context, PaulaDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        }

        @AfterAll
        @JvmStatic
        fun tearDownClass() {
            db.close()
        }
    }

    @Test
    fun testUserDaoInsertAndPinFields() = runBlocking {
        val userDao = db.getUserDao()
        val user = User(
            oauthKey = "key123",
            displayName = "Test Child",
            isChildMode = true,
            pinHash = "abc"
        )
        userDao.insert(user)
        val retrieved = userDao.findByOauthKey("key123")
        assertEquals(true, retrieved?.isChildMode)
        assertEquals("abc", retrieved?.pinHash)
    }

    @Test
    fun testPinSecurityHelperOnAndroid() {
        val hash = PinSecurityHelper.hashPin("4321")
        assertTrue(PinSecurityHelper.verifyPin("4321", hash))
        assertFalse(PinSecurityHelper.verifyPin("0000", hash))

        val legacyHash = "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4"
        assertTrue(PinSecurityHelper.verifyPin("1234", legacyHash))
        assertTrue(PinSecurityHelper.needsUpgrade(legacyHash))
    }

    @Test
    fun testThemeHelperResIds() {
        assertEquals(R.style.AppTheme_CrispWhite, ThemeHelper.getThemeResId("crisp_white"))
        assertEquals(R.style.AppTheme_VelvetNoir, ThemeHelper.getThemeResId("velvet_noir"))
    }
}