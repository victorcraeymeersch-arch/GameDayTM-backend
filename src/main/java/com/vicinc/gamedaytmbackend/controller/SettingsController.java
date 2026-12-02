package com.vicinc.gamedaytmbackend.controller;

import com.vicinc.gamedaytmbackend.dto.ChangeOwnPasswordRequest;
import com.vicinc.gamedaytmbackend.dto.ClearPersonalDataResponse;
import com.vicinc.gamedaytmbackend.dto.CreateNameChangeRequest;
import com.vicinc.gamedaytmbackend.dto.NameChangeRequestDto;
import com.vicinc.gamedaytmbackend.dto.SettingsProfileResponse;
import com.vicinc.gamedaytmbackend.dto.UpdateSettingsProfileRequest;
import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import com.vicinc.gamedaytmbackend.service.SettingsService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    private final SettingsService settingsService;

    public SettingsController(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping({"/me", "/profile"})
    public SettingsProfileResponse getMySettings(@AuthenticationPrincipal AuthenticatedUser principal) {
        return settingsService.getSettings(principal);
    }

    @RequestMapping(value = {"/profile", "/me"}, method = {RequestMethod.PATCH, RequestMethod.PUT})
    public SettingsProfileResponse updateMyProfile(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestBody UpdateSettingsProfileRequest request
    ) {
        return settingsService.updateProfile(principal, request);
    }

    @RequestMapping(value = "/password", method = {RequestMethod.POST, RequestMethod.PATCH, RequestMethod.PUT})
    public Map<String, Object> changeOwnPassword(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ChangeOwnPasswordRequest request
    ) {
        return settingsService.changeOwnPassword(principal, request);
    }

    @PostMapping("/name-change-request")
    @ResponseStatus(HttpStatus.CREATED)
    public NameChangeRequestDto requestNameChange(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody CreateNameChangeRequest request
    ) {
        return settingsService.requestNameChange(principal, request);
    }

    @PostMapping("/clear-personal-data")
    public ClearPersonalDataResponse clearPersonalData(@AuthenticationPrincipal AuthenticatedUser principal) {
        return settingsService.clearPersonalData(principal);
    }

    @DeleteMapping({"/account", "/me"})
    public Map<String, Object> deleteOwnAccount(@AuthenticationPrincipal AuthenticatedUser principal) {
        return settingsService.deleteOwnAccount(principal);
    }
}
