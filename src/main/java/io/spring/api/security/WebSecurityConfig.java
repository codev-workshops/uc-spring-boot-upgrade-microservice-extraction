package io.spring.api.security;

import static java.util.Arrays.asList;
import static org.springframework.security.web.util.matcher.AntPathRequestMatcher.antMatcher;

import io.spring.core.service.JwtService;
import io.spring.core.user.UserRepository;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
public class WebSecurityConfig {

  private final CorrelationIdFilter correlationIdFilter;

  public WebSecurityConfig(CorrelationIdFilter correlationIdFilter) {
    this.correlationIdFilter = correlationIdFilter;
  }

  @Bean
  public JwtTokenFilter jwtTokenFilter(UserRepository userRepository, JwtService jwtService) {
    return new JwtTokenFilter(userRepository, jwtService);
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtTokenFilter jwtTokenFilter)
      throws Exception {

    http.csrf(AbstractHttpConfigurer::disable)
        .cors(Customizer.withDefaults())
        .exceptionHandling(
            exceptions ->
                exceptions.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            authorize ->
                authorize
                    // Security 6 also authorizes FORWARD/ERROR dispatches (e.g. /graphiql's
                    // forward to its static page, /error); Security 5 did not.
                    .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR)
                    .permitAll()
                    .requestMatchers(antMatcher(HttpMethod.OPTIONS))
                    .permitAll()
                    .requestMatchers(antMatcher("/graphiql"))
                    .permitAll()
                    .requestMatchers(antMatcher("/graphql"))
                    .permitAll()
                    .requestMatchers(antMatcher(HttpMethod.GET, "/articles/feed"))
                    .authenticated()
                    .requestMatchers(antMatcher(HttpMethod.GET, "/articles/bookmarked"))
                    .authenticated()
                    .requestMatchers(
                        antMatcher(HttpMethod.POST, "/users"),
                        antMatcher(HttpMethod.POST, "/users/login"))
                    .permitAll()
                    .requestMatchers(
                        antMatcher(HttpMethod.GET, "/articles/**"),
                        antMatcher(HttpMethod.GET, "/profiles/**"),
                        antMatcher(HttpMethod.GET, "/tags"),
                        antMatcher(HttpMethod.GET, "/stats/**"))
                    .permitAll()
                    .requestMatchers(
                        antMatcher("/actuator/health"),
                        antMatcher("/actuator/health/**"),
                        antMatcher("/actuator/info"))
                    .permitAll()
                    .requestMatchers(antMatcher("/actuator/**"))
                    .authenticated()
                    .anyRequest()
                    .authenticated());

    http.addFilterBefore(jwtTokenFilter, UsernamePasswordAuthenticationFilter.class);
    http.addFilterBefore(correlationIdFilter, JwtTokenFilter.class);
    return http.build();
  }

  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    final CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(asList("*"));
    configuration.setAllowedMethods(asList("HEAD", "GET", "POST", "PUT", "DELETE", "PATCH"));
    // setAllowCredentials(true) is important, otherwise:
    // The value of the 'Access-Control-Allow-Origin' header in the response must not be the
    // wildcard '*' when the request's credentials mode is 'include'.
    configuration.setAllowCredentials(false);
    // setAllowedHeaders is important! Without it, OPTIONS preflight request
    // will fail with 403 Invalid CORS request
    configuration.setAllowedHeaders(
        asList(
            "Authorization",
            "Cache-Control",
            "Content-Type",
            CorrelationIdFilter.CORRELATION_ID_HEADER));
    configuration.setExposedHeaders(asList(CorrelationIdFilter.CORRELATION_ID_HEADER));
    final UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }
}
