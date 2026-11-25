package com.example.claimsdesk.quarkus;

import io.vertx.ext.web.Router;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Singleton;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import java.util.List;
import java.util.Map;

/**
 * Serving the React client (built into {@code META-INF/resources}): a client route such as {@code /claim/5}, any path
 * that is not a file, the API or {@code /management}, is answered with {@code index.html}.
 */
@Singleton
class ClientRoutes {

    void indexFallback(@Observes Router router) {
        router
            .get()
            .order(Integer.MIN_VALUE)
            .handler(context -> {
                String path = context.normalizedPath();
                if (!path.startsWith("/api") && !path.startsWith("/management") && !path.contains(".") && !"/".equals(path)) {
                    context.reroute("/index.html");
                } else {
                    context.next();
                }
            });
    }

    /**
     * Temporary, until the client lane removes the call: {@code GET /management/info}, which the client reads on every
     * page load for the development ribbon, with exactly the contract's answer (section 7).
     */
    @Path("/management/info")
    public static class ManagementInfo {

        @GET
        public Map<String, Object> info() {
            return Map.of("display-ribbon-on-profiles", "dev", "activeProfiles", List.of("dev", "api-docs"));
        }
    }
}
