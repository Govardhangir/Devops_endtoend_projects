package com.visualpathit.account.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;

/** Load container secrets before Spring resolves application property placeholders. */
public class SecretInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    @Override public void initialize(ConfigurableApplicationContext context) {
        var values = new HashMap<String, Object>();
        for (String name : new String[]{"DB_PASSWORD", "RABBITMQ_PASSWORD", "ELASTICSEARCH_PASSWORD"}) {
            String file = System.getenv(name + "_FILE");
            if (file != null) {
                try {
                    String value = Files.readString(Path.of(file)).strip();
                    if (value.isEmpty()) throw new IllegalStateException("Empty secret: " + name);
                    values.put(name, value);
                } catch (java.io.IOException ex) { throw new IllegalStateException("Cannot read secret: " + name); }
            }
        }
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("containerSecrets", values));
    }
}
