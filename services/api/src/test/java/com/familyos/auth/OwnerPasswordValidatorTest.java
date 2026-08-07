package com.familyos.auth;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class OwnerPasswordValidatorTest {

    @Test
    void blankPasswordFailsStartup() {
        OwnerPasswordValidator validator = new OwnerPasswordValidator("");

        assertThatThrownBy(() -> validator.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FAMILYOS_OWNER_PASSWORD");
    }

    @Test
    void knownWeakPasswordFailsStartup() {
        OwnerPasswordValidator validator = new OwnerPasswordValidator("changeme");

        assertThatThrownBy(() -> validator.run(null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void strongPasswordPasses() {
        OwnerPasswordValidator validator = new OwnerPasswordValidator("a-strong-family-password");

        assertThatCode(() -> validator.run(null)).doesNotThrowAnyException();
    }
}
