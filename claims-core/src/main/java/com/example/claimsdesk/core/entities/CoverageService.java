package com.example.claimsdesk.core.entities;

import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.CoverageRepository;
import com.example.claimsdesk.core.domain.Coverage;
import java.util.List;
import java.util.Optional;

/** The coverage entity screens: supervisors only. */
public class CoverageService extends EntityService<Coverage> {

    private final CoverageRepository coverageRepository;

    public CoverageService(Transactions tx, CoverageRepository coverageRepository) {
        super(tx, coverageRepository, "coverage", Coverage::getId);
        this.coverageRepository = coverageRepository;
    }

    @Override
    protected List<Coverage> findAllEager() {
        return coverageRepository.findAllWithEagerRelationships();
    }

    @Override
    protected Optional<Coverage> findOneEager(Long id) {
        return coverageRepository.findOneWithEagerRelationships(id);
    }

    @Override
    protected void patch(Coverage existing, Coverage patch) {
        updateIfPresent(existing::setPeril, patch.getPeril());
        updateIfPresent(existing::setCoverageLimit, patch.getCoverageLimit());
    }
}
