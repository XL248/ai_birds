package com.eco.bird.rbac.application;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Component
public class RbacPermissionVersionStore {
    private final AtomicLong version = new AtomicLong(1);

    public long current() {
        return version.get();
    }

    public long bump() {
        return version.incrementAndGet();
    }
}
