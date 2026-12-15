package com.bank.crm.security;

import com.bank.crm.common.BusinessException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 标准 RFC 7519 HS256 JWT 工具类（基于 JDK 原生 HmacSHA256，无外部冲突依赖）
 */
@Component
public class JwtUtil {

    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private final ObjectMapper objectMapper;
    private final byte[] secretBytes;
    private final long expireSeconds;

    public JwtUtil(ObjectMapper objectMapper,
                   @Value("${bank-crm.jwt.secret}") String secret,
                   @Value("${bank-crm.jwt.expire-hours:12}") long expireHours) {
        this.objectMapper = objectMapper;
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.expireSeconds = expireHours * 3600L;
    }

    public String generateToken(LoginUser user) {
        try {
            String headerB64 = base64UrlEncode(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
            long now = Instant.now().getEpochSecond();
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sub", user.getUserId());
            payload.put("username", user.getUsername());
            payload.put("roleCode", user.getRoleCode());
            payload.put("dataScope", user.getDataScope());
            payload.put("iat", now);
            payload.put("exp", now + expireSeconds);

            String payloadB64 = base64UrlEncode(objectMapper.writeValueAsBytes(payload));
            String signingInput = headerB64 + "." + payloadB64;
            String signatureB64 = base64UrlEncode(hmacSha256(signingInput.getBytes(StandardCharsets.UTF_8)));
            return signingInput + "." + signatureB64;
        } catch (Exception ex) {
            throw new IllegalStateException("JWT 生成失败", ex);
        }
    }

    public Long parseUserId(String token) {
        if (token == null || token.isBlank()) {
            throw BusinessException.unauthorized("缺少认证令牌");
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw BusinessException.unauthorized("无效的认证令牌格式");
        }
        String signingInput = parts[0] + "." + parts[1];
        byte[] expectedSig = hmacSha256(signingInput.getBytes(StandardCharsets.UTF_8));
        byte[] actualSig;
        try {
            actualSig = Base64.getUrlDecoder().decode(parts[2]);
        } catch (IllegalArgumentException ex) {
            throw BusinessException.unauthorized("认证令牌签名解码失败");
        }
        if (!MessageDigest.isEqual(expectedSig, actualSig)) {
            throw BusinessException.unauthorized("认证令牌签名无效");
        }

        try {
            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            Map<String, Object> claims = objectMapper.readValue(payloadBytes, new TypeReference<>() {});
            Object expObj = claims.get("exp");
            if (!(expObj instanceof Number expNum) || Instant.now().getEpochSecond() > expNum.longValue()) {
                throw BusinessException.unauthorized("登录已过期，请重新登录");
            }
            Object subObj = claims.get("sub");
            if (!(subObj instanceof Number subNum)) {
                throw BusinessException.unauthorized("令牌缺少用户标识");
            }
            return subNum.longValue();
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw BusinessException.unauthorized("认证令牌解析失败");
        }
    }

    private byte[] hmacSha256(byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretBytes, "HmacSHA256"));
            return mac.doFinal(data);
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC-SHA256 计算失败", ex);
        }
    }

    private String base64UrlEncode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
