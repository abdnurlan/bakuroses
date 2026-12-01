package az.bakuroses;

import az.bakuroses.common.DotEnv;
import az.bakuroses.seed.Seeder;
import java.nio.file.Path;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync

@EnableJpaRepositories(considerNestedRepositories = true)
public class BakurosesApplication {
  public static void main(String[] args) {
    SpringApplication app = new SpringApplication(BakurosesApplication.class);

    app.setDefaultProperties(DotEnv.load(Path.of(".env")));

    if (args.length > 0 && "seed".equals(args[0])) {
      app.setWebApplicationType(WebApplicationType.NONE);
      try (ConfigurableApplicationContext ctx = app.run(args)) {
        ctx.getBean(Seeder.class).run();
      }
      return;
    }

    app.run(args);
  }
}
