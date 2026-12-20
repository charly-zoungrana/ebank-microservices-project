package net.zoungrana.credit.config;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth.requestMatchers("/actuator/health/**","/mcp","/mcp/**").permitAll().anyRequest().authenticated())
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(this::authentication)))
            .build();
    }
    private AbstractAuthenticationToken authentication(Jwt jwt) {
        Object access = jwt.getClaims().get("realm_access");
        Object roles = access instanceof Map<?, ?> map ? map.get("roles") : null;
        var authorities = roles instanceof Collection<?> values ? values.stream()
            .map(String::valueOf).map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList() : List.<SimpleGrantedAuthority>of();
        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }
}
