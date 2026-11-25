package com.example.claimsdesk.quarkus;

import io.vertx.ext.web.Router;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Singleton;

/**
 * Serving the React client (built into {@code META-INF/resources}): a client route such as {@code /claim/5}, any path
 * that is not a file or the API, is answered with {@code index.html}.
 */
@Singleton
class ClientRoutes {

    void indexFallback(@Observes Router router) {
        router
            .get()
            .order(Integer.MIN_VALUE)
            .handler(context -> {
                String path = context.normalizedPath();
                if (!path.startsWith("/api") && !path.contains(".") && !"/".equals(path)) {
                    context.reroute("/index.html");
                } else {
                    context.next();
                }
            });
    }
}
