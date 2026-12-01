package az.bakuroses.meta;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class MetaCapiServiceTest {
  @Test
  void normalisesAzerbaijaniPhoneNumbers() {
    assertThat(MetaCapiService.normalizePhone("050 123 45 67")).isEqualTo("994501234567");
    assertThat(MetaCapiService.normalizePhone("+994 50 123 45 67")).isEqualTo("994501234567");
    assertThat(MetaCapiService.normalizePhone("501234567")).isEqualTo("994501234567");
    assertThat(MetaCapiService.normalizePhone("00994501234567")).isEqualTo("994501234567");
    assertThat(MetaCapiService.normalizePhone("(055) 555-55-55")).isEqualTo("994555555555");
    assertThat(MetaCapiService.normalizePhone("123")).isNull();
  }

  @Test
  void hashesLikeNode() {
    assertThat(MetaCapiService.sha256("994501234567"))
        .isEqualTo("6878509fec498b26fdbf7db3495a7e4e0bceda9e9170b399baff6de3d933ba77");
  }

  @Test
  void normalisesNamesWithAzerbaijaniCasing() {
    assertThat(MetaCapiService.normalizeName(" İlkin! ")).isEqualTo("ilkin");
    assertThat(MetaCapiService.normalizeName("Məmmədova")).isEqualTo("məmmədova");
    assertThat(MetaCapiService.normalizeName("--")).isNull();
  }

  @Test
  void takesTheFirstForwardedHop() {
    MockHttpServletRequest req = new MockHttpServletRequest();
    req.setRemoteAddr("::ffff:127.0.0.1");
    assertThat(MetaCapiService.clientIpOf(req)).isEqualTo("127.0.0.1");
    req.addHeader("X-Forwarded-For", "203.0.113.9, 10.0.0.1");
    assertThat(MetaCapiService.clientIpOf(req)).isEqualTo("203.0.113.9");
  }
}
