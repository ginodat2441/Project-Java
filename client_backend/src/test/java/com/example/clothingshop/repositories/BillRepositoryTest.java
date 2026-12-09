package com.example.clothingshop.repositories;

import com.example.clothingshop.common.SqlHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BillRepositoryTest {

    private RecordingSqlHelper sql;

    private BillRepository repository;

    @BeforeEach
    void setUp() {
        sql = new RecordingSqlHelper();
        repository = new BillRepository(sql);
    }

    @Test
    void reserveStockDecreasesAvailableAndIncreasesReservedAtomically() {
        sql.updateResults.add(1);

        assertEquals(1, repository.reserveStock(345, 1));

        assertEquals(Map.of("id", 345L, "qty", 1), sql.parameters.get(0));
        assertTrue(sql.statements.get(0).contains("QUANTITY = QUANTITY - :qty"));
        assertTrue(sql.statements.get(0).contains("RESERVED_QUANTITY = RESERVED_QUANTITY + :qty"));
        assertTrue(sql.statements.get(0).contains("QUANTITY >= :qty"));
    }

    @Test
    void availableVouchersKeepUnrestrictedAndMatchAnyCheckoutProduct() {
        repository.findAvailableVouchers(7L, List.of(12L, 34L, 12L));

        String query = sql.statements.get(0);
        assertTrue(query.contains("NOT EXISTS"));
        assertTrue(query.contains("FROM VOUCHER_PRODUCT vp"));
        assertTrue(query.contains("OR EXISTS"));
        assertTrue(query.contains("JOIN PRODUCT_DETAIL pd ON pd.PRODUCT_ID = vp.PRODUCT_ID"));
        assertTrue(query.contains("pd.ID IN (:productDetailIds)"));
        assertEquals(7L, sql.parameters.get(0).get("customerId"));
        assertEquals(List.of(12L, 34L), sql.parameters.get(0).get("productDetailIds"));
    }

    @Test
    void availableVouchersWithoutCheckoutItemsDoNotFilterProductSpecificVouchers() {
        repository.findAvailableVouchers(7L);

        assertFalse(sql.statements.get(0).contains("VOUCHER_PRODUCT"));
        assertEquals(Map.of("customerId", 7L), sql.parameters.get(0));
    }

    @Test
    void checkoutProductDataLoadsCurrentPriceAndProductIdForAllVariantsInOneQuery() {
        Map<String, Object> row = new HashMap<>();
        row.put("PRODUCT_DETAIL_ID", 12L);
        row.put("PRODUCT_ID", 4L);
        row.put("PRICE", java.math.BigDecimal.valueOf(25000));
        sql.mapResults.add(List.of(row));

        assertEquals(
                Map.of(12L, new BillRepository.CheckoutProductData(
                        4L, java.math.BigDecimal.valueOf(25000))),
                repository.findCheckoutProductData(List.of(12L, 12L, 13L)));
        assertTrue(sql.statements.get(0).contains("pd.PRICE"));
        assertTrue(sql.statements.get(0).contains("pd.ID IN (:productDetailIds)"));
        assertEquals(List.of(12L, 13L), sql.parameters.get(0).get("productDetailIds"));
    }

    @Test
    void releaseReservationUpdatesQuantityAndReservedOnlyOnce() {
        sql.updateResults.addAll(List.of(1, 1));
        sql.expectedProducts = 1L;

        repository.releaseReservedStockForBill(81);

        assertTrue(sql.statements.get(0).contains("STOCK_RESERVED = 0"));
        assertTrue(sql.statements.get(1).contains("RESERVED_QUANTITY = RESERVED_QUANTITY -"));
        assertTrue(sql.statements.get(1).contains("QUANTITY = QUANTITY +"));
    }

    @Test
    void releaseReservationDoesNothingWhenBillHasNoActiveReservation() {
        sql.updateResults.add(0);

        repository.releaseReservedStockForBill(81);

        assertEquals(1, sql.statements.size());
        assertEquals(0, sql.scalarCalls);
    }

    @Test
    void releaseReservationFailsWhenNotAllBillProductsCanBeReleased() {
        sql.updateResults.addAll(List.of(1, 0));
        sql.expectedProducts = 1L;

        Assertions.assertThrows(IllegalStateException.class,
                () -> repository.releaseReservedStockForBill(81));
    }

    private static final class RecordingSqlHelper extends SqlHelper {
        private final List<String> statements = new ArrayList<>();
        private final List<Map<String, ?>> parameters = new ArrayList<>();
        private final Deque<Integer> updateResults = new ArrayDeque<>();
        private final Deque<List<Map<String, Object>>> mapResults = new ArrayDeque<>();
        private Long expectedProducts;
        private int scalarCalls;

        private RecordingSqlHelper() {
            super(null);
        }

        @Override
        public int update(String statement, Map<String, ?> parameters) {
            this.statements.add(statement);
            this.parameters.add(parameters);
            return updateResults.removeFirst();
        }

        @Override
        public <T> List<T> list(String statement, Map<String, ?> parameters, Class<T> type) {
            this.statements.add(statement);
            this.parameters.add(parameters);
            return List.of();
        }

        @Override
        public List<Map<String, Object>> maps(String statement, Map<String, ?> parameters) {
            this.statements.add(statement);
            this.parameters.add(parameters);
            return mapResults.removeFirst();
        }

        @Override
        public <T> Optional<T> scalar(String statement, Map<String, ?> parameters, Class<T> type) {
            scalarCalls++;
            return Optional.of(type.cast(expectedProducts));
        }
    }
}
