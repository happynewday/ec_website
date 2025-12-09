package com.ec_website.order_core.service;

import cn.hutool.core.util.RandomUtil;
import com.ec_website.order_core.common.enums.DeliveryMethodEnum;
import com.ec_website.order_core.common.enums.OrderStatusEnum;
import com.ec_website.order_core.common.enums.PaymentMethodEnum;
import com.ec_website.order_core.manager.facade.product_catalog.ProductSkuBaseDtoServiceInOrderCoreRpcAdapter;
import com.ec_website.order_core.manager.facade.user_core.DeliveryAddressBaseDtoServiceInOrderCoreRpcAdapter;
import com.ec_website.order_core.persist.eo.CreateOrderEo;
import com.ec_website.order_core.persist.eo.CreateOrderItemEo;
import com.ec_website.order_core.persist.eo.DeliveryAddressSnapshotEo;
import com.ec_website.order_core.persist.eo.ProductSkuSnapshotEo;
import com.ec_website.order_core.persist.eo.ProductSpuSnapshotEo;
import com.ec_website.order_core.service.bto.CreateOrderWithItemsBto;
import com.ec_website.product_catalog.manager.dto.ProductSkuBaseDto;
import com.ec_website.user_core.manager.dto.DeliveryAddressBaseDto;
import com.vs.ox.common.exception.IgnoredException;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Order management service handling business logic for order operations
 */
@Service
public class OrderManageService {

    @Resource
    private DeliveryAddressBaseDtoServiceInOrderCoreRpcAdapter deliveryAddressBaseDtoServiceInOrderCoreRpcAdapter;

    @Resource
    private ProductSkuBaseDtoServiceInOrderCoreRpcAdapter productSkuBaseDtoServiceInOrderCoreRpcAdapter;

    @Resource
    private OrderBOService orderBOService;

    /**
     * Create order from order items with delivery address and payment information
     *
     * @param createOrderEo Order creation parameters
     * @param currentUserId Current user ID from controller
     * @return Order ID and order number
     */
    public CreateOrderResult createOrder(CreateOrderEo createOrderEo, Long currentUserId) {

        {
            // Step 1: Validate parameters
            if (createOrderEo.getOrderItems() == null || createOrderEo.getOrderItems().isEmpty()) {
                throw new IgnoredException(400, "Order items cannot be empty");
            }
            if (createOrderEo.getDeliveryAddressId() == null) {
                throw new IgnoredException(400, "Delivery address ID is required");
            }
            if (createOrderEo.getDeliveryMethod() == null) {
                throw new IgnoredException(400, "Delivery method is required");
            }
            if (createOrderEo.getPaymentMethod() == null) {
                throw new IgnoredException(400, "Payment method is required");
            }

            // Validate quantities
            for (CreateOrderItemEo item : createOrderEo.getOrderItems()) {
                if (item.getQuantity() == null || item.getQuantity() <= 0) {
                    throw new IgnoredException(400, "Item quantity must be greater than 0");
                }
            }
        }

        DeliveryAddressBaseDto deliveryAddress;
        {
            // Step 2: Get and validate delivery address
            deliveryAddress = deliveryAddressBaseDtoServiceInOrderCoreRpcAdapter
                    .getByAddressId(createOrderEo.getDeliveryAddressId());
            
            if (deliveryAddress == null) {
                throw new IgnoredException(400, "Delivery address not found");
            }

            // Verify address belongs to current user 
            if (!currentUserId.equals(deliveryAddress.getUserId())) {
                throw new IgnoredException(400, "Delivery address does not belong to current user");
            }
        }

        Map<Long, ProductSkuBaseDto> skuMap;
        {
            // Step 3: Get and validate SKU information
            List<Long> skuIds = createOrderEo.getOrderItems().stream()
                    .map(CreateOrderItemEo::getSkuId)
                    .collect(Collectors.toList());
            
            List<ProductSkuBaseDto> skuList = productSkuBaseDtoServiceInOrderCoreRpcAdapter.getBySkuIds(skuIds);
            
            if (skuList == null || skuList.size() != skuIds.size()) {
                throw new IgnoredException(400, "Some SKUs not found");
            }

            skuMap = skuList.stream()
                    .collect(Collectors.toMap(ProductSkuBaseDto::getSkuId, Function.identity()));

            // Validate all SKUs are available
            for (Long skuId : skuIds) {
                ProductSkuBaseDto sku = skuMap.get(skuId);
                if (sku == null) {
                    throw new IgnoredException(400, "SKU not found: " + skuId);
                }
                // Note: Assuming ON_SHELF is the available status
                if (sku.getStatus() == null || !"ON_SHELF".equals(sku.getStatus().name())) {
                    throw new IgnoredException(400, "SKU is not available: " + sku.getSkuName());
                }
            }
        }

        String orderNumber;
        {
            // Step 4: Generate unique order number
            orderNumber = "ORD" + System.currentTimeMillis() + RandomUtil.randomNumbers(6);
        }

        DeliveryAddressSnapshotEo addressSnapshot;
        {
            // Step 5: Create delivery address snapshot
            addressSnapshot = DeliveryAddressSnapshotEo.builder()
                    .recipientName(deliveryAddress.getRecipientName())
                    .recipientPhone(deliveryAddress.getRecipientPhone())
                    .province(deliveryAddress.getProvince())
                    .city(deliveryAddress.getCity())
                    .district(deliveryAddress.getDistrict())
                    .detailedAddress(deliveryAddress.getDetailedAddress())
                    .postalCode(deliveryAddress.getPostalCode())
                    .build();
        }

        List<CreateOrderWithItemsBto.OrderItemBto> orderItemBtoList = new ArrayList<>();
        BigDecimal subtotalAmount = BigDecimal.ZERO;
        {
            // Step 6: Create order items with snapshots and calculate amounts
            for (CreateOrderItemEo item : createOrderEo.getOrderItems()) {
                ProductSkuBaseDto sku = skuMap.get(item.getSkuId());
                
                // Create SPU snapshot (using SKU information since SPU data is not directly available)
                ProductSpuSnapshotEo spuSnapshot = ProductSpuSnapshotEo.builder()
                        .spuCode(sku.getSkuCode() != null ? sku.getSkuCode().substring(0, Math.min(sku.getSkuCode().length(), 10)) : "")
                        .spuName(sku.getSkuName())
                        .mainImage(sku.getMainImage())
                        .build();

                // Create SKU snapshot
                ProductSkuSnapshotEo skuSnapshot = ProductSkuSnapshotEo.builder()
                        .skuCode(sku.getSkuCode())
                        .skuName(sku.getSkuName())
                        .specifications(sku.getSpecifications())
                        .mainImage(sku.getMainImage())
                        .build();

                // Calculate item subtotal
                BigDecimal unitPrice = sku.getPrice();
                BigDecimal itemSubtotal = unitPrice.multiply(new BigDecimal(item.getQuantity()))
                        .setScale(2, RoundingMode.HALF_UP);

                // Create order item BTO
                CreateOrderWithItemsBto.OrderItemBto orderItemBto = new CreateOrderWithItemsBto.OrderItemBto();
                orderItemBto.setProductSkuId(item.getSkuId());
                orderItemBto.setSpuSnapshot(spuSnapshot);
                orderItemBto.setSkuSnapshot(skuSnapshot);
                orderItemBto.setUnitPrice(unitPrice);
                orderItemBto.setQuantity(item.getQuantity());
                orderItemBto.setSubtotal(itemSubtotal);

                orderItemBtoList.add(orderItemBto);
                subtotalAmount = subtotalAmount.add(itemSubtotal);
            }
        }

        BigDecimal taxAmount;
        BigDecimal totalAmount;
        {
            // Step 7: Calculate order amounts
            // Tax rate: 10%
            taxAmount = subtotalAmount.multiply(new BigDecimal("0.10"))
                    .setScale(2, RoundingMode.HALF_UP);
            totalAmount = subtotalAmount.add(taxAmount)
                    .setScale(2, RoundingMode.HALF_UP);
        }

        Long orderId;
        {
            // Step 8: Build BTO and create order
            CreateOrderWithItemsBto bto = new CreateOrderWithItemsBto();
            bto.setOrderNumber(orderNumber);
            bto.setUserId(currentUserId);
            bto.setOrderStatus(OrderStatusEnum.PENDING_PAYMENT);
            bto.setPaymentMethod(PaymentMethodEnum.valueOf(createOrderEo.getPaymentMethod()));
            bto.setDeliveryMethod(DeliveryMethodEnum.valueOf(createOrderEo.getDeliveryMethod()));
            bto.setDeliveryAddressSnapshot(addressSnapshot);
            bto.setRecipientName(addressSnapshot.getRecipientName());
            bto.setRecipientPhone(addressSnapshot.getRecipientPhone());
            bto.setSubtotalAmount(subtotalAmount);
            bto.setTaxAmount(taxAmount);
            bto.setAdjustmentAmount(BigDecimal.ZERO);
            bto.setTotalAmount(totalAmount);
            bto.setOrderRemark(createOrderEo.getRemark());
            bto.setOrderItemBtoList(orderItemBtoList);

            orderId = orderBOService.createOrderWithItems(bto);
        }

        {
            // Step 9: Return result
            return new CreateOrderResult(orderId, orderNumber);
        }
    }

    /**
     * Result class for order creation
     */
    public static class CreateOrderResult {
        private final Long orderId;
        private final String orderNumber;

        public CreateOrderResult(Long orderId, String orderNumber) {
            this.orderId = orderId;
            this.orderNumber = orderNumber;
        }

        public Long getOrderId() {
            return orderId;
        }

        public String getOrderNumber() {
            return orderNumber;
        }
    }
}
