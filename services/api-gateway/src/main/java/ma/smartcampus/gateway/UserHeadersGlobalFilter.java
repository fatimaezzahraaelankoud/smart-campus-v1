package ma.smartcampus.gateway;

import ma.smartcampus.common.security.Roles;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Après validation du JWT par Spring Security, transmet l'identité aux services via {@code X-User-Id} et
 * {@code X-User-Role}. Les services re-valident néanmoins le jeton (défense en profondeur) : ces en-têtes
 * servent aux journaux et à la limitation de débit, pas de preuve d'identité.
 */
@Component
public class UserHeadersGlobalFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .map(ctx -> ctx.getAuthentication())
                .filter(auth -> auth instanceof JwtAuthenticationToken)
                .map(auth -> ((JwtAuthenticationToken) auth).getToken())
                .map(jwt -> withUserHeaders(exchange, jwt.getSubject(), jwt.getClaimAsString("role")))
                .defaultIfEmpty(exchange)
                .flatMap(chain::filter);
    }

    private static ServerWebExchange withUserHeaders(ServerWebExchange exchange, String userId, String role) {
        HttpHeaders headers = new HttpHeaders();
        headers.putAll(exchange.getRequest().getHeaders());
        headers.remove(Roles.HEADER_USER_ID);
        headers.remove(Roles.HEADER_USER_ROLE);
        headers.set(Roles.HEADER_USER_ID, userId);
        if (role != null) {
            headers.set(Roles.HEADER_USER_ROLE, role);
        }

        ServerHttpRequest request = new ServerHttpRequestDecorator(exchange.getRequest()) {
            @Override
            public HttpHeaders getHeaders() {
                return HttpHeaders.readOnlyHttpHeaders(headers);
            }
        };
        return exchange.mutate().request(request).build();
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
