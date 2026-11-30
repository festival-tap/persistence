package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.exception.InvalidTapCommandException;
import com.festival.tap.core.ports.out.TapRegistryPort;
import com.sugarcoatlabs.persistence.Jdk;
import com.sugarcoatlabs.persistence.PersistenceEngines;
import com.sugarcoatlabs.persistence.exception.DuplicateEntityException;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class JDKTapRegistry implements TapRegistryPort {

    private final StateStoreEngine<String, TapDto> stateStore;

    public JDKTapRegistry() {
        this(PersistenceEngines.using(Jdk.inMemory()).stateStore());
    }

    public JDKTapRegistry(StateStoreEngine<String, TapDto> stateStore) {
        this.stateStore = Objects.requireNonNull(stateStore, "stateStore must not be null");
    }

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

    @Override
    public Optional<TapDto> findById(String id) {
        validateId(id);
        return stateStore.findById(id);
    }

    @Override
    public List<TapDto> findAll() {
        return stateStore.findAll();
    }

    @Override
    public boolean exists(String id) {
        validateId(id);
        return stateStore.exists(id);
    }

    private static void validateId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Tap id must not be null or blank");
        }
    }
}
