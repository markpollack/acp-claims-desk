package com.example.claimsdesk.service;

import com.example.claimsdesk.domain.Conversation;
import com.example.claimsdesk.repository.ConversationRepository;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.example.claimsdesk.domain.Conversation}.
 */
@Service
@Transactional
public class ConversationService {

    private static final Logger LOG = LoggerFactory.getLogger(ConversationService.class);

    private final ConversationRepository conversationRepository;

    public ConversationService(ConversationRepository conversationRepository) {
        this.conversationRepository = conversationRepository;
    }

    /**
     * Save a conversation.
     *
     * @param conversation the entity to save.
     * @return the persisted entity.
     */
    public Conversation save(Conversation conversation) {
        LOG.debug("Request to save Conversation : {}", conversation);
        return conversationRepository.save(conversation);
    }

    /**
     * Update a conversation.
     *
     * @param conversation the entity to save.
     * @return the persisted entity.
     */
    public Conversation update(Conversation conversation) {
        LOG.debug("Request to update Conversation : {}", conversation);
        return conversationRepository.save(conversation);
    }

    /**
     * Partially update a conversation.
     *
     * @param conversation the entity to update partially.
     * @return the persisted entity.
     */
    public Optional<Conversation> partialUpdate(Conversation conversation) {
        LOG.debug("Request to partially update Conversation : {}", conversation);

        return conversationRepository
            .findById(conversation.getId())
            .map(existingConversation -> {
                updateIfPresent(existingConversation::setAcpSessionId, conversation.getAcpSessionId());
                updateIfPresent(existingConversation::setWorkingDirectory, conversation.getWorkingDirectory());
                updateIfPresent(existingConversation::setCreatedAt, conversation.getCreatedAt());

                return existingConversation;
            })
            .map(conversationRepository::save);
    }

    /**
     * Get all the conversations.
     *
     * @return the list of entities.
     */
    @Transactional(readOnly = true)
    public List<Conversation> findAll() {
        LOG.debug("Request to get all Conversations");
        return conversationRepository.findAll();
    }

    /**
     * Get all the conversations with eager load of many-to-many relationships.
     *
     * @return the list of entities.
     */
    public List<Conversation> findAllWithEagerRelationships() {
        return conversationRepository.findAllWithEagerRelationships();
    }

    /**
     * Get one conversation by id.
     *
     * @param id the id of the entity.
     * @return the entity.
     */
    @Transactional(readOnly = true)
    public Optional<Conversation> findOne(Long id) {
        LOG.debug("Request to get Conversation : {}", id);
        return conversationRepository.findOneWithEagerRelationships(id);
    }

    /**
     * Delete the conversation by id.
     *
     * @param id the id of the entity.
     */
    public void delete(Long id) {
        LOG.debug("Request to delete Conversation : {}", id);
        conversationRepository.deleteById(id);
    }

    private <T> void updateIfPresent(Consumer<T> setter, T value) {
        if (value != null) {
            setter.accept(value);
        }
    }
}
