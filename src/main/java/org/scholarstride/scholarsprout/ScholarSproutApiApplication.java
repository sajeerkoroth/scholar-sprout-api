package org.scholarstride.scholarsprout;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ScholarSproutApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ScholarSproutApiApplication.class, args);
    }
}
