package com.eco.bird.auth.application;

import com.eco.bird.auth.domain.EmailPurpose;

public interface EmailCodeSender {
    void send(String email, EmailPurpose purpose, String code);
}
