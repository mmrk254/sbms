package com.sbms.repository;

import com.sbms.entity.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {
    List<CustomerOrder> findByBusinessIdOrderByCreatedAtDesc(Long businessId);
    List<CustomerOrder> findByBusinessIdAndCustomerPhoneOrderByCreatedAtDesc(Long businessId, String customerPhone);
}

