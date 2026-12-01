package az.bakuroses.admin;

import az.bakuroses.common.AppEnv;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class AdminSession {
  public static final String COOKIE_NAME = "br_admin_session";
  private static final long SESSION_TTL_SECONDS = 60L * 60 * 8;
  private static final Pattern EXP = Pattern.compile("\"exp\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)");

  private static final Base64.Encoder B64URL = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder B64URL_DECODER = Base64.getUrlDecoder();

  private final AppEnv env;

  public AdminSession(AppEnv env) {
    this.env = env;
  }

  private String secret() {
    String secret = env.get("ADMIN_SESSION_SECRET", env.get("ADMIN_PASSWORD"));
    if (secret == null) {
      throw new IllegalStateException("ADMIN_PASSWORD or ADMIN_SESSION_SECRET must be configured");
    }
    return secret;
  }

  private String sign(String payload) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      return B64URL.encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    } catch (java.security.GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  static boolean safeEqual(String a, String b) {
    try {
      MessageDigest sha = MessageDigest.getInstance("SHA-256");
      byte[] ha = sha.digest(a.getBytes(StandardCharsets.UTF_8));
      byte[] hb = MessageDigest.getInstance("SHA-256").digest(b.getBytes(StandardCharsets.UTF_8));
      return MessageDigest.isEqual(ha, hb);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  public boolean verifyPassword(String password) {
    String configured = env.get("ADMIN_PASSWORD");
    if (configured == null || configured.isEmpty()) return false;
    return safeEqual(password, configured);
  }

  public String createToken() {
    long exp = System.currentTimeMillis() / 1000 + SESSION_TTL_SECONDS;
    String payload = B64URL.encodeToString(("{\"exp\":" + exp + "}").getBytes(StandardCharsets.UTF_8));
    return payload + "." + sign(payload);
  }

  public boolean isValidToken(String token) {
    if (token == null || token.isEmpty()) return false;
    String[] parts = token.split("\\.", -1);
    if (parts.length < 2 || parts[0].isEmpty() || parts[1].isEmpty()) return false;
    if (!safeEqual(parts[1], sign(parts[0]))) return false;

    try {
      String json = new String(B64URL_DECODER.decode(parts[0]), StandardCharsets.UTF_8);
      Matcher m = EXP.matcher(json);
      if (!m.find()) return false;
      return Double.parseDouble(m.group(1)) > System.currentTimeMillis() / 1000;
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  public boolean hasSession(HttpServletRequest req) {
    Cookie[] cookies = req.getCookies();
    if (cookies == null) return false;
    for (Cookie c : cookies) {
      if (COOKIE_NAME.equals(c.getName())) return isValidToken(c.getValue());
    }
    return false;
  }

  public void setCookie(HttpServletResponse res, String token) {
    res.addHeader(HttpHeaders.SET_COOKIE, cookie(token, Duration.ofSeconds(SESSION_TTL_SECONDS)).toString());
  }

  public void clearCookie(HttpServletResponse res) {
    res.addHeader(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString());
  }

  private ResponseCookie cookie(String value, Duration maxAge) {
    return ResponseCookie.from(COOKIE_NAME, value)
        .httpOnly(true)
        .sameSite("Lax")
        .secure(env.isProduction())
        .maxAge(maxAge)
        .path("/")
        .build();
  }
}
