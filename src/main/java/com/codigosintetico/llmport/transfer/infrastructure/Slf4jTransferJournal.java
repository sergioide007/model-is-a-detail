package com.codigosintetico.llmport.transfer.infrastructure;

import com.codigosintetico.llmport.shared.infrastructure.logging.PrivateData;
import com.codigosintetico.llmport.transfer.application.TransferJournal;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.spi.LoggingEventBuilder;

final class Slf4jTransferJournal implements TransferJournal {

    private static final Logger LOG = LoggerFactory.getLogger("journal.transfer");

    @Override
    public void received(Transfer transfer) {
        describe(LOG.atInfo(), "transfer.received", transfer).log();
    }

    @Override
    public void receivedAgain(Transfer transfer) {
        describe(LOG.atInfo(), "transfer.received_again", transfer).log();
    }

    @Override
    public <T> T tracing(Transfer transfer, Supplier<T> work) {
        try (MDC.MDCCloseable _ = MDC.putCloseable("transferId", transfer.id())) {
            return work.get();
        }
    }

    @Override
    public void screened(Transfer transfer) {
        describe(LOG.atInfo(), "transfer.screened", transfer).addKeyValue("decidedBy", "screening-policy").log();
    }

    @Override
    public void screeningFailed(Transfer transfer, RuntimeException failure) {
        describe(LOG.atError(), "transfer.screening_failed", transfer)
                .addKeyValue("errorType", failure.getClass().getSimpleName())
                .addKeyValue("error", PrivateData.freeText(failure.getMessage())).log();
    }

    @Override
    public void settlementOutcome(Transfer transfer) {
        describe(LOG.atInfo(), "transfer.settlement", transfer).addKeyValue("decidedBy", "settlement-batch").log();
    }

    @Override
    public void settlementRolledBack(int transfers) {
        LOG.atWarn().setMessage("settlement.chunk_rolled_back").addKeyValue("transfers", transfers).log();
    }

    @Override
    public void reviewedBy(String reviewer, Transfer transfer) {
        describe(LOG.atInfo(), "transfer.reviewed", transfer)
                .addKeyValue("decidedBy", PrivateData.freeText(reviewer)).log();
    }

    private static LoggingEventBuilder describe(LoggingEventBuilder event, String fact, Transfer transfer) {
        TransferOrder order = transfer.order();
        return event.setMessage(fact).addKeyValue("transferId", transfer.id())
                .addKeyValue("status", transfer.status())
                .addKeyValue("amount", order.amount().amount().stripTrailingZeros().toPlainString())
                .addKeyValue("currency", order.amount().currency())
                .addKeyValue("from", PrivateData.account(order.sourceAccountId()))
                .addKeyValue("to", PrivateData.account(order.targetAccountId()));
    }
}
