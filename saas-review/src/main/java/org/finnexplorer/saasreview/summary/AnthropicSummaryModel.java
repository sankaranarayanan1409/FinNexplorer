package org.finnexplorer.saasreview.summary;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import com.anthropic.models.messages.StructuredOutputConfig;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AnthropicSummaryModel implements SummaryModel {

    private static final long MAX_TOKENS = 16_000;

    private final String model;
    private final String effort;

    // Made on first use, so the app starts without ANTHROPIC_API_KEY.
    private AnthropicClient client;

    public AnthropicSummaryModel(
            @Value("${app.summary.model}") String model,
            @Value("${app.summary.effort}") String effort) {
        this.model = model;
        this.effort = effort;
    }

    @Override
    public Result summarize(String planName, List<ReviewInput> reviews) {
        StructuredMessageCreateParams<DraftSummary> params =
                MessageCreateParams.builder()
                        .model(model)
                        .maxTokens(MAX_TOKENS)
                        .system(SummaryPrompt.SYSTEM)
                        .addUserMessage(SummaryPrompt.user(planName, reviews))
                        .outputConfig(
                                StructuredOutputConfig.<DraftSummary>builder()
                                        .format(DraftSummary.class)
                                        .effort(OutputConfig.Effort.of(effort))
                                        .build())
                        .build();

        StructuredMessage<DraftSummary> response = client().messages().create(params);
        StopReason stop = response.stopReason().orElse(null);
        if (!StopReason.END_TURN.equals(stop)) {
            // A refusal or a cut off answer. The old summary stays.
            throw new IllegalStateException("The model did not finish: " + stop);
        }
        DraftSummary summary =
                response.content().stream()
                        .flatMap(block -> block.text().stream())
                        .findFirst()
                        .orElseThrow()
                        .text();
        return new Result(summary, response.usage().inputTokens(), response.usage().outputTokens());
    }

    @Override
    public String name() {
        return model;
    }

    private synchronized AnthropicClient client() {
        if (client == null) {
            client = AnthropicOkHttpClient.fromEnv();
        }
        return client;
    }
}
