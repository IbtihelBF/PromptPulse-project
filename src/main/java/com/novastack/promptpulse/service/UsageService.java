package com.novastack.promptpulse.service;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.novastack.promptpulse.dto.UsageResponse;
import com.novastack.promptpulse.exception.ResourceNotFoundException;
import com.novastack.promptpulse.model.Engineer;
import com.novastack.promptpulse.model.LlmModel;
import com.novastack.promptpulse.model.UsageLog;
import com.novastack.promptpulse.repository.EngineerRepository;
import com.novastack.promptpulse.repository.LlmModelRepository;
import com.novastack.promptpulse.repository.UsageLogRepository;

@Service
public class UsageService {
    private final EngineerRepository engineerRepository;
    private final LlmModelRepository modelRepository;
    private final UsageLogRepository usageLogRepository;
    public UsageService(EngineerRepository engineerRepository, LlmModelRepository modelRepository, UsageLogRepository usageLogRepository) {
        this.engineerRepository = engineerRepository;
        this.modelRepository = modelRepository;
        this.usageLogRepository = usageLogRepository;
    }

    @Transactional
    public UsageLog recordUsage(Long engineerId, Long modelId, Long inputTokens, Long outputTokens, String purpose) {
        if (engineerId == null || modelId == null) {
            throw new IllegalArgumentException( "Engineer ID and Model ID are required." );
        }

        if (inputTokens == null || outputTokens == null
                || inputTokens < 0 || outputTokens < 0) {
            throw new IllegalArgumentException("Token quantities must be non-negative." );
        }

        if (purpose == null || purpose.isBlank()) {
            throw new IllegalArgumentException( "Purpose is required.");
        }

        Engineer engineer = engineerRepository.findById(engineerId)
                .orElseThrow(() -> new ResourceNotFoundException("Engineer not found: " + engineerId));

        LlmModel model = modelRepository.findById(modelId)
                .orElseThrow(() -> new ResourceNotFoundException(
                    "Model not found: " + modelId
                ));

        if (!engineer.isActive()) {
            throw new IllegalArgumentException( "Engineer is inactive." );
        }

        if (!model.isActive()) {
            throw new IllegalArgumentException( "Model is inactive." );
        }

        UsageLog usageLog = new UsageLog(
                engineer,
                model,
                inputTokens,
                outputTokens,
                purpose,
                LocalDateTime.now()
        );

        return usageLogRepository.save(usageLog);
    }

    public List<UsageResponse> getAllUsages() {
        return usageLogRepository.findAll()
                .stream()
                .map(u -> new UsageResponse(
                        u.getId(),
                        u.getEngineer().getId(),
                        u.getEngineer().getFullName(),
                        u.getModel().getId(),
                        u.getModel().getModelName(),
                        u.getInputTokens(),
                        u.getOutputTokens(),
                        u.getPurpose(),
                        u.getUsedAt()
                ))
                .toList();
    }

    public Long getMonthlyConsumedTokens(Long engineerId) {

        LocalDateTime start = LocalDateTime.now()
                .withDayOfMonth(1)
                .toLocalDate()
                .atStartOfDay();

        LocalDateTime end = start.plusMonths(1);
        return usageLogRepository.calculateMonthlyConsumedTokens(
                engineerId, start, end
        );
    }
}