package dev.peluci.doceenccoreapi.customer;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerTest {

    @Test
    void constructorEnforcesStoreNameConsistencyForRetailAndWholesale() {
        assertThatThrownBy(() -> new Customer("Ana", CustomerType.RETAIL, null, null, "Loja", null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new Customer("João", CustomerType.WHOLESALE, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);

        Customer retail = new Customer("Ana", CustomerType.RETAIL, null, null, null, null);
        Customer wholesale = new Customer("João", CustomerType.WHOLESALE, null, null, "Doces do João", null);
        assertThat(retail.getStoreName()).isNull();
        assertThat(wholesale.getStoreName()).isEqualTo("Doces do João");
    }
}
