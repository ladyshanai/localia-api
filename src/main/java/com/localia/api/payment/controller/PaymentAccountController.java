package com.localia.api.payment.controller;

import com.localia.api.payment.dto.FinishConnectionRequest;
import com.localia.api.payment.dto.FinishConnectionResponse;
import com.localia.api.payment.dto.PaymentSettingsResponse;
import com.localia.api.payment.dto.StartConnectionRequest;
import com.localia.api.payment.dto.StartConnectionResponse;
import com.localia.api.payment.service.PaymentAccountService;
import com.localia.api.user.entity.User;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Solo dueños. */
@RestController
@RequestMapping("/api")
public class PaymentAccountController {

    private final PaymentAccountService accountService;

    public PaymentAccountController(PaymentAccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/businesses/{businessId}/payment-settings")
    public ResponseEntity<PaymentSettingsResponse> getSettings(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId
    ) {
        return ResponseEntity.ok(accountService.getSettings(user, businessId));
    }

    @PostMapping("/businesses/{businessId}/payment-settings/connection")
    public ResponseEntity<StartConnectionResponse> startConnection(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @Valid @RequestBody StartConnectionRequest request
    ) {
        return ResponseEntity.ok(new StartConnectionResponse(accountService.startConnection(user, businessId)));
    }

    @DeleteMapping("/businesses/{businessId}/payment-settings/connection")
    public ResponseEntity<Void> disconnect(@AuthenticationPrincipal User user, @PathVariable Long businessId) {
        accountService.disconnect(user, businessId);
        return ResponseEntity.noContent().build();
    }

    /** El local va dentro de state: Mercado Pago exige una dirección de vuelta fija. */
    @PostMapping("/mercado-pago/connection")
    public ResponseEntity<FinishConnectionResponse> finishConnection(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody FinishConnectionRequest request
    ) {
        return ResponseEntity.ok(new FinishConnectionResponse(
                accountService.finishConnection(user, request.code(), request.state())));
    }
}
