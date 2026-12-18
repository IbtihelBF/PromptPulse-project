package com.novastack.promptpulse.service;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.stereotype.Service;
import com.novastack.promptpulse.model.Engineer;
import com.novastack.promptpulse.model.UsageLog;
import com.novastack.promptpulse.repository.EngineerRepository;
import com.novastack.promptpulse.repository.UsageLogRepository;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

@Service
public class AiAssistantService {

    private final ChatClient chatClient;
    private final EngineerRepository engineerRepository;
    private final UsageLogRepository usageRepository;
    private static final double QUOTA_WARNING_PERCENTAGE = 80.0;
    
    public AiAssistantService( ChatModel chatModel, SessionService sessionService, SyncMcpToolCallbackProvider mcpTools,  EngineerRepository engineerRepository, UsageLogRepository usageRepository) {
        this.engineerRepository = engineerRepository;
        this.usageRepository = usageRepository;
        this.chatClient = ChatClient.builder(chatModel)

            .defaultSystem("""
                You are PromptPulse AI, an assistant for monitoring
                AI token consumption, engineers, quotas and AI models.

                IMPORTANT RULES:

                1. Never invent database information.
                2. Never invent engineer names or token counts.
                3. Never use placeholder names such as Engineer A
                   or Engineer B.
                4. When actual database information is needed,
                   use the available database tools.
                5. If information cannot be retrieved, explain why.
                6. Answer in the same language as the user.
                7. Keep answers clear and concise.

                For general questions, answer normally.
                For database questions, use actual retrieved data.
                """)

            .defaultTools(mcpTools)

            .defaultAdvisors(
                SessionAdvisors.builder(sessionService).build()
            )

            .build();
    }

    public String ask(String question, String conversationId) {

        validateRequest(question, conversationId);

        String normalized = normalizeText(question);

        if (isIndividualUsageQuestion(normalized)) {
            Engineer engineer = findEngineerMentioned(normalized);

            if (engineer != null) {
                return getEngineerMonthlyUsage(engineer);
            }
        }

        if (isTeamUsageQuestion(normalized)) {
            return getAllEngineersUsage();
        }

        if (isQuotaQuestion(normalized)) {
            return getEngineersNearQuota();
        }

        if (isModelSummaryQuestion(normalized)) {
            return getModelUsageSummary();
        }

        return chatClient.prompt()
            .user(question)
            .advisors(
                SessionAdvisors.session(conversationId)
            )
            .call()
            .content();
    }

    private String normalizeText(String text) {

        return Normalizer.normalize(text, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .toLowerCase(Locale.ROOT)
            .replaceAll("\\s+", " ")
            .trim();
    }

    private boolean isIndividualUsageQuestion(String question) {

        if (isQuotaQuestion(question)) {
            return false;
        }

        return question.contains("how many tokens") || question.contains("how much token") || question.contains("token consumption") || question.contains("tokens used")  || question.contains("tokens has") || question.contains("consumed this month") || question.contains("used this month") || question.contains("usage this month");
    }

    private Engineer findEngineerMentioned(String question) {

        List<Engineer> engineers = engineerRepository.findAll();

        for (Engineer engineer : engineers) {

            if (engineer.getFullName() == null) {
                continue;
            }

            String normalizedName =
                normalizeText(engineer.getFullName());

            if (question.contains(normalizedName)) {
                return engineer;
            }
        }

        return null;
    }

    private String getEngineerMonthlyUsage(Engineer engineer) {
        YearMonth currentMonth = YearMonth.now();
        LocalDateTime start = currentMonth.atDay(1).atStartOfDay();
        
        LocalDateTime end =currentMonth.plusMonths(1)
                .atDay(1).atStartOfDay();

        Long result = usageRepository.calculateMonthlyConsumedTokens(
                engineer.getId(),
                start,
                end
            );

        long consumed = result == null ? 0L : result;
        return engineer.getFullName()  + " has used " + formatNumber(consumed) + " tokens this month.";
    }

    private boolean isTeamUsageQuestion(String question) {
        return question.contains("each engineer") || question.contains("all engineers") || question.contains("every engineer") || question.contains("team consumption") || question.contains("engineers usage") || question.contains("engineer consumption") || question.contains("team usage");
    }

    private boolean isQuotaQuestion(String question) {

        return question.contains("close to their quota") || question.contains("near their quota") || question.contains("approaching their quota") || question.contains("monthly quota") || question.contains("quota limit") || question.contains("near quota") || question.contains("quota");
    }

    private boolean isModelSummaryQuestion(String question) {
        return question.contains("model usage") || question.contains("usage by model")  || question.contains("ai model") || question.contains("models usage") || question.contains("summary of model");
    }

    private String getAllEngineersUsage() {

        YearMonth currentMonth = YearMonth.now();
        LocalDateTime start =currentMonth.atDay(1).atStartOfDay();

        LocalDateTime end = currentMonth.plusMonths(1)
                .atDay(1).atStartOfDay();

        List<Engineer> engineers = engineerRepository.findAll();

        if (engineers.isEmpty()) {
            return "No engineers are registered in the database.";
        }

        StringBuilder response = new StringBuilder();
        response.append("Monthly token consumption for ")
            .append(currentMonth)
            .append(":\n\n");

        long grandTotal = 0;
        for (Engineer engineer : engineers) {

            Long result = usageRepository.calculateMonthlyConsumedTokens(
                    engineer.getId(),
                    start,
                    end
                );

            long consumed = result == null ? 0L : result;
            grandTotal += consumed;
            response.append("- ")
                .append(engineer.getFullName())
                .append(": ")
                .append(formatNumber(consumed))
                .append(" tokens\n");
        }

        response.append("\nTotal team consumption: ")
            .append(formatNumber(grandTotal))
            .append(" tokens.");

        return response.toString();
    }

    private String getEngineersNearQuota() {

        YearMonth currentMonth = YearMonth.now();

        LocalDateTime start = currentMonth.atDay(1).atStartOfDay();

        LocalDateTime end = currentMonth.plusMonths(1)
                .atDay(1).atStartOfDay();

        List<Engineer> engineers = engineerRepository.findAll();

        if (engineers.isEmpty()) {
            return "No engineers are registered in the database.";
        }
        StringBuilder response = new StringBuilder();

        response.append( "Engineers using at least 80% of their monthly quota:\n\n");

        boolean found = false;
        for (Engineer engineer : engineers) {
            Long result = usageRepository.calculateMonthlyConsumedTokens(
                    engineer.getId(),
                    start,
                    end
                );

            long consumed = result == null ? 0L : result;
            Long quotaValue = engineer.getMonthlyTokenLimit();
            long quota = quotaValue == null ? 0L : quotaValue;

            if (quota <= 0) {
                continue;
            }

            double percentage = consumed * 100.0 / quota;
            long remaining = Math.max(0L, quota - consumed);
            if (percentage >= QUOTA_WARNING_PERCENTAGE) {
                found = true;
                response.append("- ")
                    .append(engineer.getFullName())
                    .append("\n  Consumed: ")
                    .append(formatNumber(consumed))
                    .append(" / ")
                    .append(formatNumber(quota))
                    .append(" tokens")
                    .append("\n  Remaining: ")
                    .append(formatNumber(remaining))
                    .append(" tokens")
                    .append("\n  Quota usage: ")
                    .append(String.format(
                        Locale.US,
                        "%.1f%%",
                        percentage
                    ))
                    .append("\n\n");
            }
        }

        if (!found) {
            response.append( "No engineers have reached 80% of their monthly quota." );
        }

        response.append( "\nThe warning threshold is 80% of the monthly quota." );

        return response.toString();
    }

    private String getModelUsageSummary() {

        YearMonth currentMonth = YearMonth.now();

        LocalDateTime start = currentMonth.atDay(1).atStartOfDay();

        LocalDateTime end = currentMonth.plusMonths(1)
                .atDay(1).atStartOfDay();

        List<UsageLog> usages = usageRepository.findAllByOrderByUsedAtDesc();

        Map<String, long[]> modelTotals = new LinkedHashMap<>();

        for (UsageLog usage : usages) {
            if (usage.getUsedAt() == null
                    || usage.getUsedAt().isBefore(start)
                    || !usage.getUsedAt().isBefore(end)) {

                continue;
            }

            String provider = "Unknown provider";
            String modelName = "Unknown model";

            if (usage.getModel() != null) {

                if (usage.getModel().getProvider() != null) {
                    provider = usage.getModel().getProvider();
                }

                if (usage.getModel().getModelName() != null) {
                    modelName = usage.getModel().getModelName();
                }
            }

            String key = provider + " - " + modelName;
            long[] totals = modelTotals.computeIfAbsent(
                key,
                k -> new long[3]
            );

            Long input = usage.getInputTokens();
            Long output = usage.getOutputTokens();
            totals[0] += input == null ? 0L : input;
            totals[1] += output == null ? 0L : output;
            totals[2]++;
        }

        if (modelTotals.isEmpty()) {
            return "No AI model usage records were found for " + currentMonth + ".";
        }

        StringBuilder response = new StringBuilder();

        response.append("AI model usage summary for ")
            .append(currentMonth)
            .append(":\n\n");

        long grandInput = 0;
        long grandOutput = 0;
        long grandEvents = 0;

        for (Map.Entry<String, long[]> entry : modelTotals.entrySet()) {
            long[] totals = entry.getValue();
            long totalTokens = totals[0] + totals[1];

            grandInput += totals[0];
            grandOutput += totals[1];
            grandEvents += totals[2];

            response.append("- ")
                .append(entry.getKey())
                .append("\n  Input tokens: ")
                .append(formatNumber(totals[0]))
                .append("\n  Output tokens: ")
                .append(formatNumber(totals[1]))
                .append("\n  Total tokens: ")
                .append(formatNumber(totalTokens))
                .append("\n  Usage events: ")
                .append(totals[2])
                .append("\n\n");
        }

        response.append("TOTAL MODEL CONSUMPTION")
            .append("\nInput tokens: ")
            .append(formatNumber(grandInput))
            .append("\nOutput tokens: ")
            .append(formatNumber(grandOutput))
            .append("\nTotal tokens: ")
            .append(formatNumber(grandInput + grandOutput))
            .append("\nUsage events: ")
            .append(grandEvents);

        return response.toString();
    }

    private String formatNumber(long value) {

        return NumberFormat
            .getIntegerInstance(Locale.US)
            .format(value);
    }

    private void validateRequest(
            String question,
            String conversationId) {

        if (question == null || question.isBlank()) {

            throw new IllegalArgumentException(
                "Question must not be empty."
            );
        }

        if (conversationId == null || conversationId.isBlank()) {
            throw new IllegalArgumentException(
                "Conversation ID must not be empty."
            );
        }
    }

    public Flux<String> askStream(
            String question,
            String conversationId) {

        validateRequest(question, conversationId);

        return Flux.defer(() -> {

            String normalized = normalizeText(question);
            if (isIndividualUsageQuestion(normalized)
                    && findEngineerMentioned(normalized) != null) {

                return Flux.just(ask(question, conversationId));
            }

            if (isTeamUsageQuestion(normalized)  || isQuotaQuestion(normalized)|| isModelSummaryQuestion(normalized)) {

                return Flux.just(ask(question, conversationId));
            }

            return chatClient.prompt()
                .user(question)
                .advisors(
                    SessionAdvisors.session(conversationId)
                )
                .stream()
                .content();

        }).subscribeOn(Schedulers.boundedElastic());
    }
}
