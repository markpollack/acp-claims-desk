package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.Page;
import com.example.claimsdesk.core.PageRequest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.metamodel.EntityType;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Data access for one entity, on plain {@link EntityManager}: what the core's services need, and the familiar names
 * ({@code save}, {@code findById}, {@code saveAndFlush}...) so tests read the same in every application. The
 * {@code EntityManager} is the application's own, bound to its current transaction; the caller runs each call inside
 * one ({@link com.example.claimsdesk.core.Transactions}).
 */
public abstract class JpaRepository<T, ID> {

    protected final EntityManager em;
    private final Class<T> type;

    protected JpaRepository(EntityManager em, Class<T> type) {
        this.em = em;
        this.type = type;
    }

    public Optional<T> findById(ID id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(type, id));
    }

    public boolean existsById(ID id) {
        return findById(id).isPresent();
    }

    /** All of them, in id order. */
    public List<T> findAll() {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<T> query = cb.createQuery(type);
        Root<T> root = query.from(type);
        return em.createQuery(query.select(root).orderBy(cb.asc(idPath(root)))).getResultList();
    }

    public Page<T> findAll(PageRequest request) {
        return page(request, (cb, root) -> null);
    }

    public long count() {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> count = cb.createQuery(Long.class);
        count.select(cb.count(count.from(type)));
        return em.createQuery(count).getSingleResult();
    }

    /** Inserts a new entity, or merges a detached one, and returns the managed entity. */
    public T save(T entity) {
        if (isNew(entity)) {
            em.persist(entity);
            return entity;
        }
        return em.merge(entity);
    }

    public T saveAndFlush(T entity) {
        T saved = save(entity);
        em.flush();
        return saved;
    }

    public void delete(T entity) {
        if (isNew(entity)) {
            return;
        }
        if (em.contains(entity)) {
            em.remove(entity);
            return;
        }
        findById(idOf(entity)).ifPresent(em::remove);
    }

    /** Deletes the entity with this id; nothing happens if there is none. */
    public void deleteById(ID id) {
        findById(id).ifPresent(em::remove);
    }

    public void deleteAll() {
        findAll().forEach(em::remove);
    }

    public void flush() {
        em.flush();
    }

    public T getReferenceById(ID id) {
        return em.getReference(type, id);
    }

    private Path<?> idPath(Root<T> root) {
        EntityType<T> entity = em.getMetamodel().entity(type);
        return root.get(entity.getId(entity.getIdType().getJavaType()));
    }

    @SuppressWarnings("unchecked")
    protected ID idOf(T entity) {
        return (ID) em.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(entity);
    }

    /** Whether the entity has not been stored yet: by default, it has no id. */
    protected boolean isNew(T entity) {
        return idOf(entity) == null;
    }

    protected Optional<T> single(TypedQuery<T> query) {
        return query.setMaxResults(1).getResultStream().findFirst();
    }

    /** Entities matching the condition ({@code null}: all). */
    protected TypedQuery<T> query(BiFunction<CriteriaBuilder, Root<T>, Predicate> where) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<T> query = cb.createQuery(type);
        Root<T> root = query.from(type);
        Predicate predicate = where.apply(cb, root);
        if (predicate != null) {
            query.where(predicate);
        }
        return em.createQuery(query.select(root));
    }

    /**
     * One page of the entities matching the condition, in the requested order.
     *
     * @throws IllegalArgumentException if a sort key is not an attribute of the entity
     */
    protected Page<T> page(PageRequest request, BiFunction<CriteriaBuilder, Root<T>, Predicate> where) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<T> query = cb.createQuery(type);
        Root<T> root = query.from(type);
        Predicate predicate = where.apply(cb, root);
        if (predicate != null) {
            query.where(predicate);
        }
        List<Order> order = request
            .sort()
            .stream()
            .map(o -> {
                Path<?> path = root;
                for (String part : o.property().split("\\.")) {
                    path = path.get(part);
                }
                return o.ascending() ? cb.asc(path) : cb.desc(path);
            })
            .toList();
        query.select(root).orderBy(order);
        List<T> content = em
            .createQuery(query)
            .setFirstResult(request.page() * request.size())
            .setMaxResults(request.size())
            .getResultList();

        CriteriaQuery<Long> count = cb.createQuery(Long.class);
        Root<T> countRoot = count.from(type);
        Predicate countPredicate = where.apply(cb, countRoot);
        if (countPredicate != null) {
            count.where(countPredicate);
        }
        long total = em.createQuery(count.select(cb.count(countRoot))).getSingleResult();
        return new Page<>(content, total, request);
    }
}
