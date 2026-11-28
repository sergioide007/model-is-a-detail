package com.codigosintetico.llmport.transfer.application;

import static com.codigosintetico.llmport.support.Bank.CLOCK;
import static com.codigosintetico.llmport.support.Bank.LUIS;
import static com.codigosintetico.llmport.support.Bank.ROSA;
import static com.codigosintetico.llmport.support.Bank.SHOP;
import static com.codigosintetico.llmport.support.Bank.pen;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codigosintetico.llmport.llm.infrastructure.provider.fake.FakeScenario;
import com.codigosintetico.llmport.screening.application.ScreeningService;
import com.codigosintetico.llmport.screening.domain.ScreeningPolicy;
import com.codigosintetico.llmport.shared.domain.NotFound;
import com.codigosintetico.llmport.support.Bank;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import com.codigosintetico.llmport.transfer.domain.TransferStatus;
import com.codigosintetico.llmport.transfer.infrastructure.idempotency.InMemoryIdempotencyStore;
import org.junit.jupiter.api.Test;

class TransferUseCasesTest {

    private final Bank bank = new Bank(FakeScenario.CLEAR);
    private final RequestTransfer request =
            new RequestTransfer(bank.transfers, new InMemoryIdempotencyStore(), bank.accounts, bank.journal, CLOCK);
    private final ScreenReceivedTransfers screen =
            new ScreenReceivedTransfers(bank.transfers, bank.accounts, bank.screening, bank.journal, new WorkLimits(20, 4));
    private final SettleApprovedTransfers settle =
            new SettleApprovedTransfers(bank.transfers, bank.accounts, Runnable::run, bank.journal, new BatchLimits(500, 2));
    private final TransferService transfers = new TransferService(bank.transfers, bank.accounts, bank.journal);

    @Test
    void trf1_aRequestedTransferIsStoredAsReceivedAndMovesNoMoney() {
        Transfer received = request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("500")));

        assertThat(received.status()).isEqualTo(TransferStatus.RECEIVED);
        assertThat(bank.accounts.find(SHOP).balance()).isEqualTo(pen("4000.00"));
    }

    @Test
    void trf2_theSameIdempotencyKeyReturnsTheSameTransfer() {
        Transfer first = request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("500")));
        Transfer retry = request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("500")));

        assertThat(retry.id()).isEqualTo(first.id());
    }

    @Test
    void trf1_aTransferToAnUnknownAccountIsRefused() {
        assertThatThrownBy(() -> request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, "PE-404", pen("500"))))
                .isInstanceOf(NotFound.class);
    }

    @Test
    void trf4_theWorkerScreensEveryReceivedTransferOnce() {
        for (int i = 0; i < 10; i++) {
            request.handle(Bank.ownerOf(ROSA), "key-" + i, new TransferOrder(ROSA, SHOP, pen("100")));
        }

        assertThat(screen.run()).isEqualTo(10);
        assertThat(screen.run()).isZero();
        assertThat(bank.usage.all()).hasSize(10);
    }

    @Test
    void trf4_aTransferClaimedByAnotherWorkerIsSkipped() {
        Transfer received = request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("100")));
        bank.transfers.save(received.startScreening());

        assertThat(screen.run()).isZero();
    }

    @Test
    void trf4_aTransferWhoseScreeningCrashesIsHeldInsteadOfStayingInScreening() {
        ScreeningService broken = new ScreeningService(null, new ScreeningPolicy(pen("10000"), pen("1000")), bank.cases, bank.journal, CLOCK);
        Transfer received = request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("100")));

        new ScreenReceivedTransfers(bank.transfers, bank.accounts, broken, bank.journal, new WorkLimits(20, 4)).run();

        assertThat(transfers.find(received.id()).status()).isEqualTo(TransferStatus.HELD);
    }

    @Test
    void trf5_theBatchSettlesApprovedTransfersAndMovesTheMoney() {
        for (int i = 0; i < 5; i++) {
            request.handle(Bank.ownerOf(ROSA), "key-" + i, new TransferOrder(ROSA, SHOP, pen("100")));
        }
        screen.run();

        assertThat(settle.run()).isEqualTo(5);
        assertThat(bank.accounts.find(ROSA).balance()).isEqualTo(pen("24500.00"));
        assertThat(bank.accounts.find(SHOP).balance()).isEqualTo(pen("4500.00"));
    }

    @Test
    void trf6_aTransferWithoutFundsAtSettlementIsRejectedByRuleNotByTheModel() {
        Transfer received = request.handle(Bank.ownerOf(LUIS), "key-1", new TransferOrder(LUIS, ROSA, pen("900")));
        screen.run();
        settle.run();

        Transfer rejected = transfers.find(received.id());
        assertThat(rejected.status()).isEqualTo(TransferStatus.REJECTED);
        assertThat(rejected.reason()).contains("insufficient funds");
    }

    @Test
    void trf7_aHeldTransferIsSettledOnlyAfterAHumanReleasesIt() {
        Transfer received = request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("15000")));
        screen.run();
        assertThat(transfers.find(received.id()).status()).isEqualTo(TransferStatus.HELD);
        assertThat(settle.run()).isZero();

        transfers.releaseAfterHumanReview(received.id(), "ana.torres");

        assertThat(settle.run()).isEqualTo(1);
        assertThat(transfers.find(received.id()).status()).isEqualTo(TransferStatus.SETTLED);
    }
}
