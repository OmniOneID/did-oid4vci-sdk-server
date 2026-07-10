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

package org.omnione.did.oid4vc.authorization.authorization.config;

import org.omnione.did.oid4vc.authorization.authorization.config.Oid4vcAuthServerProperties;
import org.omnione.did.oid4vc.authorization.authorization.oid4vci.AuthorizationDetailsService;
import org.omnione.did.oid4vc.authorization.authorization.oid4vci.CustomTokenResponseHandler;
import org.omnione.did.oid4vc.authorization.authorization.oid4vci.credentialidentifier.api.IssuerFeign;
import org.omnione.did.oid4vc.authorization.authorization.oid4vci.credentialidentifier.service.CredentialIdentifierFeignService;
import org.omnione.did.oid4vc.authorization.authorization.oid4vci.preauthorized.grant.PreAuthorizedCodeGrantAuthenticationConverter;
import org.omnione.did.oid4vc.authorization.authorization.oid4vci.preauthorized.grant.PreAuthorizedCodeGrantAuthenticationProvider;
import org.omnione.did.oid4vc.authorization.authorization.oid4vci.preauthorized.grant.PreAuthorizedCodeGrantAuthenticationToken;
import org.omnione.did.oid4vc.authorization.authorization.oid4vci.preauthorized.service.PreAuthorizationService;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.authorization.InMemoryOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configurers.OAuth2AuthorizationServerConfigurer;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.JwtGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@AutoConfiguration // @Configuration 대신 사용
@EnableWebSecurity
@EnableConfigurationProperties(Oid4vcAuthServerProperties.class)
@EnableFeignClients(clients = {IssuerFeign.class})
@ComponentScan(basePackages = "org.omnione.did.oid4vc.authorization.authorization")
@Slf4j
public class Oid4vcAuthServerAutoConfiguration {

    private static final KeyPair rsaKeyPair = generateRsaKey();

    @Bean
    @Order(1)
    @ConditionalOnMissingBean(name = "authorizationServerSecurityFilterChain")
    public SecurityFilterChain authorizationServerSecurityFilterChain(
            HttpSecurity http,
            RegisteredClientRepository registeredClientRepository,
            PreAuthorizedCodeGrantAuthenticationProvider preAuthorizedCodeGrantAuthenticationProvider,
            CustomTokenResponseHandler customTokenResponseHandler,
            Oid4vcAuthServerProperties properties) throws Exception {

        OAuth2AuthorizationServerConfigurer authorizationServerConfigurer =
                new OAuth2AuthorizationServerConfigurer();

        RequestMatcher endpointsMatcher = authorizationServerConfigurer.getEndpointsMatcher();

        authorizationServerConfigurer.oidc(Customizer.withDefaults());

        authorizationServerConfigurer
                .authorizationServerMetadataEndpoint(metadataEndpoint ->
                        metadataEndpoint.authorizationServerMetadataCustomizer(metadata -> {
                            metadata.claim("token_endpoint_auth_methods_supported", List.of("none", "urn:ietf:params:oauth:client-assertion-type:jwt-client-attestation"));
                            metadata.claim("grant_types_supported", List.of("authorization_code", "refresh_token", "urn:ietf:params:oauth:grant-type:pre-authorized_code"));
                        })
                )
                .clientAuthentication(clientAuthentication ->
                        clientAuthentication
                                .authenticationConverter(request -> {
                                    String clientId = request.getParameter("client_id");
                                    String clientAssertionType = request.getParameter("client_assertion_type");
                                    String androidClientId = properties.getClients().getAndroid().getClientId();
                                    String androidOpenidClientId = properties.getClients().getAndroidOpenid().getClientId();
                                    String iosClientId = properties.getClients().getIos().getClientId();
                                    String iosOpenidClientId = properties.getClients().getIosOpenid().getClientId();

                                    if (isPreAuthorizedCodeTokenRequest(request)
                                            && !StringUtils.hasText(clientId)
                                            && !StringUtils.hasText(request.getHeader(HttpHeaders.AUTHORIZATION))) {
                                        clientId = resolveDefaultNoneClientId(properties, registeredClientRepository);
                                        if (StringUtils.hasText(clientId)) {
                                            return new OAuth2ClientAuthenticationToken(clientId, ClientAuthenticationMethod.NONE, null, null);
                                        }
                                    }

                                    if ("urn:ietf:params:oauth:client-assertion-type:jwt-client-attestation".equals(clientAssertionType)) {
                                        if (!StringUtils.hasText(clientId)) {
                                            clientId = androidClientId;
                                        }
                                        return new OAuth2ClientAuthenticationToken(clientId, ClientAuthenticationMethod.NONE, null, null);
                                    }

                                    if (androidClientId != null && androidClientId.equals(clientId)
                                            || androidOpenidClientId != null && androidOpenidClientId.equals(clientId)
                                            || iosClientId != null && iosClientId.equals(clientId)
                                            || iosOpenidClientId != null && iosOpenidClientId.equals(clientId)) {
                                        return new OAuth2ClientAuthenticationToken(clientId, ClientAuthenticationMethod.NONE, null, null);
                                    }
                                    return null;
                                })
                                .authenticationProvider(new AuthenticationProvider() {
                                    @Override
                                    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
                                        OAuth2ClientAuthenticationToken clientAuth = (OAuth2ClientAuthenticationToken) authentication;
                                        if (ClientAuthenticationMethod.NONE.equals(clientAuth.getClientAuthenticationMethod())) {
                                            String clientId = clientAuth.getPrincipal().toString();
                                            String androidClientId = properties.getClients().getAndroid().getClientId();
                                            String androidOpenidClientId = properties.getClients().getAndroidOpenid().getClientId();
                                            String iosClientId = properties.getClients().getIos().getClientId();
                                            String iosOpenidClientId = properties.getClients().getIosOpenid().getClientId();

                                            if (androidClientId != null && androidClientId.equals(clientId)
                                                    || androidOpenidClientId != null && androidOpenidClientId.equals(clientId)
                                                    || iosClientId != null && iosClientId.equals(clientId)
                                                    || iosOpenidClientId != null && iosOpenidClientId.equals(clientId)) {
                                                RegisteredClient registeredClient = registeredClientRepository.findByClientId(clientId);
                                                if (registeredClient != null) {
                                                    return new OAuth2ClientAuthenticationToken(registeredClient, clientAuth.getClientAuthenticationMethod(), null);
                                                }
                                            }
                                        }
                                        return null;
                                    }

                                    @Override
                                    public boolean supports(Class<?> authentication) {
                                        return OAuth2ClientAuthenticationToken.class.isAssignableFrom(authentication);
                                    }
                                })
                );

        http
                .securityMatcher(endpointsMatcher)
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .csrf(csrf -> csrf.ignoringRequestMatchers(endpointsMatcher))
                .exceptionHandling(exceptions ->
                        exceptions.authenticationEntryPoint(new LoginUrlAuthenticationEntryPoint("/login"))
                )
                .apply(authorizationServerConfigurer);

        http.addFilterAfter(new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
                    throws ServletException, IOException {
                String androidOpenidClientId = properties.getClients().getAndroidOpenid().getClientId();
                String iosOpenidClientId = properties.getClients().getIosOpenid().getClientId();
                if ("/oauth2/authorize".equals(request.getRequestURI())) {
                    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
                    boolean anonymous = authentication == null || !authentication.isAuthenticated()
                            || "anonymousUser".equals(authentication.getPrincipal());
                    if ((StringUtils.hasText(androidOpenidClientId)
                            && androidOpenidClientId.equals(request.getParameter("client_id"))
                            || StringUtils.hasText(iosOpenidClientId)
                            && iosOpenidClientId.equals(request.getParameter("client_id")))
                            && anonymous) {
                        HttpSessionRequestCache requestCache = new HttpSessionRequestCache();
                        requestCache.saveRequest(request, response);
                        LoginUrlAuthenticationEntryPoint entryPoint = new LoginUrlAuthenticationEntryPoint("/login");
                        entryPoint.commence(request, response,
                                new InsufficientAuthenticationException("Authentication required for OpenID wallet client"));
                        return;
                    }
                }

                filterChain.doFilter(request, response);
            }
        }, SecurityContextHolderFilter.class);

        http.getConfigurer(OAuth2AuthorizationServerConfigurer.class)
                .tokenEndpoint(tokenEndpoint ->
                        tokenEndpoint
                                .accessTokenRequestConverter(new PreAuthorizedCodeGrantAuthenticationConverter())
                                .authenticationProvider(preAuthorizedCodeGrantAuthenticationProvider)
                                .accessTokenResponseHandler(customTokenResponseHandler)
                );

        return http.build();
    }

    private static boolean isPreAuthorizedCodeTokenRequest(HttpServletRequest request) {
        return "/oauth2/token".equals(request.getRequestURI())
                && PreAuthorizedCodeGrantAuthenticationToken.PRE_AUTHORIZED_CODE.getValue()
                .equals(request.getParameter(OAuth2ParameterNames.GRANT_TYPE));
    }

    private static String resolveDefaultNoneClientId(
            Oid4vcAuthServerProperties properties,
            RegisteredClientRepository registeredClientRepository) {
        return Stream.of(
                        properties.getClients().getAndroid().getClientId(),
                        properties.getClients().getIos().getClientId(),
                        properties.getClients().getAndroidOpenid().getClientId(),
                        properties.getClients().getIosOpenid().getClientId()
                )
                .filter(StringUtils::hasText)
                .filter(clientId -> {
                    RegisteredClient registeredClient = registeredClientRepository.findByClientId(clientId);
                    return registeredClient != null
                            && registeredClient.getClientAuthenticationMethods().contains(ClientAuthenticationMethod.NONE)
                            && registeredClient.getAuthorizationGrantTypes().contains(PreAuthorizedCodeGrantAuthenticationToken.PRE_AUTHORIZED_CODE);
                })
                .findFirst()
                .orElse(null);
    }

    /**
     * Default Security Filter Chain (Login Page etc.)
     * 앱에서 별도의 SecurityConfig를 정의하면 이 빈은 생성되지 않습니다.
     */
    @Bean
    @Order(3)
    @ConditionalOnMissingBean(name = "defaultSecurityFilterChain")
    public SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(authorize ->
                        authorize
                                .requestMatchers("/", "/pre-authorize", "/auth/callback", "/login").permitAll()
                                .requestMatchers("/images/**", "/css/**", "/js/**", "/webjars/**", "/favicon.ico").permitAll()
                                .anyRequest().authenticated()
                )
                .csrf(csrf -> csrf.ignoringRequestMatchers("/pre-authorize"))
                .formLogin(form -> form.loginPage("/login"))
                .oauth2Login(oauth2 -> oauth2.loginPage("/login"));
        return http.build();
    }

    @Bean
    @ConditionalOnMissingBean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * UserDetailsService
     * 앱에서 DB 기반 UserDetailsService를 등록하면 이 In-Memory 빈은 무시됩니다.
     */
    @Bean
    @ConditionalOnMissingBean
    public UserDetailsService userDetailsService(PasswordEncoder passwordEncoder) {
        var userDetails = User.builder()
                .username("user")
                .password(passwordEncoder.encode("password"))
                .roles("USER")
                .build();
        return new InMemoryUserDetailsManager(userDetails);
    }

    @Bean
    @ConditionalOnMissingBean
    public DaoAuthenticationProvider daoAuthenticationProvider(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    /**
     * RegisteredClientRepository
     * 앱에서 DB 기반 ClientRepository를 등록하면 이 In-Memory 빈은 무시됩니다.
     * 하드코딩된 값 대신 Oid4vcAuthServerProperties를 사용합니다.
     */
    @Bean
    @ConditionalOnMissingBean
    public RegisteredClientRepository registeredClientRepository(
            PasswordEncoder passwordEncoder,
            Oid4vcAuthServerProperties properties) { // Properties 주입

        Oid4vcAuthServerProperties.Clients clientProps = properties.getClients();

        RegisteredClient.Builder webClientBuilder = RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId(clientProps.getClientId())
                .clientSecret(passwordEncoder.encode(clientProps.getClientSecret()))
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .authorizationGrantType(PreAuthorizedCodeGrantAuthenticationToken.PRE_AUTHORIZED_CODE);

        if (clientProps.getRedirectUris() != null && !clientProps.getRedirectUris().isEmpty()) {
            clientProps.getRedirectUris().forEach(webClientBuilder::redirectUri);
        }
        if (StringUtils.hasText(clientProps.getRedirectUrl())) {
            webClientBuilder.redirectUri(clientProps.getRedirectUrl());
        }

        if (clientProps.getScopes() != null && !clientProps.getScopes().isEmpty()) {
            clientProps.getScopes().forEach(webClientBuilder::scope);
        }

        RegisteredClient webClient = webClientBuilder
                .clientSettings(ClientSettings.builder()
                        .requireProofKey(false)
                        .requireAuthorizationConsent(false)
                        .build())
                .build();

        // Android Client
        Oid4vcAuthServerProperties.ClientDetail androidProps = clientProps.getAndroid();
        RegisteredClient.Builder androidClientBuilder = RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId(androidProps.getClientId())
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                .clientAuthenticationMethod(new ClientAuthenticationMethod("urn:ietf:params:oauth:client-assertion-type:jwt-client-attestation"))
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(PreAuthorizedCodeGrantAuthenticationToken.PRE_AUTHORIZED_CODE);

        if (androidProps.getRedirectUris() != null && !androidProps.getRedirectUris().isEmpty()) {
            androidProps.getRedirectUris().forEach(androidClientBuilder::redirectUri);
        }

        if (androidProps.getScopes() != null && !androidProps.getScopes().isEmpty()) {
            androidProps.getScopes().forEach(androidClientBuilder::scope);
        }
        RegisteredClient androidClient = androidClientBuilder
                .clientSettings(ClientSettings.builder().requireProofKey(false).build())
                .build();

        // Android OpenID Client
        Oid4vcAuthServerProperties.ClientDetail androidOpenidProps = clientProps.getAndroidOpenid();
        RegisteredClient androidOpenidClient = null;
        if (StringUtils.hasText(androidOpenidProps.getClientId())) {
            RegisteredClient.Builder androidOpenidClientBuilder = RegisteredClient.withId(UUID.randomUUID().toString())
                    .clientId(androidOpenidProps.getClientId())
                    .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                    .clientAuthenticationMethod(new ClientAuthenticationMethod("urn:ietf:params:oauth:client-assertion-type:jwt-client-attestation"))
                    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .authorizationGrantType(PreAuthorizedCodeGrantAuthenticationToken.PRE_AUTHORIZED_CODE);

            if (androidOpenidProps.getRedirectUris() != null && !androidOpenidProps.getRedirectUris().isEmpty()) {
                androidOpenidProps.getRedirectUris().forEach(androidOpenidClientBuilder::redirectUri);
            }

            if (androidOpenidProps.getScopes() != null && !androidOpenidProps.getScopes().isEmpty()) {
                androidOpenidProps.getScopes().forEach(androidOpenidClientBuilder::scope);
            }

            androidOpenidClient = androidOpenidClientBuilder
                    .clientSettings(ClientSettings.builder().requireProofKey(false).build())
                    .build();
        }

        // iOS Client
        Oid4vcAuthServerProperties.ClientDetail iosProps = clientProps.getIos();
        RegisteredClient.Builder iosClientBuilder = RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId(iosProps.getClientId())
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                .clientAuthenticationMethod(new ClientAuthenticationMethod("urn:ietf:params:oauth:client-assertion-type:jwt-client-attestation"))
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(PreAuthorizedCodeGrantAuthenticationToken.PRE_AUTHORIZED_CODE);

        if (iosProps.getRedirectUris() != null && !iosProps.getRedirectUris().isEmpty()) {
            iosProps.getRedirectUris().forEach(iosClientBuilder::redirectUri);
        }

        if (iosProps.getScopes() != null && !iosProps.getScopes().isEmpty()) {
            iosProps.getScopes().forEach(iosClientBuilder::scope);
        }
        RegisteredClient iosClient = iosClientBuilder
                .clientSettings(ClientSettings.builder().requireProofKey(false).build())
                .build();

        // iOS OpenID Client
        Oid4vcAuthServerProperties.ClientDetail iosOpenidProps = clientProps.getIosOpenid();
        RegisteredClient iosOpenidClient = null;
        if (StringUtils.hasText(iosOpenidProps.getClientId())) {
            RegisteredClient.Builder iosOpenidClientBuilder = RegisteredClient.withId(UUID.randomUUID().toString())
                    .clientId(iosOpenidProps.getClientId())
                    .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                    .clientAuthenticationMethod(new ClientAuthenticationMethod("urn:ietf:params:oauth:client-assertion-type:jwt-client-attestation"))
                    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .authorizationGrantType(PreAuthorizedCodeGrantAuthenticationToken.PRE_AUTHORIZED_CODE);

            if (iosOpenidProps.getRedirectUris() != null && !iosOpenidProps.getRedirectUris().isEmpty()) {
                iosOpenidProps.getRedirectUris().forEach(iosOpenidClientBuilder::redirectUri);
            }

            if (iosOpenidProps.getScopes() != null && !iosOpenidProps.getScopes().isEmpty()) {
                iosOpenidProps.getScopes().forEach(iosOpenidClientBuilder::scope);
            }

            iosOpenidClient = iosOpenidClientBuilder
                    .clientSettings(ClientSettings.builder().requireProofKey(false).build())
                    .build();
        }

        if (androidOpenidClient != null && iosOpenidClient != null) {
            return new InMemoryRegisteredClientRepository(webClient, androidClient, androidOpenidClient, iosClient, iosOpenidClient);
        }
        if (androidOpenidClient != null) {
            return new InMemoryRegisteredClientRepository(webClient, androidClient, androidOpenidClient, iosClient);
        }
        if (iosOpenidClient != null) {
            return new InMemoryRegisteredClientRepository(webClient, androidClient, iosClient, iosOpenidClient);
        }
        return new InMemoryRegisteredClientRepository(webClient, androidClient, iosClient);
    }

    @Bean
    @ConditionalOnMissingBean
    public JWKSource<SecurityContext> jwkSource() {
        RSAPublicKey publicKey = (RSAPublicKey) rsaKeyPair.getPublic();
        RSAPrivateKey privateKey = (RSAPrivateKey) rsaKeyPair.getPrivate();

        RSAKey rsaKey = new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .keyID(UUID.randomUUID().toString())
                .build();
        JWKSet jwkSet = new JWKSet(rsaKey);
        return new ImmutableJWKSet<>(jwkSet);
    }

    private static KeyPair generateRsaKey() {
        KeyPair keyPair;
        try {
            KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
            keyPairGenerator.initialize(2048);
            keyPair = keyPairGenerator.generateKeyPair();
        } catch (NoClassDefFoundError | NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        return keyPair;
    }

    @Bean
    @ConditionalOnMissingBean
    public JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource) {
        return OAuth2AuthorizationServerConfiguration.jwtDecoder(jwkSource);
    }

    @Bean
    @ConditionalOnMissingBean
    public AuthorizationServerSettings authorizationServerSettings(Oid4vcAuthServerProperties properties) {
        return AuthorizationServerSettings.builder()
                .issuer(properties.getIssuerUrl()) // 프로퍼티 사용
                .build();
    }

    @Bean
    @ConditionalOnMissingBean
    public OAuth2AuthorizationService authorizationService() {
        return new InMemoryOAuth2AuthorizationService();
    }

    @Bean
    @ConditionalOnMissingBean
    public OAuth2TokenGenerator<?> tokenGenerator(JWKSource<SecurityContext> jwkSource) {
        return new JwtGenerator(new NimbusJwtEncoder(jwkSource));
    }

    @Bean
    @ConditionalOnMissingBean
    public PreAuthorizedCodeGrantAuthenticationProvider preAuthorizedCodeGrantAuthenticationProvider(
            OAuth2AuthorizationService authorizationService,
            OAuth2TokenGenerator<?> tokenGenerator,
            PreAuthorizationService preAuthorizationService,
            AuthorizationDetailsService authorizationDetailsService) {
        return new PreAuthorizedCodeGrantAuthenticationProvider(authorizationService, tokenGenerator, preAuthorizationService, authorizationDetailsService);
    }

    @Bean
    @ConditionalOnMissingBean
    public CustomTokenResponseHandler customTokenResponseHandler(OAuth2AuthorizationService authorizationService, AuthorizationDetailsService authorizationDetailsService) {
        return new CustomTokenResponseHandler(authorizationService, authorizationDetailsService);
    }

    @Bean
    @ConditionalOnMissingBean
    public AuthorizationDetailsService authorizationDetailsService(CredentialIdentifierFeignService credentialIdentifierFeignService) {
        return new AuthorizationDetailsService(credentialIdentifierFeignService);
    }

    @Bean
    @ConditionalOnMissingBean
    public OAuth2TokenCustomizer<JwtEncodingContext> tokenCustomizer() {
        return context -> {
            JwtClaimsSet.Builder claims = context.getClaims();

            if (context.getTokenType().equals(OAuth2TokenType.ACCESS_TOKEN)) {
                // Set subject from the principal name stored in the Authorization object
                if (context.getAuthorization() != null) {
                    claims.subject(context.getAuthorization().getPrincipalName());
                }

                if (context.getAuthorizationGrantType().equals(AuthorizationGrantType.AUTHORIZATION_CODE) ||
                        context.getAuthorizationGrantType().equals(AuthorizationGrantType.REFRESH_TOKEN)) {
                    
                    Authentication principal = context.getPrincipal();
                    claims.claim("authorities", principal.getAuthorities().stream()
                            .map(auth -> auth.getAuthority())
                            .collect(Collectors.toList()));

                } else if (context.getAuthorizationGrantType().equals(PreAuthorizedCodeGrantAuthenticationToken.PRE_AUTHORIZED_CODE)) {
                    claims.claim("flow_type", "oid4vci_pre-authorized_code");
                }
            }
        };
    }
}
