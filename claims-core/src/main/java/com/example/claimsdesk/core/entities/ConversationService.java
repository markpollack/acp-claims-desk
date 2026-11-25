package com.example.claimsdesk.core.entities;

import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.ConversationRepository;
import com.example.claimsdesk.core.domain.Conversation;
import java.util.List;
import java.util.Optional;

/** The conversation entity screens: supervisors only. */
public class ConversationService extends EntityService<Conversation> {

    private final ConversationRepository conversationRepository;

    public ConversationService(Transactions tx, ConversationRepository conversationRepository) {
        super(tx, conversationRepository, "conversation", Conversation::getId);
        this.conversationRepository = conversationRepository;
    }

    @Override
    protected List<Conversation> findAllEager() {
        return conversationRepository.findAllWithEagerRelationships();
    }

    @Override
    protected Optional<Conversation> findOneEager(Long id) {
        return conversationRepository.findOneWithEagerRelationships(id);
    }

    @Override
    protected void patch(Conversation existing, Conversation patch) {
        updateIfPresent(existing::setAcpSessionId, patch.getAcpSessionId());
        updateIfPresent(existing::setWorkingDirectory, patch.getWorkingDirectory());
        updateIfPresent(existing::setCreatedAt, patch.getCreatedAt());
    }
}
