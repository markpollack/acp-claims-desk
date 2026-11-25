package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.conversation.ChatService;
import com.example.claimsdesk.core.conversation.PermissionDesk.StaleAnswerException;
import com.example.claimsdesk.core.error.ForbiddenException;
import com.example.claimsdesk.core.error.NotFoundException;
import com.example.claimsdesk.security.Actors;
import com.example.claimsdesk.web.sse.SseStream;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Chat with the agent about a claim. Open (or join) the claim's conversation, read its server-sent event stream, post
 * messages, and answer the agent's permission requests; the agent's answer arrives on the stream. The person acting is
 * always the authenticated principal. Answering an approval request records the decision through the claims service:
 * 403 if the person may not answer it, 400 with the service's reason if it refuses the amount; either way the request
 * stays pending. The core's {@link ChatService} decides everything; this translates HTTP.
 */
@RestController
@RequestMapping("/api/claims/{claimId}/conversation")
public class ClaimChatResource {

    /** A message. It goes to the agent if its text mentions {@code @agent}; otherwise to the people only. */
    public record NewMessage(@NotBlank @Size(max = 4000) String text) {}

    public record Answer(@NotNull Boolean allow) {}

    private final ChatService chatService;

    public ClaimChatResource(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public Map<String, Object> open(@PathVariable Long claimId, Authentication authentication) {
        var conversation = chatService.open(claimId, Actors.of(authentication));
        return Map.of("conversationId", conversation.conversationId());
    }

    @GetMapping(path = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(@PathVariable Long claimId, Authentication authentication) {
        var actor = Actors.of(authentication);
        return SseStream.open(stream -> chatService.stream(claimId, actor, stream));
    }

    @PostMapping("/messages")
    public ResponseEntity<Void> send(@PathVariable Long claimId, @Valid @RequestBody NewMessage message, Authentication authentication) {
        chatService.send(claimId, Actors.of(authentication), message.text());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/permissions/{requestId}")
    public ResponseEntity<Void> answer(
        @PathVariable Long claimId,
        @PathVariable String requestId,
        @Valid @RequestBody Answer answer,
        Authentication authentication
    ) {
        chatService.answer(claimId, requestId, answer.allow(), Actors.of(authentication));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> close(@PathVariable Long claimId, Authentication authentication) {
        chatService.close(claimId, Actors.of(authentication));
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<Void> notFound() {
        return ResponseEntity.notFound().build();
    }

    @ExceptionHandler(ForbiddenException.class)
    ResponseEntity<String> forbidden(ForbiddenException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<String> refused(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }

    @ExceptionHandler(StaleAnswerException.class)
    ResponseEntity<Void> stale() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
