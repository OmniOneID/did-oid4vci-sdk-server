package com.example.did.oid4vc.issuer.job.status;

import lombok.RequiredArgsConstructor;
import com.example.did.oid4vc.issuer.service.status.StatusListOperationsService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;

import java.time.LocalDateTime;

@Component
@Profile("!local")
@RequiredArgsConstructor
public class StatusListExpirationJob {
    private final StatusListOperationsService operationsService;

    @Scheduled(cron = "${issuer.status-list.deactivation-cron:0 0 * * * *}")
    public void deactivateExpiredLists() {
        operationsService.deactivateExpiredLists(LocalDateTime.now());
    }
}
