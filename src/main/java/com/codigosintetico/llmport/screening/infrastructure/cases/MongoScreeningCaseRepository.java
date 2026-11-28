package com.codigosintetico.llmport.screening.infrastructure.cases;

import com.codigosintetico.llmport.screening.domain.ScreeningCase;
import com.codigosintetico.llmport.screening.domain.ScreeningCaseRepository;
import com.codigosintetico.llmport.screening.domain.ScreeningDecision;
import com.codigosintetico.llmport.screening.domain.ScreeningGround;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import java.util.Date;
import java.util.Optional;
import org.bson.Document;

public final class MongoScreeningCaseRepository implements ScreeningCaseRepository {

    private final MongoCollection<Document> cases;

    public MongoScreeningCaseRepository(MongoCollection<Document> cases) {
        this.cases = cases;
    }

    @Override
    public void save(ScreeningCase screeningCase) {
        cases.replaceOne(Filters.eq("_id", screeningCase.transferId()), toDocument(screeningCase),
                new ReplaceOptions().upsert(true));
    }

    @Override
    public Optional<ScreeningCase> findByTransferId(String transferId) {
        return Optional.ofNullable(cases.find(Filters.eq("_id", transferId)).first())
                .map(MongoScreeningCaseRepository::toScreeningCase);
    }

    private static Document toDocument(ScreeningCase screeningCase) {
        return new Document("_id", screeningCase.transferId())
                .append("decision", screeningCase.decision().name())
                .append("ground", screeningCase.ground().name())
                .append("reason", screeningCase.reason())
                .append("policyClauseIds", screeningCase.policyClauseIds())
                .append("promptReference", screeningCase.promptReference())
                .append("answeredBy", screeningCase.answeredBy())
                .append("decidedAt", Date.from(screeningCase.decidedAt()));
    }

    private static ScreeningCase toScreeningCase(Document document) {
        return new ScreeningCase(document.getString("_id"),
                ScreeningDecision.valueOf(document.getString("decision")),
                ScreeningGround.valueOf(document.getString("ground")), document.getString("reason"),
                document.getList("policyClauseIds", String.class), document.getString("promptReference"),
                document.getString("answeredBy"), document.getDate("decidedAt").toInstant());
    }
}
