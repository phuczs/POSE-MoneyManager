package com.example.moneymanager

import android.content.Context
import android.content.SharedPreferences
import com.example.moneymanager.data.repository.FirebaseAuthRepositoryImpl
import com.example.moneymanager.data.repository.SettingsRepositoryImpl
import com.example.moneymanager.domain.model.AppThemeMode
import com.example.moneymanager.domain.usecase.auth.GetCurrentUserUseCase
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * In-memory [SharedPreferences] test double that tracks synchronous [commit] vs async [apply]
 * calls so tests verify settings are flushed immediately to disk.
 */
private class CommitTrackingSharedPreferences : SharedPreferences {
    val store = mutableMapOf<String, Any?>()
    var commitCount = 0
    var applyCount = 0

    override fun getAll(): MutableMap<String, *> = store.toMutableMap()
    override fun getString(key: String?, defValue: String?): String? =
        (store[key] as? String) ?: defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        (store[key] as? Set<String>)?.toMutableSet() ?: defValues

    override fun getInt(key: String?, defValue: Int): Int = (store[key] as? Int) ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = (store[key] as? Long) ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = (store[key] as? Float) ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean =
        (store[key] as? Boolean) ?: defValue

    override fun contains(key: String?): Boolean = store.containsKey(key)

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any?>()
        private val removals = mutableSetOf<String>()
        private var clearAll = false

        override fun putString(key: String?, value: String?) = apply {
            if (key != null) pending[key] = value
        }

        override fun putStringSet(key: String?, values: MutableSet<String>?) = apply {
            if (key != null) pending[key] = values?.toSet()
        }

        override fun putInt(key: String?, value: Int) = apply {
            if (key != null) pending[key] = value
        }

        override fun putLong(key: String?, value: Long) = apply {
            if (key != null) pending[key] = value
        }

        override fun putFloat(key: String?, value: Float) = apply {
            if (key != null) pending[key] = value
        }

        override fun putBoolean(key: String?, value: Boolean) = apply {
            if (key != null) pending[key] = value
        }

        override fun remove(key: String?) = apply {
            if (key != null) removals.add(key)
        }

        override fun clear() = apply { clearAll = true }

        private fun flush() {
            if (clearAll) store.clear()
            removals.forEach { store.remove(it) }
            pending.forEach { (k, v) ->
                if (v == null) store.remove(k) else store[k] = v
            }
        }

        override fun commit(): Boolean {
            flush()
            commitCount++
            return true
        }

        override fun apply() {
            flush()
            applyCount++
        }
    }

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit
}

class SessionAndSettingsPersistenceTest {

    private fun mockContextWithPrefs(prefs: SharedPreferences): Context =
        mockk<Context>(relaxed = true).also {
            every { it.getSharedPreferences("app_settings", Context.MODE_PRIVATE) } returns prefs
        }

    private fun mockFirebaseUser(uid: String, email: String = "user@example.com"): FirebaseUser =
        mockk<FirebaseUser>(relaxed = true).also {
            every { it.uid } returns uid
            every { it.email } returns email
            every { it.displayName } returns "Tester"
            every { it.photoUrl } returns null
            every { it.phoneNumber } returns null
        }

    @Test
    fun `firebaseAuthRepositoryImpl exposes cached user synchronously without waiting for listener`() = runTest {
        val firebaseUser = mockFirebaseUser("uid_123")
        val firebaseAuth = mockk<FirebaseAuth>(relaxed = true)
        every { firebaseAuth.currentUser } returns firebaseUser

        val listenerSlot = slot<FirebaseAuth.AuthStateListener>()
        every { firebaseAuth.addAuthStateListener(capture(listenerSlot)) } returns Unit

        val repo = FirebaseAuthRepositoryImpl(firebaseAuth)
        val useCase = GetCurrentUserUseCase(repo)

        // Synchronous snapshot is immediately available on frame 1
        assertEquals("uid_123", useCase.currentUserSnapshot?.id)
        assertTrue(repo.isUserAuthenticated.first())

        // Sign out event propagates through the listener
        every { firebaseAuth.currentUser } returns null
        listenerSlot.captured.onAuthStateChanged(firebaseAuth)
        assertNull(useCase.currentUserSnapshot)
        assertFalse(repo.isUserAuthenticated.first())
    }

    @Test
    fun `settings mutations commit synchronously and survive repository recreation`() {
        val prefs = CommitTrackingSharedPreferences()
        val firebaseAuth = mockk<FirebaseAuth>(relaxed = true)
        val firebaseUser = mockFirebaseUser("uid_123")
        every { firebaseAuth.currentUser } returns firebaseUser

        val repo1 = SettingsRepositoryImpl.createForTest(mockContextWithPrefs(prefs), firebaseAuth, null)
        repo1.setLanguage("en")
        repo1.setCurrency("USD")
        repo1.setThemeMode(AppThemeMode.DARK)
        repo1.setAccentColorHex("#10B981")
        repo1.setNotificationsEnabled(false)
        repo1.setOnboardingCompleted(true)

        assertTrue("Expected synchronous commit() writes", prefs.commitCount >= 6)
        assertEquals("Expected zero async-only apply() writes", 0, prefs.applyCount)

        // Simulate cold restart by constructing a brand-new repository against the same prefs
        val repo2 = SettingsRepositoryImpl.createForTest(mockContextWithPrefs(prefs), firebaseAuth, null)
        assertEquals("en", repo2.currentLanguage.value)
        assertEquals("USD", repo2.selectedCurrency.value)
        assertEquals(AppThemeMode.DARK, repo2.themeMode.value)
        assertEquals("#10B981", repo2.accentColorHex.value)
        assertFalse(repo2.isNotificationsEnabled.value)
        assertTrue(repo2.hasCompletedOnboarding.value)
    }

    @Test
    fun `sign out clears anonymous flag without erasing signed-in user onboarding`() {
        val prefs = CommitTrackingSharedPreferences()
        val firebaseAuth = mockk<FirebaseAuth>(relaxed = true)
        val firebaseUser = mockFirebaseUser("uid_A")
        every { firebaseAuth.currentUser } returns firebaseUser

        val repo = SettingsRepositoryImpl.createForTest(mockContextWithPrefs(prefs), firebaseAuth, null)
        repo.setOnboardingCompleted(true)
        assertTrue(repo.hasCompletedOnboarding.value)

        // Sign out
        repo.checkUserOnboarding("")
        assertFalse(repo.hasCompletedOnboarding.value)

        // Different user signs in -> still needs onboarding
        repo.checkUserOnboarding("uid_B")
        assertFalse(repo.hasCompletedOnboarding.value)

        // Original user signs back in -> onboarding remains completed
        repo.checkUserOnboarding("uid_A")
        assertTrue(repo.hasCompletedOnboarding.value)
    }

    @Test
    fun `syncFromRemote restores settings and onboarding after local wipe`() = runTest {
        val prefs = CommitTrackingSharedPreferences()
        val firebaseAuth = mockk<FirebaseAuth>(relaxed = true)
        val firestore = mockk<FirebaseFirestore>(relaxed = true)
        val usersCol = mockk<CollectionReference>(relaxed = true)
        val userDoc = mockk<DocumentReference>(relaxed = true)
        val snapshot = mockk<DocumentSnapshot>(relaxed = true)

        val task = mockk<Task<DocumentSnapshot>>(relaxed = true)
        every { task.isComplete } returns true
        every { task.isCanceled } returns false
        every { task.isSuccessful } returns true
        every { task.exception } returns null
        every { task.result } returns snapshot

        every { firestore.collection("users") } returns usersCol
        every { usersCol.document("uid_restore") } returns userDoc
        every { userDoc.get() } returns task

        every { snapshot.exists() } returns true
        every { snapshot.getLong("settingsUpdatedAt") } returns 1_700_000_000_000L
        every { snapshot.getBoolean("onboardingCompleted") } returns true
        every { snapshot.getString("language") } returns "en"
        every { snapshot.getString("currency") } returns "EUR"
        every { snapshot.getString("themeMode") } returns "dark"
        every { snapshot.getString("accentColorHex") } returns "#2563EB"
        every { snapshot.getBoolean("notificationsEnabled") } returns false
        every { snapshot.get("dashboardWidgetsOrder") } returns listOf("Overview", "AiInsight")
        every { snapshot.getString("ollamaBaseUrl") } returns "http://192.168.1.50:11434/"
        every { snapshot.getBoolean("developerModeEnabled") } returns true
        every { snapshot.getBoolean("bankNotificationSyncEnabled") } returns false

        val repo = SettingsRepositoryImpl.createForTest(mockContextWithPrefs(prefs), firebaseAuth, firestore)
        assertFalse(repo.hasCompletedOnboarding.value)

        repo.syncFromRemote("uid_restore")

        assertTrue(repo.hasCompletedOnboarding.value)
        assertEquals("en", repo.currentLanguage.value)
        assertEquals("EUR", repo.selectedCurrency.value)
        assertEquals(AppThemeMode.DARK, repo.themeMode.value)
        assertEquals("#2563EB", repo.accentColorHex.value)
        assertFalse(repo.isNotificationsEnabled.value)
        assertEquals(listOf("Overview", "AiInsight"), repo.dashboardWidgetsOrder.value)
        assertEquals("http://192.168.1.50:11434/", repo.ollamaBaseUrl.value)
        assertTrue(repo.isDeveloperModeEnabled.value)
        assertFalse(repo.isBankNotificationSyncEnabled.value)
        assertNotNull(prefs.store["onboarding_completed_uid_restore"])
    }
}
