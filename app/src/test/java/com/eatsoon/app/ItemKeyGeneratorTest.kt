package com.eatsoon.app

import com.eatsoon.app.domain.key.ItemKeyGenerator
import org.junit.Assert.assertEquals
import org.junit.Test

class ItemKeyGeneratorTest {
    @Test
    fun generatesSequentialUniqueKeysPerProductPrefix() {
        val k1 = ItemKeyGenerator.generateUnique("Soybeans", emptyList())
        assertEquals("SOY-01", k1)

        val k2 = ItemKeyGenerator.generateUnique("Soybeans", listOf("soy-01"))
        assertEquals("SOY-02", k2)

        val k3 = ItemKeyGenerator.generateUnique("Soybeans", listOf("SOY-01", "SOY-03"))
        assertEquals("SOY-02", k3)
    }

    @Test
    fun handlesShortAndSpecialNames() {
        assertEquals("ES-01", ItemKeyGenerator.generateUnique("!!!", emptyList()))
        assertEquals("OX-01", ItemKeyGenerator.generateUnique("O", emptyList()))
        assertEquals("WHO-01", ItemKeyGenerator.generateUnique("Whole Milk", emptyList()))
    }
}
