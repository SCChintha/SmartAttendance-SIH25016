package com.smartattend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String timezone = "Asia/Kolkata";
    private Cors cors = new Cors();
    private Security security = new Security();
    private Seed seed = new Seed();

    public ZoneId getZoneId() {
        return ZoneId.of(timezone);
    }

    @Getter
    @Setter
    public static class Cors {
        private String allowedOrigin = "http://localhost:3000";

        public List<String> getAllowedOriginList() {
            if (allowedOrigin == null || allowedOrigin.isBlank()) {
                return List.of("http://localhost:3000");
            }
            return Arrays.stream(allowedOrigin.split(","))
                    .map(String::trim)
                    .map(s -> s.replaceAll("/+$", ""))
                    .filter(s -> !s.isEmpty())
                    .toList();
        }
    }

    @Getter
    @Setter
    public static class Security {
        private String jwtSecret;
        private long accessTokenMinutes = 15;
        private long refreshTokenDays = 7;
        private String adminEmail;
        private String adminPassword;
        private String adminName = "System Administrator";
    }

    @Getter
    @Setter
    public static class Seed {
        private boolean devEnabled = false;
    }
}
