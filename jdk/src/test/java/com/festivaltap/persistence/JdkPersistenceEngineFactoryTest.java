package com.festivaltap.persistence;

/**
 * Pure-JDK contract test realization backed by {@link PersistenceEngineFactory#jdk()}.
 */
class JdkPersistenceEngineFactoryTest extends AbstractPersistenceEngineFactoryTest {

    @Override
    protected PersistenceEngineFactory createFactory() {
        return PersistenceEngineFactory.jdk();
    }
}