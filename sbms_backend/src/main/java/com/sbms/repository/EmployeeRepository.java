package com.sbms.repository;

import com.sbms.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    List<Employee> findByBusinessIdOrderByFullNameAsc(Long businessId);

    List<Employee> findByBusinessIdAndStatusOrderByFullNameAsc(Long businessId, Employee.EmployeeStatus status);

    Optional<Employee> findByIdAndBusinessId(Long id, Long businessId);

    long countByBusinessIdAndStatus(Long businessId, Employee.EmployeeStatus status);

    @Query("SELECT e FROM Employee e WHERE e.businessId = :businessId AND " +
            "(LOWER(e.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(e.position) LIKE LOWER(CONCAT('%', :search, '%'))) " +
            "ORDER BY e.fullName ASC")
    List<Employee> searchEmployees(@Param("businessId") Long businessId, @Param("search") String search);
}