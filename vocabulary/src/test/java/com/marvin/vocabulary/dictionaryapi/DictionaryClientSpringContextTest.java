package com.marvin.vocabulary.dictionaryapi;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/**
 * Verifies that Spring can instantiate {@link DictionaryClient} as a bean, guarding against ambiguous constructors.
 */
class DictionaryClientSpringContextTest {

    @Test
    void springShouldCreateDictionaryClientBean() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(
                HtmlCleaner.class, WiktionaryResponseMapper.class, DictionaryClient.class)) {
            assertThat(context.getBean(DictionaryClient.class)).isNotNull();
        }
    }
}
