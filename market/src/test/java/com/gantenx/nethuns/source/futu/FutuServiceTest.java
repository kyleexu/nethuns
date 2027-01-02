package com.gantenx.nethuns.source.futu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Period;

class FutuServiceTest {

    @Test
    void mapsNethunsPeriodsToFutuKtypes() {
        assertEquals(2, FutuService.toKtype(Period.D_1));
        assertEquals(1, FutuService.toKtype(Period.M_1));
        assertEquals(7, FutuService.toKtype(Period.M_15));
        assertEquals(8, FutuService.toKtype(Period.M_30));
        assertEquals(9, FutuService.toKtype(Period.H_1));
        assertEquals(15, FutuService.toKtype(Period.H_4));
        assertEquals(3, FutuService.toKtype(Period.W_1));
        assertEquals(4, FutuService.toKtype(Period.MON_1));
    }
}
