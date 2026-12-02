package com.vicinc.gamedaytmbackend.controller;

import com.vicinc.gamedaytmbackend.dto.ActivateAccountRequest;
import com.vicinc.gamedaytmbackend.dto.ActivationTokenInfoResponse;
import com.vicinc.gamedaytmbackend.dto.AuthMeResponse;
import com.vicinc.gamedaytmbackend.dto.AuthResponse;
import com.vicinc.gamedaytmbackend.dto.LoginRequest;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import com.vicinc.gamedaytmbackend.service.AuthService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/activate/{token}")
    public ActivationTokenInfoResponse inspectActivationByPath(@PathVariable String token) {
        return authService.inspectActivationToken(token);
    }

    @GetMapping("/activate")
    public ActivationTokenInfoResponse inspectActivationByQuery(@RequestParam("token") String token) {
        return authService.inspectActivationToken(token);
    }

    @PostMapping("/activate")
    public AuthResponse activateAccount(@Valid @RequestBody ActivateAccountRequest request) {
        return authService.activateAccount(request);
    }

    @GetMapping("/me")
    public AuthMeResponse me(@AuthenticationPrincipal AuthenticatedUser principal) {
        return authService.me(principal);
    }

    @PostMapping("/logout")
    public Map<String, String> logout(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader
    ) {
        authService.logout(authorizationHeader);
        return Map.of("message", "Logged out successfully");
    }
}
