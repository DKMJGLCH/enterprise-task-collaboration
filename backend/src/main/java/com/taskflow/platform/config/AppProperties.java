package com.taskflow.platform.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Cors cors = new Cors();
    private Storage storage = new Storage();
    private Bootstrap bootstrap = new Bootstrap();

    @Data
    public static class Jwt {
        private String secret;
        private String issuer = "taskflow";
        private long expirationSeconds = 7200;
    }

    @Data
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();
    }

    @Data
    public static class Storage {
        private String location = "./data/uploads";
        private DataSize maxFileSize = DataSize.ofMegabytes(20);
        private List<String> allowedExtensions = new ArrayList<>();
    }

    @Data
    public static class Bootstrap {
        private boolean enabled = true;
        private String adminPassword = "Admin@123";
        private boolean demoData = true;
        private String demoPassword = "Demo@123";
    }
}
