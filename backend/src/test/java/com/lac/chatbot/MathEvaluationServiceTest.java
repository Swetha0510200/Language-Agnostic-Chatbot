package com.lac.chatbot;

import com.lac.chatbot.service.GreetingService;
import com.lac.chatbot.service.MathEvaluationService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MathEvaluationServiceTest {

    private final MathEvaluationService math = new MathEvaluationService();
    private final GreetingService greeting = new GreetingService();

    @Test
    void evaluatesArithmeticAndPercentageExpressionsAccurately() {
        var pct = math.tryEvaluate("Calculate 15% of 2400");
        assertThat(pct).isPresent();
        assertThat(pct.get().formattedResult()).isEqualTo("360");

        var expr = math.tryEvaluate("What is (12 + 8) * 3 - sqrt(144)?");
        assertThat(expr).isPresent();
        assertThat(expr.get().formattedResult()).isEqualTo("48");

        assertThat(math.tryEvaluate("Who is eligible for PM-USP in 2026?")).isEmpty();
    }

    @Test
    void greetsUserByNameNaturallyForIntroductions() {
        assertThat(greeting.isGreetingOrPleasantry("Hii, I am Swetha.")).isTrue();
        assertThat(greeting.buildReply("Hii, I am Swetha.", "en"))
                .contains("Swetha")
                .contains("How can I help you today");
    }
}
