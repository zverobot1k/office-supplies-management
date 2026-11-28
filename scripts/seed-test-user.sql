\getenv test_username TEST_USERNAME
\getenv test_password TEST_PASSWORD

\if :{?test_username}
\else
\echo 'TEST_USERNAME is required'
\quit 1
\endif

\if :{?test_password}
\else
\echo 'TEST_PASSWORD is required'
\quit 1
\endif

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO app_users (username, password_hash, role, must_change_password)
VALUES (:'test_username', crypt(:'test_password', gen_salt('bf', 12)), 'ADMIN', TRUE)
ON CONFLICT DO NOTHING;
