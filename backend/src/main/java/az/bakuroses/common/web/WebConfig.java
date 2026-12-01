package az.bakuroses.common.web;

import az.bakuroses.admin.AdminGuardInterceptor;
import java.nio.file.Path;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.filter.UrlHandlerFilter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
  public static final Path UPLOAD_ROOT = Path.of("uploads").toAbsolutePath().normalize();

  private final AdminGuardInterceptor adminGuard;

  public WebConfig(AdminGuardInterceptor adminGuard) {
    this.adminGuard = adminGuard;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(adminGuard);
  }

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry.addResourceHandler("/uploads/**").addResourceLocations(UPLOAD_ROOT.toUri().toString() + "/");
  }

  @Bean
  FilterRegistrationBean<UrlHandlerFilter> trailingSlashFilter() {
    FilterRegistrationBean<UrlHandlerFilter> bean = new FilterRegistrationBean<>(
        UrlHandlerFilter.trailingSlashHandler("/api/**").wrapRequest().build());
    bean.setOrder(Ordered.HIGHEST_PRECEDENCE + 30);
    return bean;
  }
}
