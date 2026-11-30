
package com.festivaltap.persistence.connector;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.exception.InvalidTapCommandException;
import com.festival.tap.core.ports.out.TapRegistryPort;
import com.sugarcoatlabs.persistence.exception.DuplicateEntityException;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Connector that adapts the outbound {@link TapRegistryPort} onto a generic
 * {@link StateStoreEngine} ({@code StateStoreEngine<String, TapDto>}).
 *
 * <h2>What Is Connected &amp; Transformed</h2>
 * <ul>
 *   <li><strong>Outbound Port (Consumer Side):</strong> Implements {@link TapRegistryPort}
 *       ({@link #save(TapDto)}, {@link #findById(String)}, {@link #findAll()}, and
 *       {@link #exists(String)}).</li>
 *   <li><strong>Persistence Engine (Provider Side):</strong> Delegates to
 *       {@link StateStoreEngine}{@code <String, TapDto>}, connecting {@code String} tap
 *       identifiers as keys to {@link TapDto} state snapshots as values.</li>
 *   <li><strong>Write &amp; Validation Transformation:</strong> Validates non-null {@link TapDto}
 *       and non-null/non-blank tap IDs, and maps {@link #save(TapDto)} to an atomic insert
 *       ({@link StateStoreEngine#putIfAbsent(Object, Object)}) keyed by {@link TapDto#id()}.</li>
 *   <li><strong>Exception Translation:</strong> Catches {@link DuplicateEntityException} from the
 *       state store and translates it into the port layer's {@link InvalidTapCommandException}.</li>
 * </ul>
 *
 * @see TapRegistryPort
 * @see StateStoreEngine
 * @see TapDto
 * @see InvalidTapCommandException
 */
public final class TapRegistryConnector implements TapRegistryPort {

    private final StateStoreEngine<String, TapDto> stateStore;

    /**
     * Creates a new connector backed by the given {@link StateStoreEngine}.
     *
     * @param stateStore underlying state store engine for {@link TapDto} records
     * @throws NullPointerException if {@code stateStore} is {@code null}
     */
    public TapRegistryConnector(StateStoreEngine<String, TapDto> stateStore) {
        this.stateStore = Objects.requireNonNull(stateStore, "stateStore must not be null");
    }

    /**
     * Registers a new {@link TapDto} atomically if its ID is not already present, translating
     * {@link DuplicateEntityException} into {@link InvalidTapCommandException}.
     *
     * @param tap tap DTO to register
     * @throws IllegalArgumentException if {@code tap} is {@code null}
     * @throws InvalidTapCommandException if a tap with {@code tap.id()} is already registered
     */
    @Override
    public void save(TapDto tap) {
        if (tap == null) {
            throw new IllegalArgumentException("TapDto must not be null");
        }
        try {
            stateStore.putIfAbsent(tap.id(), tap);
        } catch (DuplicateEntityException ex) {
            throw new InvalidTapCommandException("Tap already registered with id: " + tap.id(), ex);
        }
    }

    /**
     * Finds a registered tap by its identifier.
     *
     * @param id tap identifier
     * @return matching {@link TapDto} wrapped in an {@link Optional}, or empty if absent
     * @throws IllegalArgumentException if {@code id} is {@code null} or blank
     */
    @Override
    public Optional<TapDto> findById(String id) {
        validateId(id);
        return stateStore.findById(id);
    }

    /**
     * Returns all currently registered taps.
     *
     * @return list of {@link TapDto} records
     */
    @Override
    public List<TapDto> findAll() {
        return stateStore.findAll();
    }

    /**
     * Checks whether a tap with the given identifier is registered.
     *
     * @param id tap identifier
     * @return {@code true} if present, {@code false} otherwise
     * @throws IllegalArgumentException if {@code id} is {@code null} or blank
     */
    @Override
    public boolean exists(String id) {
        validateId(id);
        return stateStore.exists(id);
    }

    private void validateId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Tap id must not be null or blank");
        }
    }
}
