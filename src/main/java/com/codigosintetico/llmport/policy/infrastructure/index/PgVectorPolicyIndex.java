package com.codigosintetico.llmport.policy.infrastructure.index;

import com.codigosintetico.llmport.policy.domain.Embedding;
import com.codigosintetico.llmport.policy.domain.PolicyClause;
import com.codigosintetico.llmport.policy.domain.PolicyIndex;
import jakarta.persistence.EntityManager;
import java.util.Arrays;
import java.util.List;
import org.springframework.transaction.support.TransactionTemplate;

public final class PgVectorPolicyIndex implements PolicyIndex {

    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS policy_clauses (
                id VARCHAR(64) PRIMARY KEY, title VARCHAR(200) NOT NULL, text TEXT NOT NULL,
                embedding vector(%d) NOT NULL)""";
    private static final String UPSERT = """
            INSERT INTO policy_clauses (id, title, text, embedding)
            VALUES (:id, :title, :text, CAST(:embedding AS vector))
            ON CONFLICT (id) DO UPDATE
            SET title = EXCLUDED.title, text = EXCLUDED.text, embedding = EXCLUDED.embedding""";
    private static final String NEAREST_BY_COSINE_DISTANCE = """
            SELECT id, title, text FROM policy_clauses
            ORDER BY embedding <=> CAST(:embedding AS vector) LIMIT :limit""";

    private final EntityManager entityManager;
    private final TransactionTemplate transactions;

    public PgVectorPolicyIndex(EntityManager entityManager, TransactionTemplate transactions, int dimensions) {
        this.entityManager = entityManager;
        this.transactions = transactions;
        transactions.executeWithoutResult(_ -> initSchema(dimensions));
    }

    private void initSchema(int dimensions) {
        entityManager.createNativeQuery("CREATE EXTENSION IF NOT EXISTS vector").executeUpdate();
        entityManager.createNativeQuery(CREATE_TABLE.formatted(dimensions)).executeUpdate();
    }

    @Override
    public void store(PolicyClause clause, Embedding embedding) {
        transactions.executeWithoutResult(_ -> upsert(clause, embedding));
    }

    private void upsert(PolicyClause clause, Embedding embedding) {
        entityManager.createNativeQuery(UPSERT)
                .setParameter("id", clause.id()).setParameter("title", clause.title())
                .setParameter("text", clause.text()).setParameter("embedding", literalOf(embedding))
                .executeUpdate();
    }

    @Override
    public List<PolicyClause> nearestTo(Embedding embedding, int limit) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(NEAREST_BY_COSINE_DISTANCE)
                .setParameter("embedding", literalOf(embedding)).setParameter("limit", limit).getResultList();
        return rows.stream().map(PgVectorPolicyIndex::toClause).toList();
    }

    private static PolicyClause toClause(Object[] row) {
        return new PolicyClause((String) row[0], (String) row[1], (String) row[2]);
    }

    private static String literalOf(Embedding embedding) {
        return Arrays.toString(embedding.values());
    }
}
