package com.example.claimsdesk.core.entities;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.AuthoritiesConstants;
import com.example.claimsdesk.core.Roles;
import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.JpaRepository;
import com.example.claimsdesk.core.error.BadRequestException;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The entity screens' create, read, update and delete for one entity, behind {@code /api/<entities>}: the checks of
 * the request (an id where one is needed, the same id in the path and the body, an entity that exists), who may call
 * it, and the transaction. Each application's endpoint translates HTTP to these calls and back; see the HTTP contract.
 *
 * <p>Only supervisors use these screens, except the claims, which adjusters read too ({@code ClaimService}). Their
 * writes cannot record a decision on a claim: that goes through {@code ClaimDecisionService}.
 *
 * @param <T> the entity
 */
public abstract class EntityService<T> {

    protected final Transactions tx;
    protected final JpaRepository<T, Long> repository;
    private final String entityName;
    private final Function<T, Long> id;

    protected EntityService(Transactions tx, JpaRepository<T, Long> repository, String entityName, Function<T, Long> id) {
        this.tx = tx;
        this.repository = repository;
        this.entityName = entityName;
        this.id = id;
    }

    /** The entity's name in the client's alerts, for example {@code policyHolder}. */
    public String entityName() {
        return entityName;
    }

    /** Who may read: supervisors. */
    protected void mayRead(Actor actor) {
        Roles.require(actor, AuthoritiesConstants.SUPERVISOR);
    }

    /** Who may write: supervisors. */
    protected void mayWrite(Actor actor) {
        Roles.require(actor, AuthoritiesConstants.SUPERVISOR);
    }

    /** Checks made on a write before it is stored, inside its transaction; {@code existing} is null on a create. */
    protected void beforeWrite(T entity, T existing) {}

    /** Copies the fields the patch sets (not null) onto the existing entity. */
    protected abstract void patch(T existing, T patch);

    /** All of them, with their to-one relationships when {@code eagerload}. */
    public List<T> findAll(boolean eagerload, Actor actor) {
        mayRead(actor);
        return tx.read(() -> eagerload ? findAllEager() : repository.findAll());
    }

    protected List<T> findAllEager() {
        return repository.findAll();
    }

    /** One, with its to-one relationships, if it exists. */
    public Optional<T> findOne(Long id, Actor actor) {
        mayRead(actor);
        return tx.read(() -> findOneEager(id));
    }

    protected Optional<T> findOneEager(Long id) {
        return repository.findById(id);
    }

    /**
     * Creates a new one.
     *
     * @throws BadRequestException {@code idexists} if it already has an id
     */
    public T create(T entity, Actor actor) {
        mayWrite(actor);
        if (id.apply(entity) != null) {
            throw new BadRequestException("A new " + entityName + " cannot already have an ID", entityName, "idexists");
        }
        return tx.write(() -> {
            beforeWrite(entity, null);
            return repository.save(entity);
        });
    }

    /**
     * Replaces an existing one.
     *
     * @throws BadRequestException {@code idnull}, {@code idinvalid} (not the path's id) or {@code idnotfound}
     */
    public T update(Long pathId, T entity, Actor actor) {
        mayWrite(actor);
        checkId(pathId, entity);
        return tx.write(() -> {
            T existing = repository.findById(pathId).orElseThrow(this::notFound);
            beforeWrite(entity, existing);
            return repository.save(entity);
        });
    }

    /**
     * Changes the fields the patch sets on an existing one.
     *
     * @throws BadRequestException {@code idnull}, {@code idinvalid} or {@code idnotfound}
     */
    public Optional<T> partialUpdate(Long pathId, T patch, Actor actor) {
        mayWrite(actor);
        checkId(pathId, patch);
        return tx.write(() -> {
            if (!repository.existsById(pathId)) {
                throw notFound();
            }
            return repository
                .findById(pathId)
                .map(existing -> {
                    beforePatch(existing, patch);
                    patch(existing, patch);
                    return existing;
                })
                .map(repository::save);
        });
    }

    /** Checks made on a partial update before the patch is applied, inside its transaction. */
    protected void beforePatch(T existing, T patch) {}

    /** Deletes it; nothing happens if there is none. */
    public void delete(Long id, Actor actor) {
        mayWrite(actor);
        tx.run(() -> repository.deleteById(id));
    }

    private void checkId(Long pathId, T entity) {
        Long bodyId = id.apply(entity);
        if (bodyId == null) {
            throw new BadRequestException("Invalid id", entityName, "idnull");
        }
        if (!bodyId.equals(pathId)) {
            throw new BadRequestException("Invalid ID", entityName, "idinvalid");
        }
    }

    private BadRequestException notFound() {
        return new BadRequestException("Entity not found", entityName, "idnotfound");
    }

    /** Sets the field to the value, if the value is not null. */
    protected static <V> void updateIfPresent(Consumer<V> setter, V value) {
        if (value != null) {
            setter.accept(value);
        }
    }
}
