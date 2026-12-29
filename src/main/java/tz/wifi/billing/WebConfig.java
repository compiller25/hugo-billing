package tz.wifi.billing;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AdminGate gate;
    private final Path mediaDirectory;

    public WebConfig(AdminGate gate, @Value("${app.media-dir:uploads}") String mediaDir) {
        this.gate = gate;
        this.mediaDirectory = Path.of(mediaDir).toAbsolutePath().normalize();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(gate)
                .addPathPatterns("/api/admin/**")
                .excludePathPatterns("/api/admin/login", "/api/admin/logout", "/api/admin/me");
    }

    @Override
    public void addResourceHandlers(org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry registry) {
        try {
            Files.createDirectories(mediaDirectory);
        } catch (IOException e) {
            throw new IllegalStateException("Could not prepare media storage", e);
        }
        registry.addResourceHandler("/media/**")
                .addResourceLocations(mediaDirectory.toUri().toString());
    }
}
