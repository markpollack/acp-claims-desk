package com.example.claimsdesk.micronaut;

import static org.assertj.core.api.Assertions.assertThat;

import io.micronaut.runtime.server.EmbeddedServer;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The chat contract on Micronaut, with the fake agent CLI standing in for Claude Code. */
@MicronautTest
class ChatControllerTest {

    @Inject
    EmbeddedServer server;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void bobsMessageReachesTheAgentAndTheAnswerStreamsBack() throws Exception {
        assertThat(http.send(request("bob", "").POST(BodyPublishers.noBody()).build(), BodyHandlers.ofString()).statusCode()).isEqualTo(
            200
        );
        var stream = http.send(request("bob", "/events").GET().build(), BodyHandlers.ofLines());
        assertThat(stream.statusCode()).isEqualTo(200);
        CompletableFuture<List<String>> events = CompletableFuture.supplyAsync(() -> untilDone(stream.body()));

        var message = request("bob", "/messages")
            .header("Content-Type", "application/json")
            .POST(BodyPublishers.ofString("{\"text\":\"Is this covered?\"}"))
            .build();
        assertThat(http.send(message, BodyHandlers.ofString()).statusCode()).isEqualTo(202);

        String received = String.join("\n", events.get(30, TimeUnit.SECONDS));
        assertThat(received)
            .contains("event:said", "\"login\":\"bob\"", "\"text\":\"Is this covered?\"")
            .contains("event:message", "Fake agent in CLM-2026-0001-")
            .contains("claim.md", "homeguard-policy-wording.md", "policy-schedule.md")
            .contains("Mode: default.", "Sender: bob.")
            .contains("event:done", "end_turn");

        assertThat(http.send(request("bob", "").DELETE().build(), BodyHandlers.ofString()).statusCode()).isEqualTo(204);
    }

    @Test
    void anotherAdjusterCannotOpenBobsClaimsConversation() throws Exception {
        assertThat(http.send(request("doug", "").POST(BodyPublishers.noBody()).build(), BodyHandlers.ofString()).statusCode()).isEqualTo(
            403
        );
        assertThat(
            http.send(HttpRequest.newBuilder(conversation()).POST(BodyPublishers.noBody()).build(), BodyHandlers.ofString()).statusCode()
        ).isEqualTo(401);
    }

    private URI conversation() {
        return server.getURI().resolve("/api/claims/1/conversation");
    }

    private HttpRequest.Builder request(String login, String path) {
        String credentials = Base64.getEncoder().encodeToString((login + ":password").getBytes(StandardCharsets.UTF_8));
        return HttpRequest.newBuilder(URI.create(conversation() + path)).header("Authorization", "Basic " + credentials);
    }

    /** The stream's lines up to the end of the first turn, its {@code done} event's data included. */
    private static List<String> untilDone(Stream<String> lines) {
        List<String> read = new ArrayList<>();
        Iterator<String> it = lines.iterator();
        boolean done = false;
        while (it.hasNext()) {
            String line = it.next().replace("event: ", "event:").replace("data: ", "data:");
            read.add(line);
            if (done && line.startsWith("data:")) {
                break;
            }
            done = done || line.equals("event:done");
        }
        lines.close();
        return read;
    }
}
