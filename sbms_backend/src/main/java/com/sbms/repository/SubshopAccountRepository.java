package com.sbms.repository;

import com.sbms.entity.SubshopAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubshopAccountRepository extends JpaRepository<SubshopAccount, Long> {
    Optional<SubshopAccount> findByBusinessIdAndEmailIgnoreCase(Long businessId, String email);
    Optional<SubshopAccount> findByBusinessIdAndEmployeeId(Long businessId, Long employeeId);
    List<SubshopAccount> findByBusinessIdOrderByCreatedAtDesc(Long businessId);
}

