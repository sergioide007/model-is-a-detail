package com.codigosintetico.llmport.shared.infrastructure.security;

import com.codigosintetico.llmport.shared.application.Role;
import jakarta.servlet.DispatcherType;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class SecurityConfiguration implements WebMvcConfigurer {

    private static final String CUSTOMER = Role.CUSTOMER.name();
    private static final String ANALYST = Role.COMPLIANCE_ANALYST.name();
    private static final String OPERATIONS = Role.OPERATIONS.name();

    private static final String[] PUBLIC = {"/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/error",
        "/actuator/health/**", "/actuator/prometheus"};

    @Bean
    SecurityFilterChain api(HttpSecurity http, SecurityProperties security) {
        SecurityProblems problems = new SecurityProblems();
        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rules -> staffRules(customerRules(publicRules(rules))))
                .oauth2ResourceServer(server -> server.authenticationEntryPoint(problems).accessDeniedHandler(problems)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new CallerTokenConverter(security.principalClaim()))))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(problems).accessDeniedHandler(problems))
                .build();
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CallerArgumentResolver());
    }

    private static AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry publicRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry rules) {
        return rules.requestMatchers(PUBLIC).permitAll().dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll();
    }

    private static AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry customerRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry rules) {
        return rules.requestMatchers(HttpMethod.POST, "/transfers").hasRole(CUSTOMER)
                .requestMatchers(HttpMethod.GET, "/transfers/*", "/transfers/*/events", "/transfers/*/decision")
                .hasAnyRole(CUSTOMER, ANALYST)
                .requestMatchers(HttpMethod.GET, "/accounts/*").hasAnyRole(CUSTOMER, ANALYST, OPERATIONS);
    }

    private static void staffRules(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry rules) {
        rules.requestMatchers(HttpMethod.POST, "/transfers/*/release", "/transfers/*/reject").hasRole(ANALYST)
                .requestMatchers(HttpMethod.GET, "/screenings/*", "/policies/search").hasRole(ANALYST)
                .requestMatchers(HttpMethod.POST, "/settlements").hasRole(OPERATIONS)
                .requestMatchers(HttpMethod.GET, "/usage/summary", "/runtime/**", "/actuator/**").hasRole(OPERATIONS)
                .anyRequest().denyAll();
    }
}
