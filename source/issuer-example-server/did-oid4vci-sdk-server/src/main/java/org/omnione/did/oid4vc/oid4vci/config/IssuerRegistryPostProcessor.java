/*
 * Copyright 2026 OmniOne.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.omnione.did.oid4vc.oid4vci.config;

import lombok.extern.slf4j.Slf4j;
import org.omnione.did.oid4vc.formatter.oid4vci.generator.VcFormat;
import org.omnione.did.oid4vc.oid4vci.adapter.Oid4vcIssuer;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.env.Environment;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

import java.beans.Introspector;
import java.util.Set;

/**
 * Automatically registers Oid4vcIssuer and their corresponding VcGenerator beans 
 * by scanning for classes annotated with @VcFormat.
 */
@Slf4j
@Component
public class IssuerRegistryPostProcessor implements BeanDefinitionRegistryPostProcessor, EnvironmentAware {
    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) throws BeansException {
        log.info("IssuerRegistryPostProcessor: Starting dynamic bean registration...");

        // YAML 설정을 직접 바인딩
        IssuerSdkProperties properties = Binder.get(environment)
                .bind("issuer.sdk", IssuerSdkProperties.class)
                .orElse(new IssuerSdkProperties());

        // @VcFormat 어노테이션 클래스 스캔
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(VcFormat.class));

        Set<BeanDefinition> candidates = scanner.findCandidateComponents("org.omnione.did.oid4vc.formatter");

        for (BeanDefinition candidate : candidates) {
            try {
                String className = candidate.getBeanClassName();
                Class<?> clazz = ClassUtils.forName(className, getClass().getClassLoader());
                VcFormat annotation = clazz.getAnnotation(VcFormat.class);
                String format = annotation.value();

                Set<String> identifiers = properties.getIdentifiersByFormat(format);
                if (identifiers == null || identifiers.isEmpty()) {
                    log.debug("No identifiers configured for format: {}. Skipping.", format);
                    continue;
                }

                // Generator 빈 등록 (존재하지 않는 경우)
                String generatorBeanName = Introspector.decapitalize(ClassUtils.getShortName(className));
                if (!registry.containsBeanDefinition(generatorBeanName)) {
                    registry.registerBeanDefinition(generatorBeanName, 
                        BeanDefinitionBuilder.genericBeanDefinition(clazz).getBeanDefinition());
                    log.info("Registered Generator bean: {}", generatorBeanName);
                }

                // Oid4vcIssuer 빈 등록
                String issuerBeanName = format.replaceAll("[^a-zA-Z0-9]", "") + "ProtocolIssuer";
                BeanDefinitionBuilder issuerBuilder = BeanDefinitionBuilder.genericBeanDefinition(Oid4vcIssuer.class);
                issuerBuilder.addConstructorArgReference(generatorBeanName);
                issuerBuilder.addConstructorArgValue(identifiers);

                registry.registerBeanDefinition(issuerBeanName, issuerBuilder.getBeanDefinition());
                log.info("Registered ProtocolIssuer bean: {} for format: {}", issuerBeanName, format);

            } catch (ClassNotFoundException | LinkageError | BeansException e) {
                log.error("Failed to register dynamic beans for: " + candidate.getBeanClassName(), e);
            } catch (RuntimeException e) {
                log.error("Unexpected runtime error during dynamic bean registration for: " + candidate.getBeanClassName(), e);
            }
        }
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
    }
}
