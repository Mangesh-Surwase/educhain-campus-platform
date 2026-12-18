package com.educhain.auth.config;

import com.educhain.auth.entity.AllowedDomain;
import com.educhain.auth.entity.PrimaryPortal;
import com.educhain.auth.entity.Role;
import com.educhain.auth.entity.User;
import com.educhain.auth.entity.UserStatus;
import com.educhain.auth.repository.AllowedDomainRepository;
import com.educhain.auth.repository.RoleRepository;
import com.educhain.auth.repository.UserRepository;
import com.educhain.common.core.context.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

/**
 * Syncs configured college email domains and seeds the initial {@code SUPER_ADMIN} from environment variables.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SuperAdminBootstrap implements ApplicationRunner {

    private final AuthProperties properties;
    private final AllowedDomainRepository allowedDomainRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        syncAllowedDomains();
        seedSuperAdminIfConfigured();
    }

    private void syncAllowedDomains() {
        if (properties.getAllowedDomains() == null) {
            return;
        }
        for (String rawDomain : properties.getAllowedDomains()) {
            if (rawDomain == null || rawDomain.isBlank()) {
                continue;
            }
            String normalized = rawDomain.trim().toLowerCase();
            if (!allowedDomainRepository.existsByTenantIdAndDomainIgnoreCaseAndActiveTrue(
                    TenantContext.DEFAULT_TENANT_ID, normalized)) {
                AllowedDomain entry = new AllowedDomain();
                entry.setTenantId(TenantContext.DEFAULT_TENANT_ID);
                entry.setDomain(normalized);
                entry.setPortalScope("ALL");
                entry.setActive(true);
                allowedDomainRepository.save(entry);
            }
        }
    }

    private void seedSuperAdminIfConfigured() {
        AuthProperties.SeedAdmin seed = properties.getSeedAdmin();
        if (seed == null || seed.getEmail() == null || seed.getEmail().isBlank()
                || seed.getPassword() == null || seed.getPassword().isBlank()) {
            return;
        }
        String email = seed.getEmail().trim().toLowerCase();
        if (userRepository.existsByTenantIdAndEmailIgnoreCase(TenantContext.DEFAULT_TENANT_ID, email)) {
            return;
        }

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow(() -> new IllegalStateException("ADMIN role missing"));
        Role superAdminRole = roleRepository.findByName("SUPER_ADMIN")
                .orElseThrow(() -> new IllegalStateException("SUPER_ADMIN role missing"));

        User admin = new User();
        admin.setTenantId(TenantContext.DEFAULT_TENANT_ID);
        admin.setFullName(seed.getFullName());
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(seed.getPassword()));
        admin.setStatus(UserStatus.ACTIVE);
        admin.setPrimaryPortal(PrimaryPortal.ADMIN);
        admin.setEmailVerifiedAt(Instant.now());
        admin.setRoles(Set.of(adminRole, superAdminRole));
        userRepository.save(admin);
        log.info("Seeded initial SUPER_ADMIN account for {}", email);
    }
}
