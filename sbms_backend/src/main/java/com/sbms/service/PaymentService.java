package com.sbms.service;

import com.sbms.dto.PaymentDto;
import com.sbms.dto.PaymentRequestDto;
import com.sbms.entity.Payment;
import com.sbms.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class PaymentService {

    @Autowired
    private PaymentRepository paymentRepository;

    public List<PaymentDto> getAllPaymentsByBusiness(Long businessId) {
        return paymentRepository.findByBusinessIdOrderByPaymentDateDesc(businessId)
                .stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public List<PaymentDto> getPaymentsByDateRange(Long businessId, LocalDateTime startDate, LocalDateTime endDate) {
        return paymentRepository.findByBusinessIdAndDateRange(businessId, startDate, endDate)
                .stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public Double getTotalPayments(Long businessId) {
        return paymentRepository.getTotalPaymentsByBusiness(businessId);
    }

    public Double getTotalPaymentsByDateRange(Long businessId, LocalDateTime startDate, LocalDateTime endDate) {
        return paymentRepository.getTotalPaymentsByBusinessAndDateRange(businessId, startDate, endDate);
    }

    public Optional<PaymentDto> getPaymentById(Long id) {
        return paymentRepository.findById(id)
                .map(this::convertToDto);
    }

    @Transactional
    public PaymentDto createPayment(Long businessId, PaymentRequestDto requestDto) {
        Payment payment = new Payment();
        payment.setBusinessId(businessId);
        payment.setCustomerName(requestDto.getCustomerName());
        payment.setAmount(requestDto.getAmount());
        payment.setPaymentMethod(requestDto.getPaymentMethod());
        payment.setReferenceNumber(requestDto.getReferenceNumber());
        payment.setSaleId(requestDto.getSaleId());
        payment.setPaymentDate(LocalDateTime.now());

        Payment savedPayment = paymentRepository.save(payment);
        return convertToDto(savedPayment);
    }

    @Transactional
    public Optional<PaymentDto> updatePayment(Long id, PaymentRequestDto requestDto) {
        return paymentRepository.findById(id)
                .map(payment -> {
                    payment.setCustomerName(requestDto.getCustomerName());
                    payment.setAmount(requestDto.getAmount());
                    payment.setPaymentMethod(requestDto.getPaymentMethod());
                    payment.setReferenceNumber(requestDto.getReferenceNumber());
                    payment.setSaleId(requestDto.getSaleId());

                    Payment updatedPayment = paymentRepository.save(payment);
                    return convertToDto(updatedPayment);
                });
    }

    @Transactional
    public boolean deletePayment(Long id) {
        return paymentRepository.findById(id)
                .map(payment -> {
                    paymentRepository.delete(payment);
                    return true;
                })
                .orElse(false);
    }

    private PaymentDto convertToDto(Payment payment) {
        PaymentDto dto = new PaymentDto();
        dto.setId(payment.getId());
        dto.setBusinessId(payment.getBusinessId());
        dto.setCustomerName(payment.getCustomerName());
        dto.setAmount(payment.getAmount());
        dto.setPaymentMethod(payment.getPaymentMethod());
        dto.setReferenceNumber(payment.getReferenceNumber());
        dto.setSaleId(payment.getSaleId());
        dto.setPaymentDate(payment.getPaymentDate());
        dto.setCreatedAt(payment.getCreatedAt());
        return dto;
    }
}