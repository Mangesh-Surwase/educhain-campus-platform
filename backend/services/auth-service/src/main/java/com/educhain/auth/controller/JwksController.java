package com.educhain.auth.controller;

import com.educhain.auth.service.JwtKeyProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Exposes public RS256 JSON Web Key Set for gateway and downstream microservice verification.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "JWKS", description = "Public RS256 signing keys")
public class JwksController {

    private final JwtKeyProvider keyProvider;

    @Operation(summary = "Return public JWKS key set")
    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> jwks() {
        return keyProvider.getPublicJwks();
    }
}
