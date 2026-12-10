package com.example.creditpayment.application.port;

import com.example.creditpayment.domain.model.Credit;
import java.util.Optional;

public interface CreditRepository {

    Optional<Credit> findByCreditNumber(String creditNumber);

    /** Loads the credit holding a row lock so concurrent payments on the same credit are serialized. */
    Optional<Credit> findByCreditNumberForUpdate(String creditNumber);

    Credit save(Credit credit);
}
