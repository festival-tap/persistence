package com.festivaltap.persistence;

import com.festivaltap.core.exception.InvalidTapCommandException;
import com.festivaltap.core.model.Tap;
import com.festivaltap.core.ports.out.TapRegistryPort;
import com.sugarcoatlabs.persistence.exception.DuplicateEntityException;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Package-private {@link TapRegistryPort} adapter delegating tap registration and lookup
 * operations to a {@link StateStoreEngine} and translating duplicate-entity errors into
 * {@link InvalidTapCommandException}.
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #save(Tap)} &mdash; persists a new {@link Tap} if absent, throwing
 *       {@link InvalidTapCommandException} on duplicate keys.</li>
 *   <li>{@link #findById(String)} &mdash; retrieves an optional {@link Tap} by tap ID.</li>
 *   <li>{@link #findAll()} &mdash; returns all registered {@link Tap} records.</li>
 *   <li>{@link #exists(String)} &mdash; checks whether a tap with the given ID exists.</li>
 * </ol>
 */
final class JDKTapRegistry implements TapRegistryPort {

    private final StateStoreEngine<String, Tap> store;

    /**
     * Creates a tap registry adapter backed by the given state store engine.
     *
     * @param store state store engine keyed by tap ID for {@link Tap} values; must not be null
     * @throws NullPointerException if {@code store} is {@code null}
     */
    JDKTapRegistry(StateStoreEngine<String, Tap> store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    /**
     * Saves a new {@link Tap} in the underlying store if no entry with {@code tap.id()}
     * already exists.
     *
     * @param tap tap entity to persist; must not be null
     * @throws NullPointerException if {@code tap} is {@code null}
     * @throws InvalidTapCommandException if a tap with {@code tap.id()} already exists
     */
    @Override
    public void save(Tap tap) {
        Objects.requireNonNull(tap, "tap must not be null");
        try {
            store.putIfAbsent(tap.id(), tap);
        } catch (DuplicateEntityException ex) {
            throw new InvalidTapCommandException("Tap already exists: " + tap.id(), ex);
        }
    }

    /**
     * Finds a {@link Tap} by its unique tap identifier.
     *
     * @param tapId identifier of the tap; must not be null
     * @return an {@link Optional} containing the matching {@link Tap}, or empty if not found
     * @throws NullPointerException if {@code tapId} is {@code null}
     */
    @Override
    public Optional<Tap> findById(String tapId) {
        Objects.requireNonNull(tapId, "tapId must not be null");
        return store.findById(tapId);
    }

    /**
     * Returns all {@link Tap} entries currently present in the store.
     *
     * @return list of all stored {@link Tap} records
     */
    @Override
    public List<Tap> findAll() {
        return store.findAll();
    }

    /**
     * Checks whether a tap with the given identifier exists in the store.
     *
     * @param tapId identifier of the tap; must not be null
     * @return {@code true} if a tap with {@code tapId} exists, {@code false} otherwise
     * @throws NullPointerException if {@code tapId} is {@code null}
     */
    @Override
    public boolean exists(String tapId) {
        Objects.requireNonNull(tapId, "tapId must not be null");
        return store.exists(tapId);
    }
}
