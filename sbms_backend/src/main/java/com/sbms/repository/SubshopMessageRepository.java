package com.sbms.repository;

import com.sbms.entity.SubshopMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SubshopMessageRepository extends JpaRepository<SubshopMessage, Long> {
    List<SubshopMessage> findByBusinessIdOrderByCreatedAtDesc(Long businessId);
    List<SubshopMessage> findByBusinessIdAndEmployeeIdOrderByCreatedAtDesc(Long businessId, Long employeeId);
    long countByBusinessIdAndReadByOwnerFalse(Long businessId);
    long countByBusinessIdAndEmployeeIdAndReadByEmployeeFalse(Long businessId, Long employeeId);
}
