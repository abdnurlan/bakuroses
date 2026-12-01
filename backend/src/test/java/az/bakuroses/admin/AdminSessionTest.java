package az.bakuroses.admin;

import static org.assertj.core.api.Assertions.assertThat;

import az.bakuroses.common.AppEnv;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class AdminSessionTest {
  private final AdminSession session = new AdminSession(new AppEnv(new MockEnvironment()
      .withProperty("ADMIN_SESSION_SECRET", "unit-secret")
      .withProperty("ADMIN_PASSWORD", "pass-1")));

  @Test
  void acceptsTokensIssuedByThePreviousNodeBackend() {
    assertThat(session.isValidToken("eyJleHAiOjQxMDI0NDQ4MDB9.rW1SlEP6I3XQHRSeCRnwxqahVA3U7AiUYZU2I9pYzFI")).isTrue();
  }

  @Test
  void rejectsExpiredTamperedAndMalformedTokens() {
    assertThat(session.isValidToken("eyJleHAiOjE3MDAwMDAwMDB9.HZJsnu9OqlZPQjkwCmH1AoTDiKGsK1vUduddfe-f37Y")).isFalse();
    assertThat(session.isValidToken("eyJleHAiOjQxMDI0NDQ4MDB9.rW1SlEP6I3XQHRSeCRnwxqahVA3U7AiUYZU2I9pYzFJ")).isFalse();
    assertThat(session.isValidToken("eyJleHAiOjQxMDI0NDQ4MDB9")).isFalse();
    assertThat(session.isValidToken("")).isFalse();
    assertThat(session.isValidToken(null)).isFalse();
  }

  @Test
  void issuesTokensItAccepts() {
    assertThat(session.isValidToken(session.createToken())).isTrue();
  }

  @Test
  void checksThePassword() {
    assertThat(session.verifyPassword("pass-1")).isTrue();
    assertThat(session.verifyPassword("pass-2")).isFalse();
  }
}
