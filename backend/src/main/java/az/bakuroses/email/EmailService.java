package az.bakuroses.email;

import az.bakuroses.common.AppEnv;
import com.github.jknack.handlebars.Handlebars;
import com.github.jknack.handlebars.Template;
import com.github.jknack.handlebars.io.ClassPathTemplateLoader;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class EmailService {
  private static final Logger log = LoggerFactory.getLogger(EmailService.class);
  private static final int ATTEMPTS = 3;
  private static final long BACKOFF_MS = 2000;

  private final ObjectProvider<JavaMailSender> mailSender;
  private final AppEnv env;

  private final Handlebars handlebars = new Handlebars(new ClassPathTemplateLoader("/templates", ".hbs"))
      .prettyPrint(true);

  public EmailService(ObjectProvider<JavaMailSender> mailSender, AppEnv env) {
    this.mailSender = mailSender;
    this.env = env;
  }

  @Async
  public void queue(String to, String subject, String template, Map<String, Object> vars) {
    for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
      try {
        send(to, subject, template, vars);
        return;
      } catch (Exception e) {
        if (attempt == ATTEMPTS) {
          log.error("E-mail \"{}\" to {} failed after {} attempts: {}", subject, to, ATTEMPTS, e.getMessage());
          return;
        }
        try {
          Thread.sleep(BACKOFF_MS * (1L << (attempt - 1)));
        } catch (InterruptedException ie) {
          Thread.currentThread().interrupt();
          return;
        }
      }
    }
  }

  public void send(String to, String subject, String template, Map<String, Object> vars) throws Exception {
    if (to == null || to.isBlank()) throw new IllegalStateException("No recipients defined");
    JavaMailSender sender = mailSender.getIfAvailable();
    if (sender == null) throw new IllegalStateException("No mail sender");

    Template compiled = handlebars.compile(template);
    String html = compiled.apply(vars);

    MimeMessage message = sender.createMimeMessage();
    MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
    helper.setFrom(new InternetAddress(env.get("EMAIL_FROM", ""), env.get("EMAIL_FROM_NAME", "Baku Roses"), "UTF-8"));
    helper.setTo(to);
    helper.setSubject(subject);
    helper.setText(html, true);
    sender.send(message);
  }
}
