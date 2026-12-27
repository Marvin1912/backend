package com.marvin.costs.repository;

import com.marvin.costs.entity.AccountBalanceEntity;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository of the closing balances of the bank accounts. */
public interface AccountBalanceRepository extends JpaRepository<AccountBalanceEntity, Long> {

    /**
     * Finds the balance of an account on one day.
     *
     * @param accountId   the identification of the account
     * @param balanceDate the day
     * @return the stored balance
     */
    Optional<AccountBalanceEntity> findByAccountIdAndBalanceDate(String accountId, LocalDate balanceDate);
}
