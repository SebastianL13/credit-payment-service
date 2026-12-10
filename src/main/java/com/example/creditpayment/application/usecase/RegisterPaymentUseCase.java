package com.example.creditpayment.application.usecase;

import com.example.creditpayment.application.port.CreditRepository;
import com.example.creditpayment.application.port.PaymentRepository;
import com.example.creditpayment.application.port.SensitiveDataCipher;
import com.example.creditpayment.domain.exception.BusinessRuleException;
import com.example.creditpayment.domain.exception.CreditNotFoundException;
import com.example.creditpayment.domain.model.Allocation;
import com.example.creditpayment.domain.model.Credit;
import com.example.creditpayment.domain.model.Payment;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class RegisterPaymentUseCase {

    private static final Logger log = LoggerFactory.getLogger(RegisterPaymentUseCase.class);

    private final CreditRepository credits;
    private final PaymentRepository payments;
    private final SensitiveDataCipher cipher;
    private final PaymentRegisteredListener listener;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public RegisterPaymentUseCase(CreditRepository credits, PaymentRepository payments, SensitiveDataCipher cipher,
                                  PaymentRegisteredListener listener, Clock clock,
                                  PlatformTransactionManager transactionManager) {
        this.credits = credits;
        this.payments = payments;
        this.cipher = cipher;
        this.listener = listener;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Not annotated with {@code @Transactional} on purpose: when two requests race on the same channel reference the
     * unique constraint rejects the loser at commit time, and that failure must be handled outside the transaction.
     */
    public PaymentResult register(RegisterPaymentCommand command) {
        try {
            return transaction.execute(status -> registerInTransaction(command));
        } catch (DataIntegrityViolationException duplicate) {
            return transaction.execute(status -> payments
                    .findByChannelAndChannelReference(command.channel(), command.channelReference())
                    .map(existing -> replay(existing, command))
                    .orElseThrow(() -> duplicate));
        }
    }

    private PaymentResult registerInTransaction(RegisterPaymentCommand command) {
        var fastPath = payments.findByChannelAndChannelReference(command.channel(), command.channelReference());
        if (fastPath.isPresent()) {
            return replay(fastPath.get(), command);
        }
        Credit credit = credits.findByCreditNumberForUpdate(command.creditNumber())
                .orElseThrow(() -> new CreditNotFoundException(command.creditNumber()));
        // A concurrent retry may have committed while we waited for the credit lock.
        var afterLock = payments.findByChannelAndChannelReference(command.channel(), command.channelReference());
        if (afterLock.isPresent()) {
            return replay(afterLock.get(), command);
        }

        List<Allocation> allocations = credit.applyPayment(command.amount());
        String account = command.sourceAccount();
        Payment payment = new Payment(UUID.randomUUID(), credit.getCreditNumber(), command.channel(),
                command.channelReference(), command.amount(), cipher.encrypt(account),
                account.substring(account.length() - 4), command.extraPaymentType(), clock.instant());
        payment.recordOutcome(allocations, credit);

        credits.save(credit);
        payments.save(payment);
        listener.onPaymentRegistered(payment, credit);
        log.info("Payment applied credit={} channel={} reference={} amount={}", credit.getCreditNumber(),
                command.channel(), command.channelReference(), command.amount());
        return new PaymentResult(payment, false);
    }

    private PaymentResult replay(Payment existing, RegisterPaymentCommand command) {
        boolean sameIntent = existing.getCreditNumber().equals(command.creditNumber())
                && existing.getAmount().compareTo(command.amount()) == 0;
        if (!sameIntent) {
            throw new BusinessRuleException("REFERENCIA_REUTILIZADA",
                    "The channel reference was already used for a different payment");
        }
        log.info("Idempotent replay credit={} channel={} reference={}", existing.getCreditNumber(),
                existing.getChannel(), existing.getChannelReference());
        return new PaymentResult(existing, true);
    }
}
