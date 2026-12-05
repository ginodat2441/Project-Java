package com.example.clothingshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.clothingshop.common.SqlHelper;
import com.example.clothingshop.repositories.BillRepository;
import com.example.clothingshop.view.BillView;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OrderRequestServiceTest {
    private static final long CUSTOMER_ID = 7L;
    private static final long BILL_ID = 15L;
    private static final String REASON = "Khách đổi ý trước khi xác nhận.";

    @Test
    void unconfirmedCodCancellationUsesImmediateCancelInsteadOfCreatingRequest() {
        var sql = new RequestSqlHelper("COD", 0);
        var bills = new RecordingBillService();
        var service = new OrderRequestService(sql, bills);

        var result = service.create(CUSTOMER_ID,
                new OrderRequestService.Request(BILL_ID, "CANCEL", REASON));

        assertTrue(result.cancelled());
        assertNull(result.requestId());
        assertEquals(CUSTOMER_ID, bills.cancelledCustomer);
        assertEquals(BILL_ID, bills.cancelledBill);
        assertEquals(REASON, bills.cancellationReason);
        assertEquals(0, sql.insertCount);
    }

    @Test
    void otherPaymentMethodsKeepAdminApprovalRequestFlow() {
        var sql = new RequestSqlHelper("SEPAY", 0);
        var bills = new RecordingBillService();
        var service = new OrderRequestService(sql, bills);

        var result = service.create(CUSTOMER_ID,
                new OrderRequestService.Request(BILL_ID, "CANCEL", REASON));

        assertFalse(result.cancelled());
        assertEquals(42L, result.requestId());
        assertNull(bills.cancelledBill);
        assertEquals(1, sql.insertCount);
    }

    private static final class RequestSqlHelper extends SqlHelper {
        private final String paymentMethod;
        private final int status;
        private int insertCount;

        private RequestSqlHelper(String paymentMethod, int status) {
            super(null);
            this.paymentMethod = paymentMethod;
            this.status = status;
        }

        @Override
        public <T> Optional<T> scalar(String query, Map<String, ?> params, Class<T> type) {
            return Optional.of(type.cast(BILL_ID));
        }

        @Override
        public List<Map<String, Object>> maps(String query, Map<String, ?> params) {
            if (query.contains("BILL_CUSTOMER_REQUEST") || query.contains("BILL_REFUND")) {
                return List.of();
            }
            return List.of(Map.of(
                    "BILL_ID", BILL_ID,
                    "STATUS", status,
                    "DISPATCHED", 0,
                    "PAYMENT_METHOD", paymentMethod,
                    "PAYMENT_STATUS", 0,
                    "CAN_RETURN", 0,
                    "RETURN_STATUS", "NONE"));
        }

        @Override
        public long insert(String query, Map<String, ?> params) {
            insertCount++;
            return 42L;
        }

        @Override
        public int update(String query, Map<String, ?> params) {
            return 1;
        }
    }

    private static final class RecordingBillService extends BillService {
        private Long cancelledCustomer;
        private Long cancelledBill;
        private String cancellationReason;

        private RecordingBillService() {
            super(new BillRepository(null), new SePayService(""), BigDecimal.valueOf(30000));
        }

        @Override
        public BillView cancel(long customerId, long billId, String reason) {
            cancelledCustomer = customerId;
            cancelledBill = billId;
            cancellationReason = reason;
            return null;
        }
    }
}
