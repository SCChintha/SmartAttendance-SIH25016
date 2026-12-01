package com.smartattend.session;

import com.smartattend.attendance.AttendanceMethod;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;

@Service
public class QrTokenService {

    private static final String HMAC_ALG = "HmacSHA256";

    public long currentWindow(Instant now, int rotationSeconds) {
        return Math.floorDiv(now.getEpochSecond(), rotationSeconds);
    }

    public int secondsRemaining(Instant now, int rotationSeconds) {
        long mod = Math.floorMod(now.getEpochSecond(), rotationSeconds);
        return (int) (rotationSeconds - mod);
    }

    public String generateQrToken(Long sessionId, String qrSecret, long windowIndex) {
        String sig = computeHmacBase64Url(qrSecret, sessionId + String.valueOf(windowIndex));
        String raw = sessionId + "." + windowIndex + "." + sig;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public String generateSixDigitCode(Long sessionId, String qrSecret, long windowIndex) {
        byte[] hmac = computeHmacBytes(qrSecret, sessionId + String.valueOf(windowIndex));
        int offset = hmac[hmac.length - 1] & 0x0F;
        int binary = ((hmac[offset] & 0x7F) << 24)
                | ((hmac[offset + 1] & 0xFF) << 16)
                | ((hmac[offset + 2] & 0xFF) << 8)
                | (hmac[offset + 3] & 0xFF);
        int otp = binary % 1_000_000;
        return String.format("%06d", otp);
    }

    public VerificationOutcome verify(Long sessionId,
                                      String qrSecret,
                                      int rotationSeconds,
                                      String submittedToken,
                                      Instant now) {
        if (submittedToken == null || submittedToken.isBlank()) {
            return VerificationOutcome.invalid();
        }
        String trimmed = submittedToken.trim();
        long currentWin = currentWindow(now, rotationSeconds);

        if (trimmed.matches("^\\d{6}$")) {
            for (long win : new long[]{currentWin, currentWin - 1}) {
                String expected = generateSixDigitCode(sessionId, qrSecret, win);
                if (MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8),
                        trimmed.getBytes(StandardCharsets.UTF_8))) {
                    return VerificationOutcome.valid(AttendanceMethod.CODE);
                }
            }
            return VerificationOutcome.invalid();
        }

        String decoded;
        try {
            decoded = new String(Base64.getUrlDecoder().decode(trimmed), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return VerificationOutcome.invalid();
        }

        String[] parts = decoded.split("\\.");
        if (parts.length != 3) {
            return VerificationOutcome.invalid();
        }

        long tokenSessionId;
        long tokenWindow;
        try {
            tokenSessionId = Long.parseLong(parts[0]);
            tokenWindow = Long.parseLong(parts[1]);
        } catch (NumberFormatException e) {
            return VerificationOutcome.invalid();
        }

        if (tokenSessionId != sessionId) {
            return VerificationOutcome.invalid();
        }
        if (tokenWindow != currentWin && tokenWindow != currentWin - 1) {
            return VerificationOutcome.invalid();
        }

        String expectedSig = computeHmacBase64Url(qrSecret, sessionId + String.valueOf(tokenWindow));
        if (MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8))) {
            return VerificationOutcome.valid(AttendanceMethod.QR);
        }
        return VerificationOutcome.invalid();
    }

    private String computeHmacBase64Url(String secret, String message) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(computeHmacBytes(secret, message));
    }

    private byte[] computeHmacBytes(String secret, String message) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALG));
            return mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC computation failed", e);
        }
    }

    public record VerificationOutcome(boolean valid, AttendanceMethod method) {
        public static VerificationOutcome valid(AttendanceMethod method) {
            return new VerificationOutcome(true, method);
        }

        public static VerificationOutcome invalid() {
            return new VerificationOutcome(false, null);
        }
    }
}
