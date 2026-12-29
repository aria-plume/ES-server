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
import java.time.Clock;
import java.util.Base64;

@Component
public class TokenProvider {

    private static final long ACCESS_TOKEN_EXPIRES_IN_SECONDS = 7200L;
    private static final long REFRESH_TOKEN_EXPIRES_IN_SECONDS = 7 * 24 * 3600L;
    private static final String TOKEN_PREFIX = "ES";
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final SecureRandom secureRandom = new SecureRandom();
    private final String tokenSecret;
    private final Clock clock;
    private static final String GAME_RENEWAL_MARKER="~GAME_RENEWAL_V1";

    public record AccessGrant(String accessToken,long expiresIn) {
        @Override public String toString(){return "AccessGrant[accessToken=<redacted>,expiresIn="+expiresIn+"]";}
    }
    private record VerifiedToken(Long userId,long expiresAt,String nonce) { }

    @org.springframework.beans.factory.annotation.Autowired
    public TokenProvider(@Value("${app.security.token-secret}") String tokenSecret,
                         @org.springframework.beans.factory.annotation.Qualifier("authClock") Clock clock) {
        this.tokenSecret = tokenSecret;
        this.clock=clock;
    }

    public TokenProvider(String tokenSecret){this(tokenSecret,Clock.systemUTC());}

    public String generateAccessToken(Long userId) {
        return issueAccessToken(userId).accessToken();
    }

    public AccessGrant issueAccessToken(Long userId){
        long now=clock.instant().getEpochSecond();
        return access(userId,now);
    }

    public AccessGrant renewAccessToken(String token,java.util.function.LongConsumer authorize){
        var claims=parseToken(token,"access");
        authorize.accept(claims.userId());
        long now=clock.instant().getEpochSecond(),oldExpiry=claims.expiresAt();
        if(oldExpiry<=now)throw new BusinessException(ErrorCode.AUTH_TOKEN_EXPIRED);
        if(!claims.nonce().endsWith(GAME_RENEWAL_MARKER))throw new BusinessException(ErrorCode.AUTH_SESSION_NOT_RENEWABLE);
        if(oldExpiry-now>900)throw new BusinessException(ErrorCode.AUTH_RENEWAL_TOO_EARLY);
        return access(claims.userId(),now);
    }

    private AccessGrant access(long user,long now){
        // 能力标记受原签名保护；每次仍是短令牌，能否续期另查实时在局与租约资格。
        String plain="access:"+user+":"+(now+ACCESS_TOKEN_EXPIRES_IN_SECONDS)+":"+randomText()+GAME_RENEWAL_MARKER;
        String payload=base64UrlEncode(plain.getBytes(StandardCharsets.UTF_8));
        return new AccessGrant(TOKEN_PREFIX+"."+payload+"."+sign(payload),ACCESS_TOKEN_EXPIRES_IN_SECONDS);
    }

    public String generateRefreshToken(Long userId) {
        return generateToken("refresh", userId, REFRESH_TOKEN_EXPIRES_IN_SECONDS);
    }

    public Long getAccessTokenExpiresInSeconds() {
        return ACCESS_TOKEN_EXPIRES_IN_SECONDS;
    }

    public Long parseAccessToken(String token) {
        return parseToken(token, "access").userId();
    }

    private String generateToken(String tokenType, Long userId, long expiresInSeconds) {
        long expiresAt = clock.instant().getEpochSecond() + expiresInSeconds;
        String random = randomText();

        String payloadPlainText = tokenType + ":" + userId + ":" + expiresAt + ":" + random;
        String payload = base64UrlEncode(payloadPlainText.getBytes(StandardCharsets.UTF_8));
        String signature = sign(payload);

        return TOKEN_PREFIX + "." + payload + "." + signature;
    }

    private VerifiedToken parseToken(String token, String expectedTokenType) {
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

            if (clock.instant().getEpochSecond() > expiresAt) {
                throw new BusinessException(ErrorCode.AUTH_TOKEN_EXPIRED);
            }

            return new VerifiedToken(userId,expiresAt,payloadParts[3]);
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
