package com.kakum.lodge.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** One injectable clock, so timestamps in bookings and history are testable. */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() { return Clock.systemUTC(); }
}
