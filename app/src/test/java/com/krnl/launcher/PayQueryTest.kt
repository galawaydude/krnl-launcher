package com.krnl.launcher

import com.krnl.launcher.data.repository.PayRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PayQueryTest {

    @Test
    fun recognisesUpiIdsAndAmounts() {
        assertEquals("rahul@okaxis" to null, PayRepository.parsePayQuery("rahul@okaxis"))
        assertEquals("rahul@okaxis" to "200", PayRepository.parsePayQuery("pay 200 to rahul@okaxis"))
        assertEquals("shop.12@ybl" to "49.50", PayRepository.parsePayQuery("Shop.12@ybl ₹49.50"))
        assertEquals("a1@paytm" to "10", PayRepository.parsePayQuery("a1@paytm rs10"))
    }

    @Test
    fun ignoresEverythingElse() {
        assertNull(PayRepository.parsePayQuery("whatsapp"))
        assertNull(PayRepository.parsePayQuery("mail someone@gmail.com"))
        assertNull(PayRepository.parsePayQuery("rahul@okaxis lunch money"))
        assertNull(PayRepository.parsePayQuery("@okaxis"))
        assertNull(PayRepository.parsePayQuery("someone@gmail.com"))
    }
}
