package com.sbms.repository;

import com.sbms.entity.CommissionWithdrawal;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CommissionWithdrawalRepository extends JpaRepository<CommissionWithdrawal, Long> {
    List<CommissionWithdrawal> findByBusinessIdAndEmployeeIdOrderByCreatedAtDesc(Long businessId, Long employeeId);
    List<CommissionWithdrawal> findByBusinessIdAndStatusOrderByCreatedAtDesc(Long businessId, String status);
}
