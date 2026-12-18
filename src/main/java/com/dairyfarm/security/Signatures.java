package com.dairyfarm.security;

import com.dairyfarm.exception.ApiException;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class Signatures {
    private Signatures() {}

    public static void verify(byte[] body, String secret, String supplied) {
        if (supplied == null || !supplied.matches("[a-fA-F0-9]{64}"))
            throw new ApiException(401, "Invalid signature");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            if (!MessageDigest.isEqual(mac.doFinal(body), HexFormat.of().parseHex(supplied))) {
                throw new ApiException(401, "Invalid signature");
            }
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Signature verification unavailable");
        }
    }
}
