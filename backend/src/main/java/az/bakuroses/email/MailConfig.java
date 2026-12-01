package az.bakuroses.email;

import az.bakuroses.common.AppEnv;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

@Configuration
public class MailConfig {
  @Bean
  JavaMailSender javaMailSender(AppEnv env) {
    JavaMailSenderImpl sender = new JavaMailSenderImpl();
    sender.setHost(env.get("SMTP_HOST", ""));
    sender.setPort(port(env.get("SMTP_PORT")));
    sender.setDefaultEncoding(StandardCharsets.UTF_8.name());

    String user = env.get("SMTP_USER", "");
    Properties props = sender.getJavaMailProperties();
    if (!user.isEmpty()) {
      sender.setUsername(user);
      sender.setPassword(env.get("SMTP_PASS", ""));
      props.put("mail.smtp.auth", "true");
    }
    props.put("mail.smtp.starttls.enable", "true");
    props.put("mail.smtp.connectiontimeout", "15000");
    props.put("mail.smtp.timeout", "15000");
    props.put("mail.smtp.writetimeout", "15000");
    return sender;
  }

  static int port(String raw) {
    try {
      int p = (int) Double.parseDouble(raw == null ? "" : raw.trim());
      return p != 0 ? p : 587;
    } catch (NumberFormatException e) {
      return 587;
    }
  }
}
