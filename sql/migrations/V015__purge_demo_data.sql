SET DEFINE OFF;
SET SERVEROUTPUT ON;
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK;

-- Run manually as CLOTHING_SHOP after taking a backup and stopping application writers.
-- This removes only the positively identified demo catalog, customer, order, and stock rows
-- from ora_data.sql. MANAGER, MANAGER_ROLE, MANAGER_PASSWORD_RESET, ROLES, and generic
-- COLOR/MATERIAL lookup rows are intentionally left untouched.
DECLARE
  TYPE t_ids IS TABLE OF NUMBER INDEX BY PLS_INTEGER;

  l_product_ids  t_ids;
  l_detail_ids   t_ids;
  l_customer_ids t_ids;
  l_bill_ids     t_ids;
  l_document_ids t_ids;
  l_image_ids    t_ids;
  l_category_ids t_ids;
  l_brand_ids    t_ids;
  l_voucher_ids  t_ids;
  v_applied      PLS_INTEGER;
  v_bad          PLS_INTEGER;
  v_references   PLS_INTEGER;
BEGIN
  SELECT COUNT(*)
    INTO v_applied
    FROM SHOP_MIGRATION
   WHERE VERSION = 'V015';

  IF v_applied = 0 THEN
    SELECT COUNT(*)
      INTO v_bad
      FROM PRODUCT p
     WHERE (p.ID BETWEEN 219 AND 234
            AND (p.PRODUCT_CODE IS NULL
                 OR p.PRODUCT_CODE <> ('SP' || TO_CHAR(p.ID - 114, 'FM000'))))
        OR (p.ID = 261 AND (p.PRODUCT_CODE IS NULL OR p.PRODUCT_CODE <> 'SP130'))
        OR (p.PRODUCT_CODE BETWEEN 'SP105' AND 'SP120'
            AND p.ID <> TO_NUMBER(SUBSTR(p.PRODUCT_CODE, 3)) + 114)
        OR (p.PRODUCT_CODE = 'SP130' AND p.ID <> 261);
    IF v_bad > 0 THEN
      RAISE_APPLICATION_ERROR(-20015, 'V015 stopped: demo product IDs/codes do not match ora_data.sql.');
    END IF;

    SELECT COUNT(*)
      INTO v_bad
      FROM CUSTOMER c
     WHERE c.ID BETWEEN 165 AND 188
       AND (c.USER_ID IS NULL
            OR c.USER_ID <> c.ID - 37
            OR c.CREATED_AT IS NULL
            OR c.CREATED_AT < TIMESTAMP '2026-11-08 16:45:23'
            OR c.CREATED_AT >= TIMESTAMP '2026-11-08 16:45:24');
    IF v_bad > 0 THEN
      RAISE_APPLICATION_ERROR(-20015, 'V015 stopped: demo customer IDs do not match ora_data.sql.');
    END IF;

    SELECT COUNT(*)
      INTO v_bad
      FROM USERS u
     WHERE u.ID BETWEEN 128 AND 151
       AND (u.ROLE_ID IS NULL
            OR u.ROLE_ID <> 1
            OR u.CREATED_AT IS NULL
            OR u.CREATED_AT < TIMESTAMP '2026-11-08 16:45:23'
            OR u.CREATED_AT >= TIMESTAMP '2026-11-08 16:45:24');
    IF v_bad > 0 THEN
      RAISE_APPLICATION_ERROR(-20015, 'V015 stopped: demo customer login IDs do not match ora_data.sql.');
    END IF;

    SELECT COUNT(*)
      INTO v_bad
      FROM CATEGORY c
     WHERE (c.ID = 153 AND (c.CATEGORY_NAME IS NULL OR c.CATEGORY_NAME <> N'Thời trang demo'))
        OR (c.ID = 154 AND (c.PARENT_ID IS NULL OR c.PARENT_ID <> 153
                            OR c.CATEGORY_NAME IS NULL OR c.CATEGORY_NAME <> N'Áo thun'))
        OR (c.ID = 155 AND (c.PARENT_ID IS NULL OR c.PARENT_ID <> 153
                            OR c.CATEGORY_NAME IS NULL OR c.CATEGORY_NAME <> N'Áo sơ mi'))
        OR (c.ID = 156 AND (c.PARENT_ID IS NULL OR c.PARENT_ID <> 153
                            OR c.CATEGORY_NAME IS NULL OR c.CATEGORY_NAME <> N'Quần jeans'))
        OR (c.ID = 157 AND (c.PARENT_ID IS NULL OR c.PARENT_ID <> 153
                            OR c.CATEGORY_NAME IS NULL OR c.CATEGORY_NAME <> N'Quần short'))
        OR (c.ID = 158 AND (c.PARENT_ID IS NULL OR c.PARENT_ID <> 153
                            OR c.CATEGORY_NAME IS NULL OR c.CATEGORY_NAME <> N'Áo khoác'))
        OR (c.ID = 159 AND (c.PARENT_ID IS NULL OR c.PARENT_ID <> 153
                            OR c.CATEGORY_NAME IS NULL OR c.CATEGORY_NAME <> N'Váy và phụ kiện'))
        OR (c.ID = 160 AND (c.PARENT_ID IS NULL OR c.PARENT_ID <> 153
                            OR c.CATEGORY_NAME IS NULL OR c.CATEGORY_NAME <> N'Bộ sưu tập đã ẩn'))
        OR (c.CATEGORY_NAME = N'Thời trang demo' AND c.ID <> 153);
    IF v_bad > 0 THEN
      RAISE_APPLICATION_ERROR(-20015, 'V015 stopped: demo category IDs do not match ora_data.sql.');
    END IF;

    SELECT COUNT(*)
      INTO v_bad
      FROM BRAND b
     WHERE (b.ID = 56 AND b.BRAND_NAME <> N'Demo Wear 1')
        OR (b.ID = 57 AND b.BRAND_NAME <> N'Demo Wear 2')
        OR (b.ID = 58 AND b.BRAND_NAME <> N'Demo Wear 3')
        OR (b.ID BETWEEN 56 AND 58 AND b.BRAND_NAME IS NULL)
        OR (b.BRAND_NAME IN (N'Demo Wear 1', N'Demo Wear 2', N'Demo Wear 3')
            AND b.ID NOT IN (56, 57, 58));
    IF v_bad > 0 THEN
      RAISE_APPLICATION_ERROR(-20015, 'V015 stopped: demo brand IDs do not match ora_data.sql.');
    END IF;

    SELECT COUNT(*)
      INTO v_bad
      FROM VOUCHER v
     WHERE (v.ID BETWEEN 159 AND 163
            AND v.CODE IS NULL)
        OR (v.ID = 159 AND v.CODE <> 'DEMO10')
        OR (v.ID = 160 AND v.CODE <> 'DEMO50K')
        OR (v.ID = 161 AND v.CODE <> 'HETHAN')
        OR (v.ID = 162 AND v.CODE <> 'SAPMO')
        OR (v.ID = 163 AND v.CODE <> 'TATMA')
        OR (v.CODE IN ('DEMO10', 'DEMO50K', 'HETHAN', 'SAPMO', 'TATMA')
            AND v.ID NOT BETWEEN 159 AND 163);
    IF v_bad > 0 THEN
      RAISE_APPLICATION_ERROR(-20015, 'V015 stopped: demo voucher IDs do not match ora_data.sql.');
    END IF;

    SELECT COUNT(*)
      INTO v_bad
      FROM CATEGORY c
     WHERE c.PARENT_ID IN (153, 154, 155, 156, 157, 158, 159, 160)
       AND c.ID NOT IN (154, 155, 156, 157, 158, 159, 160);
    IF v_bad > 0 THEN
      RAISE_APPLICATION_ERROR(-20015, 'V015 stopped: the demo category tree has additional children.');
    END IF;

    SELECT COUNT(*)
      INTO v_bad
      FROM PRODUCT p
     WHERE p.CATEGORY_ID IN (153, 154, 155, 156, 157, 158, 159, 160)
       AND NOT ((p.ID BETWEEN 219 AND 234 AND p.PRODUCT_CODE BETWEEN 'SP105' AND 'SP120')
                OR (p.ID = 261 AND p.PRODUCT_CODE = 'SP130'));
    IF v_bad > 0 THEN
      RAISE_APPLICATION_ERROR(-20015, 'V015 stopped: a non-demo product uses the demo category tree.');
    END IF;

    SELECT COUNT(*)
      INTO v_bad
      FROM PRODUCT p
     WHERE p.BRAND_ID IN (56, 57, 58)
       AND NOT ((p.ID BETWEEN 219 AND 234 AND p.PRODUCT_CODE BETWEEN 'SP105' AND 'SP120')
                OR (p.ID = 261 AND p.PRODUCT_CODE = 'SP130'));
    IF v_bad > 0 THEN
      RAISE_APPLICATION_ERROR(-20015, 'V015 stopped: a non-demo product uses a demo brand.');
    END IF;

    SELECT p.ID
      BULK COLLECT INTO l_product_ids
      FROM PRODUCT p
     WHERE (p.ID BETWEEN 219 AND 234 AND p.PRODUCT_CODE BETWEEN 'SP105' AND 'SP120')
        OR (p.ID = 261 AND p.PRODUCT_CODE = 'SP130');

    SELECT pd.ID
      BULK COLLECT INTO l_detail_ids
      FROM PRODUCT_DETAIL pd
     WHERE pd.PRODUCT_ID IN (
       SELECT p.ID
         FROM PRODUCT p
        WHERE (p.ID BETWEEN 219 AND 234 AND p.PRODUCT_CODE BETWEEN 'SP105' AND 'SP120')
           OR (p.ID = 261 AND p.PRODUCT_CODE = 'SP130')
     );

    SELECT c.ID
      BULK COLLECT INTO l_customer_ids
      FROM CUSTOMER c
     WHERE c.ID BETWEEN 165 AND 188
       AND c.USER_ID = c.ID - 37
       AND c.CREATED_AT >= TIMESTAMP '2026-11-08 16:45:23'
       AND c.CREATED_AT < TIMESTAMP '2026-11-08 16:45:24';

    SELECT b.ID
      BULK COLLECT INTO l_brand_ids
      FROM BRAND b
     WHERE (b.ID = 56 AND b.BRAND_NAME = N'Demo Wear 1')
        OR (b.ID = 57 AND b.BRAND_NAME = N'Demo Wear 2')
        OR (b.ID = 58 AND b.BRAND_NAME = N'Demo Wear 3');

    SELECT c.ID
      BULK COLLECT INTO l_category_ids
      FROM CATEGORY c
     WHERE (c.ID = 153 AND c.CATEGORY_NAME = N'Thời trang demo')
        OR (c.ID = 154 AND c.PARENT_ID = 153 AND c.CATEGORY_NAME = N'Áo thun')
        OR (c.ID = 155 AND c.PARENT_ID = 153 AND c.CATEGORY_NAME = N'Áo sơ mi')
        OR (c.ID = 156 AND c.PARENT_ID = 153 AND c.CATEGORY_NAME = N'Quần jeans')
        OR (c.ID = 157 AND c.PARENT_ID = 153 AND c.CATEGORY_NAME = N'Quần short')
        OR (c.ID = 158 AND c.PARENT_ID = 153 AND c.CATEGORY_NAME = N'Áo khoác')
        OR (c.ID = 159 AND c.PARENT_ID = 153 AND c.CATEGORY_NAME = N'Váy và phụ kiện')
        OR (c.ID = 160 AND c.PARENT_ID = 153 AND c.CATEGORY_NAME = N'Bộ sưu tập đã ẩn');

    SELECT v.ID
      BULK COLLECT INTO l_voucher_ids
      FROM VOUCHER v
     WHERE v.ID BETWEEN 159 AND 163
       AND v.CODE IN ('DEMO10', 'DEMO50K', 'HETHAN', 'SAPMO', 'TATMA');

    SELECT b.ID
      BULK COLLECT INTO l_bill_ids
      FROM BILL b
     WHERE b.BILL_CODE LIKE 'DEMO-HD-%'
        OR b.CUSTOMER_ID IN (
             SELECT c.ID
               FROM CUSTOMER c
              WHERE c.ID BETWEEN 165 AND 188
                AND c.USER_ID = c.ID - 37
                AND c.CREATED_AT >= TIMESTAMP '2026-11-08 16:45:23'
                AND c.CREATED_AT < TIMESTAMP '2026-11-08 16:45:24'
           )
        OR EXISTS (
             SELECT 1
               FROM BILL_DETAIL bd
               JOIN PRODUCT_DETAIL pd ON pd.ID = bd.PRODUCT_DETAIL_ID
              WHERE bd.BILL_ID = b.ID
                AND pd.PRODUCT_ID IN (
                  SELECT p.ID
                    FROM PRODUCT p
                   WHERE (p.ID BETWEEN 219 AND 234 AND p.PRODUCT_CODE BETWEEN 'SP105' AND 'SP120')
                      OR (p.ID = 261 AND p.PRODUCT_CODE = 'SP130')
                )
           );

    SELECT d.ID
      BULK COLLECT INTO l_document_ids
      FROM INVENTORY_DOCUMENT d
     START WITH d.ID IN (
       SELECT d0.ID
         FROM INVENTORY_DOCUMENT d0
        WHERE d0.BILL_ID IN (
                SELECT b.ID
                  FROM BILL b
                 WHERE b.BILL_CODE LIKE 'DEMO-HD-%'
                    OR b.CUSTOMER_ID IN (
                         SELECT c.ID
                           FROM CUSTOMER c
                          WHERE c.ID BETWEEN 165 AND 188
                            AND c.USER_ID = c.ID - 37
                            AND c.CREATED_AT >= TIMESTAMP '2026-11-08 16:45:23'
                            AND c.CREATED_AT < TIMESTAMP '2026-11-08 16:45:24'
                       )
                    OR EXISTS (
                         SELECT 1
                           FROM BILL_DETAIL bd
                           JOIN PRODUCT_DETAIL pd ON pd.ID = bd.PRODUCT_DETAIL_ID
                          WHERE bd.BILL_ID = b.ID
                            AND pd.PRODUCT_ID IN (
                              SELECT p.ID
                                FROM PRODUCT p
                               WHERE (p.ID BETWEEN 219 AND 234 AND p.PRODUCT_CODE BETWEEN 'SP105' AND 'SP120')
                                  OR (p.ID = 261 AND p.PRODUCT_CODE = 'SP130')
                            )
                       )
              )
           OR EXISTS (
                SELECT 1
                  FROM INVENTORY_DOCUMENT_LINE l
                  JOIN PRODUCT_DETAIL pd ON pd.ID = l.PRODUCT_DETAIL_ID
                 WHERE l.DOCUMENT_ID = d0.ID
                   AND pd.PRODUCT_ID IN (
                     SELECT p.ID
                       FROM PRODUCT p
                      WHERE (p.ID BETWEEN 219 AND 234 AND p.PRODUCT_CODE BETWEEN 'SP105' AND 'SP120')
                         OR (p.ID = 261 AND p.PRODUCT_CODE = 'SP130')
                   )
              )
     )
     CONNECT BY NOCYCLE PRIOR d.ID = d.SOURCE_ID;

    SELECT pi.ID
      BULK COLLECT INTO l_image_ids
      FROM PRODUCT_IMAGE pi
     WHERE pi.PRODUCT_ID IN (
       SELECT p.ID
         FROM PRODUCT p
        WHERE (p.ID BETWEEN 219 AND 234 AND p.PRODUCT_CODE BETWEEN 'SP105' AND 'SP120')
           OR (p.ID = 261 AND p.PRODUCT_CODE = 'SP130')
     );

    IF l_bill_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_bill_ids.COUNT LOOP
        DELETE FROM ADMIN_AUDIT
         WHERE OBJECT_TYPE = 'BILL'
           AND OBJECT_ID = l_bill_ids(i);
        DELETE FROM V008_BACKUP_AUDIT
         WHERE OBJECT_TYPE = 'BILL'
           AND OBJECT_ID = l_bill_ids(i);
      END LOOP;
    END IF;

    IF l_document_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_document_ids.COUNT LOOP
        DELETE FROM ADMIN_AUDIT
         WHERE OBJECT_TYPE = 'INVENTORY_DOCUMENT'
           AND OBJECT_ID = l_document_ids(i);
        DELETE FROM V008_BACKUP_AUDIT
         WHERE OBJECT_TYPE = 'INVENTORY_DOCUMENT'
           AND OBJECT_ID = l_document_ids(i);
      END LOOP;
    END IF;

    IF l_product_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_product_ids.COUNT LOOP
        DELETE FROM ADMIN_AUDIT
         WHERE OBJECT_TYPE = 'PRODUCT'
           AND OBJECT_ID = l_product_ids(i);
        DELETE FROM V008_BACKUP_AUDIT
         WHERE OBJECT_TYPE = 'PRODUCT'
           AND OBJECT_ID = l_product_ids(i);
      END LOOP;
    END IF;

    IF l_image_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_image_ids.COUNT LOOP
        DELETE FROM ADMIN_AUDIT
         WHERE OBJECT_TYPE = 'PRODUCT_IMAGE'
           AND OBJECT_ID = l_image_ids(i);
        DELETE FROM V008_BACKUP_AUDIT
         WHERE OBJECT_TYPE = 'PRODUCT_IMAGE'
           AND OBJECT_ID = l_image_ids(i);
      END LOOP;
    END IF;

    IF l_category_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_category_ids.COUNT LOOP
        DELETE FROM ADMIN_AUDIT
         WHERE OBJECT_TYPE = 'CATEGORY'
           AND OBJECT_ID = l_category_ids(i);
        DELETE FROM V008_BACKUP_AUDIT
         WHERE OBJECT_TYPE = 'CATEGORY'
           AND OBJECT_ID = l_category_ids(i);
      END LOOP;
    END IF;

    IF l_brand_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_brand_ids.COUNT LOOP
        DELETE FROM ADMIN_AUDIT
         WHERE OBJECT_TYPE = 'BRAND'
           AND OBJECT_ID = l_brand_ids(i);
        DELETE FROM V008_BACKUP_AUDIT
         WHERE OBJECT_TYPE = 'BRAND'
           AND OBJECT_ID = l_brand_ids(i);
      END LOOP;
    END IF;

    IF l_document_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_document_ids.COUNT LOOP
        UPDATE INVENTORY_DOCUMENT
           SET SOURCE_ID = NULL
         WHERE SOURCE_ID = l_document_ids(i);

        DELETE FROM BILL_REFUND
         WHERE RETURN_DOCUMENT_ID = l_document_ids(i);
        DELETE FROM BILL_VIETTEL_DISPATCH
         WHERE DOCUMENT_ID = l_document_ids(i);
        DELETE FROM INVENTORY_DOCUMENT_LINE
         WHERE DOCUMENT_ID = l_document_ids(i);
        DELETE FROM INVENTORY_HISTORY
         WHERE DOCUMENT_ID = l_document_ids(i);
        DELETE FROM V008_BACKUP_LINE
         WHERE DOCUMENT_ID = l_document_ids(i);
        DELETE FROM V008_BACKUP_HISTORY
         WHERE DOCUMENT_ID = l_document_ids(i);
        DELETE FROM V008_BACKUP_DOC
         WHERE ID = l_document_ids(i);
        DELETE FROM INVENTORY_DOCUMENT
         WHERE ID = l_document_ids(i);
      END LOOP;
    END IF;

    IF l_bill_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_bill_ids.COUNT LOOP
        DELETE FROM BILL_CUSTOMER_REQUEST
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM BILL_CHECKOUT_REQUEST
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM BILL_VIETTEL_EVENT
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM BILL_VIETTEL_TRACKING
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM BILL_VIETTEL_DISPATCH
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM BILL_REFUND
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM PAYMENT_HISTORY
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM BILL_HISTORY
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM INVENTORY_HISTORY
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM BILL_DETAIL
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM V008_BACKUP_BILL
         WHERE ID = l_bill_ids(i);
        DELETE FROM V008_BACKUP_BD
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM V008_BACKUP_HISTORY
         WHERE BILL_ID = l_bill_ids(i);
        DELETE FROM BILL
         WHERE ID = l_bill_ids(i);
      END LOOP;
    END IF;

    IF l_customer_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_customer_ids.COUNT LOOP
        DELETE FROM BILL_CUSTOMER_REQUEST
         WHERE CUSTOMER_ID = l_customer_ids(i);
        DELETE FROM BILL_CHECKOUT_REQUEST
         WHERE CUSTOMER_ID = l_customer_ids(i);
        DELETE FROM CART_DETAIL
         WHERE CART_ID IN (SELECT ID FROM CART WHERE CUSTOMER_ID = l_customer_ids(i));
        DELETE FROM CART
         WHERE CUSTOMER_ID = l_customer_ids(i);
        DELETE FROM ADDRESS
         WHERE CUSTOMER_ID = l_customer_ids(i);
        DELETE FROM CUSTOMER
         WHERE ID = l_customer_ids(i);
      END LOOP;
    END IF;

    DELETE FROM USERS
     WHERE ID BETWEEN 128 AND 151
       AND ROLE_ID = 1
       AND CREATED_AT >= TIMESTAMP '2026-11-08 16:45:23'
       AND CREATED_AT < TIMESTAMP '2026-11-08 16:45:24';

    IF l_detail_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_detail_ids.COUNT LOOP
        DELETE FROM CART_DETAIL
         WHERE PRODUCT_DETAIL_ID = l_detail_ids(i);
        DELETE FROM BILL_DETAIL
         WHERE PRODUCT_DETAIL_ID = l_detail_ids(i);
        DELETE FROM INVENTORY_DOCUMENT_LINE
         WHERE PRODUCT_DETAIL_ID = l_detail_ids(i);
        DELETE FROM INVENTORY_HISTORY
         WHERE PRODUCT_DETAIL_ID = l_detail_ids(i);
        DELETE FROM STOCK_COST_ADJUSTMENT
         WHERE PRODUCT_DETAIL_ID = l_detail_ids(i);
        DELETE FROM V008_BACKUP_BD
         WHERE PRODUCT_DETAIL_ID = l_detail_ids(i);
        DELETE FROM V008_BACKUP_LINE
         WHERE PRODUCT_DETAIL_ID = l_detail_ids(i);
        DELETE FROM V008_BACKUP_HISTORY
         WHERE PRODUCT_DETAIL_ID = l_detail_ids(i);
      END LOOP;
    END IF;

    IF l_product_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_product_ids.COUNT LOOP
        DELETE FROM INVENTORY_COST_OPENING
         WHERE PRODUCT_ID = l_product_ids(i);
        DELETE FROM PRODUCT_IMAGE
         WHERE PRODUCT_ID = l_product_ids(i);
        DELETE FROM VOUCHER_PRODUCT
         WHERE PRODUCT_ID = l_product_ids(i);
        DELETE FROM V008_BACKUP_PD
         WHERE PRODUCT_ID = l_product_ids(i);
        DELETE FROM V008_BACKUP_PRODUCT
         WHERE ID = l_product_ids(i);
        DELETE FROM PRODUCT_DETAIL
         WHERE PRODUCT_ID = l_product_ids(i);
        DELETE FROM PRODUCT
         WHERE ID = l_product_ids(i);
      END LOOP;
    END IF;

    IF l_voucher_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_voucher_ids.COUNT LOOP
        SELECT COUNT(*)
          INTO v_references
          FROM BILL b
          JOIN VOUCHER v ON v.CODE = b.VOUCHER_CODE
         WHERE v.ID = l_voucher_ids(i);

        IF v_references = 0 THEN
          DELETE FROM VOUCHER_PRODUCT
           WHERE VOUCHER_ID = l_voucher_ids(i);
          DELETE FROM ADMIN_AUDIT
           WHERE OBJECT_TYPE = 'VOUCHER'
             AND OBJECT_ID = l_voucher_ids(i);
          DELETE FROM V008_BACKUP_AUDIT
           WHERE OBJECT_TYPE = 'VOUCHER'
             AND OBJECT_ID = l_voucher_ids(i);
          DELETE FROM VOUCHER
           WHERE ID = l_voucher_ids(i);
        END IF;
      END LOOP;
    END IF;

    IF l_category_ids.COUNT > 0 THEN
      DELETE FROM CATEGORY
       WHERE ID BETWEEN 154 AND 160
         AND PARENT_ID = 153;
      DELETE FROM CATEGORY
       WHERE ID = 153
         AND CATEGORY_NAME = N'Thời trang demo';
    END IF;

    IF l_brand_ids.COUNT > 0 THEN
      FOR i IN 1 .. l_brand_ids.COUNT LOOP
        DELETE FROM BRAND
         WHERE ID = l_brand_ids(i);
      END LOOP;
    END IF;

    INSERT INTO SHOP_MIGRATION (VERSION) VALUES ('V015');
    COMMIT;
    DBMS_OUTPUT.PUT_LINE('V015 demo-data cleanup completed; all MANAGER accounts were preserved.');
  ELSE
    DBMS_OUTPUT.PUT_LINE('V015 is already recorded; no changes were made.');
  END IF;
EXCEPTION
  WHEN OTHERS THEN
    ROLLBACK;
    RAISE;
END;
/
