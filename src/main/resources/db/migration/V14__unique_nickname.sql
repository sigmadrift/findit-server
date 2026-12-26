-- 닉네임을 한 사람만 쓰게 한다. nickname_key 는 대소문자와 _ - 를 뺀 비교용 값이다.
ALTER TABLE profiles ADD COLUMN nickname_key VARCHAR(100);

UPDATE profiles SET nickname = btrim(nickname) WHERE nickname IS NOT NULL;

-- 같은 키를 여럿이 쓰고 있으면 먼저 만든 프로필만 닉네임을 지킨다.
UPDATE profiles p
SET nickname_key = k.key
FROM (
    SELECT id,
           lower(replace(replace(nickname, '-', ''), '_', '')) AS key,
           row_number() OVER (
               PARTITION BY lower(replace(replace(nickname, '-', ''), '_', ''))
               ORDER BY created_at, id) AS rn
    FROM profiles
    WHERE nickname IS NOT NULL
) k
WHERE p.id = k.id AND k.rn = 1 AND k.key <> '';

-- 닉네임을 잃은 사용자는 다음 로그인 때 닉네임을 다시 정한다.
UPDATE profiles SET nickname = NULL WHERE nickname IS NOT NULL AND nickname_key IS NULL;

CREATE UNIQUE INDEX uq_profiles_nickname_key ON profiles (nickname_key);
