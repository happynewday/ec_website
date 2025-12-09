package com.ec_website.product_catalog.service;

import com.ec_website.product_catalog.manager.bo.ProductSkuBO;
import com.ec_website.product_catalog.manager.bo.ProductSpuBO;
import com.ec_website.product_catalog.persist.dos.ProductSku;
import com.ec_website.product_catalog.persist.mapper.ProductSkuDao;
import com.ec_website.product_catalog.service.bto.UpdateProductSpuWithSkusBto;
import com.vs.ox.common.exception.ErrorCode;
import com.vs.ox.common.exception.IgnoredException;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service for validating SKU operations with FULL_MERGE strategy
 */
@Service
@Slf4j
public class ProductSkuValidationService {
    
    @Resource
    private ProductSkuDao productSkuDao;
    
    /**
     * Validate FULL_MERGE SKU operations before execution
     * 
     * @param bto Update request containing SPU and complete SKU list
     * @param existingSpuBo Existing SPU business object
     */
    public void validateFullMergeSkuOperations(UpdateProductSpuWithSkusBto bto, ProductSpuBO existingSpuBo) {
        // {1. Validate SKU list is not empty (business rule: SPU must have ≥1 SKU)}
        if (bto.getProductSkuBtoList() == null || bto.getProductSkuBtoList().isEmpty()) {
            throw new IgnoredException(
                ErrorCode.WRONG_PARAMETER,
                "SPU must have at least one SKU. Cannot send empty SKU list."
            );
        }
        
        // {2. Extract submitted SKU IDs for comparison}
        List<Long> submittedSkuIds = bto.getProductSkuBtoList().stream()
            .map(UpdateProductSpuWithSkusBto.ProductSkuBto::getSkuId)
            .filter(Objects::nonNull)  // Exclude new SKUs (sku_id = null)
            .collect(Collectors.toList());
        
        // {3. Get all existing SKUs for this SPU}
        Set<ProductSkuBO> existingSkus = existingSpuBo.getProductSkuBOSet();
        List<Long> existingSkuIds = existingSkus.stream()
            .map(ProductSkuBO::getSkuId)
            .collect(Collectors.toList());
        
        // {4. CRITICAL: Identify SKUs that will be DELETED by FULL_MERGE}
        List<Long> skuIdsToDelete = existingSkuIds.stream()
            .filter(existingId -> !submittedSkuIds.contains(existingId))
            .collect(Collectors.toList());
        
        log.info("FULL_MERGE operation - SPU: {}, Existing SKUs: {}, Submitted SKUs: {}, Will be deleted: {}", 
                 bto.getSpuId(), existingSkuIds, submittedSkuIds, skuIdsToDelete);
        
        // {5. VALIDATION: Check if to-be-deleted SKUs have existing orders}
        // TODO: Uncomment when order module is available
        if (!skuIdsToDelete.isEmpty()) {
            /*
            boolean hasOrders = orderCheckService.hasOrdersForSkus(skuIdsToDelete);
            if (hasOrders) {
                List<String> skuCodesWithOrders = existingSkus.stream()
                    .filter(sku -> skuIdsToDelete.contains(sku.getSkuId()))
                    .map(ProductSkuBO::getSkuCode)
                    .collect(Collectors.toList());
                
                throw new IgnoredException(
                    ErrorCode.WRONG_PARAMETER,
                    String.format("Cannot delete SKUs with existing orders: %s. " +
                                 "Please include these SKUs in the request or set their status to DISCONTINUED.",
                                 String.join(", ", skuCodesWithOrders))
                );
            }
            */
            log.warn("Skipping order check for SKU deletion (order module not yet integrated). SKUs to delete: {}", 
                    skuIdsToDelete);
        }
        
        // {6. Validate submitted SKUs belong to this SPU (for UPDATE operations)}
        if (!submittedSkuIds.isEmpty()) {
            List<ProductSku> submittedExistingSkus = productSkuDao.getBySkuIds(submittedSkuIds);
            for (ProductSku sku : submittedExistingSkus) {
                if (!sku.getSpuId().equals(bto.getSpuId())) {
                    throw new IgnoredException(
                        ErrorCode.WRONG_PARAMETER,
                        String.format("SKU %s (ID: %d) does not belong to SPU %d. Cannot update.",
                                     sku.getSkuCode(), sku.getSkuId(), bto.getSpuId())
                    );
                }
            }
        }
        
        // {7. Validate SKU code uniqueness within the submitted list}
        List<String> submittedSkuCodes = bto.getProductSkuBtoList().stream()
            .map(UpdateProductSpuWithSkusBto.ProductSkuBto::getSkuCode)
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
        
        Set<String> uniqueSkuCodes = new HashSet<>(submittedSkuCodes);
        if (uniqueSkuCodes.size() < submittedSkuCodes.size()) {
            throw new IgnoredException(
                ErrorCode.WRONG_PARAMETER,
                "Duplicate SKU codes found in submitted list. Each SKU must have unique code."
            );
        }
        
        // {8. Validate new SKU codes don't conflict with existing SKUs in other SPUs}
        List<String> newSkuCodes = bto.getProductSkuBtoList().stream()
            .filter(skuBto -> skuBto.getSkuId() == null)  // New SKUs
            .map(UpdateProductSpuWithSkusBto.ProductSkuBto::getSkuCode)
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
        
        if (!newSkuCodes.isEmpty()) {
            List<ProductSku> duplicateSkus = productSkuDao.getBySkuCodes(newSkuCodes);
            if (!duplicateSkus.isEmpty()) {
                String duplicateCodes = duplicateSkus.stream()
                    .map(ProductSku::getSkuCode)
                    .collect(Collectors.joining(", "));
                throw new IgnoredException(
                    ErrorCode.WRONG_PARAMETER,
                    String.format("SKU codes already exist in system: %s. Please use unique codes.", duplicateCodes)
                );
            }
        }
        
        // {9. Warning log for large deletions (safety check)}
        if (skuIdsToDelete.size() > 3) {
            log.warn("FULL_MERGE will delete {} SKUs for SPU {}. Existing: {}, Submitted: {}, To delete: {}", 
                     skuIdsToDelete.size(), bto.getSpuId(), existingSkuIds.size(), 
                     submittedSkuIds.size(), skuIdsToDelete);
        }
    }
}
