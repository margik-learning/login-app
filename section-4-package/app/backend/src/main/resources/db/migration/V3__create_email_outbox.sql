-- Added by pathway section 4: emails waiting for the background worker (APP_ROLE=worker).
CREATE TABLE email_outbox (
  id BIGSERIAL PRIMARY KEY,
  to_email VARCHAR(320) NOT NULL,
  subject VARCHAR(200) NOT NULL,
  body TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  sent_at TIMESTAMPTZ
);
CREATE INDEX email_outbox_unsent ON email_outbox (id) WHERE sent_at IS NULL;
