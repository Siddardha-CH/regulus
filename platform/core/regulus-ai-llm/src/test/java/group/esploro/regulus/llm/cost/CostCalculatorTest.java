package group.esploro.regulus.llm.cost;

import group.esploro.regulus.llm.LlmResponse.CostEstimate;
import group.esploro.regulus.llm.LlmResponse.TokenUsage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class CostCalculatorTest {

    private static final TokenUsage ONE_MILLION_EACH = new TokenUsage(1_000_000, 1_000_000, 2_000_000);
    private static final double TOLERANCE = 1e-9;

    private final Locale originalLocale = Locale.getDefault();
    private final CostCalculator calculator = new CostCalculator();

    @AfterEach
    void restoreLocale() {
        Locale.setDefault(originalLocale);
    }

    private static void assertCost(CostEstimate cost, double input, double output) {
        assertThat(cost.inputCost()).isCloseTo(input, within(TOLERANCE));
        assertThat(cost.outputCost()).isCloseTo(output, within(TOLERANCE));
        assertThat(cost.totalCost()).isCloseTo(input + output, within(TOLERANCE));
        assertThat(cost.currency()).isEqualTo("USD");
    }

    @Test
    void pricesAKnownModelPerMillionTokens() {
        assertCost(calculator.calculate("gpt-4o-mini", ONE_MILLION_EACH), 0.15, 0.60);
    }

    @Test
    void matchesModelNamesIgnoringCaseAndSurroundingSpaces() {
        assertCost(calculator.calculate(" GPT-4o ", ONE_MILLION_EACH), 2.50, 10.00);
        assertCost(calculator.calculate("Claude-3-Haiku", ONE_MILLION_EACH), 0.25, 1.25);
    }

    @Test
    void unknownModelUsesTheDefaultAndNullModelCostsNothing() {
        assertCost(calculator.calculate("some-new-model", ONE_MILLION_EACH), 5.0, 15.0);
        assertCost(calculator.calculate(null, ONE_MILLION_EACH), 0.0, 0.0);
    }

    @Test
    void upperCaseModelNamesArePricedCorrectlyUnderATurkishLocale() {
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));

        assertCost(calculator.calculate("GPT-4O-MINI", ONE_MILLION_EACH), 0.15, 0.60);
        assertCost(calculator.calculate("GEMINI-1.5-PRO", ONE_MILLION_EACH), 1.25, 5.00);
        assertCost(calculator.calculate("CLAUDE-3-HAIKU", ONE_MILLION_EACH), 0.25, 1.25);
    }

    @Test
    void nullUsageIsRejectedByName() {
        assertThatThrownBy(() -> calculator.calculate("gpt-4o", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("usage");
    }

    @Test
    void negativeTokenCountsAreRejected() {
        assertThatThrownBy(() -> calculator.calculate("gpt-4o", new TokenUsage(-1, 10, 9)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("promptTokens");
        assertThatThrownBy(() -> calculator.calculate("gpt-4o", new TokenUsage(10, -1, 9)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("completionTokens");
        assertThatThrownBy(() -> calculator.estimate("gpt-4o", "hello", -500))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("estimatedOutputTokens must not be negative: -500");
    }
}
