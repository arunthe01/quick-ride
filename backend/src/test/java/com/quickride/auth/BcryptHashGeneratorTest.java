package com.quickride.auth;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class BcryptHashGeneratorTest {
    @Test
    void printDemoHash() {
        System.out.println("HASH=" + new BCryptPasswordEncoder().encode("demo123"));
    }
}
