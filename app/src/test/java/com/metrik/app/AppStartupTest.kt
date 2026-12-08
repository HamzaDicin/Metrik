package com.metrik.app

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.pricebook.DefaultPriceBook
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Starts the real application and main screen: catches crashes in the Hilt
 * graph, database creation, first-launch price book seeding and the UI shell.
 */
@RunWith(AndroidJUnit4::class)
class AppStartupTest {

    @Test
    fun `app starts and seeds the default price book`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.moveToState(Lifecycle.State.RESUMED)
            val app = ApplicationProvider.getApplicationContext<MetrikApplication>()
            val repo = app.priceBook // injected by Hilt in the real application
            val items = runBlocking {
                withTimeoutOrNull(10_000) {
                    repo.observe("DJF").filter { it.isNotEmpty() }.first()
                }
            }
            assertNotNull("price book was not seeded at startup", items)
            assertEquals(DefaultPriceBook.items("DJF").size, items!!.size)
            assertEquals(50.0, items.first { it.materialType == MaterialType.CEMENT }.packSize, 0.0)
        }
    }
}
