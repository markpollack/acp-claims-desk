package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.domain.Conversation;
import com.example.claimsdesk.core.entities.ConversationService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/conversations}: the conversation entity screens. The core's {@link ConversationService} decides. */
@RestController
@RequestMapping("/api/conversations")
public class ConversationResource extends EntityResource<Conversation> {

    public ConversationResource(ConversationService service) {
        super(service, "/api/conversations", Conversation::getId);
    }
}
