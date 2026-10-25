-- Filtered indexes allow multiple NULL values on SQL Server.
CREATE UNIQUE INDEX ux_newsletter_confirmation ON newsletter_subscriptions(confirmation_hash) WHERE confirmation_hash IS NOT NULL;
CREATE UNIQUE INDEX ux_newsletter_unsubscribe ON newsletter_subscriptions(unsubscribe_hash) WHERE unsubscribe_hash IS NOT NULL;
