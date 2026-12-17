package ru.mirea.autoservice.filter;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;


class SearchMaskTest {

    @Test
    void plainTextBecomesContainsPattern() {
        assertThat(SearchMask.pattern("Иванов")).isEqualTo("%иванов%");
    }

    @Test
    void starAndQuestionBecomeSqlWildcards() {
        assertThat(SearchMask.pattern("А123*")).isEqualTo("а123%");
        assertThat(SearchMask.pattern("A?3")).isEqualTo("a_3");
    }

    @Test
    void sqlWildcardsAreEscaped() {
        assertThat(SearchMask.pattern("100%_")).isEqualTo("%100\\%\\_%");
    }

    @Test
    void matchesSupportsMaskInMemory() {
        assertThat(SearchMask.matches("Замена масла", "Замена*")).isTrue();
        assertThat(SearchMask.matches("Замена масла", "масло")).isFalse();
        assertThat(SearchMask.matches("Замена масла", "*масла")).isTrue();
    }
}
