package com.example.claimsdesk.micronaut;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Temporary, until the core's unique-key queries that fetch a collection stop setting a row limit
 * ({@code JpaRepository.single} on {@code u.authorities} and {@code conversation.participants}): the
 * {@code EntityManager} handed to the core, whose queries' {@code getResultStream()} reads {@code getResultList()}.
 * Hibernate 6.6 (Micronaut's) puts the row limit of a streamed query into the SQL even when it fetches a collection,
 * which cuts the collection short (bob signs in without {@code ROLE_ADJUSTER}); a list applies it in memory. Spring's
 * Hibernate 7 does not need this.
 */
final class RowLimitInMemory {

    private RowLimitInMemory() {}

    static EntityManager of(EntityManager entityManager) {
        return proxy(EntityManager.class, entityManager, (target, method, args) ->
            method.getName().equals("createQuery") && method.getReturnType() == TypedQuery.class
                ? query((TypedQuery<?>) call(target, method, args))
                : call(target, method, args)
        );
    }

    private static TypedQuery<?> query(TypedQuery<?> query) {
        TypedQuery<?>[] self = new TypedQuery<?>[1];
        self[0] = proxy(TypedQuery.class, query, (target, method, args) -> {
            if (method.getName().equals("getResultStream")) {
                return ((TypedQuery<?>) target).getResultList().stream();
            }
            Object result = call(target, method, args);
            return result == target ? self[0] : result;
        });
        return self[0];
    }

    private interface Call {
        Object invoke(Object target, Method method, Object[] args) throws Throwable;
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, Object target, Call call) {
        InvocationHandler handler = (p, method, args) -> call.invoke(target, method, args);
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler);
    }

    private static Object call(Object target, Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
