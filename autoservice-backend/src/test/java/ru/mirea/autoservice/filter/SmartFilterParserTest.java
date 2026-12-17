package ru.mirea.autoservice.filter;

import org.junit.jupiter.api.Test;
import ru.mirea.autoservice.domain.OrderStatus;
import ru.mirea.autoservice.domain.PriorityLevel;
import ru.mirea.autoservice.error.BadRequestException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


class SmartFilterParserTest {
    private final SmartFilterParser parser = new SmartFilterParser();

    @Test
    void parsesMixedSmartQuery() {
        OrderFilter result = parser.parse("Иванов авто:А123ВС77 стоимость>20000 срочно:да приоритет:высокий тег:срочный");
        assertThat(result.freeText()).isEqualTo("Иванов");
        assertThat(result.car()).isEqualTo("А123ВС77");
        assertThat(result.status()).isNull();
        assertThat(result.urgent()).isTrue();
        assertThat(result.priority()).isEqualTo(PriorityLevel.HIGH);
        assertThat(result.tag()).isEqualTo("срочный");
        assertThat(result.archived()).isFalse();
        assertThat(result.costs()).hasSize(1);
    }

    @Test
    void supportsQuotedFreeTextAndStatus() {
        OrderFilter result = parser.parse("\"Замена масла\" status:in_progress archived:all");
        assertThat(result.freeText()).isEqualTo("Замена масла");
        assertThat(result.status()).isEqualTo(OrderStatus.IN_PROGRESS);
        assertThat(result.archived()).isNull();
    }

    @Test
    void rejectsOutOfRangeCost() {
        assertThatThrownBy(() -> parser.parse("стоимость>20000000"))
                .isInstanceOf(BadRequestException.class);
    }
}
