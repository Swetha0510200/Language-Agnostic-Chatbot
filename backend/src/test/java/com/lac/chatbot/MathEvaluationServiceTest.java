package com.lac.chatbot;

import com.lac.chatbot.service.MathEvaluationService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MathEvaluationServiceTest {

    private final MathEvaluationService mathService = new MathEvaluationService();

    @Test
    void evaluatesArithmeticPercentagesAndDiscounts() {
        var add = mathService.tryEvaluate("What is 2 + 3?");
        assertThat(add).isPresent();
        assertThat(add.get().formattedResult()).isEqualTo("5");

        var pct = mathService.tryEvaluate("Calculate 15% of 2400");
        assertThat(pct).isPresent();
        assertThat(pct.get().formattedResult()).isEqualTo("360");

        var disc = mathService.tryEvaluate("₹800 with a 15% discount");
        assertThat(disc).isPresent();
        assertThat(disc.get().formattedResult()).isEqualTo("680");

        var discAlt = mathService.tryEvaluate("15% off on Rs. 800");
        assertThat(discAlt).isPresent();
        assertThat(discAlt.get().formattedResult()).isEqualTo("680");

        var root = mathService.tryEvaluate("sqrt(144) + 8");
        assertThat(root).isPresent();
        assertThat(root.get().formattedResult()).isEqualTo("20");
    }
}
