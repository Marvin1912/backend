package com.marvin.vocabulary.dictionaryimport;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.vocabulary.suggestion.WordSuggestionService;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/**
 * Verifies that Spring can wire the dictionary import and suggestion beans, guarding against missing bean annotations.
 */
class DictionaryImportSpringContextTest {

    @Test
    void springShouldCreateDictionaryImportAndSuggestionBeans() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(DataSource.class, () -> Mockito.mock(DataSource.class));
            context.scan("com.marvin.vocabulary.dictionaryimport", "com.marvin.vocabulary.suggestion");
            context.refresh();
            assertThat(context.getBean(DictionaryImportService.class)).isNotNull();
            assertThat(context.getBean(WordSuggestionService.class)).isNotNull();
        }
    }
}
