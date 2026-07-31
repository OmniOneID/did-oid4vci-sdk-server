/*
 * Copyright 2026 OmniOne.
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
package com.example.did.oid4vc.issuer.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration
@EnableJpaAuditing
@Profile("!local")
public class JpaAuditingConfig {
}
