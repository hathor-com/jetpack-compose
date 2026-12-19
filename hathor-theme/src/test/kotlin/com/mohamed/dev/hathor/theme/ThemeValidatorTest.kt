package com.mohamed.dev.hathor.theme

import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.ValidationCode
import com.mohamed.dev.hathor.core.themeProperty
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeValidatorTest {
    @Test
    fun `duplicate overrides are diagnosed`() {
        val property = themeProperty(PropertyId<Int>("test.value"), TypeDescriptor.of(Int::class), 0)
        val definition = theme(ThemeId("test"), "Test") {
            set(property, 1)
            set(property, 2)
        }

        val issues = ThemeValidator().validate(definition)

        assertTrue(issues.any { it.code == ValidationCode.DuplicateOverride })
    }
}
