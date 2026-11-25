-- OPTIONAL: hides old placeholder-photo catalog entries. Does not delete orders, variants or products.
SET NAMES utf8mb4;
START TRANSACTION;
UPDATE products p SET p.lifecycle_status='INACTIVE',p.catalog_revision=p.catalog_revision+1,p.version=p.version+1 WHERE (p.code REGEXP '^SVL-00[1-9]$|^SVL-01[0-2]$|^SV-1[01][0-9]$|^SV-120$') AND p.lifecycle_status='ACTIVE' AND EXISTS(SELECT 1 FROM product_images i WHERE i.product_id=p.id AND i.media_kind='LOCAL_SPRITE') AND NOT EXISTS(SELECT 1 FROM product_images i WHERE i.product_id=p.id AND i.media_kind='FILE');
INSERT INTO assistant_catalog_sync_jobs(product_id,revision,pending,force_refresh,next_attempt_at) SELECT p.id,p.catalog_revision,1,1,CURRENT_TIMESTAMP(6) FROM products p WHERE p.lifecycle_status='INACTIVE' AND (p.code REGEXP '^SVL-00[1-9]$|^SVL-01[0-2]$|^SV-1[01][0-9]$|^SV-120$') ON DUPLICATE KEY UPDATE revision=VALUES(revision),pending=1,force_refresh=1,next_attempt_at=CURRENT_TIMESTAMP(6);
COMMIT;
