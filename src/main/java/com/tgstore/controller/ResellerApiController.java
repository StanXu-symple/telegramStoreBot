package com.tgstore.controller;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.PaymentConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.ProductDetail;
import com.tgstore.model.entity.ResellerApiKey;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.service.OrderService;
import com.tgstore.service.ProductService;
import com.tgstore.service.ResellerApiService;
import com.tgstore.service.SystemSettingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 分销商 API 对外接口控制器（Reseller API）。
 * <p>调用方在请求头 X-Reseller-Key 中携带机器人“API 权限”页生成的密钥，
 * 密钥按 HMAC-SHA-256（pepper 见环境变量）摘要比对，原文不落库。
 * Jk Digital 的官方文档页内容未验证，本接口先提供商品目录、订单查询、
 * 余额下单与按订单取发货内容四类端点，文档以 /docs 占位说明为准。
 * 订单列表不再返回发货内容（见 M5），发货内容须通过
 * GET /api/reseller/v1/orders/{id}/delivery 按单显式拉取。</p>
 */
@RestController
@RequestMapping(ApiPathConstants.RESELLER_BASE)
public class ResellerApiController {

    private static final String FIELD_API = "api";
    private static final String FIELD_VERSION = "version";
    private static final String FIELD_AUTH = "auth";
    private static final String FIELD_ENDPOINTS = "endpoints";
    private static final String FIELD_NOTE = "note";
    private static final String FIELD_PRODUCTS = "products";
    private static final String FIELD_ORDERS = "orders";
    private static final String FIELD_PRODUCT_ID = "product_id";
    private static final String FIELD_NAME = "name";
    private static final String FIELD_PRICE = "price";
    private static final String FIELD_CURRENCY = "currency";
    private static final String FIELD_STOCK = "stock";
    private static final String FIELD_DELIVERY_TYPE = "delivery_type";
    private static final String FIELD_FORM = "form";
    private static final String FIELD_WARRANTY = "warranty";
    private static final String FIELD_DURATION = "duration";
    private static final String FIELD_QUANTITY = "quantity";
    private static final String FIELD_ORDER_NO = "order_no";
    private static final String FIELD_TOTAL_AMOUNT = "total_amount";
    private static final String FIELD_STATUS = "status";
    private static final String FIELD_DELIVERY_CONTENT = "delivery_content";
    private static final String FIELD_ERROR = "error";

    private final ResellerApiService resellerApiService;
    private final ProductService productService;
    private final OrderService orderService;
    private final SystemSettingService settingService;

    public ResellerApiController(ResellerApiService resellerApiService,
                                 ProductService productService,
                                 OrderService orderService,
                                 SystemSettingService settingService) {
        this.resellerApiService = resellerApiService;
        this.productService = productService;
        this.orderService = orderService;
        this.settingService = settingService;
    }

    /**
     * 分销商 API 文档占位说明（端点、鉴权方式与示例）。
     *
     * @return 文档 JSON
     */
    @GetMapping(ApiPathConstants.RESELLER_DOCS_SUB)
    public Map<String, Object> docs() {
        return Map.of(
                FIELD_API, "Telegram Store Reseller API",
                FIELD_VERSION, "v1",
                FIELD_AUTH, "请求头 " + MessageConstants.RESELLER_KEY_HEADER + ": <api_key>（在机器人「API 权限」页生成）",
                FIELD_ENDPOINTS, List.of(
                        "GET " + ApiPathConstants.RESELLER_BASE + ApiPathConstants.RESELLER_PRODUCTS_SUB + " - 商品目录",
                        "GET " + ApiPathConstants.RESELLER_BASE + ApiPathConstants.RESELLER_ORDERS_SUB + " - 我的订单",
                        "POST " + ApiPathConstants.RESELLER_BASE + ApiPathConstants.RESELLER_ORDERS_SUB + " - 余额下单（product_id / quantity）",
                        "GET " + ApiPathConstants.RESELLER_BASE + "/orders/{id}/delivery - 按订单取发货内容（仅本人订单）"
                ),
                FIELD_NOTE, "完整文档待与 Jk Digital 官方文档核对后补全，当前端点以本接口实际行为为准。"
        );
    }

    /**
     * 查询在售商品目录（含实时库存、发货方式与发货形态）。
     *
     * @param apiKey 调用方 API 密钥
     * @return 商品列表 JSON
     */
    @GetMapping(ApiPathConstants.RESELLER_PRODUCTS_SUB)
    public ResponseEntity<Map<String, Object>> listProducts(
            @RequestHeader(value = MessageConstants.RESELLER_KEY_HEADER, required = false) String apiKey) {
        Optional<ResellerApiKey> validated = resellerApiService.validateApiKey(apiKey);
        if (validated.isEmpty()) {
            return unauthorized(apiKey);
        }
        List<Map<String, Object>> products = new ArrayList<>();
        for (Product product : productService.listAllProducts()) {
            if (!Boolean.TRUE.equals(product.getEnabled())) {
                continue;
            }
            ProductDetail detail = productService.getProductDetail(product.getId());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put(FIELD_PRODUCT_ID, product.getId());
            item.put(FIELD_NAME, product.getName());
            item.put(FIELD_PRICE, product.getPrice().toPlainString());
            item.put(FIELD_CURRENCY, settingService.get(
                    SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY));
            item.put(FIELD_STOCK, productService.getAvailableStock(product));
            item.put(FIELD_DELIVERY_TYPE, product.getDeliveryType().name());
            item.put(FIELD_FORM, detail != null && detail.getForm() != null ? detail.getForm().name() : null);
            item.put(FIELD_WARRANTY, detail == null ? null : detail.getWarranty());
            item.put(FIELD_DURATION, detail == null ? null : detail.getDuration());
            products.add(item);
        }
        return ResponseEntity.ok(Map.of(FIELD_PRODUCTS, products));
    }

    /**
     * 查询密钥持有人的最近订单。
     * <p>出于安全考虑，列表不返回发货内容（见 M5）：批量拉取订单不应顺带
     * 暴露全部已购卡密。发货内容须通过 {@link #getOrderDelivery} 按单显式拉取。</p>
     *
     * @param apiKey 调用方 API 密钥
     * @return 订单列表 JSON
     */
    @GetMapping(ApiPathConstants.RESELLER_ORDERS_SUB)
    public ResponseEntity<Map<String, Object>> listOrders(
            @RequestHeader(value = MessageConstants.RESELLER_KEY_HEADER, required = false) String apiKey) {
        Optional<ResellerApiKey> validated = resellerApiService.validateApiKey(apiKey);
        if (validated.isEmpty()) {
            return unauthorized(apiKey);
        }
        List<Map<String, Object>> orders = new ArrayList<>();
        for (StoreOrder order : orderService.listUserOrders(validated.get().getTgUserId(), 20)) {
            orders.add(orderSummary(order));
        }
        return ResponseEntity.ok(Map.of(FIELD_ORDERS, orders));
    }

    /**
     * 按订单取发货内容（仅限密钥持有人本人订单，未发货时 delivery_content 为空）。
     *
     * @param apiKey  调用方 API 密钥
     * @param orderId 订单主键 ID
     * @return 发货内容 JSON；订单不存在返回 404，非本人订单返回 403
     */
    @GetMapping(ApiPathConstants.RESELLER_ORDER_DELIVERY_SUB)
    public ResponseEntity<Map<String, Object>> getOrderDelivery(
            @RequestHeader(value = MessageConstants.RESELLER_KEY_HEADER, required = false) String apiKey,
            @PathVariable("orderId") Long orderId) {
        Optional<ResellerApiKey> validated = resellerApiService.validateApiKey(apiKey);
        if (validated.isEmpty()) {
            return unauthorized(apiKey);
        }
        StoreOrder order;
        try {
            order = orderService.getOrder(orderId);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    FIELD_ERROR, MessageConstants.ERR_ORDER_NOT_FOUND
            ));
        }
        if (!order.getTgUserId().equals(validated.get().getTgUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    FIELD_ERROR, MessageConstants.ERR_ORDER_NO_PERMISSION
            ));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(FIELD_ORDER_NO, order.getOrderNo());
        body.put(FIELD_STATUS, order.getStatus().name());
        body.put(FIELD_DELIVERY_CONTENT, order.getDeliveryContent());
        return ResponseEntity.ok(body);
    }

    /**
     * 使用密钥持有人站内余额下单购买商品（余额不足或库存不足时返回 400）。
     *
     * @param apiKey 调用方 API 密钥
     * @param body   请求体（含 product_id、quantity）
     * @return 新订单摘要 JSON
     */
    @PostMapping(ApiPathConstants.RESELLER_ORDERS_SUB)
    public ResponseEntity<Map<String, Object>> createOrder(
            @RequestHeader(value = MessageConstants.RESELLER_KEY_HEADER, required = false) String apiKey,
            @RequestBody Map<String, Object> body) {
        Optional<ResellerApiKey> validated = resellerApiService.validateApiKey(apiKey);
        if (validated.isEmpty()) {
            return unauthorized(apiKey);
        }
        try {
            Long productId = Long.parseLong(String.valueOf(body.get(FIELD_PRODUCT_ID)));
            int quantity = body.get(FIELD_QUANTITY) == null ? 1
                    : Integer.parseInt(String.valueOf(body.get(FIELD_QUANTITY)));
            StoreOrder order = orderService.createProductOrder(
                    validated.get().getTgUserId(), productId, quantity, PaymentMethod.BALANCE);
            return ResponseEntity.status(HttpStatus.CREATED).body(orderSummary(order));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    FIELD_ERROR, e.getMessage()
            ));
        }
    }

    private Map<String, Object> orderSummary(StoreOrder order) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put(FIELD_ORDER_NO, order.getOrderNo());
        item.put(FIELD_NAME, order.getProductName());
        item.put(FIELD_QUANTITY, order.getQuantity());
        item.put(FIELD_TOTAL_AMOUNT, order.getTotalAmount().toPlainString());
        item.put(FIELD_CURRENCY, order.getPayCurrency());
        item.put(FIELD_STATUS, order.getStatus() == OrderStatus.COMPLETED ? "COMPLETED" : order.getStatus().name());
        // 注意：列表不返回 delivery_content（见 M5），发货内容须走按单拉取端点
        return item;
    }

    private ResponseEntity<Map<String, Object>> unauthorized(String apiKey) {
        String message = apiKey == null || apiKey.isBlank()
                ? MessageConstants.ERR_RESELLER_KEY_REQUIRED : MessageConstants.ERR_RESELLER_KEY_INVALID;
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                PaymentConstants.FIELD_OK, false,
                FIELD_ERROR, message
        ));
    }
}
