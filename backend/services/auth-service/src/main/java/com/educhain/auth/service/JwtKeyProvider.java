package com.educhain.auth.service;

import com.educhain.auth.config.AuthProperties;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Map;

/**
 * Loads RS256 signing/verification keys from PEM files or generates a dev key pair if none are configured.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtKeyProvider {

    private final AuthProperties properties;

    @Getter
    private RSAKey rsaKey;

    @PostConstruct
    public void init() {
        String privPath = properties.getJwt().getPrivateKeyPath();
        String pubPath = properties.getJwt().getPublicKeyPath();
        String keyId = properties.getJwt().getKeyId();

        if (privPath != null && !privPath.isBlank() && pubPath != null && !pubPath.isBlank()
                && Files.isReadable(Path.of(privPath)) && Files.isReadable(Path.of(pubPath))) {
            try {
                RSAPublicKey pub = readPublicKey(Path.of(pubPath));
                RSAPrivateKey priv = readPrivateKey(Path.of(privPath));
                this.rsaKey = new RSAKey.Builder(pub)
                        .privateKey(priv)
                        .keyUse(KeyUse.SIGNATURE)
                        .keyID(keyId)
                        .build();
                log.info("Loaded RS256 JWT key pair from PEM files (kid={})", keyId);
                return;
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to load RS256 PEM keys", ex);
            }
        }

        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            this.rsaKey = new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                    .privateKey((RSAPrivateKey) pair.getPrivate())
                    .keyUse(KeyUse.SIGNATURE)
                    .keyID(keyId)
                    .build();
            log.warn("Using ephemeral dev RS256 key pair (kid={}); configure JWT_PRIVATE_KEY_PATH/JWT_PUBLIC_KEY_PATH for persistent keys.", keyId);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate RSA key pair", ex);
        }
    }

    public RSAPublicKey getPublicKey() {
        try {
            return rsaKey.toRSAPublicKey();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to extract RSA public key", ex);
        }
    }

    public RSAPrivateKey getPrivateKey() {
        try {
            return rsaKey.toRSAPrivateKey();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to extract RSA private key", ex);
        }
    }

    public Map<String, Object> getPublicJwks() {
        return new JWKSet(rsaKey.toPublicJWK()).toJSONObject();
    }

    private RSAPublicKey readPublicKey(Path path) throws Exception {
        String pem = Files.readString(path, StandardCharsets.UTF_8)
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] der = Base64.getDecoder().decode(pem);
        return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
    }

    private RSAPrivateKey readPrivateKey(Path path) throws Exception {
        String pem = Files.readString(path, StandardCharsets.UTF_8)
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] der = Base64.getDecoder().decode(pem);
        return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    }
}
