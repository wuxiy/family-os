package com.familyos.ai;

import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Starts a short JDBC transaction only for persisting an already-computed AI
 * result. Tests and service-level callers can use the direct fallback without
 * requiring a transaction manager.
 */
@Component
public class AiWriteBoundary {

    private final TransactionTemplate transaction;
    private final boolean direct;

    public AiWriteBoundary(PlatformTransactionManager transactionManager) {
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.direct = false;
    }

    private AiWriteBoundary() {
        this.transaction = null;
        this.direct = true;
    }

    public static AiWriteBoundary direct() {
        return new AiWriteBoundary();
    }

    public <T> T execute(Supplier<T> work) {
        if (direct) {
            return work.get();
        }
        return transaction.execute(status -> work.get());
    }
}
