package com.qlskdd.modules.qrcode.application;

import io.jsonwebtoken.io.Decoders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/** Signs ticket codes so a QR can be authenticated before consulting MySQL. */
@Component
public class TicketQrSigner {
    private static final String ALGORITHM = "HmacSHA256";

    @Value("${app.qr.secret}")
    private String secret;

    public String sign(String code) {
        return "v1:" + code + ":" + signature(code);
    }

    public String verifyAndReadCode(String payload) {
        if (payload == null) return null;
        String[] parts = payload.split(":", -1);
        if (parts.length != 3 || !"v1".equals(parts[0]) || parts[1].isBlank()) return null;
        byte[] expected = signature(parts[1]).getBytes(StandardCharsets.US_ASCII);
        byte[] supplied = parts[2].getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, supplied) ? parts[1] : null;
    }

    private String signature(String code) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(Decoders.BASE64.decode(secret), ALGORITHM));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(("qlskdd:ticket-qr:v1:" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể ký mã vé QR", ex);
        }
    }
}
