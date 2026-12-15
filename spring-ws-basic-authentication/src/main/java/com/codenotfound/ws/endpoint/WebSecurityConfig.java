package com.codenotfound.ws.endpoint;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class WebSecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    return http
        // every request needs an authenticated user
        .authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
        // the client authenticates with HTTP basic authentication
        .httpBasic(Customizer.withDefaults())
        // the client sends its credentials with every request: no HTTP session needed
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // CSRF protection is for browsers: a web service client has no CSRF token. Only SOAP
        // clients call this path, never a browser, so ignoring CSRF is safe (Sonar java:S4502)
        .csrf(csrf -> csrf.ignoringRequestMatchers("/codenotfound/ws/**")) // NOSONAR
        .build();
  }
}
