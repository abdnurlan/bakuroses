package az.bakuroses.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommonTest {
  @Test
  void roundsLikeJavaScriptToFixed() {
    assertThat(Money.round2(1.005)).isEqualTo(1.0);
    assertThat(Money.round2(2.675)).isEqualTo(2.67);
    assertThat(Money.round2(10.235)).isEqualTo(10.23);
    assertThat(Money.round2(0.125)).isEqualTo(0.13);
    assertThat(Money.round2(214.7)).isEqualTo(214.7);
    assertThat(Money.toQapik(214.7)).isEqualTo(21470);
  }

  @Test
  void printsNumbersTheJavaScriptWay() {
    assertThat(Body.jsNumber(89.0)).isEqualTo("89");
    assertThat(Body.jsNumber(214.7)).isEqualTo("214.7");
  }

  @Test
  void readsDotEnvLikeDotenv(@TempDir Path dir) throws IOException {
    Path file = dir.resolve(".env");
    Files.writeString(file, """
        # comment
        PORT=3002
        ADMIN_PASSWORD="quoted value"
        EMPTY=
        export CLIENT_URL=http://localhost:3000 # trailing comment
        """);
    Map<String, Object> env = DotEnv.load(file);
    assertThat(env).containsEntry("PORT", "3002")
        .containsEntry("ADMIN_PASSWORD", "quoted value")
        .containsEntry("EMPTY", "")
        .containsEntry("CLIENT_URL", "http://localhost:3000");
    assertThat(DotEnv.load(dir.resolve("missing"))).isEmpty();
  }

  @Test
  void turnsThePrismaDatabaseUrlIntoJdbc() {
    var jdbc = DataSourceConfig.toJdbc("postgresql://bakuroses:p%40ss@postgres:5432/bakuroses_db?schema=public");
    assertThat(jdbc.url()).isEqualTo("jdbc:postgresql://postgres:5432/bakuroses_db?currentSchema=public");
    assertThat(jdbc.user()).isEqualTo("bakuroses");
    assertThat(jdbc.password()).isEqualTo("p@ss");

    assertThat(DataSourceConfig.toJdbc("postgresql://u:a+b%2Bc@localhost:5432/db").password()).isEqualTo("a+b+c");

    var noPassword = DataSourceConfig.toJdbc("postgresql://me@localhost:5432/db");
    assertThat(noPassword.url()).isEqualTo("jdbc:postgresql://localhost:5432/db");
    assertThat(noPassword.password()).isNull();
  }

  @Test
  void generatesCuidShapedIds() {
    String id = Ids.cuid();
    assertThat(id).matches("c[a-z0-9]{24}");
    assertThat(Ids.cuid()).isNotEqualTo(id);
  }
}
