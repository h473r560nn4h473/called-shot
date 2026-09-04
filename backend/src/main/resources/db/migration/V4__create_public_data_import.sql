-- 공공데이터 가게 가져오기의 진행 기록. 시·도와 업종 묶음마다 한 줄이며 끊기면 last_page 다음 쪽부터 다시 받는다.
CREATE TABLE public_data_import (
    province_code VARCHAR(10) NOT NULL,
    kind          VARCHAR(20) NOT NULL,
    last_page     INT         NOT NULL DEFAULT 0,
    status        VARCHAR(10) NOT NULL,
    inserted      INT         NOT NULL DEFAULT 0,
    updated       INT         NOT NULL DEFAULT 0,
    skipped       INT         NOT NULL DEFAULT 0,
    fallback      INT         NOT NULL DEFAULT 0,
    started_at    DATETIME(6) NOT NULL,
    finished_at   DATETIME(6) NULL,
    PRIMARY KEY (province_code, kind)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
