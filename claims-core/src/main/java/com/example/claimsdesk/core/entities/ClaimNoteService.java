package com.example.claimsdesk.core.entities;

import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.ClaimNoteRepository;
import com.example.claimsdesk.core.domain.ClaimNote;
import java.util.List;
import java.util.Optional;

/** The claimNote entity screens: supervisors only. */
public class ClaimNoteService extends EntityService<ClaimNote> {

    private final ClaimNoteRepository claimNoteRepository;

    public ClaimNoteService(Transactions tx, ClaimNoteRepository claimNoteRepository) {
        super(tx, claimNoteRepository, "claimNote", ClaimNote::getId);
        this.claimNoteRepository = claimNoteRepository;
    }

    @Override
    protected List<ClaimNote> findAllEager() {
        return claimNoteRepository.findAllWithEagerRelationships();
    }

    @Override
    protected Optional<ClaimNote> findOneEager(Long id) {
        return claimNoteRepository.findOneWithEagerRelationships(id);
    }

    @Override
    protected void patch(ClaimNote existing, ClaimNote patch) {
        updateIfPresent(existing::setAuthor, patch.getAuthor());
        updateIfPresent(existing::setKind, patch.getKind());
        updateIfPresent(existing::setBody, patch.getBody());
        updateIfPresent(existing::setCreatedAt, patch.getCreatedAt());
    }
}
