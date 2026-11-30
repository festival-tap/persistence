package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.exception.InvalidTapCommandException;
import com.festival.tap.core.ports.out.TapRegistryPort;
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
 *   <li>{@link #save(TapDto)} &mdash; persists a new {@link TapDto} if absent, throwing
 *       {@link InvalidTapCommandException} on duplicate keys.</li>
 *   <li>{@link #findById(String)} &mdash; retrieves an optional {@link TapDto} by tap ID.</li>
 *   <li>{@link #findAll()} &mdash; returns all registered {@link TapDto} records.</li>
 *   <li>{@link #exists(String)} &mdash; checks whether a tap with the given ID exists.</li>
 * </ol>
 */
final class JDKTapRegistry implements TapRegistryPort {

    private final StateStoreEngine<String, TapDto> store;

    /**
     * Creates a tap registry adapter backed by the given state store engine.
     *
     * @param store state store engine keyed by tap ID for {@link TapDto} values; must not be null
     * @throws NullPointerException if {@code store} is {@code null}
     */
    JDKTapRegistry(StateStoreEngine<String, TapDto> store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    /**
     * Saves a new {@link TapDto} in the underlying store if no entry with {@code tap.id()}
     * already exists.
     *
     * @param tap tap DTO to persist; must not be null
     * @throws NullPointerException if {@code tap} is {@code null}
     * @throws InvalidTapCommandException if a tap with {@code tap.id()} already exists
     */
    @Override
    public void save(TapDto tap) {
        Objects.requireNonNull(tap, "tap must not be null");
        try {
            store.putIfAbsent(tap.id(), tap);
        } catch (DuplicateEntityException ex) {
            throw new InvalidTapCommandException("Tap already exists: " + tap.id(), ex);
        }
    }

    /**
     * Finds a {@link TapDto} by its unique tap identifier.
     *
     * @param tapId identifier of the tap; must not be null
     * @return an {@link Optional} containing the matching {@link TapDto}, or empty if not found
     * @throws NullPointerException if {@code tapId} is {@code null}
     */
    @Override
    public Optional<TapDto> findById(String tapId) {
        Objects.requireNonNull(tapId, "tapId must not be null");
        return store.findById(tapId);
    }

    /**
     * Returns all {@link TapDto} entries currently present in the store.
     *
     * @return list of all stored {@link TapDto} records
     */
    @Override
    public List<TapDto> findAll() {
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
