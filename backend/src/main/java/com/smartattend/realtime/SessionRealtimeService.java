package com.smartattend.realtime;

import com.smartattend.attendance.AttendanceStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class SessionRealtimeService {

    private final SimpMessagingTemplate messagingTemplate;

    public SessionRealtimeService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void publishRecordUpdate(Long sessionId,
                                    Long studentId,
                                    String name,
                                    String rollNo,
                                    AttendanceStatus status,
                                    Instant markedAt,
                                    long presentCount,
                                    long total) {
        SessionAttendanceEvent event = new SessionAttendanceEvent(
                sessionId,
                studentId,
                name,
                rollNo,
                status,
                markedAt,
                presentCount,
                total
        );
        messagingTemplate.convertAndSend("/topic/sessions/" + sessionId, event);
    }

    public record SessionAttendanceEvent(
            Long sessionId,
            Long studentId,
            String name,
            String rollNo,
            AttendanceStatus status,
            Instant markedAt,
            long presentCount,
            long total
    ) {
    }
}
