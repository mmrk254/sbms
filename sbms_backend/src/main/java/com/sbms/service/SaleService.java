package com.sbms.service;

import com.sbms.dto.SaleDto;
import com.sbms.dto.SaleRequestDto;
import com.sbms.entity.Sale;
import com.sbms.repository.SaleRepository;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SaleService {

    private final SaleRepository saleRepository;

    public SaleService(SaleRepository saleRepository) {
        this.saleRepository = saleRepository;
    }

    public List<SaleDto> getAllSalesForBusiness(Long businessId) {
        return saleRepository.findByBusinessId(businessId)
                .stream().map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<SaleDto> getSalesForBusinessOnDay(Long businessId, long start, long end) {
        return saleRepository.findSalesForBusinessOnDay(businessId, start, end)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public SaleDto addSale(SaleRequestDto request) {
        Sale sale = new Sale();
        sale.setBusinessId(request.getBusinessId());
        sale.setProductId(request.getProductId());
        sale.setCustomerName(request.getCustomerName());
        sale.setQuantity(request.getQuantity());
        sale.setAmountPaidKes(request.getAmountPaidKes());
        sale.setCategory(request.getCategory());
        sale.setReceiptUriString(request.getReceiptUriString());
        sale.setTimestampMillis(System.currentTimeMillis());

        Sale saved = saleRepository.save(sale);
        return toDto(saved);
    }

    public void deleteSale(Long id) {
        saleRepository.deleteById(id);
    }

    // Helper to convert Entity -> DTO
    private SaleDto toDto(Sale sale) {
        SaleDto dto = new SaleDto();
        dto.setId(sale.getId());
        dto.setBusinessId(sale.getBusinessId());
        dto.setProductId(sale.getProductId());
        dto.setCustomerName(sale.getCustomerName());
        dto.setQuantity(sale.getQuantity());
        dto.setAmountPaidKes(sale.getAmountPaidKes());
        dto.setCategory(sale.getCategory());
        dto.setTimestampMillis(sale.getTimestampMillis());
        dto.setReceiptUriString(sale.getReceiptUriString());
        dto.setCreatedAt(sale.getCreatedAt());
        dto.setUpdatedAt(sale.getUpdatedAt());
        return dto;
    }
}
