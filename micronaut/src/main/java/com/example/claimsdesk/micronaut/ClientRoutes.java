package com.example.claimsdesk.micronaut;

import io.micronaut.context.annotation.Value;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.server.types.files.SystemFile;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * The built client ({@code ./npmw run webapp:build}), served as it is: a file if there is one, otherwise
 * {@code index.html}, so the client's own routes (for example {@code /claim/5}) load the client. {@code /api/**},
 * {@code /management/**} and {@code /v3/api-docs/**} are never the client.
 */
@Controller
class ClientRoutes {

    private final Path client;

    ClientRoutes(@Value("${claims-desk.client}") String client) {
        this.client = Path.of(client).toAbsolutePath().normalize();
    }

    /**
     * Temporary, until the client stops asking for it (step 11's client lane): the one {@code /management} answer the
     * client reads on every page load, exactly as the HTTP contract gives it.
     */
    @Get("/management/info")
    Map<String, Object> info() {
        return Map.of("display-ribbon-on-profiles", "dev", "activeProfiles", new String[] { "dev", "api-docs" });
    }

    @Get(uris = { "/", "/{+path}" })
    HttpResponse<?> serve(HttpRequest<?> request, @Nullable String path) {
        String p = path == null ? "" : path;
        if (p.startsWith("api/") || p.startsWith("management/") || p.startsWith("v3/api-docs")) {
            return Problems.problem(request, HttpStatus.NOT_FOUND, "Not Found", "404 NOT_FOUND", Map.of());
        }
        Path file = client.resolve(p).normalize();
        if (!file.startsWith(client) || !Files.isRegularFile(file)) {
            file = client.resolve("index.html");
        }
        return HttpResponse.ok(new SystemFile(new File(file.toString())));
    }
}
