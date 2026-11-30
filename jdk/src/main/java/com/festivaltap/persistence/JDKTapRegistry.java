package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.exception.InvalidTapCommandException;
import com.festival.tap.core.ports.out.TapRegistryPort;
import com.sugarcoatlabs.persistence.exception.DuplicateEntityException;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class JDKTapRegistry implements TapRegistryPort {

    private final StateStoreEngine<String, TapDto> store;

    JDKTapRegistry(StateStoreEngine<String, TapDto> store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public void save(TapDto tap) {
        Objects.requireNonNull(tap, "tap must not be null");
        try {
            store.putIfAbsent(tap.id(), tap);
        } catch (DuplicateEntityException ex) {
            throw new InvalidTapCommandException("Tap already exists: " + tap.id(), ex);
        }
    }

    @Override
    public Optional<TapDto> findById(String tapId) {
        Objects.requireNonNull(tapId, "tapId must not be null");
        return store.findById(tapId);
    }

    @Override
    public List<TapDto> findAll() {
        return store.findAll();
    }

    @Override
    public boolean exists(String tapId) {
        Objects.requireNonNull(tapId, "tapId must not be null");
        return store.exists(tapId);
    }
}
