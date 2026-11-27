package edu.scnu.campuswall;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
public class Application {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(Application.class, args);
        if (context.getEnvironment().acceptsProfiles(org.springframework.core.env.Profiles.of("search-import"))) {
            context.close();
        }
    }

}
