package com.ariaplume.es.auth.token;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

@Component
public class TokenProvider {

    private static final long ACCESS_TOKEN_EXPIRES_IN_SECONDS = 7200L;
    private static final long REFRESH_TOKEN_EXPIRES_IN_SECONDS = 7 * 24 * 3600L;
    private static final String TOKEN_PREFIX = "ES";
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final SecureRandom secureRandom = new SecureRandom();
    private final String tokenSecret;

    public TokenProvider(@Value("${app.security.token-secret}") String tokenSecret) {
        this.tokenSecret = tokenSecret;
    }

    public String generateAccessToken(Long userId) {
        return generateToken("access", userId, ACCESS_TOKEN_EXPIRES_IN_SECONDS);
    }

    public String generateRefreshToken(Long userId) {
        return generateToken("refresh", userId, REFRESH_TOKEN_EXPIRES_IN_SECONDS);
    }

    public Long getAccessTokenExpiresInSeconds() {
        return ACCESS_TOKEN_EXPIRES_IN_SECONDS;
    }

    public Long parseAccessToken(String token) {
        return parseToken(token, "access");
    }

    private String generateToken(String tokenType, Long userId, long expiresInSeconds) {
        long expiresAt = Instant.now().getEpochSecond() + expiresInSeconds;
        String random = randomText();

        String payloadPlainText = tokenType + ":" + userId + ":" + expiresAt + ":" + random;
        String payload = base64UrlEncode(payloadPlainText.getBytes(StandardCharsets.UTF_8));
        String signature = sign(payload);

        return TOKEN_PREFIX + "." + payload + "." + signature;
    }

    private Long parseToken(String token, String expectedTokenType) {
        try {
            if (token == null || token.isBlank()) {
                throw new BusinessException(ErrorCode.AUTH_REQUIRED);
            }

            String[] parts = token.split("\\.");

            if (parts.length != 3 || !TOKEN_PREFIX.equals(parts[0])) {
                throw new BusinessException(ErrorCode.AUTH_TOKEN_EXPIRED);
            }

            String payload = parts[1];
            String signature = parts[2];
            String expectedSignature = sign(payload);

            boolean signatureMatches = MessageDigest.isEqual(
                    signature.getBytes(StandardCharsets.UTF_8),
                    expectedSignature.getBytes(StandardCharsets.UTF_8)
            );

            if (!signatureMatches) {
                throw new BusinessException(ErrorCode.AUTH_TOKEN_EXPIRED);
            }

            String payloadPlainText = new String(
                    Base64.getUrlDecoder().decode(payload),
                    StandardCharsets.UTF_8
            );

            String[] payloadParts = payloadPlainText.split(":", 4);

            if (payloadParts.length != 4) {
                throw new BusinessException(ErrorCode.AUTH_TOKEN_EXPIRED);
            }

            String tokenType = payloadParts[0];
            Long userId = Long.valueOf(payloadParts[1]);
            long expiresAt = Long.parseLong(payloadParts[2]);

            if (!expectedTokenType.equals(tokenType)) {
                throw new BusinessException(ErrorCode.AUTH_TOKEN_EXPIRED);
            }

            if (Instant.now().getEpochSecond() > expiresAt) {
                throw new BusinessException(ErrorCode.AUTH_TOKEN_EXPIRED);
            }

            return userId;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AUTH_TOKEN_EXPIRED);
        }
    }

    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            SecretKeySpec secretKeySpec = new SecretKeySpec(
                    tokenSecret.getBytes(StandardCharsets.UTF_8),
                    HMAC_ALGORITHM
            );
            mac.init(secretKeySpec);
            return base64UrlEncode(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Token 签名失败", e);
        }
    }

    private String randomText() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return base64UrlEncode(bytes);
    }

    private String base64UrlEncode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}