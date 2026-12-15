package com.aitaskmanager.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.aitaskmanager.support.IntegrationTestBase;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class FlywaySmokeTest extends IntegrationTestBase {

    @Autowired
    private Flyway flyway;

    @Test
    void flywayAppliesVersionedMigrations() {
        assertThat(flyway.info().current()).isNotNull();
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
    }
}
