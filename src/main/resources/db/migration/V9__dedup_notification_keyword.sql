-- 키워드 알림 멱등성 보장: (user_id, item_id, keyword) 당 1건만 허용한다.
-- 신규 판별 버그로 누적된 기존 중복 행을 정리한 뒤 유니크 인덱스를 만든다.
-- H2(테스트)와 PostgreSQL(운영) 모두에서 동작하도록 표준 SQL 로 작성한다.

-- 1) 중복 정리: 동일 (user_id, item_id, keyword) 그룹마다 id 가 가장 작은 1건만 남긴다.
DELETE FROM notification
WHERE type = 'keyword'
  AND id NOT IN (
      SELECT keep_id FROM (
          SELECT MIN(id) AS keep_id
          FROM notification
          WHERE type = 'keyword'
          GROUP BY user_id, item_id, keyword
      ) kept
  );

-- 2) 유니크 인덱스: (user_id, item_id, keyword).
--    item_id/keyword 가 NULL 인 비(非)키워드 알림은 NULL 이 서로 구별되어 영향받지 않는다.
CREATE UNIQUE INDEX IF NOT EXISTS ux_notification_keyword
    ON notification (user_id, item_id, keyword);
