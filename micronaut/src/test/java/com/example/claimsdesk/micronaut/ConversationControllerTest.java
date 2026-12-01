package com.example.claimsdesk.micronaut;

import static org.assertj.core.api.Assertions.assertThat;

import io.micronaut.runtime.server.EmbeddedServer;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.micronaut.test.support.TestPropertyProvider;
import jakarta.inject.Inject;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The app on Micronaut, end to end on PostgreSQL (in a container) with the sample data: sign-in, the claim access
 * rules, and a conversation with the fake agent CLI standing in for Claude Code.
 */
@MicronautTest(transactional = false)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ConversationControllerTest implements TestPropertyProvider {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.6");

    @Inject
    EmbeddedServer server;

    private final HttpClient http = HttpClient.newHttpClient();

    @Override
    public Map<String, String> getProperties() {
        POSTGRES.start();
        return Map.of(
            "datasources.default.url",
            POSTGRES.getJdbcUrl(),
            "datasources.default.username",
            POSTGRES.getUsername(),
            "datasources.default.password",
            POSTGRES.getPassword()
        );
    }

    @AfterAll
    void stopDatabase() {
        POSTGRES.stop();
    }

    @Test
    void bobsMessageReachesTheAgentAndTheAnswerStreamsBack() throws Exception {
        String bob = token("bob");
        assertThat(send(request(bob, "api/claims/1/conversation").POST(BodyPublishers.noBody())).body()).contains("\"conversationId\"");
        var stream = http.send(request(bob, "api/claims/1/conversation/events").GET().build(), BodyHandlers.ofLines());
        assertThat(stream.statusCode()).isEqualTo(200);
        CompletableFuture<List<String>> events = CompletableFuture.supplyAsync(() -> untilDone(stream.body()));

        var message = request(bob, "api/claims/1/conversation/messages")
            .header("Content-Type", "application/json")
            .POST(BodyPublishers.ofString("{\"text\":\"@agent Is this covered?\"}"));
        assertThat(send(message).statusCode()).isEqualTo(202);

        String received = String.join("\n", events.get(60, TimeUnit.SECONDS));
        assertThat(received)
            .contains("event:open", "event:joined")
            .contains("event:said", "\"login\":\"bob\"", "\"text\":\"@agent Is this covered?\"", "\"toAgent\":true")
            .contains("event:message", "Fake agent in CLM-2026-0001-", "Mode: default.", "Sender: bob.")
            .contains("event:done", "end_turn");

        assertThat(send(request(bob, "api/claims/1/conversation").DELETE()).statusCode()).isEqualTo(204);
    }

    @Test
    void anyoneWhoMaySeeTheClaimStopsTheRunningTurnAndItEndsCancelled() throws Exception {
        String bob = token("bob");
        assertThat(send(request(bob, "api/claims/3/conversation/cancel").POST(BodyPublishers.noBody())).statusCode()).isEqualTo(404);
        assertThat(send(request(bob, "api/claims/3/conversation").POST(BodyPublishers.noBody())).statusCode()).isEqualTo(200);
        var stream = http.send(request(bob, "api/claims/3/conversation/events").GET().build(), BodyHandlers.ofLines());
        var working = new CompletableFuture<Void>();
        CompletableFuture<List<String>> events = CompletableFuture.supplyAsync(() -> untilDone(stream.body(), working));
        var message = request(bob, "api/claims/3/conversation/messages")
            .header("Content-Type", "application/json")
            .POST(BodyPublishers.ofString("{\"text\":\"@agent Work through it slowly\"}"));
        assertThat(send(message).statusCode()).isEqualTo(202);
        working.get(60, TimeUnit.SECONDS);

        var refused = send(request(token("doug"), "api/claims/3/conversation/cancel").POST(BodyPublishers.noBody()));
        assertThat(refused.statusCode()).isEqualTo(403);
        assertThat(send(request(token("alice"), "api/claims/3/conversation/cancel").POST(BodyPublishers.noBody())).statusCode()).isEqualTo(
            202
        );

        String received = String.join("\n", events.get(30, TimeUnit.SECONDS));
        assertThat(received).contains("Working.", "Cancelled.", "event:done", "\"stopReason\":\"cancelled\"");
        assertThat(send(request(bob, "api/claims/3/conversation").DELETE()).statusCode()).isEqualTo(204);
    }

    @Test
    void theClaimsDeskRefusesWhoMayNotSeeTheClaim() throws Exception {
        String doug = token("doug");
        var refused = send(request(doug, "api/claims/1/conversation").POST(BodyPublishers.noBody()));
        assertThat(refused.statusCode()).isEqualTo(403);
        assertThat(refused.body()).isEqualTo("Not your claim");
        assertThat(send(request(doug, "api/claims/1")).statusCode()).isEqualTo(403);
        assertThat(send(HttpRequest.newBuilder(root().resolve("api/claims/1"))).statusCode()).isEqualTo(401);
        assertThat(send(request(token("user"), "api/claims")).statusCode()).isEqualTo(403);
    }

    @Test
    void signInAnswersTheSameTokenAsTheOtherApps() throws Exception {
        var signIn = send(
            HttpRequest.newBuilder(root().resolve("api/authenticate"))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"username\":\"bob\",\"password\":\"wrong\",\"rememberMe\":false}"))
        );
        assertThat(signIn.statusCode()).isEqualTo(401);
        assertThat(signIn.body()).contains("\"detail\":\"Bad credentials\"");
        var account = send(request(token("alice"), "api/account"));
        assertThat(account.statusCode()).isEqualTo(200);
        assertThat(account.body()).contains("\"login\":\"alice\"", "ROLE_SUPERVISOR");
    }

    private URI root() {
        return server.getURI().resolve("/");
    }

    private String token(String login) throws Exception {
        String password = login.equals("user") ? "user" : "password";
        var answer = send(
            HttpRequest.newBuilder(root().resolve("api/authenticate"))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"username\":\"" + login + "\",\"password\":\"" + password + "\",\"rememberMe\":false}"))
        );
        assertThat(answer.statusCode()).isEqualTo(200);
        return answer.headers().firstValue("Authorization").orElseThrow().substring("Bearer ".length());
    }

    private HttpRequest.Builder request(String token, String path) {
        return HttpRequest.newBuilder(root().resolve(path)).header("Authorization", "Bearer " + token);
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return http.send(request.build(), BodyHandlers.ofString());
    }

    /** The stream's lines up to the end of the first turn, its {@code done} event's data included. */
    private static List<String> untilDone(Stream<String> lines) {
        return untilDone(lines, new CompletableFuture<>());
    }

    /** As {@link #untilDone(Stream)}, completing {@code working} once the agent says it is working. */
    private static List<String> untilDone(Stream<String> lines, CompletableFuture<Void> working) {
        List<String> read = new ArrayList<>();
        Iterator<String> it = lines.iterator();
        boolean done = false;
        while (it.hasNext()) {
            String line = it.next().replace("event: ", "event:").replace("data: ", "data:");
            read.add(line);
            if (line.contains("Working.")) {
                working.complete(null);
            }
            if (done && line.startsWith("data:")) {
                break;
            }
            done = done || line.equals("event:done");
        }
        lines.close();
        return read;
    }
}
