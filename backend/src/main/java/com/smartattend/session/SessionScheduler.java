package com.smartattend.session;

import com.smartattend.config.AppProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class SessionScheduler {

    private final SessionService sessionService;
    private final AppProperties properties;

    public SessionScheduler(SessionService sessionService, AppProperties properties) {
        this.sessionService = sessionService;
        this.properties = properties;
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "${app.timezone:Asia/Kolkata}")
    public void generateDailySessions() {
        sessionService.generateSessionsForDate(LocalDate.now(properties.getZoneId()));
    }

    @Scheduled(fixedDelay = 30000)
    public void autoCloseExpiredSessions() {
        sessionService.autoCloseExpiredSessions();
    }
}
