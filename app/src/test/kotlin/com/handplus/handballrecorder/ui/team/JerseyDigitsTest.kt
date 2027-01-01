package com.handplus.handballrecorder.ui.team

import org.junit.Assert.assertEquals
import org.junit.Test

class JerseyDigitsTest {

    @Test
    fun `数字以外を落とし、全角の数字は半角にする`() {
        assertEquals("7", jerseyDigits("7番"))
        assertEquals("10", jerseyDigits("１０"))
        assertEquals("12", jerseyDigits("-1.2"))
        assertEquals("", jerseyDigits("なし"))
    }

    @Test
    fun `4 桁目からは入らない`() {
        assertEquals("123", jerseyDigits("1234"))
    }
}
