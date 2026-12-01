package com.smartattend.session;

import com.smartattend.attendance.AttendanceMethod;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class QrTokenServiceTest {

    private final QrTokenService service = new QrTokenService();

    @Test
    void verifiesCurrentAndPreviousWindowOnly() {
        String secret = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        long sessionId = 42L;
        int rotation = 20;
        Instant t0 = Instant.ofEpochSecond(1_700_000_005L);
        long w0 = service.currentWindow(t0, rotation);

        String qrToken = service.generateQrToken(sessionId, secret, w0);
        String code6 = service.generateSixDigitCode(sessionId, secret, w0);

        // Current window succeeds
        var curQr = service.verify(sessionId, secret, rotation, qrToken, t0);
        assertThat(curQr.valid()).isTrue();
        assertThat(curQr.method()).isEqualTo(AttendanceMethod.QR);

        var curCode = service.verify(sessionId, secret, rotation, code6, t0);
        assertThat(curCode.valid()).isTrue();
        assertThat(curCode.method()).isEqualTo(AttendanceMethod.CODE);

        // Next window (previous window accepted) succeeds
        Instant t1 = t0.plusSeconds(rotation);
        assertThat(service.verify(sessionId, secret, rotation, qrToken, t1).valid()).isTrue();
        assertThat(service.verify(sessionId, secret, rotation, code6, t1).valid()).isTrue();

        // Two windows later is rejected
        Instant t2 = t0.plusSeconds(rotation * 2L);
        assertThat(service.verify(sessionId, secret, rotation, qrToken, t2).valid()).isFalse();
        assertThat(service.verify(sessionId, secret, rotation, code6, t2).valid()).isFalse();

        // Wrong session is rejected
        assertThat(service.verify(99L, secret, rotation, qrToken, t0).valid()).isFalse();
    }
}
