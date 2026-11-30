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
 * boundary {@link InvalidTapCommandException}.
 */
final class JDKTapRegistry implements TapRegistryPort {

    private final StateStoreEngine<String, TapDto> store;

    JDKTapRegistry(StateStoreEngine<String, TapDto> store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public void save(TapDto tap) {
        if (tap == null) {
            throw new IllegalArgumentException("tap must not be null");
        }
        requireNonBlankId(tap.id(), "tap.id");
        try {
            store.putIfAbsent(tap.id(), tap);
        } catch (DuplicateEntityException ex) {
            throw new InvalidTapCommandException("Tap already exists: " + tap.id(), ex);
        }
    }

    @Override
    public Optional<TapDto> findById(String id) {
        requireNonBlankId(id, "id");
        return store.findById(id);
    }

    @Override
    public List<TapDto> findAll() {
        return List.copyOf(store.findAll());
    }

    @Override
    public boolean exists(String id) {
        requireNonBlankId(id, "id");
        return store.exists(id);
    }

    private static void requireNonBlankId(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
    }
}
