package com.smartmart.pos.web;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import com.smartmart.pos.service.ReturnService.ReturnData;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The return form on pos/return-form.html (SCRUM-69): a quantity per sale line, a reason, restock or write off. */
@Getter
@Setter
@NoArgsConstructor
public class ReturnForm {

    private Long saleId;

    private Map<Long, BigDecimal> quantities = new HashMap<>();

    @NotBlank(message = "Say why the items came back")
    @Size(max = 255, message = "The reason can have at most 255 characters")
    private String reason;

    private boolean restock = true;

    ReturnData toData() {
        return new ReturnData(quantities, reason, restock);
    }
}
