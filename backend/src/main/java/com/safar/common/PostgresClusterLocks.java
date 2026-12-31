package com.safar.common;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Coordinates multi-replica scheduled tasks via PostgreSQL transaction-scoped advisory locks
 * ({@code pg_try_advisory_xact_lock}) so zero external Redis/ZooKeeper cluster is needed.
 */
@Component
public class PostgresClusterLocks {

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    public PostgresClusterLocks() {
        this((JdbcTemplate) null, null);
    }

    public PostgresClusterLocks(JdbcTemplate jdbcTemplate, TransactionTemplate transactionTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
    }

    @Autowired
    public PostgresClusterLocks(ObjectProvider<JdbcTemplate> jdbcProvider,
                                ObjectProvider<TransactionTemplate> txProvider) {
        this(
                jdbcProvider != null ? jdbcProvider.getIfAvailable() : null,
                txProvider != null ? txProvider.getIfAvailable() : null
        );
    }

    public boolean tryRunLocked(long lockKey, Runnable task) {
        if (jdbcTemplate == null || transactionTemplate == null) {
            task.run();
            return true;
        }
        try {
            Boolean ran = transactionTemplate.execute(status -> {
                Boolean acquired = jdbcTemplate.queryForObject(
                        "SELECT pg_try_advisory_xact_lock(?)",
                        Boolean.class,
                        lockKey
                );
                if (!Boolean.TRUE.equals(acquired)) {
                    return Boolean.FALSE;
                }
                task.run();
                return Boolean.TRUE;
            });
            return Boolean.TRUE.equals(ran);
        } catch (RuntimeException ex) {
            // If advisory lock query unavailable (e.g. non-PG mock), still run safely on single node
            task.run();
            return true;
        }
    }
}
