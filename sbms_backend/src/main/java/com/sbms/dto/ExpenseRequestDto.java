package com.sbms.dto;

import lombok.Data;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

@Data
public class ExpenseRequestDto {

    @NotBlank(message = "Category is required")
    @Pattern(regexp = "Salary|Renovation|Utilities|Rent|Other",
            message = "Category must be one of: Salary, Renovation, Utilities, Rent, Other")
    private String category;

    @Size(max = 255, message = "Description cannot exceed 255 characters")
    private String description;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    private BigDecimal amount;
}