package com.ecommerce.util;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * The threads on which services run independent queries in parallel. Each query gets its own thread, and so its
 * own Hibernate session.
 *
 * <p>Only for reads outside {@link Transactions#run}: a transaction belongs to one thread, so a query started
 * here would not see its changes. A query running here must not wait for another one started here.</p>
 */
public final class ParallelQueries {

    /** Each thread can hold a database connection: keep this well below hibernate.connection.pool_size (10). */
    private static final int THREADS = 5;

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(THREADS, _task -> {
        Thread _thread = new Thread(_task, "parallel-query");
        _thread.setDaemon(true); // only reads run here, so nothing is lost if the app stops
        return _thread;
    });

    private ParallelQueries() {
    }

    /** The shared executor, passed to the services that need it. */
    public static ExecutorService executor() {
        return EXECUTOR;
    }

    /**
     * Waits until every query is done. If one failed, throws its exception, as a direct call would;
     * after the timeout, throws a DataAccessException. Queries that have not started yet are then dropped.
     */
    public static void awaitAll(long timeoutSeconds, CompletableFuture<?>... queries) {
        try {
            CompletableFuture.allOf(queries).get(timeoutSeconds, TimeUnit.SECONDS);
        } catch (ExecutionException _exception) {
            if (_exception.getCause() instanceof RuntimeException _cause) {
                throw _cause;
            }
            throw new DataAccessException("A parallel query failed", _exception.getCause());
        } catch (TimeoutException _exception) {
            cancel(queries);
            throw new DataAccessException("The queries took longer than " + timeoutSeconds + " seconds", _exception);
        } catch (InterruptedException _exception) {
            cancel(queries);
            Thread.currentThread().interrupt();
            throw new DataAccessException("Interrupted while waiting for the queries", _exception);
        }
    }

    private static void cancel(CompletableFuture<?>[] queries) {
        List.of(queries).forEach(_query -> _query.cancel(false));
    }

    public static void shutdown() {
        EXECUTOR.shutdownNow();
    }
}
