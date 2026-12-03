package com.classos.platform.provisioning;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("!migrate-platform")
@EnableConfigurationProperties(ProvisioningProperties.class)
class ProvisioningConfig {
}
