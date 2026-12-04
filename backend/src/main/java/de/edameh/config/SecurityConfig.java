package de.edameh.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   SecurityContextRepository securityContextRepo,
                                                   CookieCsrfTokenRepository csrfTokenRepository,
                                                   @Qualifier("handlerExceptionResolver")
                                                   HandlerExceptionResolver exceptionResolver) throws Exception {

        http.csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))

                .cors(Customizer.withDefaults())
                .securityContext(sec -> sec.securityContextRepository(securityContextRepo))

                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET , "/api/kategorien").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/csrf").permitAll()
                        .requestMatchers(HttpMethod.GET , "/api/technologien").permitAll()
                        .requestMatchers(HttpMethod.GET , "/api/anzeigen/{id:[0-9]+}").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/registrierung").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/anmeldung").permitAll()
                        .requestMatchers(HttpMethod.GET , "/api/anzeigen").permitAll()
                        .requestMatchers(HttpMethod.GET , "/api/profile/{benutzerId:[0-9]+}").permitAll()
                        .anyRequest().authenticated())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)

                .exceptionHandling(error -> error

                        .authenticationEntryPoint((request, response, authException) ->

                                exceptionResolver.resolveException(
                                        request,
                                        response,
                                        null,
                                        new ResponseStatusException(
                                                HttpStatus.UNAUTHORIZED,
                                                "Anmeldung erforderlich."
                                        )

                                )

                        ).accessDeniedHandler((request, response, exception) ->
                                exceptionResolver.resolveException(
                                        request,
                                        response,
                                        null,
                                        new ResponseStatusException(
                                                HttpStatus.FORBIDDEN,
                                                "Zugriff verweigert."
                                        )
                                )
                        )
                );
        return http.build();

    }

    @Bean
    public UrlBasedCorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration corsConfiguration = new CorsConfiguration();

        corsConfiguration.setAllowedOrigins(
                List.of("http://localhost:5173"));

        corsConfiguration.setAllowedMethods(
                List.of("GET",
                        "POST",
                        "PUT",
                        "PATCH",
                        "DELETE",
                        "OPTIONS"));

        corsConfiguration.setAllowedHeaders(
                List.of("Content-Type",
                        "X-XSRF-TOKEN"));

        corsConfiguration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration(
                "/api/**",
                corsConfiguration
        );

        return source;


    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public CookieCsrfTokenRepository csrfTokenRepository() {
        return CookieCsrfTokenRepository.withHttpOnlyFalse();
    }


}
