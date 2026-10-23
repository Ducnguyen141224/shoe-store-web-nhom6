package iuh.fit.soleva.infrastructure.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

@Component
public class TokenService {
    private final SecureRandom random=new SecureRandom();
    private final byte[] quoteKey;
    private final ObjectMapper mapper;
    public TokenService(@Value("${soleva.quote-secret}") String secret, Environment env, ObjectMapper mapper) {
        this.mapper=mapper;
        if(secret.isBlank()) {
            if(Arrays.asList(env.getActiveProfiles()).contains("sqlserver"))
                throw new IllegalStateException("Set QUOTE_SECRET (at least 32 characters) for sqlserver");
            quoteKey=new byte[32]; random.nextBytes(quoteKey);
        } else {
            if(secret.length()<32) throw new IllegalStateException("QUOTE_SECRET must have at least 32 characters");
            quoteKey=secret.getBytes(StandardCharsets.UTF_8);
        }
    }
    public String randomToken() {
        byte[] bytes=new byte[32]; random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
    public String hash(String text) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))); }
        catch(NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
    public String fingerprint(Object object) {
        try { return hash(mapper.writeValueAsString(object)); }
        catch(JsonProcessingException ex) { throw new IllegalStateException(ex); }
    }
    public String sign(String text) {
        try {
            Mac mac=Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(quoteKey,"HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch(GeneralSecurityException ex) { throw new IllegalStateException(ex); }
    }
    public boolean matches(String a,String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8));
    }
}
