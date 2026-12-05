SET DEFINE OFF;
SET SERVEROUTPUT ON;
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK;

-- Run manually as CLOTHING_SHOP after taking a backup and stopping application writers.
DECLARE
  v_v018 PLS_INTEGER;
  v_applied PLS_INTEGER;
  v_table PLS_INTEGER;
  v_columns PLS_INTEGER;
  v_constraints PLS_INTEGER;
BEGIN
  SELECT COUNT(*) INTO v_v018 FROM SHOP_MIGRATION WHERE VERSION = 'V018';
  IF v_v018 <> 1 THEN
    RAISE_APPLICATION_ERROR(-20019, 'V019 stopped: V018 banner layouts must be applied exactly once.');
  END IF;

  SELECT COUNT(*) INTO v_applied FROM SHOP_MIGRATION WHERE VERSION = 'V019';
  IF v_applied > 1 THEN
    RAISE_APPLICATION_ERROR(-20019, 'V019 stopped: duplicate migration records exist.');
  END IF;

  SELECT COUNT(*) INTO v_table FROM USER_TABLES WHERE TABLE_NAME = 'STORE_BANNER_SLOT_IMAGES';
  IF v_table = 0 THEN
    IF v_applied = 1 THEN
      RAISE_APPLICATION_ERROR(-20019, 'V019 stopped: the recorded banner slot image table is missing.');
    END IF;
    EXECUTE IMMEDIATE q'~CREATE TABLE STORE_BANNER_SLOT_IMAGES (
      SETTINGS_ID NUMBER(1,0) DEFAULT 1 NOT NULL,
      SLOT_INDEX NUMBER(1,0) NOT NULL,
      IMAGE_ORDER NUMBER(2,0) NOT NULL,
      IMAGE_URL VARCHAR2(1000 CHAR) NOT NULL,
      CONSTRAINT PK_STORE_BANNER_SLOT_IMAGES
        PRIMARY KEY (SETTINGS_ID, SLOT_INDEX, IMAGE_ORDER),
      CONSTRAINT CK_STORE_BANNER_SLOT_SETTINGS CHECK (SETTINGS_ID = 1),
      CONSTRAINT CK_STORE_BANNER_SLOT_INDEX CHECK (SLOT_INDEX BETWEEN 1 AND 5),
      CONSTRAINT CK_STORE_BANNER_IMAGE_ORDER CHECK (IMAGE_ORDER BETWEEN 1 AND 10),
      CONSTRAINT FK_STORE_BANNER_SLOT_SETTINGS
        FOREIGN KEY (SETTINGS_ID) REFERENCES STORE_BANNER_SETTINGS(ID) ON DELETE CASCADE
    )~';
  END IF;

  SELECT COUNT(*)
    INTO v_columns
    FROM USER_TAB_COLUMNS
   WHERE TABLE_NAME = 'STORE_BANNER_SLOT_IMAGES'
     AND ((COLUMN_NAME = 'SETTINGS_ID' AND DATA_TYPE = 'NUMBER' AND DATA_PRECISION = 1)
       OR (COLUMN_NAME = 'SLOT_INDEX' AND DATA_TYPE = 'NUMBER' AND DATA_PRECISION = 1)
       OR (COLUMN_NAME = 'IMAGE_ORDER' AND DATA_TYPE = 'NUMBER' AND DATA_PRECISION = 2)
       OR (COLUMN_NAME = 'IMAGE_URL' AND DATA_TYPE = 'VARCHAR2' AND CHAR_LENGTH = 1000));
  IF v_columns <> 4 THEN
    RAISE_APPLICATION_ERROR(-20019, 'V019 stopped: banner slot image columns have an unexpected definition.');
  END IF;

  SELECT COUNT(*)
    INTO v_constraints
    FROM USER_CONSTRAINTS
   WHERE TABLE_NAME = 'STORE_BANNER_SLOT_IMAGES'
     AND STATUS = 'ENABLED'
     AND CONSTRAINT_NAME IN (
       'PK_STORE_BANNER_SLOT_IMAGES',
       'CK_STORE_BANNER_SLOT_SETTINGS',
       'CK_STORE_BANNER_SLOT_INDEX',
       'CK_STORE_BANNER_IMAGE_ORDER',
       'FK_STORE_BANNER_SLOT_SETTINGS'
     );
  IF v_constraints <> 5 THEN
    RAISE_APPLICATION_ERROR(-20019, 'V019 stopped: banner slot image constraints are missing or disabled.');
  END IF;
END;
/

DECLARE
  v_applied PLS_INTEGER;
  v_constraints PLS_INTEGER;
  v_rows PLS_INTEGER;
  v_singleton_rows PLS_INTEGER;
  v_bad PLS_INTEGER;
  v_layout STORE_BANNER_SETTINGS.LAYOUT%TYPE;
  v_url1 STORE_BANNER_SETTINGS.IMAGE_URL%TYPE;
  v_url2 STORE_BANNER_SETTINGS.IMAGE_URL_2%TYPE;
  v_url3 STORE_BANNER_SETTINGS.IMAGE_URL_3%TYPE;
  v_url4 STORE_BANNER_SETTINGS.IMAGE_URL_4%TYPE;
  v_url5 STORE_BANNER_SETTINGS.IMAGE_URL_5%TYPE;
  v_url STORE_BANNER_SETTINGS.IMAGE_URL%TYPE;
  v_order PLS_INTEGER;

  PROCEDURE ensure_image(p_slot PLS_INTEGER, p_order PLS_INTEGER, p_url VARCHAR2) IS
    v_conflicts PLS_INTEGER;
  BEGIN
    SELECT COUNT(*)
      INTO v_conflicts
      FROM STORE_BANNER_SLOT_IMAGES
     WHERE SETTINGS_ID = 1
       AND SLOT_INDEX = p_slot
       AND IMAGE_ORDER = p_order
       AND IMAGE_URL <> p_url;
    IF v_conflicts > 0 THEN
      RAISE_APPLICATION_ERROR(-20019, 'V019 stopped: existing slot image data conflicts with legacy banner settings.');
    END IF;

    INSERT INTO STORE_BANNER_SLOT_IMAGES (SETTINGS_ID, SLOT_INDEX, IMAGE_ORDER, IMAGE_URL)
    SELECT 1, p_slot, p_order, p_url
      FROM DUAL
     WHERE NOT EXISTS (
       SELECT 1
         FROM STORE_BANNER_SLOT_IMAGES
        WHERE SETTINGS_ID = 1 AND SLOT_INDEX = p_slot AND IMAGE_ORDER = p_order
     );
  END;
BEGIN
  SELECT COUNT(*) INTO v_applied FROM SHOP_MIGRATION WHERE VERSION = 'V019';

  SELECT COUNT(*) INTO v_rows FROM STORE_BANNER_SETTINGS;
  SELECT COUNT(*) INTO v_singleton_rows FROM STORE_BANNER_SETTINGS WHERE ID = 1;
  IF v_rows <> 1 OR v_singleton_rows <> 1 THEN
    RAISE_APPLICATION_ERROR(-20019, 'V019 stopped: the singleton banner settings row is missing or duplicated.');
  END IF;

  IF v_applied = 0 THEN
    SELECT LAYOUT, IMAGE_URL, IMAGE_URL_2, IMAGE_URL_3, IMAGE_URL_4, IMAGE_URL_5
      INTO v_layout, v_url1, v_url2, v_url3, v_url4, v_url5
      FROM STORE_BANNER_SETTINGS
     WHERE ID = 1;

    IF v_layout = 'CAROUSEL' THEN
      v_order := 0;
      FOR slot_index IN 1..5 LOOP
        v_url := CASE slot_index
          WHEN 1 THEN v_url1
          WHEN 2 THEN v_url2
          WHEN 3 THEN v_url3
          WHEN 4 THEN v_url4
          WHEN 5 THEN v_url5
        END;
        IF v_url IS NOT NULL AND TRIM(v_url) IS NOT NULL THEN
          v_order := v_order + 1;
          ensure_image(1, v_order, v_url);
        END IF;
      END LOOP;

      UPDATE STORE_BANNER_SETTINGS
         SET LAYOUT = 'SINGLE',
             IMAGE_URL = (SELECT IMAGE_URL FROM STORE_BANNER_SLOT_IMAGES
                           WHERE SETTINGS_ID = 1 AND SLOT_INDEX = 1 AND IMAGE_ORDER = 1),
             IMAGE_URL_2 = NULL,
             IMAGE_URL_3 = NULL,
             IMAGE_URL_4 = NULL,
             IMAGE_URL_5 = NULL
       WHERE ID = 1;
    ELSE
      FOR slot_index IN 1..5 LOOP
        v_url := CASE slot_index
          WHEN 1 THEN v_url1
          WHEN 2 THEN v_url2
          WHEN 3 THEN v_url3
          WHEN 4 THEN v_url4
          WHEN 5 THEN v_url5
        END;
        IF v_url IS NOT NULL AND TRIM(v_url) IS NOT NULL THEN
          ensure_image(slot_index, 1, v_url);
        END IF;
      END LOOP;
    END IF;
  END IF;

  SELECT COUNT(*)
    INTO v_bad
    FROM STORE_BANNER_SETTINGS s
   WHERE s.LAYOUT IS NULL
      OR s.LAYOUT NOT IN ('SINGLE', 'LARGE_LEFT_2', 'LARGE_LEFT_4')
      OR (s.ENABLED = 1 AND
          (SELECT COUNT(*) FROM STORE_BANNER_SLOT_IMAGES i
            WHERE i.SETTINGS_ID = s.ID AND i.SLOT_INDEX = 1) = 0)
      OR (s.ENABLED = 1 AND s.LAYOUT IN ('LARGE_LEFT_2', 'LARGE_LEFT_4')
          AND (SELECT COUNT(*) FROM STORE_BANNER_SLOT_IMAGES i
                WHERE i.SETTINGS_ID = s.ID AND i.SLOT_INDEX = 2) = 0)
      OR (s.ENABLED = 1 AND s.LAYOUT IN ('LARGE_LEFT_2', 'LARGE_LEFT_4')
          AND (SELECT COUNT(*) FROM STORE_BANNER_SLOT_IMAGES i
                WHERE i.SETTINGS_ID = s.ID AND i.SLOT_INDEX = 3) = 0)
      OR (s.ENABLED = 1 AND s.LAYOUT = 'LARGE_LEFT_4'
          AND (SELECT COUNT(*) FROM STORE_BANNER_SLOT_IMAGES i
                WHERE i.SETTINGS_ID = s.ID AND i.SLOT_INDEX = 4) = 0)
      OR (s.ENABLED = 1 AND s.LAYOUT = 'LARGE_LEFT_4'
          AND (SELECT COUNT(*) FROM STORE_BANNER_SLOT_IMAGES i
                WHERE i.SETTINGS_ID = s.ID AND i.SLOT_INDEX = 5) = 0);
  IF v_bad > 0 THEN
    RAISE_APPLICATION_ERROR(-20019, 'V019 stopped: existing banner layout or slot image data is invalid.');
  END IF;

  SELECT COUNT(*)
    INTO v_bad
    FROM (
      SELECT SLOT_INDEX, COUNT(*) image_count, MIN(IMAGE_ORDER) first_order,
             MAX(IMAGE_ORDER) last_order
        FROM STORE_BANNER_SLOT_IMAGES
       WHERE SETTINGS_ID = 1
       GROUP BY SLOT_INDEX
      HAVING COUNT(*) > 10 OR MIN(IMAGE_ORDER) <> 1 OR MAX(IMAGE_ORDER) <> COUNT(*)
    );
  IF v_bad > 0 THEN
    RAISE_APPLICATION_ERROR(-20019, 'V019 stopped: banner slot images exceed limits or have gaps in order.');
  END IF;

  SELECT COUNT(*)
    INTO v_constraints
    FROM USER_CONSTRAINTS
   WHERE TABLE_NAME = 'STORE_BANNER_SETTINGS'
     AND CONSTRAINT_NAME = 'CK_STORE_BANNER_LAYOUT';
  IF v_constraints > 1 THEN
    RAISE_APPLICATION_ERROR(-20019, 'V019 stopped: the banner layout constraint is ambiguous.');
  ELSIF v_constraints = 1 THEN
    SELECT COUNT(*)
      INTO v_bad
      FROM USER_CONSTRAINTS
     WHERE TABLE_NAME = 'STORE_BANNER_SETTINGS'
       AND CONSTRAINT_NAME = 'CK_STORE_BANNER_LAYOUT'
       AND CONSTRAINT_TYPE = 'C';
    IF v_bad <> 1 THEN
      RAISE_APPLICATION_ERROR(-20019, 'V019 stopped: the banner layout constraint has an unexpected type.');
    END IF;
    EXECUTE IMMEDIATE 'ALTER TABLE STORE_BANNER_SETTINGS DROP CONSTRAINT CK_STORE_BANNER_LAYOUT';
  END IF;
  EXECUTE IMMEDIATE q'~ALTER TABLE STORE_BANNER_SETTINGS
    ADD CONSTRAINT CK_STORE_BANNER_LAYOUT
    CHECK (LAYOUT IN ('SINGLE', 'LARGE_LEFT_2', 'LARGE_LEFT_4'))~';

  IF v_applied = 0 THEN
    INSERT INTO SHOP_MIGRATION (VERSION) VALUES ('V019');
    DBMS_OUTPUT.PUT_LINE('V019 per-slot banner carousels enabled.');
  ELSE
    DBMS_OUTPUT.PUT_LINE('V019 is already recorded; per-slot banner images were verified.');
  END IF;
  COMMIT;
EXCEPTION
  WHEN OTHERS THEN
    ROLLBACK;
    RAISE;
END;
/
