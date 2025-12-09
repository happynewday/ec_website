package com.ec_website.product_catalog.service;

import com.ec_website.product_catalog.manager.bo.ProductSpuBO;
import com.ec_website.product_catalog.service.bto.UpdateProductSpuWithSkusBto;
import com.vs.ox.common.exception.ErrorCode;
import com.vs.ox.common.exception.IgnoredException;
import jakarta.annotation.Resource;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * High-level service for product management operations
 * Handles validation and business logic before calling TOCO-generated BOService methods
 */
@Service
@Slf4j
public class ProductManagementService {
    
    @Resource
    private ProductSpuBOService productSpuBOService;
    
    @Resource
    private ProductSkuValidationService productSkuValidationService;
    
    /**
     * Update product SPU with FULL_MERGE SKU operations
     * Performs validation before delegating to TOCO-generated BOService
     * 
     * @param bto Update request containing SPU and complete SKU list
     * @return SPU ID
     */
    @Transactional
    public Long updateProductSpuWithSkus(UpdateProductSpuWithSkusBto bto) {
        // {1. Validate SPU exists}
        ProductSpuBO existingSpuBo = ProductSpuBO.getBySpuId(bto.getSpuId());
        if (existingSpuBo == null) {
            throw new IgnoredException(
                ErrorCode.WRONG_PARAMETER,
                "SPU not found: " + bto.getSpuId()
            );
        }
        
        // {2. Perform FULL_MERGE SKU validations}
        productSkuValidationService.validateFullMergeSkuOperations(bto, existingSpuBo);
        
        // {3. Execute TOCO-generated write plan}
        Long result = productSpuBOService.updateProductSpuWithSkus(bto);
        
        log.info("Successfully updated SPU {} with FULL_MERGE. Result SPU ID: {}", bto.getSpuId(), result);
        
        return result;
    }
}
