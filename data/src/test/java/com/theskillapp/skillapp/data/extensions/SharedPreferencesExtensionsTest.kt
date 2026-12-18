package com.theskillapp.skillapp.data.extensions

import androidx.core.content.edit
import com.theskillapp.skillapp.data.StubSharedPreferences
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withTimeout

class SharedPreferencesExtensionsTest : StringSpec({
    "getStringFlow()" {
        val sharedPreferences = StubSharedPreferences(mapOf("key" to "initial_value"))

        withTimeout(5_000) {
            val firstValueReceived = CompletableDeferred<Unit>()
            val values = async {
                sharedPreferences.getStringFlow("key")
                    .onEach { firstValueReceived.complete(Unit) }
                    .take(4)
                    .toList()
            }
            firstValueReceived.await()

            sharedPreferences.edit { putString("key", "value") }
            sharedPreferences.edit { remove("key") }
            sharedPreferences.edit { putString("key", "new_value") }

            values.await() shouldBe listOf("initial_value", "value", null, "new_value")
        }
    }
})
