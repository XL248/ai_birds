package com.eco.bird.auth.application;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthChallengeStoreTest {
    private final AuthChallengeStore store = new AuthChallengeStore();

    @Test
    void captchaAndEmailCodesAreOneTime() {
        store.saveCaptcha("challenge", "client", "LOGIN", "hash", Duration.ofMinutes(2));
        assertTrue(store.consumeCaptcha("challenge", "client", "LOGIN", "hash"));
        assertFalse(store.consumeCaptcha("challenge", "client", "LOGIN", "hash"));

        store.saveEmailCode("mail:REGISTER", "code-hash", Duration.ofMinutes(5));
        assertTrue(store.consumeEmailCode("mail:REGISTER", "code-hash"));
        assertFalse(store.consumeEmailCode("mail:REGISTER", "code-hash"));
    }

    @Test
    void emailSendCooldownIsEnforced() {
        assertTrue(store.reserveEmailSend("mail:LOGIN", Duration.ofSeconds(60)));
        assertFalse(store.reserveEmailSend("mail:LOGIN", Duration.ofSeconds(60)));
    }
}
