package com.familyos.auth;

import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Fails fast at startup when the owner password is missing or a known weak
 * default. The previous `changeme` fallback allowed a publicly reachable
 * deployment to run with a guessable password.
 */
@Component
public class OwnerPasswordValidator implements ApplicationRunner {

    private static final Set<String> WEAK_PASSWORDS = Set.of("changeme", "password", "123456");

    private final String ownerPassword;

    public OwnerPasswordValidator(@Value("${familyos.owner-password}") String ownerPassword) {
        this.ownerPassword = ownerPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (ownerPassword == null || ownerPassword.isBlank() || WEAK_PASSWORDS.contains(ownerPassword)) {
            throw new IllegalStateException(
                    "familyos.owner-password 未配置或过于简单，请通过环境变量 FAMILYOS_OWNER_PASSWORD 设置强密码后重启");
        }
    }
}
