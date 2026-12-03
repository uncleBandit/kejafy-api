package com.pitahmzalendo.kejafy.payment.controller;

import com.pitahmzalendo.kejafy.config.security.KejafyOidcUser;
import com.pitahmzalendo.kejafy.payment.dto.request.InitiateCardPaymentRequest;
import com.pitahmzalendo.kejafy.payment.dto.request.InitiateFeaturedCardPaymentRequest;
import com.pitahmzalendo.kejafy.payment.dto.request.InitiateFeaturedMpesaPaymentRequest;
import com.pitahmzalendo.kejafy.payment.dto.request.InitiateMpesaPaymentRequest;
import com.pitahmzalendo.kejafy.payment.dto.response.CardPaymentInitiationResponse;
import com.pitahmzalendo.kejafy.payment.dto.response.MpesaPaymentInitiationResponse;
import com.pitahmzalendo.kejafy.payment.dto.response.PaymentStatusResponse;
import com.pitahmzalendo.kejafy.payment.service.PaymentService;
import com.pitahmzalendo.kejafy.user.entity.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Payments", description = "M-Pesa and card checkout for seller plans and featured listings")
@SecurityRequirement(name = "sessionCookie")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/mpesa/initiate")
    @Operation(
            summary = "Start an M-Pesa STK push for a seller plan (sellers only)",
            description = "Triggers the payment prompt on the customer's phone. Poll " +
                    "GET /api/v1/payments/{transactionId}/status for the result — there is " +
                    "no synchronous confirmation."
    )
    @ApiResponse(responseCode = "200", description = "STK push sent")
    @ApiResponse(responseCode = "400", description = "Not a seller, unknown plan, or the launch free period is on")
    @ApiResponse(responseCode = "502", description = "M-Pesa could not be reached or declined the request")
    public ResponseEntity<MpesaPaymentInitiationResponse> initiateMpesaPayment(
            @AuthenticationPrincipal KejafyOidcUser principal,
            @Valid @RequestBody InitiateMpesaPaymentRequest request
    ) {
        User viewer = principal.getDomainUser();
        return ResponseEntity.ok(paymentService.initiateMpesaPayment(viewer, request));
    }

    @PostMapping("/stripe/initiate")
    @Operation(
            summary = "Start a card payment for a seller plan (sellers only)",
            description = "Returns a Stripe PaymentIntent client secret for the client SDK " +
                    "(Payment Sheet / Elements) to confirm directly with Stripe."
    )
    @ApiResponse(responseCode = "200", description = "PaymentIntent created")
    public ResponseEntity<CardPaymentInitiationResponse> initiateCardPayment(
            @AuthenticationPrincipal KejafyOidcUser principal,
            @Valid @RequestBody InitiateCardPaymentRequest request
    ) {
        User viewer = principal.getDomainUser();
        return ResponseEntity.ok(paymentService.initiateCardPayment(viewer, request));
    }

    @PostMapping("/featured/mpesa/initiate")
    @Operation(
            summary = "Pay by M-Pesa to feature one of your published listings",
            description = "featuredPackage is a code from GET /api/v1/featured/packages. Poll " +
                    "GET /api/v1/payments/{transactionId}/status for the result; once SUCCEEDED the " +
                    "listing is featured (added on top of any featured time it already has)."
    )
    @ApiResponse(responseCode = "200", description = "STK push sent")
    @ApiResponse(responseCode = "400", description = "Package not on sale, or the listing isn't live")
    @ApiResponse(responseCode = "403", description = "Not your listing")
    @ApiResponse(responseCode = "502", description = "M-Pesa could not be reached or declined the request")
    public ResponseEntity<MpesaPaymentInitiationResponse> initiateFeaturedMpesaPayment(
            @AuthenticationPrincipal KejafyOidcUser principal,
            @Valid @RequestBody InitiateFeaturedMpesaPaymentRequest request
    ) {
        return ResponseEntity.ok(paymentService.initiateFeaturedMpesaPayment(principal.getDomainUser(), request));
    }

    @PostMapping("/featured/stripe/initiate")
    @Operation(
            summary = "Pay by card to feature one of your published listings",
            description = "Returns a Stripe PaymentIntent client secret, same as the plan card flow."
    )
    @ApiResponse(responseCode = "200", description = "PaymentIntent created")
    @ApiResponse(responseCode = "400", description = "Package not on sale, or the listing isn't live")
    @ApiResponse(responseCode = "403", description = "Not your listing")
    public ResponseEntity<CardPaymentInitiationResponse> initiateFeaturedCardPayment(
            @AuthenticationPrincipal KejafyOidcUser principal,
            @Valid @RequestBody InitiateFeaturedCardPaymentRequest request
    ) {
        return ResponseEntity.ok(paymentService.initiateFeaturedCardPayment(principal.getDomainUser(), request));
    }

    @GetMapping("/{transactionId}/status")
    @Operation(summary = "Poll the status of a payment attempt")
    @ApiResponse(responseCode = "200", description = "Current status")
    @ApiResponse(responseCode = "404", description = "No such transaction for the caller")
    public ResponseEntity<PaymentStatusResponse> getStatus(
            @AuthenticationPrincipal KejafyOidcUser principal,
            @PathVariable Long transactionId
    ) {
        User viewer = principal.getDomainUser();
        return ResponseEntity.ok(PaymentStatusResponse.from(paymentService.getTransaction(transactionId, viewer)));
    }
}
