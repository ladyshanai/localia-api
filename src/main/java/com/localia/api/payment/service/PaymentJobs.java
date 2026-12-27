package com.localia.api.payment.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Red de seguridad: ningún pago depende solo de que llegue un aviso. */
@Component
public class PaymentJobs {

    private final PaymentService paymentService;
    private final RefundService refundService;
    private final PaymentAccountService accountService;

    public PaymentJobs(
            PaymentService paymentService,
            RefundService refundService,
            PaymentAccountService accountService
    ) {
        this.paymentService = paymentService;
        this.refundService = refundService;
        this.accountService = accountService;
    }

    @Scheduled(initialDelayString = "PT20S", fixedDelayString = "${app.jobs.interval:PT1M}")
    public void updatePayments() {
        paymentService.expireOrders();
        paymentService.checkPending();
        refundService.attemptPending();
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT6H")
    public void renewTokens() {
        accountService.renewTokens();
    }
}
