package com.eco.bird.auth.domain;

import java.util.Locale;

public enum EmailPurpose {
    REGISTER,
    LOGIN;

    public static EmailPurpose from(String value) {
        try {
            return valueOf(value == null ? "" : value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("验证码用途必须是 REGISTER 或 LOGIN");
        }
    }
}
