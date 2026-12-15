package com.splitter.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class AppConfig {

    /** One shared clock, so "today" means the same thing everywhere (and is easy to replace in tests). */
    @Bean
    Clock clock() {
        return Clock.system(Dates.APP_ZONE);
    }
}
