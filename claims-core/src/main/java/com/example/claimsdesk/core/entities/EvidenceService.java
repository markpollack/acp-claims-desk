package com.example.claimsdesk.core.entities;

import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.EvidenceRepository;
import com.example.claimsdesk.core.domain.Evidence;
import java.util.List;
import java.util.Optional;

/** The evidence entity screens: supervisors only. */
public class EvidenceService extends EntityService<Evidence> {

    private final EvidenceRepository evidenceRepository;

    public EvidenceService(Transactions tx, EvidenceRepository evidenceRepository) {
        super(tx, evidenceRepository, "evidence", Evidence::getId);
        this.evidenceRepository = evidenceRepository;
    }

    @Override
    protected List<Evidence> findAllEager() {
        return evidenceRepository.findAllWithEagerRelationships();
    }

    @Override
    protected Optional<Evidence> findOneEager(Long id) {
        return evidenceRepository.findOneWithEagerRelationships(id);
    }

    @Override
    protected void patch(Evidence existing, Evidence patch) {
        updateIfPresent(existing::setKind, patch.getKind());
        updateIfPresent(existing::setFileName, patch.getFileName());
        updateIfPresent(existing::setDescription, patch.getDescription());
        updateIfPresent(existing::setUploadedAt, patch.getUploadedAt());
    }
}
