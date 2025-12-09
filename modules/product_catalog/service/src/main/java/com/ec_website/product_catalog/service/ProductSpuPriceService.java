package com.ec_website.product_catalog.service;

import com.ec_website.product_catalog.manager.bo.ProductSpuBO;
import com.ec_website.product_catalog.manager.dto.ProductSkuBaseDto;
import com.vs.ox.common.exception.IgnoredException;
import com.vs.persist.transactional.TransactionalSessionFactory;
import jakarta.transaction.Transactional;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * SPU price recalculation service
 * Calculates SPU price as minimum of all SKU prices
 */
@Service
@Slf4j
public class ProductSpuPriceService {

    @Resource
    private ProductSkuBaseDtoService productSkuBaseDtoService;


    /**
     * Recalculate SPU price based on all its SKUs
     * SPU price = MIN(all SKU prices)
     * 
     * @param spuId SPU ID
     */
    @Transactional
    public void recalculateSpuPrice(Long spuId) {
        if (spuId == null) {
            throw new IgnoredException(400, "SPU ID cannot be null");
        }

        // {Query all SKUs of this SPU}
        List<ProductSkuBaseDto> skuList = productSkuBaseDtoService.getBySpuId(spuId);
        
        if (skuList == null || skuList.isEmpty()) {
            throw new IgnoredException(400, "SPU has no SKUs, cannot calculate price");
        }

        // {Calculate minimum price from all SKUs}
        BigDecimal minPrice = skuList.stream()
                .map(ProductSkuBaseDto::getPrice)
                .filter(price -> price != null)
                .min(BigDecimal::compareTo)
                .orElseThrow(() -> new IgnoredException(400, "All SKU prices are null"));

        // {Update SPU price in database}
        ProductSpuBO productSpuBO = ProductSpuBO.getBySpuId(spuId);
        if (productSpuBO == null) {
            throw new IgnoredException(404, "SPU not found: " + spuId);
        }
        
        productSpuBO.setPrice(minPrice);
        productSpuBO.persist();

        log.info("Recalculated SPU price: spuId={}, newPrice={}", spuId, minPrice);
    }
}
