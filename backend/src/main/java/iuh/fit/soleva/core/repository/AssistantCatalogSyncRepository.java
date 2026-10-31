package iuh.fit.soleva.core.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.*;

@Repository
public class AssistantCatalogSyncRepository {
    private final JdbcTemplate jdbc;
    public AssistantCatalogSyncRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }

    public record Job(long productId, long revision, boolean forceRefresh, int attempts,
                      String indexedHash, String token) { }
    public record Summary(long pending, long processing, long retrying, LocalDateTime lastSyncedAt) { }

    public void enqueue(long productId, boolean force) {
        jdbc.update("""
                INSERT INTO assistant_catalog_sync_jobs(product_id,force_refresh) VALUES (?,?)
                ON DUPLICATE KEY UPDATE revision=revision+1,pending=TRUE,
                  force_refresh=(force_refresh OR VALUES(force_refresh)),attempts=0,
                  next_attempt_at=UTC_TIMESTAMP(6),last_error_code=NULL
                """,productId,force);
    }

    public void enqueueCategory(long categoryId) { enqueueProducts(" WHERE category_id=?",false,false,categoryId); }

    /** Must execute in one transaction: category/product updates and this queue commit together. */
    public long enqueueAll(boolean force) {
        enqueueProducts("",force,!force);
        // Also reconcile products deleted directly in SQL, not just through ProductService.
        jdbc.update("""
                UPDATE assistant_catalog_sync_jobs j LEFT JOIN products p ON p.id=j.product_id
                SET j.revision=j.revision+1,j.pending=TRUE,j.attempts=0,
                    j.next_attempt_at=UTC_TIMESTAMP(6),j.last_error_code=NULL
                WHERE p.id IS NULL AND (j.indexed_hash IS NOT NULL OR j.pending=TRUE)
                  AND (?=TRUE OR j.pending=FALSE)
                """,force);
        return Objects.requireNonNull(jdbc.queryForObject(
                "SELECT COUNT(*) FROM assistant_catalog_sync_jobs WHERE pending=TRUE",Long.class));
    }

    private void enqueueProducts(String where, boolean force, boolean preservePending, Object... values) {
        var args=new ArrayList<Object>(); args.add(force); Collections.addAll(args,values);
        String duplicate=preservePending ? """
                 ON DUPLICATE KEY UPDATE revision=IF(pending,revision,revision+1),
                  next_attempt_at=IF(pending,next_attempt_at,UTC_TIMESTAMP(6)),pending=TRUE
                """ : """
                 ON DUPLICATE KEY UPDATE revision=revision+1,pending=TRUE,
                  force_refresh=(force_refresh OR VALUES(force_refresh)),attempts=0,
                  next_attempt_at=UTC_TIMESTAMP(6),last_error_code=NULL
                """;
        jdbc.update("""
                INSERT INTO assistant_catalog_sync_jobs(product_id,force_refresh)
                SELECT id,? FROM products
                """+where+duplicate,args.toArray());
    }

    /** Caller owns a short transaction; no network operation is allowed before commit. */
    public Optional<Job> claim() {
        var jobs=jdbc.query("""
                SELECT product_id,revision,force_refresh,attempts,indexed_hash
                FROM assistant_catalog_sync_jobs
                WHERE pending=TRUE AND next_attempt_at<=UTC_TIMESTAMP(6)
                  AND (lock_token IS NULL OR locked_until<=UTC_TIMESTAMP(6))
                ORDER BY next_attempt_at,product_id LIMIT 1 FOR UPDATE SKIP LOCKED
                """,(row,n) -> new Job(row.getLong("product_id"),row.getLong("revision"),
                row.getBoolean("force_refresh"),row.getInt("attempts"),row.getString("indexed_hash"),UUID.randomUUID().toString()));
        if (jobs.isEmpty()) return Optional.empty();
        var job=jobs.getFirst();
        jdbc.update("UPDATE assistant_catalog_sync_jobs SET lock_token=?,locked_until=DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 10 MINUTE) WHERE product_id=?",
                job.token(),job.productId());
        return Optional.of(job);
    }

    public void complete(Job job, String hash) {
        // If the product changed during embedding, preserve the newer generation for the next pass.
        jdbc.update("""
                UPDATE assistant_catalog_sync_jobs SET indexed_hash=?,last_synced_at=UTC_TIMESTAMP(6),
                  pending=(revision<>?),force_refresh=IF(revision=?,FALSE,force_refresh),attempts=0,
                  next_attempt_at=UTC_TIMESTAMP(6),last_error_code=NULL,lock_token=NULL,locked_until=NULL
                WHERE product_id=? AND lock_token=?
                """,hash,job.revision(),job.revision(),job.productId(),job.token());
    }

    public void retry(Job job, String errorCode, int delaySeconds) {
        jdbc.update("""
                UPDATE assistant_catalog_sync_jobs SET attempts=IF(revision=?,attempts+1,0),
                  next_attempt_at=IF(revision=?,TIMESTAMPADD(SECOND,?,UTC_TIMESTAMP(6)),UTC_TIMESTAMP(6)),
                  last_error_code=IF(revision=?, ?,NULL),lock_token=NULL,locked_until=NULL
                WHERE product_id=? AND lock_token=?
                """,job.revision(),job.revision(),delaySeconds,job.revision(),errorCode,job.productId(),job.token());
    }

    public Summary summary() {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(pending=TRUE),0) pending,
                  COALESCE(SUM(pending=TRUE AND lock_token IS NOT NULL AND locked_until>UTC_TIMESTAMP(6)),0) processing,
                  COALESCE(SUM(pending=TRUE AND attempts>0),0) retrying,MAX(last_synced_at) synced
                FROM assistant_catalog_sync_jobs
                """,(row,n) -> new Summary(row.getLong("pending"),row.getLong("processing"),row.getLong("retrying"),
                row.getObject("synced",LocalDateTime.class)));
    }
}
