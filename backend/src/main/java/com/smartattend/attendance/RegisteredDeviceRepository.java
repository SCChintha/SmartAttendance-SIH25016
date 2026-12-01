package com.smartattend.attendance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RegisteredDeviceRepository extends JpaRepository<RegisteredDevice, Long> {
    Optional<RegisteredDevice> findByStudentIdAndStatus(Long studentId, DeviceStatus status);
    Optional<RegisteredDevice> findByStudentIdAndDeviceHash(Long studentId, String deviceHash);
    List<RegisteredDevice> findByStudentId(Long studentId);
}
