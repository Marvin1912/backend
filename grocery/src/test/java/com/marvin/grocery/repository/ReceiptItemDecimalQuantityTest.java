package com.marvin.grocery.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.grocery.configuration.FlywayConfig;
import com.marvin.grocery.entity.ReceiptEntity;
import com.marvin.grocery.entity.ReceiptItemEntity;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Verifies that the receipt item quantity column keeps three decimals. */
@DataJpaTest
@Import(FlywayConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class ReceiptItemDecimalQuantityTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15");

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void storesFractionalQuantity() {
        final ReceiptEntity receipt = entityManager.persist(new ReceiptEntity());
        final ReceiptItemEntity item = new ReceiptItemEntity();
        item.setReceipt(receipt);
        item.setName("Bananen");
        item.setSinglePrice(new BigDecimal("1.99"));
        item.setQuantity(new BigDecimal("0.532"));
        item.setPrice(new BigDecimal("1.06"));

        final Long id = entityManager.persistAndFlush(item).getId();
        entityManager.clear();

        assertThat(entityManager.find(ReceiptItemEntity.class, id).getQuantity()).isEqualByComparingTo("0.532");
    }
}
