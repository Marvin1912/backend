package com.marvin.vocabulary.dictionaryapi;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/**
 * Verifies that Spring can instantiate {@link DictionaryClient} as a bean, guarding against ambiguous constructors.
 */
class DictionaryClientSpringContextTest {

    @Test
    void springShouldCreateDictionaryClientBean() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(DataSource.class, () -> Mockito.mock(DataSource.class));
            context.register(DictionaryRepository.class, DictionaryClient.class);
            context.refresh();
            assertThat(context.getBean(DictionaryClient.class)).isNotNull();
        }
    }
}
