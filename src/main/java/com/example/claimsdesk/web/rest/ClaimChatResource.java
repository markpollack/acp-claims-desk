package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.agent.ClaimsMeta.Actor;
import com.example.claimsdesk.service.ChatService;
import com.example.claimsdesk.service.ChatService.ConversationBusyException;
import com.example.claimsdesk.service.ChatService.NoConversationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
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
 * Chat with the agent about a claim. Open the conversation, read its server-sent event stream, and post messages to
 * it; the agent's answer arrives on the stream. The person acting is always the authenticated principal.
 */
@RestController
@RequestMapping("/api/claims/{claimId}/conversation")
public class ClaimChatResource {

    public record NewMessage(@NotBlank @Size(max = 4000) String text) {}

    private final ChatService chatService;

    public ClaimChatResource(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public Map<String, Object> open(@PathVariable Long claimId, Authentication authentication) {
        var conversation = chatService.open(claimId, actor(authentication));
        return Map.of("conversationId", conversation.conversationId());
    }

    @GetMapping(path = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(@PathVariable Long claimId, Authentication authentication) {
        return chatService.stream(claimId, actor(authentication));
    }

    @PostMapping("/messages")
    public ResponseEntity<Void> send(@PathVariable Long claimId, @Valid @RequestBody NewMessage message, Authentication authentication) {
        chatService.send(claimId, actor(authentication), message.text());
        return ResponseEntity.accepted().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> close(@PathVariable Long claimId, Authentication authentication) {
        chatService.close(claimId, actor(authentication));
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(NoConversationException.class)
    ResponseEntity<Void> notFound() {
        return ResponseEntity.notFound().build();
    }

    @ExceptionHandler(ConversationBusyException.class)
    ResponseEntity<Void> busy() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    /** The person acting, from the server's authenticated principal, with their roles; nothing the browser sends is used. */
    private static Actor actor(Authentication authentication) {
        return new Actor(
            authentication.getName(),
            authentication
                .getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .sorted()
                .toList()
        );
    }
}
