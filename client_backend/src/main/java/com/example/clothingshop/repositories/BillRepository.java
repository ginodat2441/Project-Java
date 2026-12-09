package com.example.clothingshop.repositories;

import com.example.clothingshop.common.SqlHelper;
import com.example.clothingshop.entity.Bill;
import com.example.clothingshop.entity.BillDetail;
import com.example.clothingshop.entity.SePayPaymentAttempt;
import com.example.clothingshop.view.BillLineView;
import com.example.clothingshop.view.BillHistoryView;
import com.example.clothingshop.view.CustomerVoucherView;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class BillRepository {
    public record CheckoutProductData(long productId, BigDecimal price) {}

    public boolean hasPendingCustomerRequest(long billId) {
        return sql.scalar("SELECT COUNT(*) FROM BILL_CUSTOMER_REQUEST WHERE BILL_ID=:id AND STATUS='PENDING'",Map.of("id",billId),Long.class).orElse(0L)>0;
    }

    private final SqlHelper sql;

    public BillRepository(SqlHelper sql) { this.sql = sql; }

    /** Snapshot địa chỉ giao hàng (gộp thành 1 chuỗi bằng toán tử || của Oracle) */
    public record AddressSnapshot(String receiverName, String receiverPhone, String fullAddress) {}

    public Optional<AddressSnapshot> findAddress(long addressId, long customerId) {
        String q = """
                SELECT RECEIVER_NAME, RECEIVER_PHONE,
                       DETAIL_ADDRESS || ', ' || WARD || ', ' || PROVINCE AS FULL_ADDRESS
                  FROM ADDRESS
                 WHERE ID = :id AND CUSTOMER_ID = :cid AND DELETE_FLAG = 0
                """;
        return sql.one(q, Map.of("id", addressId, "cid", customerId), AddressSnapshot.class);
    }

    public Optional<BigDecimal> findPrice(long productDetailId) {
        return sql.scalar("SELECT pd.PRICE FROM PRODUCT_DETAIL pd JOIN PRODUCT p ON p.ID=pd.PRODUCT_ID "
                + "WHERE pd.ID=:id AND pd.DELETE_FLAG=0 AND pd.STATUS=1 AND p.DELETE_FLAG=0 AND p.STATUS=1 "
                + "AND (p.CATEGORY_ID IS NULL OR p.CATEGORY_ID NOT IN "
                + "(SELECT ID FROM CATEGORY START WITH STATUS=0 CONNECT BY NOCYCLE PRIOR ID=PARENT_ID))",
                Map.of("id", productDetailId), BigDecimal.class);
    }

    public Optional<Long> findProductId(long productDetailId) {
        return sql.scalar("""
                SELECT pd.PRODUCT_ID
                  FROM PRODUCT_DETAIL pd JOIN PRODUCT p ON p.ID = pd.PRODUCT_ID
                 WHERE pd.ID = :id AND pd.DELETE_FLAG = 0 AND pd.STATUS = 1
                   AND p.DELETE_FLAG = 0 AND p.STATUS = 1
                """, Map.of("id", productDetailId), Long.class);
    }

    public Map<Long, CheckoutProductData> findCheckoutProductData(List<Long> productDetailIds) {
        if (productDetailIds == null || productDetailIds.isEmpty()) return Map.of();
        Map<Long, CheckoutProductData> products = new HashMap<>();
        for (Map<String, Object> row : sql.maps("""
                SELECT pd.ID PRODUCT_DETAIL_ID, pd.PRODUCT_ID, pd.PRICE
                  FROM PRODUCT_DETAIL pd
                  JOIN PRODUCT p ON p.ID = pd.PRODUCT_ID
                 WHERE pd.ID IN (:productDetailIds)
                   AND pd.DELETE_FLAG = 0 AND pd.STATUS = 1
                   AND p.DELETE_FLAG = 0 AND p.STATUS = 1
                   AND (p.CATEGORY_ID IS NULL OR p.CATEGORY_ID NOT IN
                       (SELECT ID FROM CATEGORY START WITH STATUS = 0
                        CONNECT BY NOCYCLE PRIOR ID = PARENT_ID))
                """, Map.of("productDetailIds", productDetailIds.stream().distinct().toList()))) {
            long productDetailId = ((Number) row.get("PRODUCT_DETAIL_ID")).longValue();
            products.put(productDetailId, new CheckoutProductData(
                    ((Number) row.get("PRODUCT_ID")).longValue(),
                    (BigDecimal) row.get("PRICE")));
        }
        return products;
    }

    public List<Long> findVoucherProductIds(String code) {
        Long id = sql.scalar("""
                SELECT v.ID FROM VOUCHER v WHERE v.CODE = :code
                """, Map.of("code", code), Long.class).orElse(null);
        if (id == null) return List.of();
        return sql.maps("SELECT PRODUCT_ID FROM VOUCHER_PRODUCT WHERE VOUCHER_ID = :id",
                        Map.of("id", id)).stream()
                .map(row -> ((Number) row.get("PRODUCT_ID")).longValue())
                .toList();
    }

    public Map<Long, List<Long>> findVoucherProductIds(List<Long> voucherIds) {
        if (voucherIds == null || voucherIds.isEmpty()) return Map.of();
        Map<Long, List<Long>> productIdsByVoucher = new HashMap<>();
        for (Map<String, Object> row : sql.maps("""
                SELECT VOUCHER_ID, PRODUCT_ID
                  FROM VOUCHER_PRODUCT
                 WHERE VOUCHER_ID IN (:voucherIds)
                """, Map.of("voucherIds", voucherIds.stream().distinct().toList()))) {
            long voucherId = ((Number) row.get("VOUCHER_ID")).longValue();
            long productId = ((Number) row.get("PRODUCT_ID")).longValue();
            productIdsByVoucher.computeIfAbsent(voucherId, ignored -> new java.util.ArrayList<>())
                    .add(productId);
        }
        return productIdsByVoucher;
    }

    public List<CustomerVoucherView> findAvailableVouchers(long customerId) {
        return findAvailableVouchers(customerId, List.of());
    }

    public List<CustomerVoucherView> findAvailableVouchers(
            long customerId, List<Long> productDetailIds) {
        String productFilter = "";
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("customerId", customerId);
        if (productDetailIds != null && !productDetailIds.isEmpty()) {
            productFilter = """
                   AND (
                       NOT EXISTS (
                           SELECT 1
                             FROM VOUCHER_PRODUCT vp
                            WHERE vp.VOUCHER_ID = v.ID
                       )
                       OR EXISTS (
                           SELECT 1
                             FROM VOUCHER_PRODUCT vp
                             JOIN PRODUCT_DETAIL pd ON pd.PRODUCT_ID = vp.PRODUCT_ID
                            WHERE vp.VOUCHER_ID = v.ID
                              AND pd.ID IN (:productDetailIds)
                       )
                   )
                """;
            parameters.put("productDetailIds", productDetailIds.stream().distinct().toList());
        }
        return sql.list("""
                SELECT v.ID, v.CODE, v.DISCOUNT_TYPE, v.DISCOUNT_VALUE, v.MIN_ORDER,
                       v.MAX_DISCOUNT, v.STARTS_AT, v.ENDS_AT
                  FROM VOUCHER v
                 WHERE v.STATUS = 1
                   AND v.STARTS_AT <= LOCALTIMESTAMP
                   AND (v.ENDS_AT IS NULL OR v.ENDS_AT > LOCALTIMESTAMP)
                   AND v.USED_COUNT < v.USAGE_LIMIT
                """ + productFilter + """
                   AND EXISTS (
                       SELECT 1
                         FROM CUSTOMER c
                        WHERE c.ID = :customerId AND c.DELETE_FLAG = 0
                          AND (v.NEW_ACCOUNT_DAYS IS NULL OR
                               c.CREATED_AT >= LOCALTIMESTAMP - NUMTODSINTERVAL(v.NEW_ACCOUNT_DAYS, 'DAY'))
                          AND (v.NO_PREVIOUS_ORDERS = 0 OR NOT EXISTS (
                               SELECT 1 FROM BILL b
                                WHERE b.CUSTOMER_ID = c.ID AND b.DELETE_FLAG = 0
                                  AND b.STATUS NOT IN (4, 6)))
                          AND (v.MINIMUM_ORDERS IS NULL OR (
                               SELECT COUNT(*) FROM BILL b
                                WHERE b.CUSTOMER_ID = c.ID AND b.DELETE_FLAG = 0
                                  AND b.STATUS NOT IN (4, 6)) >= v.MINIMUM_ORDERS)
                   )
                 ORDER BY v.STARTS_AT DESC, v.ID DESC
                """, parameters, CustomerVoucherView.class);
    }

    public Optional<Map<String, Object>> findEligibleVoucher(
            String code, long customerId, BigDecimal eligibleSubtotal, boolean lock) {
        String query = """
                SELECT v.ID, v.DISCOUNT_TYPE, v.DISCOUNT_VALUE, v.MIN_ORDER, v.MAX_DISCOUNT
                  FROM VOUCHER v
                 WHERE v.CODE = :code AND v.STATUS = 1
                   AND v.STARTS_AT <= LOCALTIMESTAMP
                   AND (v.ENDS_AT IS NULL OR v.ENDS_AT > LOCALTIMESTAMP)
                   AND v.USED_COUNT < v.USAGE_LIMIT AND v.MIN_ORDER <= :subtotal
                   AND EXISTS (
                       SELECT 1
                         FROM CUSTOMER c
                        WHERE c.ID = :customerId AND c.DELETE_FLAG = 0
                          AND (v.NEW_ACCOUNT_DAYS IS NULL OR
                               c.CREATED_AT >= LOCALTIMESTAMP - NUMTODSINTERVAL(v.NEW_ACCOUNT_DAYS, 'DAY'))
                          AND (v.NO_PREVIOUS_ORDERS = 0 OR NOT EXISTS (
                               SELECT 1 FROM BILL b
                                WHERE b.CUSTOMER_ID = c.ID AND b.DELETE_FLAG = 0
                                  AND b.STATUS NOT IN (4, 6)))
                          AND (v.MINIMUM_ORDERS IS NULL OR (
                               SELECT COUNT(*) FROM BILL b
                                WHERE b.CUSTOMER_ID = c.ID AND b.DELETE_FLAG = 0
                                  AND b.STATUS NOT IN (4, 6)) >= v.MINIMUM_ORDERS)
                   )
                """ + (lock ? " FOR UPDATE" : "");
        return sql.maps(query, Map.of(
                        "code", code, "customerId", customerId, "subtotal", eligibleSubtotal))
                .stream().findFirst();
    }

    public int claimVoucher(long voucherId, long customerId, BigDecimal eligibleSubtotal) {
        return sql.update("""
                UPDATE VOUCHER v
                   SET USED_COUNT = USED_COUNT + 1
                 WHERE v.ID = :id AND v.STATUS = 1
                   AND v.STARTS_AT <= LOCALTIMESTAMP
                   AND (v.ENDS_AT IS NULL OR v.ENDS_AT > LOCALTIMESTAMP)
                   AND v.USED_COUNT < v.USAGE_LIMIT AND v.MIN_ORDER <= :subtotal
                   AND EXISTS (
                       SELECT 1
                         FROM CUSTOMER c
                        WHERE c.ID = :customerId AND c.DELETE_FLAG = 0
                          AND (v.NEW_ACCOUNT_DAYS IS NULL OR
                               c.CREATED_AT >= LOCALTIMESTAMP - NUMTODSINTERVAL(v.NEW_ACCOUNT_DAYS, 'DAY'))
                          AND (v.NO_PREVIOUS_ORDERS = 0 OR NOT EXISTS (
                               SELECT 1 FROM BILL b
                                WHERE b.CUSTOMER_ID = c.ID AND b.DELETE_FLAG = 0
                                  AND b.STATUS NOT IN (4, 6)))
                          AND (v.MINIMUM_ORDERS IS NULL OR (
                               SELECT COUNT(*) FROM BILL b
                                WHERE b.CUSTOMER_ID = c.ID AND b.DELETE_FLAG = 0
                                  AND b.STATUS NOT IN (4, 6)) >= v.MINIMUM_ORDERS)
                   )
                """, Map.of(
                "id", voucherId, "customerId", customerId, "subtotal", eligibleSubtotal));
    }

    public int availableStock(long productDetailId) {
        return sql.scalar("SELECT QUANTITY FROM PRODUCT_DETAIL WHERE ID=:id AND DELETE_FLAG=0 AND STATUS=1",
                Map.of("id", productDetailId), Integer.class).orElse(0);
    }

    /** Giữ chỗ nguyên tử; QUANTITY vẫn là số lượng còn bán được trên website. */
    public int reserveStock(long productDetailId, int qty) {
        String q = """
                UPDATE PRODUCT_DETAIL
                   SET QUANTITY = QUANTITY - :qty,
                       RESERVED_QUANTITY = RESERVED_QUANTITY + :qty,
                       STOCK_VERSION = STOCK_VERSION + 1
                 WHERE ID = :id AND QUANTITY >= :qty AND DELETE_FLAG = 0 AND STATUS = 1
                """;
        return sql.update(q, Map.of("id", productDetailId, "qty", qty));
    }

    public long insertBill(Map<String, Object> p) {
        String q = """
                INSERT INTO BILL (BILL_CODE, CUSTOMER_ID, ADDRESS_ID, RECEIVER_NAME, RECEIVER_PHONE,
                                  SHIPPING_ADDRESS, SUB_TOTAL, SHIPPING_FEE, DISCOUNT_AMOUNT,
                                  TOTAL_AMOUNT, PAYMENT_METHOD, NOTE, VOUCHER_CODE, STOCK_RESERVED)
                VALUES (:code, :customerId, :addressId, :receiverName, :receiverPhone,
                        :shippingAddress, :subTotal, :shippingFee, :discount,
                        :total, :paymentMethod, :note, :voucherCode, 1)
                """;
        return sql.insert(q, p);
    }

    public void insertBillDetail(long billId, long productDetailId, int qty, BigDecimal unitPrice) {
        String q = """
                INSERT INTO BILL_DETAIL (BILL_ID, PRODUCT_DETAIL_ID, QUANTITY, UNIT_PRICE, TOTAL_PRICE)
                VALUES (:billId, :pdId, :qty, :price, :total)
                """;
        Map<String, Object> p = new HashMap<>();
        p.put("billId", billId);
        p.put("pdId", productDetailId);
        p.put("qty", qty);
        p.put("price", unitPrice);
        p.put("total", unitPrice.multiply(BigDecimal.valueOf(qty)));
        sql.update(q, p);
    }

    public void insertHistory(long billId, Integer oldStatus, int newStatus, String note, Long managerId) {
        String q = """
                INSERT INTO BILL_HISTORY (BILL_ID, OLD_STATUS, NEW_STATUS, NOTE, MANAGER_ID)
                VALUES (:billId, :oldStatus, :newStatus, :note, :managerId)
                """;
        Map<String, Object> p = new HashMap<>();
        p.put("billId", billId);
        p.put("oldStatus", oldStatus);
        p.put("newStatus", newStatus);
        p.put("note", note);
        p.put("managerId", managerId);
        sql.update(q, p);
    }

    public void releaseReservedStockForBill(long billId) {
        int reservationClaimed = sql.update("""
                UPDATE BILL
                   SET STOCK_RESERVED = 0
                 WHERE ID = :billId AND STOCK_RESERVED = 1 AND DELETE_FLAG = 0
                """, Map.of("billId", billId));
        if (reservationClaimed == 0) return;

        Long expectedProducts = sql.scalar("""
                SELECT COUNT(DISTINCT PRODUCT_DETAIL_ID)
                  FROM BILL_DETAIL
                 WHERE BILL_ID = :billId AND DELETE_FLAG = 0
                """, Map.of("billId", billId), Long.class).orElse(0L);
        int releasedProducts = sql.update("""
                UPDATE PRODUCT_DETAIL pd
                   SET RESERVED_QUANTITY = RESERVED_QUANTITY - (
                       SELECT SUM(bd.QUANTITY)
                         FROM BILL_DETAIL bd
                        WHERE bd.BILL_ID = :billId
                          AND bd.PRODUCT_DETAIL_ID = pd.ID
                          AND bd.DELETE_FLAG = 0
                   ),
                       QUANTITY = QUANTITY + (
                       SELECT SUM(bd.QUANTITY)
                         FROM BILL_DETAIL bd
                        WHERE bd.BILL_ID = :billId
                          AND bd.PRODUCT_DETAIL_ID = pd.ID
                          AND bd.DELETE_FLAG = 0
                   ),
                       STOCK_VERSION = STOCK_VERSION + 1
                 WHERE EXISTS (
                       SELECT 1
                         FROM BILL_DETAIL bd
                        WHERE bd.BILL_ID = :billId
                          AND bd.PRODUCT_DETAIL_ID = pd.ID
                          AND bd.DELETE_FLAG = 0
                 )
                   AND RESERVED_QUANTITY >= (
                       SELECT SUM(bd.QUANTITY)
                         FROM BILL_DETAIL bd
                        WHERE bd.BILL_ID = :billId
                          AND bd.PRODUCT_DETAIL_ID = pd.ID
                          AND bd.DELETE_FLAG = 0
                   )
                """, Map.of("billId", billId));
        if (releasedProducts != expectedProducts) {
            throw new IllegalStateException("Không thể giải phóng đủ tồn kho giữ chỗ cho đơn hàng id=" + billId);
        }
    }

    public int cancelUnconfirmedCodOrder(long billId, long customerId) {
        return sql.update("""
                UPDATE BILL
                   SET STATUS = 4
                 WHERE ID = :billId AND CUSTOMER_ID = :customerId
                   AND STATUS = 0 AND PAYMENT_METHOD = 'COD'
                   AND NVL(PAYMENT_STATUS, 0) = 0 AND DISPATCHED = 0
                   AND DELETE_FLAG = 0
                """, Map.of("billId", billId, "customerId", customerId));
    }

    public void completePendingCancellationRequests(long billId) {
        sql.update("""
                UPDATE BILL_CUSTOMER_REQUEST
                   SET STATUS = 'APPROVED',
                       RESPONSE_NOTE = 'Đơn đã được khách hàng hủy trực tiếp trước khi cửa hàng xác nhận.',
                       REVIEWED_AT = LOCALTIMESTAMP
                 WHERE BILL_ID = :billId AND REQUEST_TYPE = 'CANCEL' AND STATUS = 'PENDING'
                """, Map.of("billId", billId));
    }

    public int updateCashPaymentStatus(long billId, int oldPaymentStatus, int newPaymentStatus) {
        return sql.update("""
                UPDATE BILL
                   SET PAYMENT_STATUS = :newStatus
                 WHERE ID = :id
                   AND PAYMENT_METHOD = 'COD'
                   AND PAYMENT_STATUS = :oldStatus
                   AND DELETE_FLAG = 0
                """, Map.of("id", billId, "oldStatus", oldPaymentStatus, "newStatus", newPaymentStatus));
    }

    public void insertCashPaymentHistory(long billId, BigDecimal amount, int status,
                                         String note, boolean paid) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("billId", billId);
        parameters.put("amount", amount);
        parameters.put("status", status);
        parameters.put("note", note);
        parameters.put("paidAt", paid ? java.sql.Timestamp.from(java.time.Instant.now()) : null);
        sql.update("""
                INSERT INTO PAYMENT_HISTORY (BILL_ID, AMOUNT, PAYMENT_METHOD, STATUS, PAID_AT, NOTE)
                VALUES (:billId, :amount, 'COD', :status, :paidAt, :note)
                """, parameters);
    }

    public Optional<SePayPaymentAttempt> findPendingSePayPayment(long billId) {
        return sql.one("""
                SELECT PH.TRANSACTION_CODE AS INVOICE_NUMBER, PH.BILL_ID, PH.AMOUNT, PH.STATUS
                  FROM PAYMENT_HISTORY PH
                 WHERE PH.BILL_ID = :billId
                   AND PH.PAYMENT_METHOD = 'SEPAY'
                   AND PH.STATUS = 0
                   AND PH.DELETE_FLAG = 0
                 ORDER BY PH.CREATED_AT DESC, PH.ID DESC
                FETCH FIRST 1 ROWS ONLY
                """, Map.of("billId", billId), SePayPaymentAttempt.class);
    }

    public Optional<SePayPaymentAttempt> findSePayPayment(String invoiceNumber) {
        return sql.one("""
                SELECT PH.TRANSACTION_CODE AS INVOICE_NUMBER, PH.BILL_ID, PH.AMOUNT, PH.STATUS
                  FROM PAYMENT_HISTORY PH
                 WHERE PH.TRANSACTION_CODE = :invoiceNumber
                   AND PH.PAYMENT_METHOD = 'SEPAY'
                   AND PH.DELETE_FLAG = 0
                """, Map.of("invoiceNumber", invoiceNumber), SePayPaymentAttempt.class);
    }

    public void insertSePayPayment(long billId, BigDecimal amount, String invoiceNumber) {
        sql.update("""
                INSERT INTO PAYMENT_HISTORY (BILL_ID, AMOUNT, PAYMENT_METHOD, TRANSACTION_CODE, STATUS, NOTE)
                VALUES (:billId, :amount, 'SEPAY', :invoiceNumber, 0, 'Đang chờ thanh toán SePay')
                """, Map.of("billId", billId, "amount", amount, "invoiceNumber", invoiceNumber));
    }

    public int updateSePayPaymentStatus(String invoiceNumber, int oldStatus, int newStatus, String note) {
        return sql.update("""
                UPDATE PAYMENT_HISTORY
                   SET STATUS = :newStatus,
                       PAID_AT = CASE WHEN :newStatus = 1 THEN SYSTIMESTAMP ELSE PAID_AT END,
                       NOTE = :note
                 WHERE TRANSACTION_CODE = :invoiceNumber
                   AND PAYMENT_METHOD = 'SEPAY'
                   AND STATUS = :oldStatus
                   AND DELETE_FLAG = 0
                """, Map.of("invoiceNumber", invoiceNumber, "oldStatus", oldStatus,
                "newStatus", newStatus, "note", note));
    }

    public int markSePayBillPaid(long billId) {
        return sql.update("""
                UPDATE BILL
                   SET PAYMENT_STATUS = 1
                 WHERE ID = :billId
                   AND PAYMENT_METHOD = 'SEPAY'
                   AND PAYMENT_STATUS = 0
                   AND DELETE_FLAG = 0
                """, Map.of("billId", billId));
    }

    // ====================== ENTITY (1 bảng, trả về entity) ======================

    private static final String SELECT_BILL = """
            SELECT ID, BILL_CODE, CUSTOMER_ID, ADDRESS_ID, RECEIVER_NAME, RECEIVER_PHONE,
                   SHIPPING_ADDRESS, SUB_TOTAL, SHIPPING_FEE, DISCOUNT_AMOUNT, TOTAL_AMOUNT,
                   PAYMENT_METHOD, PAYMENT_STATUS, STATUS, NOTE, HANDLED_BY,
                   CREATED_AT, UPDATED_AT
              FROM BILL
            """;

    public Optional<Bill> findById(long id) {
        return sql.one(SELECT_BILL + " WHERE ID = :id AND DELETE_FLAG = 0", Map.of("id", id), Bill.class);
    }

    public Optional<Bill> findByIdAndCustomer(long id, long customerId) {
        return sql.one(SELECT_BILL + " WHERE ID = :id AND CUSTOMER_ID = :customerId AND DELETE_FLAG = 0",
                Map.of("id", id, "customerId", customerId), Bill.class);
    }

    public Optional<Bill> lockById(long id) {
        return sql.one(SELECT_BILL + " WHERE ID = :id AND DELETE_FLAG = 0 FOR UPDATE",
                Map.of("id", id), Bill.class);
    }

    public Optional<Bill> lockByIdAndCustomer(long id, long customerId) {
        return sql.one(SELECT_BILL + " WHERE ID = :id AND CUSTOMER_ID = :customerId AND DELETE_FLAG = 0 FOR UPDATE",
                Map.of("id", id, "customerId", customerId), Bill.class);
    }

    public List<Bill> findByCustomer(long customerId) {
        return sql.list(SELECT_BILL + " WHERE CUSTOMER_ID = :cid AND DELETE_FLAG = 0 ORDER BY CREATED_AT DESC",
                Map.of("cid", customerId), Bill.class);
    }

    public List<Bill> findAll() {
        return sql.list(SELECT_BILL + " WHERE DELETE_FLAG = 0 ORDER BY CREATED_AT DESC, ID DESC",
                Map.of(), Bill.class);
    }

    public List<BillDetail> findDetails(long billId) {
        String q = """
                SELECT ID, BILL_ID, PRODUCT_DETAIL_ID, QUANTITY, UNIT_PRICE, TOTAL_PRICE
                  FROM BILL_DETAIL
                 WHERE BILL_ID = :billId AND DELETE_FLAG = 0
                 ORDER BY ID
                """;
        return sql.list(q, Map.of("billId", billId), BillDetail.class);
    }

    public List<BillHistoryView> findHistory(long billId) {
        return sql.list("""
                SELECT ID, OLD_STATUS, NEW_STATUS, NOTE, CREATED_AT
                  FROM BILL_HISTORY
                 WHERE BILL_ID = :billId AND DELETE_FLAG = 0
                 ORDER BY CREATED_AT DESC, ID DESC
                """, Map.of("billId", billId), BillHistoryView.class);
    }

    // ====================== VIEW (JOIN nhiều bảng, trả về view) ======================

    public List<BillLineView> findLineViews(long billId) {
        String q = """
                SELECT bd.ID, bd.PRODUCT_DETAIL_ID, p.PRODUCT_NAME, c.COLOR_NAME,
                       pd.SIZE_NAME, pd.SKU, bd.QUANTITY, bd.UNIT_PRICE, bd.TOTAL_PRICE
                  FROM BILL_DETAIL bd
                  JOIN PRODUCT_DETAIL pd ON pd.ID = bd.PRODUCT_DETAIL_ID
                  JOIN PRODUCT p         ON p.ID  = pd.PRODUCT_ID
                  JOIN COLOR c           ON c.ID  = pd.COLOR_ID
                 WHERE bd.BILL_ID = :billId AND bd.DELETE_FLAG = 0
                 ORDER BY bd.ID
                """;
        return sql.list(q, Map.of("billId", billId), BillLineView.class);
    }

    /** Đổi trạng thái; điều kiện STATUS = :oldStatus tránh ghi đè khi 2 người cùng thao tác. */
    public int updateStatus(long billId, int oldStatus, int newStatus, Long managerId) {
        String q = """
                UPDATE BILL SET STATUS = :newStatus, HANDLED_BY = NVL(:managerId, HANDLED_BY)
                 WHERE ID = :id AND STATUS = :oldStatus AND DELETE_FLAG = 0
                """;
        Map<String, Object> p = new HashMap<>();
        p.put("id", billId);
        p.put("oldStatus", oldStatus);
        p.put("newStatus", newStatus);
        p.put("managerId", managerId);
        return sql.update(q, p);
    }
}
