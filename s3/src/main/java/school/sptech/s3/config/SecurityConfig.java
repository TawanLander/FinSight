package school.sptech.s3.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.util.WebUtils;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtDecoder jwtDecoder) {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
                .oauth2ResourceServer(resource -> resource
                        .bearerTokenResolver(SecurityConfig::resolveToken)
                        .jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(SecurityConfig::authenticate)))
                .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${CORS_ORIGIN:http://54.236.205.242:3333}") String origin) {
        var config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(origin.split(",")));
        config.setAllowedMethods(List.of("GET", "POST", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Content-Disposition", "Location"));
        config.setAllowCredentials(true);

        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${JWT_SECRET}") String jwtSecret) {
        byte[] secret = jwtSecret.getBytes(StandardCharsets.UTF_8);
        if (jwtSecret.isBlank() || secret.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must have at least 32 bytes for HS256");
        }

        var key = new SecretKeySpec(secret, "HmacSHA256");
        var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new JwtTimestampValidator(Duration.ZERO));
        return decoder;
    }

    private static String resolveToken(HttpServletRequest request) {
        // 1) cookie gravado pelo Node no login
        var cookie = WebUtils.getCookie(request, "accessToken");
        if (cookie != null && StringUtils.hasText(cookie.getValue())) {
            return cookie.getValue();
        }
        // 2) header accessToken (cabecalhos nao diferenciam maiusculas)
        String header = request.getHeader("accessToken");
        if (StringUtils.hasText(header)) {
            return header;
        }
        // 3) Authorization: Bearer <token>
        String auth = request.getHeader("Authorization");
        if (StringUtils.hasText(auth) && auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = auth.substring(7).trim();
            return StringUtils.hasText(token) ? token : null;
        }
        return null;
    }

    private static UsernamePasswordAuthenticationToken authenticate(Jwt jwt) {
        if (jwt.getExpiresAt() == null) {
            throw new InvalidBearerTokenException("Missing access token expiration");
        }

        Object id = jwt.getClaims().get("id");
        if (id instanceof Integer userId) {
            return UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of());
        }
        if (id instanceof Long userId && userId >= Integer.MIN_VALUE && userId <= Integer.MAX_VALUE) {
            return UsernamePasswordAuthenticationToken.authenticated(userId.intValue(), null, List.of());
        }
        throw new InvalidBearerTokenException("Invalid access token user ID");
    }
}